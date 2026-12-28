#!/usr/bin/env bash
set -Eeuo pipefail
umask 077

readonly MYSQL_CONTAINER="saas-mysql"
readonly MYSQL_IMAGE="mysql:8.0"
readonly DATABASES=(
  saas_tenant
  saas_user
  saas_auth
  saas_course
  saas_learning
  saas_exam
  saas_trade
  saas_pay
  saas_promotion
  saas_message
  saas_remark
  saas_media
  saas_push
  saas_data
  saas_platform
)

usage() {
  cat <<'EOF'
用法：sudo bash backup-dev-mysql.sh --target dev

仅为 Docker Compose 管理的 saas-mysql (mysql:8.0) 生成逻辑备份。
脚本会检查容器名称、镜像和数据库清单；不停止服务、不修改数据库、不删除旧备份。
EOF
}

die() {
  printf '错误：%s\n' "$*" >&2
  exit 1
}

target=""
while (($#)); do
  case "$1" in
    --target)
      (($# >= 2)) || die "--target 缺少参数"
      target="$2"
      shift 2
      ;;
    --help|-h)
      usage
      exit 0
      ;;
    *)
      die "未知参数：$1（使用 --help 查看用法）"
      ;;
  esac
done

[[ "$target" == "dev" ]] || die "必须显式指定 --target dev"
[[ "$EUID" -eq 0 ]] || die "请使用 sudo 执行，以便访问 Docker 并安全保存备份"

for command_name in docker awk grep gzip sha256sum stat install chown id getent date hostname mktemp mv realpath rm rmdir chmod; do
  command -v "$command_name" >/dev/null 2>&1 || die "缺少命令：$command_name"
done

container_name="$(docker inspect --format '{{.Name}}' "$MYSQL_CONTAINER" 2>/dev/null || true)"
container_state="$(docker inspect --format '{{.State.Running}}' "$MYSQL_CONTAINER" 2>/dev/null || true)"
container_image="$(docker inspect --format '{{.Config.Image}}' "$MYSQL_CONTAINER" 2>/dev/null || true)"
[[ "$container_name" == "/$MYSQL_CONTAINER" ]] || die "找不到预期容器 $MYSQL_CONTAINER"
[[ "$container_state" == "true" ]] || die "$MYSQL_CONTAINER 当前未运行"
[[ "$container_image" == "$MYSQL_IMAGE" ]] || die "$MYSQL_CONTAINER 镜像为 '$container_image'，预期 '$MYSQL_IMAGE'"

backup_owner="${SUDO_USER:-root}"
id "$backup_owner" >/dev/null 2>&1 || die "无法识别备份目录所有者：$backup_owner"
backup_group="$(id -gn "$backup_owner")"
if [[ "$backup_owner" == "root" ]]; then
  backup_dir="/var/backups/saas/mysql"
  [[ ! -L "/var/backups/saas" && ! -L "$backup_dir" ]] || die "备份目录路径不能包含符号链接"
  install -d -m 0700 -o "$backup_owner" -g "$backup_group" -- "$backup_dir"
else
  owner_home="$(getent passwd "$backup_owner" | awk -F: '{print $6}')"
  [[ -n "$owner_home" && "$owner_home" == /* ]] || die "无法确定 $backup_owner 的 home 目录"
  backup_dir="$owner_home/saas-backups/mysql"
  [[ ! -L "$owner_home/saas-backups" && ! -L "$backup_dir" ]] || die "备份目录路径不能包含符号链接"
  install -d -m 0700 -o "$backup_owner" -g "$backup_group" -- "$owner_home/saas-backups" "$backup_dir"
fi

[[ ! -L "$backup_dir" ]] || die "备份目录不能是符号链接"
backup_dir="$(realpath -e -- "$backup_dir")"
[[ "$backup_dir" != "/" && ! -L "$backup_dir" ]] || die "备份目录无效"
case "$backup_dir" in
  /var/lib/mysql|/var/lib/mysql/*) die "备份目录不能位于 MySQL 数据目录内" ;;
esac

database_rows="$(docker exec "$MYSQL_CONTAINER" sh -ec '
  : "${MYSQL_ROOT_PASSWORD:?MySQL 容器没有 MYSQL_ROOT_PASSWORD}"
  export MYSQL_PWD="$MYSQL_ROOT_PASSWORD"
  exec mysql --user=root --batch --skip-column-names \
    --execute="SELECT SCHEMA_NAME FROM information_schema.SCHEMATA ORDER BY SCHEMA_NAME"
')" || die "无法读取 MySQL 数据库清单"

missing_databases=()
for database_name in "${DATABASES[@]}"; do
  if ! grep -Fxq "$database_name" <<<"$database_rows"; then
    missing_databases+=("$database_name")
  fi
done
((${#missing_databases[@]} == 0)) || die "开发库缺少预期数据库：${missing_databases[*]}"

actual_databases=()
while IFS= read -r database_name; do
  case "$database_name" in
    saas_*) actual_databases+=("$database_name") ;;
  esac
done <<<"$database_rows"
((${#actual_databases[@]} > 0)) || die "没有找到 saas_* 数据库"

timestamp="$(date '+%Y%m%dT%H%M%S%z')"
backup_name="saas-dev-mysql-$timestamp"
final_dir="$backup_dir/$backup_name"
[[ ! -e "$final_dir" ]] || die "备份目录已存在：$final_dir"

stage_dir="$(mktemp -d "$backup_dir/.${backup_name}.partial.XXXXXX")"
cleanup() {
  if [[ -n "${stage_dir:-}" && -d "$stage_dir" ]]; then
    rm -f -- "$stage_dir/${backup_name}.sql.gz" "$stage_dir/SHA256SUMS" "$stage_dir/metadata.txt"
    rmdir -- "$stage_dir" 2>/dev/null || true
  fi
}
trap cleanup EXIT

dump_path="$stage_dir/${backup_name}.sql.gz"
docker exec "$MYSQL_CONTAINER" sh -ec '
  : "${MYSQL_ROOT_PASSWORD:?MySQL 容器没有 MYSQL_ROOT_PASSWORD}"
  export MYSQL_PWD="$MYSQL_ROOT_PASSWORD"
  exec mysqldump --user=root \
    --default-character-set=utf8mb4 \
    --single-transaction --quick \
    --routines --triggers --events --hex-blob \
    --set-gtid-purged=OFF \
    --databases "$@"
' sh "${actual_databases[@]}" | gzip -c >"$dump_path" || die "mysqldump 失败；未发布备份"

[[ -s "$dump_path" ]] || die "生成的 SQL 备份为空"
gzip -t -- "$dump_path" || die "压缩文件校验失败"
(cd "$stage_dir" && sha256sum "${backup_name}.sql.gz" > SHA256SUMS) || die "生成 SHA-256 校验文件失败"

{
  printf 'target=development-database\n'
  printf 'created_at=%s\n' "$(date --iso-8601=seconds)"
  printf 'hostname=%s\n' "$(hostname -f 2>/dev/null || hostname)"
  printf 'mysql_container=%s\n' "$MYSQL_CONTAINER"
  printf 'mysql_image=%s\n' "$container_image"
  printf 'database_count=%s\n' "${#actual_databases[@]}"
  printf 'databases=%s\n' "$(IFS=,; printf '%s' "${actual_databases[*]}")"
  printf 'dump_options=single-transaction,quick,routines,triggers,events,hex-blob,set-gtid-purged=OFF\n'
} >"$stage_dir/metadata.txt"

chmod 0600 "$dump_path" "$stage_dir/SHA256SUMS" "$stage_dir/metadata.txt"
chmod 0700 "$stage_dir"
chown -R "$backup_owner:$backup_group" "$stage_dir"
mv -- "$stage_dir" "$final_dir"
stage_dir=""

printf '备份完成：%s\n' "$final_dir"
printf '校验方式：cd %q && sha256sum -c SHA256SUMS && gzip -t ./*.sql.gz\n' "$final_dir"

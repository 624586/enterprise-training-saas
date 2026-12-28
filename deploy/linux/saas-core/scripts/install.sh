#!/usr/bin/env bash
set -euo pipefail

if [[ "${EUID}" -ne 0 ]]; then
  echo "请使用 root 或有 sudo 权限执行：sudo bash scripts/install.sh"
  exit 1
fi

BASE_DIR="$(cd "$(dirname "$0")/.." && pwd)"
APP_DIR="/opt/saas/core"
CONFIG_DIR="/etc/saas/core"
UNIT_DIR="/etc/systemd/system"

if ! command -v java >/dev/null 2>&1; then
  echo "未找到 java，请先安装 JDK 17。"
  exit 1
fi

JAVA_VERSION="$(java -version 2>&1 | head -n 1)"
echo "Java: ${JAVA_VERSION}"

if ! id saas >/dev/null 2>&1; then
  useradd --system --create-home --shell /usr/sbin/nologin saas
fi

mkdir -p "${APP_DIR}/app" "${APP_DIR}/libs" "${APP_DIR}/scripts" "${CONFIG_DIR}"
install -d -o saas -g saas -m 0750 /home/saas/logs/csp
cp -f "${BASE_DIR}"/app/*.jar "${APP_DIR}/app/"
cp -f "${BASE_DIR}"/libs/*.jar "${APP_DIR}/libs/"
# 启动前等待中间件就绪的脚本，服务单元通过 ExecStartPre 调用
cp -f "${BASE_DIR}"/scripts/wait-middleware.sh "${APP_DIR}/scripts/"
chmod 755 "${APP_DIR}/scripts/wait-middleware.sh"
# 开发环境首次生成凭据时使用；脚本拒绝覆盖已有密钥文件
if [[ -f "${BASE_DIR}/scripts/generate-dev-secrets.sh" ]]; then
  cp -f "${BASE_DIR}/scripts/generate-dev-secrets.sh" "${APP_DIR}/scripts/"
  chmod 755 "${APP_DIR}/scripts/generate-dev-secrets.sh"
fi
# 开发环境 MySQL 备份工具，不会在安装时执行
if [[ -f "${BASE_DIR}/scripts/backup-dev-mysql.sh" ]]; then
  cp -f "${BASE_DIR}/scripts/backup-dev-mysql.sh" "${APP_DIR}/scripts/"
  chmod 750 "${APP_DIR}/scripts/backup-dev-mysql.sh"
fi
# 网关登录限流回归脚本仅手动运行，不在安装时执行。
if [[ -f "${BASE_DIR}/scripts/test-login-rate-limit.sh" ]]; then
  cp -f "${BASE_DIR}/scripts/test-login-rate-limit.sh" "${APP_DIR}/scripts/"
  chmod 750 "${APP_DIR}/scripts/test-login-rate-limit.sh"
fi

for env_file in "${BASE_DIR}"/config/*.env.example; do
  name="$(basename "${env_file}" .example)"
  target="${CONFIG_DIR}/${name}"
  if [[ ! -f "${target}" ]]; then
    cp "${env_file}" "${target}"
    echo "已生成配置：${target}"
  else
    echo "保留已有配置：${target}"
  fi
done

cp -f "${BASE_DIR}"/systemd/*.service "${UNIT_DIR}/"
systemctl daemon-reload

# Docker 必须先于 Java 服务开机启动，否则容器内的 MySQL/Redis/Nacos/RabbitMQ 不会随系统拉起
if systemctl list-unit-files docker.service >/dev/null 2>&1; then
  systemctl enable docker.service
  echo "已设置 Docker 开机启动"
else
  echo "警告：未找到 docker.service，请确认 Docker 已安装并开机自启"
fi

systemctl enable saas-tenant saas-user saas-auth saas-course saas-learning saas-exam saas-message saas-platform saas-gateway

chown -R saas:saas "${APP_DIR}"
chown root:root "${CONFIG_DIR}"/*.env
chmod 600 "${CONFIG_DIR}"/*.env

echo "注意：新生成的 env.example 配置含空密钥；首次启动前必须填入开发密钥。"
echo "安装完成。启动：bash scripts/start-all.sh"

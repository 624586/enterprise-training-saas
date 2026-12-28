#!/usr/bin/env bash
set -euo pipefail

TARGET="${1:-$HOME/saas/.env}"

if [[ -e "${TARGET}" || -L "${TARGET}" ]]; then
  echo "目标密钥文件已存在，拒绝覆盖：${TARGET}" >&2
  exit 1
fi

if ! command -v openssl >/dev/null 2>&1; then
  echo "未找到 openssl，无法生成开发环境随机密钥。" >&2
  exit 1
fi

mkdir -p "$(dirname "${TARGET}")"
umask 077
{
  printf 'SAAS_BIND_HOST=127.0.0.1\n'
  printf 'SAAS_MYSQL_ROOT_PASSWORD=%s\n' "$(openssl rand -hex 32)"
  printf 'SAAS_DB_APP_PASSWORD=%s\n' "$(openssl rand -hex 32)"
  printf 'SAAS_DB_ADMIN_PASSWORD=%s\n' "$(openssl rand -hex 32)"
  printf 'SAAS_REDIS_PASSWORD=%s\n' "$(openssl rand -hex 32)"
  printf 'SAAS_RABBITMQ_PASSWORD=%s\n' "$(openssl rand -hex 32)"
  printf 'SAAS_NACOS_AUTH_TOKEN=%s\n' "$(openssl rand -base64 48 | tr -d '\n')"
  printf 'SAAS_NACOS_AUTH_IDENTITY_VALUE=%s\n' "$(openssl rand -hex 32)"
  printf 'SAAS_NACOS_ADMIN_PASSWORD=%s\n' "$(openssl rand -hex 32)"
  printf 'SAAS_JWT_SECRET=%s\n' "$(openssl rand -hex 32)"
  printf 'SAAS_TRACE_SAMPLER_PROBABILITY=1.0\n'
  printf 'SAAS_ZIPKIN_ENABLED=false\n'
  printf 'SAAS_ZIPKIN_BASE_URL=http://localhost:9411\n'
} > "${TARGET}"

chmod 600 "${TARGET}"
echo "已生成仅当前用户可读的开发密钥文件：${TARGET}"

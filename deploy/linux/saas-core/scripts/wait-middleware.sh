#!/usr/bin/env bash
# 启动前等待中间件端口就绪，避免 Java 服务在 MySQL/Nacos 未起来时反复失败。
# 默认检查本机 Compose 端口映射；需要远端中间件时可通过环境变量覆盖。
set -uo pipefail

MIDDLEWARE_HOST="${SAAS_WAIT_MIDDLEWARE_HOST:-127.0.0.1}"
MYSQL_HOST="${SAAS_WAIT_MYSQL_HOST:-${MIDDLEWARE_HOST}}"
MYSQL_PORT="${SAAS_WAIT_MYSQL_PORT:-3306}"
REDIS_HOST="${SAAS_WAIT_REDIS_HOST:-${MIDDLEWARE_HOST}}"
REDIS_PORT="${SAAS_WAIT_REDIS_PORT:-6379}"
NACOS_HOST="${SAAS_WAIT_NACOS_HOST:-${MIDDLEWARE_HOST}}"
NACOS_PORT="${SAAS_WAIT_NACOS_PORT:-8848}"
RABBIT_HOST="${SAAS_WAIT_RABBIT_HOST:-${MIDDLEWARE_HOST}}"
RABBIT_PORT="${SAAS_WAIT_RABBIT_PORT:-5672}"
TIMEOUT_SECONDS="${SAAS_WAIT_TIMEOUT:-180}"

# 用 bash 内置 /dev/tcp 检查端口，不依赖 nc 等额外工具
port_ready() {
  local host="$1"
  local port="$2"
  timeout 2 bash -c ":</dev/tcp/${host}/${port}" >/dev/null 2>&1
}

wait_port() {
  local name="$1"
  local host="$2"
  local port="$3"
  local waited=0
  while [ "${waited}" -lt "${TIMEOUT_SECONDS}" ]; do
    if port_ready "${host}" "${port}"; then
      echo "[wait-middleware] ${name} ${host}:${port} 已就绪"
      return 0
    fi
    sleep 2
    waited=$((waited + 2))
  done
  echo "[wait-middleware] ${name} ${host}:${port} 在 ${TIMEOUT_SECONDS} 秒内未就绪" >&2
  return 1
}

wait_port MySQL "${MYSQL_HOST}" "${MYSQL_PORT}" || exit 1
wait_port Redis "${REDIS_HOST}" "${REDIS_PORT}" || exit 1
wait_port Nacos "${NACOS_HOST}" "${NACOS_PORT}" || exit 1
wait_port RabbitMQ "${RABBIT_HOST}" "${RABBIT_PORT}" || exit 1

echo "[wait-middleware] 全部中间件已就绪"

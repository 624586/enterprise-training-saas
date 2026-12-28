#!/usr/bin/env bash
set -euo pipefail

if [[ "${EUID}" -ne 0 ]]; then
  echo "请使用 root 或 sudo 执行。" >&2
  exit 1
fi

ZIPKIN_JAR="${1:-}"
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
UNIT_SOURCE="${SCRIPT_DIR}/../systemd/saas-zipkin.service"
APP_DIR="/opt/saas/core/app"
UNIT_TARGET="/etc/systemd/system/saas-zipkin.service"

if [[ ! -f "${ZIPKIN_JAR}" ]]; then
  echo "请提供已下载并校验的 Zipkin executable JAR 路径。" >&2
  exit 1
fi
if [[ ! -f "${UNIT_SOURCE}" ]]; then
  echo "缺少 systemd 单元：${UNIT_SOURCE}" >&2
  exit 1
fi
if ! id saas >/dev/null 2>&1; then
  echo "未找到 saas 服务账号，请先安装核心服务。" >&2
  exit 1
fi

install -d -o saas -g saas -m 0750 "${APP_DIR}"
install -o saas -g saas -m 0640 "${ZIPKIN_JAR}" "${APP_DIR}/zipkin-server.jar"
install -o root -g root -m 0644 "${UNIT_SOURCE}" "${UNIT_TARGET}"
systemctl daemon-reload
systemctl enable --now saas-zipkin.service
systemctl is-active --quiet saas-zipkin.service
systemctl --no-pager --full status saas-zipkin.service

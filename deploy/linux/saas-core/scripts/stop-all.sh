#!/usr/bin/env bash
set -euo pipefail
systemctl stop saas-gateway saas-course saas-platform saas-auth saas-user saas-tenant
echo "已停止核心服务。"

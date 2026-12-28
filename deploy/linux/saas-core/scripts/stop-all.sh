#!/usr/bin/env bash
set -euo pipefail
systemctl stop saas-gateway saas-platform saas-message saas-exam saas-learning saas-course saas-auth saas-user saas-tenant
echo "已停止 Java 服务。"

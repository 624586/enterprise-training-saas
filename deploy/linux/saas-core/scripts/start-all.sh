#!/usr/bin/env bash
set -euo pipefail
systemctl start saas-tenant
sleep 3
systemctl start saas-user
sleep 3
systemctl start saas-auth
systemctl start saas-course
systemctl start saas-learning
sleep 3
systemctl start saas-exam
systemctl start saas-message
sleep 3
systemctl start saas-platform
sleep 5
systemctl start saas-gateway
systemctl --no-pager --full status saas-tenant saas-user saas-auth saas-course saas-learning saas-exam saas-message saas-platform saas-gateway || true

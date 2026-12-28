#!/usr/bin/env bash
set -euo pipefail

units=(saas-gateway saas-course saas-learning saas-exam saas-message saas-platform saas-auth saas-user saas-tenant)
systemctl --no-pager --full status "${units[@]}" || true

failed=0
for unit in "${units[@]}"; do
  if ! systemctl is-active --quiet "${unit}"; then
    printf '服务未运行：%s (%s)\n' "${unit}" "$(systemctl is-active "${unit}" || true)" >&2
    failed=1
  fi
done

exit "${failed}"

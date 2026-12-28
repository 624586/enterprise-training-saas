#!/usr/bin/env bash
set -euo pipefail

# 在隔离的开发环境中运行。测试使用无效账号，不读取或提交真实用户凭据。
gateway_base_url="${GATEWAY_BASE_URL:-http://localhost:10010}"
login_url="${gateway_base_url%/}/as/auth/login"
probe_body='{"phone":"rate-limit-probe","password":"unused"}'

login_status() {
  curl --silent --show-error --output /dev/null --write-out '%{http_code}' \
    --connect-timeout 5 --max-time 15 \
    --header 'Content-Type: application/json' \
    --data "$probe_body" \
    "$login_url"
}

for attempt in $(seq 1 20); do
  status="$(login_status)"
  if [[ "$status" == "429" ]]; then
    echo "限流在第 ${attempt} 次请求前已触发；请等令牌恢复后再运行。" >&2
    exit 1
  fi
done

blocked_status="$(login_status)"
if [[ "$blocked_status" != "429" ]]; then
  echo "第 21 次请求应返回 429，实际返回 HTTP ${blocked_status}。" >&2
  exit 1
fi
echo '第 21 次请求已返回 HTTP 429。'

sleep 60
recovered_status="$(login_status)"
if [[ "$recovered_status" == "429" ]]; then
  echo '等待 60 秒后仍被限流；请检查 RedisRateLimiter 配置。' >&2
  exit 1
fi
echo "令牌恢复验证通过，后续请求未被限流（HTTP ${recovered_status}）。"

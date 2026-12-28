#!/usr/bin/env bash
set -euo pipefail
journalctl -u saas-tenant -u saas-user -u saas-auth -u saas-course -u saas-platform -u saas-gateway -f

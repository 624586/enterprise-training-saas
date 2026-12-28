#!/usr/bin/env bash
set -euo pipefail
journalctl -u saas-tenant -u saas-user -u saas-auth -u saas-course -u saas-learning -u saas-exam -u saas-message -u saas-platform -u saas-gateway -f

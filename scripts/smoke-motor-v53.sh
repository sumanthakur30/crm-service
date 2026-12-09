#!/bin/bash
set -euo pipefail
GW=http://127.0.0.1:9090
echo "===== PRACTICE-DEMO-01 login ====="
PR=$(curl -sS -X POST "$GW/api/v1/auth/login" -H 'Content-Type: application/json' -d '{"shopId":"PRACTICE-DEMO-01","username":"demo","password":"Demo@2026"}')
echo "$PR" | head -c 400; echo
PT=$(echo "$PR" | sed -n 's/.*"accessToken":"\([^"]*\)".*/\1/p')
test -n "$PT"
curl -sS -o /tmp/practice-dash.json -w "practice_dashboard_http=%{http_code}\n" "$GW/api/v1/crm/practice/dashboard" -H "Authorization: Bearer $PT" -H "X-Tenant-Id: PRACTICE-DEMO-01"
head -c 300 /tmp/practice-dash.json; echo
echo "===== CRM-DEMO-01 login ====="
CR=$(curl -sS -X POST "$GW/api/v1/auth/login" -H 'Content-Type: application/json' -d '{"shopId":"CRM-DEMO-01","username":"demo","password":"Demo@2026"}')
echo "$CR" | head -c 400; echo
CT=$(echo "$CR" | sed -n 's/.*"accessToken":"\([^"]*\)".*/\1/p')
test -n "$CT"
curl -sS -o /tmp/crm-health.json -w "crm_status_http=%{http_code}\n" "$GW/api/v1/crm/status" -H "Authorization: Bearer $CT" -H "X-Tenant-Id: CRM-DEMO-01" || true
head -c 200 /tmp/crm-health.json; echo
curl -sS -o /tmp/vehicles.json -w "vehicles_http=%{http_code}\n" "$GW/api/v1/crm/vehicles" -H "Authorization: Bearer $CT" -H "X-Tenant-Id: CRM-DEMO-01" -H "X-User-Id: demo_CRM-DEMO-01"
head -c 500 /tmp/vehicles.json; echo
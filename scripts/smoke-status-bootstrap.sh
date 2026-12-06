#!/usr/bin/env bash
# Minimal crm-service smoke: GET /status and POST /workspaces/bootstrap.
# Prereq: crm-service on :8095 (profile local). For local without entitlements:
#   CRM_ENTITLEMENT_ENABLED=false mvn spring-boot:run -Dspring-boot.run.profiles=local
set -euo pipefail

BASE_URL="${CRM_BASE_URL:-http://localhost:8095}"
TENANT_ID="${CRM_TENANT_ID:-demo-crm}"
TEMPLATE="${CRM_TEMPLATE_CODE:-GENERIC}"

echo "==> GET ${BASE_URL}/api/v1/crm/status"
curl -fsS "${BASE_URL}/api/v1/crm/status"
echo ""

echo "==> POST ${BASE_URL}/api/v1/crm/workspaces/bootstrap (tenant ${TENANT_ID})"
curl -fsS -X POST "${BASE_URL}/api/v1/crm/workspaces/bootstrap" \
  -H "Content-Type: application/json" \
  -H "X-Tenant-Id: ${TENANT_ID}" \
  -d "{\"name\":\"Smoke workspace\",\"templateCode\":\"${TEMPLATE}\"}"
echo ""
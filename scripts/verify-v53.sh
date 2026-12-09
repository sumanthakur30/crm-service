#!/bin/bash
set -euo pipefail
curl -sf http://127.0.0.1:8095/actuator/health || docker exec sumanthakur30-crm-service-1 wget -qO- http://127.0.0.1:8095/actuator/health
echo
docker run --rm --network sumanthakur30_default postgres:16-alpine \
  psql 'postgresql://crmdb:crmdb@sugamflow-postgres.cnci2kmm0s4n.eu-north-1.rds.amazonaws.com:5432/crmdb?sslmode=require' \
  -c "SELECT version, script, success FROM flyway_schema_history_crm WHERE CAST(version AS INT) >= 51 ORDER BY installed_rank;"
docker run --rm --network sumanthakur30_default postgres:16-alpine \
  psql 'postgresql://crmdb:crmdb@sugamflow-postgres.cnci2kmm0s4n.eu-north-1.rds.amazonaws.com:5432/crmdb?sslmode=require' \
  -c '\dt crm_vehicle*'
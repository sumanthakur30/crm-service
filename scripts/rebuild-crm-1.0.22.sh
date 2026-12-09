#!/bin/bash
set -euo pipefail
cd /tmp/crm-motor-v53
cat > Dockerfile <<'EOF'
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY crm-service.jar app.jar
EXPOSE 8095
ENTRYPOINT ["java","-jar","/app/app.jar"]
EOF
cat -A Dockerfile
docker build --no-cache -t sumanthakur30/crm-service:1.0.22 .
docker image inspect sumanthakur30/crm-service:1.0.22 --format '{{.Config.Entrypoint}}'
docker push sumanthakur30/crm-service:1.0.22
cd /opt/sugamflow
grep '^CRM_IMAGE_TAG=' .env.production
docker compose -f docker-compose.ec2-rds.yml --env-file .env.production --profile crm up -d --force-recreate crm-service
echo "Waiting 65s..."
sleep 65
docker ps -a --filter name=crm-service --format '{{.Names}} {{.Image}} {{.Status}}'
docker logs --tail 100 sumanthakur30-crm-service-1
#!/bin/bash
set -euo pipefail
TS=$(date +%Y%m%d%H%M%S)
sudo cp -a /var/www/crm-ui "/home/ec2-user/crm-ui-backup-$TS"
sudo rm -rf /var/www/crm-ui/*
sudo tar -xzf /tmp/crm-ui-motor-phase1.tgz -C /var/www/crm-ui
sudo chown -R root:root /var/www/crm-ui
sudo nginx -t
sudo systemctl reload nginx
ls -la /var/www/crm-ui/main*.js /var/www/crm-ui/sw.js /var/www/crm-ui/index.html
grep -o 'crm-ui-shell-v[0-9]*' /var/www/crm-ui/sw.js | head -3 || true
grep -o 'Motor Insurance' /var/www/crm-ui/main*.js | head -3 || true
echo "===== HTTP ====="
curl -sI https://crm.sugamflow.com/ | head -8
curl -sI http://127.0.0.1:4500/ | head -5

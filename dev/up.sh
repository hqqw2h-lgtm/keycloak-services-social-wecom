#!/usr/bin/env bash
# Start local Keycloak with the WeCom plugin.
#
# Prereq: pick a dev hostname and map it to 127.0.0.1 in /etc/hosts.
#   export KC_DEV_HOSTNAME=sso-dev.example.com   # or your own
#   sudo sh -c "echo \"127.0.0.1 ${KC_DEV_HOSTNAME}\" >> /etc/hosts"
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

KC_DEV_HOSTNAME="${KC_DEV_HOSTNAME:-sso-dev.example.com}"
export KC_DEV_HOSTNAME

echo "==> mvn package"
mvn -q -DskipTests package

if grep -qE "[[:space:]]${KC_DEV_HOSTNAME//./\\.}([[:space:]]|$)" /etc/hosts 2>/dev/null; then
  echo "==> /etc/hosts already has ${KC_DEV_HOSTNAME}"
else
  echo "==> /etc/hosts missing ${KC_DEV_HOSTNAME}"
  echo "    Run once (password required):"
  echo "    sudo sh -c 'echo \"127.0.0.1 ${KC_DEV_HOSTNAME}\" >> /etc/hosts'"
  echo "    Continuing with docker anyway (API smoke can use --resolve)."
fi

echo "==> docker compose up (hostname=${KC_DEV_HOSTNAME})"
docker compose -f dev/docker-compose.yml up -d --force-recreate

echo "==> wait for Keycloak on :80"
for i in $(seq 1 90); do
  if curl -sf "http://127.0.0.1/" >/dev/null 2>&1 \
    || curl -sf "http://${KC_DEV_HOSTNAME}/" >/dev/null 2>&1; then
    echo "Keycloak HTTP is up"
    break
  fi
  sleep 2
  if [[ $i -eq 90 ]]; then
    echo "Keycloak did not become ready"
    docker compose -f dev/docker-compose.yml logs --tail=100
    exit 1
  fi
done

echo ""
echo "Admin:  http://${KC_DEV_HOSTNAME}/admin  (admin / admin)"
echo "Next:   ./dev/configure-wecom-idp.sh"

#!/usr/bin/env bash
# Create realm + WeCom IdP on local Keycloak (credentials from env / .env)
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

if [[ -f dev/.env ]]; then
  # shellcheck disable=SC1091
  set -a; source dev/.env; set +a
fi

CORP_ID="${WECOM_CORP_ID:?set WECOM_CORP_ID}"
CORP_SECRET="${WECOM_CORP_SECRET:?set WECOM_CORP_SECRET}"
AGENT_ID="${WECOM_AGENT_ID:?set WECOM_AGENT_ID}"
KC_DEV_HOSTNAME="${KC_DEV_HOSTNAME:-sso-dev.example.com}"
KC_URL="${KC_URL:-http://${KC_DEV_HOSTNAME}}"
REALM="${WECOM_REALM:-wecom}"
ADMIN_USER="${KC_ADMIN_USER:-admin}"
ADMIN_PASS="${KC_ADMIN_PASSWORD:-admin}"

# Force Host header / DNS to local Keycloak even before /etc/hosts is updated.
# Parses host[:port] out of KC_URL and pins it to 127.0.0.1 (default port 80).
CURL_RESOLVE=()
HOSTPORT="${KC_URL#http://}"; HOSTPORT="${HOSTPORT#https://}"; HOSTPORT="${HOSTPORT%%/*}"
RES_HOST="${HOSTPORT%%:*}"
RES_PORT="${HOSTPORT#*:}"; [[ "${RES_PORT}" == "${HOSTPORT}" ]] && RES_PORT="80"
if [[ -n "${RES_HOST}" && "${RES_HOST}" != "127.0.0.1" && "${RES_HOST}" != "localhost" ]]; then
  CURL_RESOLVE=(--resolve "${RES_HOST}:${RES_PORT}:127.0.0.1")
fi

echo "==> admin token (${KC_URL})"
TOKEN=$(curl -sS "${CURL_RESOLVE[@]}" -X POST "${KC_URL}/realms/master/protocol/openid-connect/token" \
  -d "client_id=admin-cli" \
  -d "username=${ADMIN_USER}" \
  -d "password=${ADMIN_PASS}" \
  -d "grant_type=password" | python3 -c 'import sys,json; print(json.load(sys.stdin)["access_token"])')

auth=(-H "Authorization: Bearer ${TOKEN}" -H "Content-Type: application/json")

echo "==> ensure realm ${REALM}"
CODE=$(curl -sS "${CURL_RESOLVE[@]}" -o /tmp/kc_realm.json -w "%{http_code}" "${auth[@]}" "${KC_URL}/admin/realms/${REALM}" || true)
if [[ "${CODE}" == "404" ]]; then
  curl -sS "${CURL_RESOLVE[@]}" -X POST "${auth[@]}" "${KC_URL}/admin/realms" \
    -d "{\"realm\":\"${REALM}\",\"enabled\":true,\"displayName\":\"WeCom smoke\"}"
  echo "created realm ${REALM}"
else
  echo "realm exists (${CODE})"
fi

echo "==> ensure IdP wecom"
EXIST=$(curl -sS "${CURL_RESOLVE[@]}" -o /tmp/kc_idp.json -w "%{http_code}" "${auth[@]}" \
  "${KC_URL}/admin/realms/${REALM}/identity-provider/instances/wecom" || true)

IDP_BODY=$(python3 - <<PY
import json
print(json.dumps({
  "alias": "wecom",
  "displayName": "企业微信",
  "providerId": "wecom",
  "enabled": True,
  "trustEmail": True,
  "storeToken": False,
  "addReadTokenRoleOnCreate": False,
  "authenticateByDefault": False,
  "linkOnly": False,
  "firstBrokerLoginFlowAlias": "first broker login",
  "config": {
    "clientId": "${CORP_ID}",
    "clientSecret": "${CORP_SECRET}",
    "agentId": "${AGENT_ID}",
    "usernameAttribute": "USERID",
    "emailAttribute": "BIZ_MAIL",
    "fallbackToUserId": "true",
    "defaultScope": "snsapi_privateinfo",
    "syncMode": "IMPORT"
  }
}))
PY
)

if [[ "${EXIST}" == "200" ]]; then
  curl -sS "${CURL_RESOLVE[@]}" -X PUT "${auth[@]}" "${KC_URL}/admin/realms/${REALM}/identity-provider/instances/wecom" -d "${IDP_BODY}"
  echo "updated IdP wecom"
else
  RESP=$(curl -sS "${CURL_RESOLVE[@]}" -o /tmp/kc_idp_create.json -w "%{http_code}" -X POST "${auth[@]}" \
    "${KC_URL}/admin/realms/${REALM}/identity-provider/instances" -d "${IDP_BODY}")
  echo "created IdP wecom HTTP ${RESP}"
  if [[ "${RESP}" != "201" && "${RESP}" != "204" ]]; then
    cat /tmp/kc_idp_create.json; exit 1
  fi
fi

echo "==> list identity-provider instances (wecom must exist)"
curl -sS "${CURL_RESOLVE[@]}" "${auth[@]}" "${KC_URL}/admin/realms/${REALM}/identity-provider/instances" | python3 -c '
import sys,json
data=json.load(sys.stdin)
aliases=[x.get("alias") for x in data if isinstance(x, dict)]
print("IdP aliases:", aliases)
assert "wecom" in aliases, "wecom IdP missing"
providers=[x.get("providerId") for x in data if isinstance(x, dict)]
print("providerIds:", providers)
assert "wecom" in providers, "wecom SPI/providerId missing"
'

CALLBACK="${KC_URL}/realms/${REALM}/broker/wecom/endpoint"
echo ""
echo "Callback URL:"
echo "  ${CALLBACK}"
echo "Admin console:"
echo "  ${KC_URL}/admin"
echo ""

echo "==> auto-register: Review Profile = off"
CFG_ID=$(curl -sS "${CURL_RESOLVE[@]}" "${auth[@]}" \
  "${KC_URL}/admin/realms/${REALM}/authentication/flows/first%20broker%20login/executions" \
  | python3 -c 'import sys,json
for e in json.load(sys.stdin):
  if e.get("displayName")=="Review Profile" or e.get("providerId")=="idp-review-profile":
    print(e.get("authenticationConfig") or ""); break')
if [[ -n "${CFG_ID}" ]]; then
  curl -sS "${CURL_RESOLVE[@]}" -X PUT "${auth[@]}" \
    "${KC_URL}/admin/realms/${REALM}/authentication/config/${CFG_ID}" \
    -d "{\"id\":\"${CFG_ID}\",\"alias\":\"review profile config\",\"config\":{\"update.profile.on.first.login\":\"off\"}}"
  echo "Review Profile set to off (${CFG_ID})"
else
  echo "WARN: could not find Review Profile config"
fi

echo "==> relax email/firstName/lastName required (WeCom often omits email/mobile)"
curl -sS "${CURL_RESOLVE[@]}" "${auth[@]}" "${KC_URL}/admin/realms/${REALM}/users/profile" \
  | python3 -c '
import sys,json
d=json.load(sys.stdin)
for a in d.get("attributes",[]):
  if a.get("name") in ("email","firstName","lastName"):
    a.pop("required", None)
json.dump(d, sys.stdout)
' > /tmp/kc_user_profile.json
curl -sS "${CURL_RESOLVE[@]}" -X PUT "${auth[@]}" \
  "${KC_URL}/admin/realms/${REALM}/users/profile" \
  -d @/tmp/kc_user_profile.json >/dev/null
echo "user profile updated"

# Ensure smoke client accepts callback without port
EXIST_CLIENT=$(curl -sS "${CURL_RESOLVE[@]}" "${auth[@]}" \
  "${KC_URL}/admin/realms/${REALM}/clients?clientId=wecom-smoke" | python3 -c 'import sys,json; d=json.load(sys.stdin); print(d[0]["id"] if d else "")')
CLIENT_BODY="{\"clientId\":\"wecom-smoke\",\"enabled\":true,\"publicClient\":true,\"standardFlowEnabled\":true,\"redirectUris\":[\"http://${KC_DEV_HOSTNAME}/*\",\"http://127.0.0.1/*\"],\"webOrigins\":[\"+\"]}"
if [[ -n "${EXIST_CLIENT}" ]]; then
  curl -sS "${CURL_RESOLVE[@]}" -X PUT "${auth[@]}" \
    "${KC_URL}/admin/realms/${REALM}/clients/${EXIST_CLIENT}" -d "${CLIENT_BODY}" >/dev/null
  echo "updated client wecom-smoke"
else
  curl -sS "${CURL_RESOLVE[@]}" -X POST "${auth[@]}" \
    "${KC_URL}/admin/realms/${REALM}/clients" -d "${CLIENT_BODY}" >/dev/null
  echo "created client wecom-smoke"
fi

echo "Run smoke URL:"
echo "  WECOM_REDIRECT_URI=${CALLBACK} ./dev/smoke-wecom-api.sh"

#!/usr/bin/env bash
# Smoke WeCom corp credential + print browser login URL (no Keycloak required).
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
if [[ -f "${ROOT}/dev/.env" ]]; then
  # shellcheck disable=SC1091
  set -a; source "${ROOT}/dev/.env"; set +a
fi

CORP_ID="${WECOM_CORP_ID:?set WECOM_CORP_ID}"
CORP_SECRET="${WECOM_CORP_SECRET:?set WECOM_CORP_SECRET}"
AGENT_ID="${WECOM_AGENT_ID:?set WECOM_AGENT_ID}"
KC_DEV_HOSTNAME="${KC_DEV_HOSTNAME:-sso-dev.example.com}"
REDIRECT_URI="${WECOM_REDIRECT_URI:-http://${KC_DEV_HOSTNAME}/realms/wecom/broker/wecom/endpoint}"
STATE="${WECOM_STATE:-local-smoke-$(date +%s)}"

echo "==> gettoken"
TOKEN_JSON=$(curl -sS "https://qyapi.weixin.qq.com/cgi-bin/gettoken?corpid=${CORP_ID}&corpsecret=${CORP_SECRET}")
echo "${TOKEN_JSON}" | python3 -c '
import sys,json
d=json.load(sys.stdin)
assert d.get("errcode",0)==0, d
print("gettoken OK, expires_in=", d.get("expires_in"))
'

echo "==> agent/get"
TOKEN=$(echo "${TOKEN_JSON}" | python3 -c 'import sys,json; print(json.load(sys.stdin)["access_token"])')
curl -sS "https://qyapi.weixin.qq.com/cgi-bin/agent/get?access_token=${TOKEN}&agentid=${AGENT_ID}" | python3 -c '
import sys,json
d=json.load(sys.stdin)
assert d.get("errcode",0)==0, d
print("agent OK: agentid=", d.get("agentid"), "name=", d.get("name"), "redirect_domain=", d.get("redirect_domain"))
'

AUTH=$(CORP_ID="${CORP_ID}" AGENT_ID="${AGENT_ID}" REDIRECT_URI="${REDIRECT_URI}" STATE="${STATE}" python3 - <<'PY'
import os
from urllib.parse import urlencode
q = urlencode({
  "login_type": "CorpApp",
  "appid": os.environ["CORP_ID"],
  "agentid": os.environ["AGENT_ID"],
  "redirect_uri": os.environ["REDIRECT_URI"],
  "state": os.environ["STATE"],
})
print("https://login.work.weixin.qq.com/wwlogin/sso/login?" + q)
PY
)

echo ""
echo "==> Open this URL in a browser (WeCom QR), then Keycloak callback receives code:"
echo "${AUTH}"
echo ""
echo "Expected callback:"
echo "  ${REDIRECT_URI}?code=...&state=${STATE}"

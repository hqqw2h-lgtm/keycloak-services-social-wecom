# Local WeCom smoke (Keycloak 26.7 + this plugin)

Local tooling to build the plugin, run Keycloak in Docker, wire up the WeCom IdP,
and verify the browser login redirect. Real credentials live only in `dev/.env`
(gitignored); copy `dev/.env.example` to start.

## 0. Configure

```bash
cp dev/.env.example dev/.env
# edit dev/.env: WECOM_CORP_ID / WECOM_CORP_SECRET / WECOM_AGENT_ID
# optionally change KC_DEV_HOSTNAME (default sso-dev.example.com)
```

WeCom 授权回调域 is domain-only (no port), so Keycloak is published on `:80`.
Pick a dev hostname and map it to loopback:

```bash
source dev/.env
sudo sh -c "echo \"127.0.0.1 ${KC_DEV_HOSTNAME}\" >> /etc/hosts"
```

Set that same hostname as the app's trusted/redirect domain in the WeCom admin console.

## 1. Bring up Keycloak + plugin

```bash
./dev/up.sh
```

Builds the JAR, mounts it into `quay.io/keycloak/keycloak:26.7.0`, waits for HTTP.
Admin console: `http://${KC_DEV_HOSTNAME}/admin` (`admin` / `admin`).

## 2. Create realm + IdP

```bash
./dev/configure-wecom-idp.sh
```

Creates realm `wecom` and the `wecom` IdP via the Admin REST API (Client ID = CorpID,
Client Secret = CorpSecret, Agent ID, `snsapi_privateinfo`, IMPORT sync).

## 3. Smoke the WeCom API + login URL

```bash
./dev/smoke-wecom-api.sh
```

Calls `gettoken` / `agent/get` with your credentials and prints the browser
`wwlogin` URL. Scan it with WeCom; after authorize, the browser hits the local
Keycloak callback:

```text
http://${KC_DEV_HOSTNAME}/realms/wecom/broker/wecom/endpoint?code=...&state=...
```

which drives `gettoken` → `auth/getuserinfo` → `user/get` (+ `auth/getuserdetail`
when a `user_ticket` is returned).

## Tear down

```bash
docker compose -f dev/docker-compose.yml down
# optional: remove the /etc/hosts line you added
```

## Notes

- `snsapi_privateinfo` sensitive fields (email/mobile) only come back via
  `auth/getuserdetail` when the login flow returns a `user_ticket` and the app has
  the sensitive fields enabled + member consent. `wwlogin`/QR often returns no
  ticket, so email may be empty — that's expected, not a plugin bug.
- Everything here is for local dev only; do not commit `dev/.env`.

---
name: keycloak-wecom-conventions
description: >-
  Coding and naming conventions for keycloak-services-social-wecom so Java,
  SPI, config keys, and tests stay aligned with upstream Keycloak social IdPs.
  Use when editing this repo, adding Identity Provider code, renaming config,
  writing unit tests, or reviewing WeCom broker changes.
---

# Keycloak WeCom plugin conventions

Follow **upstream Keycloak** style for this repository. Prefer patterns from
`org.keycloak.social.*` (e.g. GitHub) and LDAP federation attribute naming over
ad-hoc names.

## Package and types

| Kind | Convention | Example |
|------|------------|---------|
| Package | `org.keycloak.social.wecom` | same as Keycloak social providers |
| Provider | `{Vendor}IdentityProvider` | `WecomIdentityProvider` |
| Factory | `{Vendor}IdentityProviderFactory` | `WecomIdentityProviderFactory` |
| Config | `{Vendor}IdentityProviderConfig` extends `OAuth2IdentityProviderConfig` | |
| Provider id | lowercase short id | `wecom` |
| Display name | localized short product name | `企业微信` |

- Prefer **composition of small package-private / public final helpers** for pure logic (`*Mapper`, `*Builder`, resolvers) so unit tests do not need a full `KeycloakSession`.
- HTTP / broker wiring stays on the IdentityProvider (or a narrow client interface).

## Prefer Keycloak reuse (do not reinvent)

**切记：Keycloak / JAX-RS / OAuth2 已有的类、方法、常量、能力，一律复用，禁止在本仓库再造一份。**

Before adding a constant, helper, or HTTP client, search upstream Keycloak (`org.keycloak.*`) and reuse.

| Need | Reuse |
|------|--------|
| OAuth2 query/token field names (`code`, `state`, `scope`, `redirect_uri`, `response_type`, `access_token`, `expires_in`, `error`, …) | `org.keycloak.OAuth2Constants` |
| OAuth2 broker base / callback / token exchange patterns | `AbstractOAuth2IdentityProvider` |
| IdP client id/secret, `authorizationUrl`, `tokenUrl`, default scope | `OAuth2IdentityProviderConfig` (extend; do not re-define those map keys) |
| Store IdP JSON profile for mappers | `AbstractJsonUserAttributeMapper.storeUserProfileForMapper` |
| HTTP User-Agent header name | `jakarta.ws.rs.core.HttpHeaders.USER_AGENT` |
| URI building | `jakarta.ws.rs.core.UriBuilder` |
| Broker identity | `BrokeredIdentityContext` |
| Simple HTTP to external IdP | Keycloak `SimpleHttp` (when implementing token/userinfo calls) |

`WecomConstants` holds **WeCom-only** names (e.g. `appid`, `agentid`, `corpid`, `snsapi_base`, `userid`/`biz_mail`, qyapi paths, `wecom.*` user attrs).  
**Forbidden in `WecomConstants`:** duplicates of `OAuth2Constants` / `HttpHeaders` / OAuth2 config key names already on `OAuth2IdentityProviderConfig`.

WeCom still uses `appid` (CorpID) instead of OAuth2 `client_id` — that remains WeCom-specific.

## BrokeredIdentityContext (minimal + mappers)

`BrokeredIdentityContext` is Keycloak's DTO for **"identity returned by the external IdP after successful auth"**.
Keycloak then creates or links a local `UserModel` from it.

**Provider code sets only:**

| Setter / API | Meaning |
|--------------|---------|
| ctor `(id, idpConfig)` | Federated subject id → `FederatedIdentity` (WeCom: `userid`) |
| `setUsername` | From IdP config `usernameAttribute` |
| `setEmail` | From IdP config `emailAttribute` |
| `setIdp` | Which broker provider produced this context |
| `storeUserProfileForMapper` | Full WeCom `user/get` JSON for Admin mappers |

**Do not** hardcode `firstName` / `lastName` / `mobile` / department user-attributes in the provider.
Configure **Identity Provider Mappers** (Attribute Importer, etc.) in the Admin Console instead.
Document every remaining `context.setX(...)` with a short intent comment.
Suggested mapper target attribute names may live as `WecomConstants.USER_ATTR_*` for docs/examples only.

## No magic strings

- WeCom-specific field names, default endpoint URLs, fixed path suffixes, and `wecom.*` user-attribute names live in **`WecomConstants`**.
- Standard OAuth2 names → **`OAuth2Constants`**, not `WecomConstants`.
- **Configurable hosts** (private WeCom / proxy): `apiBaseUrl`, `webLoginUrl`, plus OAuth2 `authorizationUrl` / `tokenUrl`. Apply defaults only when blank via `WecomIdentityProviderConfig.applyEndpointDefaults()`.
- Fixed paths (`PATH_GET_TOKEN`, …) are never admin-configurable.
- Do **not** scatter literals like `"userid"`, `"biz_mail"`, `"appid"`, `"wecom.userid"`, `"wxwork"` in mappers/providers.
- Enums (`UsernameAttribute`, `EmailAttribute`) hold a `wecomField()` pointing at `WecomConstants.PROFILE_*`.
- Config map keys stay on `WecomIdentityProviderConfig` as `*_KEY` constants (camelCase values) for **WeCom-extra** settings only.
- Tests may use fixture JSON with official field names; assert using constants where practical.

## Naming (critical)

### Config map keys

- **camelCase** strings in `getConfig()` (Keycloak GitHub uses `baseUrl`, `apiUrl`, `emailUrl`).
- Java constants for keys: `SCREAMING_SNAKE` + optional `_KEY` suffix, value = camelCase.

```java
public static final String USERNAME_ATTRIBUTE_KEY = "usernameAttribute";
public static final String EMAIL_ATTRIBUTE_KEY = "emailAttribute";
public static final String AGENT_ID_KEY = "agentId";
```

### “Which WeCom field fills Keycloak field”

Use **`Attribute`**, not `Source` / `From` / `Origin`:

| Role | Type / key | Meaning |
|------|------------|---------|
| Username mapping | `UsernameAttribute` / `usernameAttribute` | Which WeCom field → Keycloak **username** |
| Email mapping | `EmailAttribute` / `emailAttribute` | Which WeCom field → Keycloak **email** |

This mirrors Keycloak LDAP (`usernameLDAPAttribute`, `emailLDAPAttribute`):
attribute = remote field name selection, not “email delivery source”.

Enum values: **SCREAMING_SNAKE** matching WeCom JSON fields where possible:
`USERID`, `BIZ_MAIL`, `EMAIL`, `MOBILE`, `NONE`.

### User attributes (via Mappers, not provider hardcode)

Suggested names when documenting Admin Attribute Importer targets (`WecomConstants.USER_ATTR_*`):

- `wecom.userid` / `wecom.mobile`

Provider must not call `setUserAttribute` for these by default; use IdP Mappers on stored profile JSON.
Scope is **login user profile only** (no department → group sync).

### Methods

- Getters/setters on config: `getUsernameAttribute()`, `setEmailAttribute(...)`, `isFallbackToUserId()`.
- Boolean config: `isXxx()` / `setXxx(boolean)`; store as `"true"` / `"false"` strings in the config map (Keycloak style).

## Code style

- Java **21**, match Keycloak 26.x APIs (`jakarta.*`, Quarkus distribution). Official Keycloak container uses JDK 21.
- Imports at **file top** (no inline imports).
- Logging: `org.jboss.logging.Logger` / `Logger.getLogger(Class.class)` like Keycloak services.
- Prefer `final` helper classes with private constructors for pure functions.
- Exhaustive `switch` on enums; add a `default` with `throw new IllegalStateException` / `never` pattern when needed.
- Do **not** pull heavy third-party WeCom SDKs unless necessary; endpoints and field names are in `WecomConstants` with Javadoc linking to WeCom doc paths.
- Brokered user id: always WeCom **`userid`** (`WecomConstants.PROFILE_USERID`, lowercased). Username/email mapping must not replace the federated id.

## SPI registration

Keep both service files pointing at the factory:

- `META-INF/services/org.keycloak.broker.social.SocialIdentityProviderFactory`
- `META-INF/services/org.keycloak.broker.provider.IdentityProviderFactory`

## WecomIdentity (core + dynamic profile)

`WecomIdentity` is **not** a growing mirror of every WeCom JSON field.

| Part | Content |
|------|---------|
| Core (typed) | `userId`, `username`, `email` — only what Provider sets on `BrokeredIdentityContext` |
| Dynamic | `JsonNode profile` — full `user/get` JSON for Admin IdP Mappers |

When WeCom adds fields, **do not** add getters to `WecomIdentity`; mappers read JSON paths.
Unit-test broker mapping via `WecomBrokerMapper` + fixture JSON (no live Keycloak).

## Tests (TDD)

- Prefer **pure unit tests** for mappers / URL builders / attribute resolvers / `WecomBrokerMapper` (Jackson fixtures OK; no Keycloak process).
- For broker context: assert **only** federated id + username/email; assert profile JSON is stored for mappers; do **not** assert firstName/mobile on context.
- Name tests after behaviour; document case ids in class Javadoc (`TC-U`, `TC-A`, `TC-P`, `TC-B`, …).
- Use JUnit 5 (`org.junit.jupiter.*`); parameterized tests for enum/config parsing.
- Mock HTTP behind a narrow interface when testing token/userinfo flows; do not hit real WeCom in unit tests.
- Run: `mvn test`. Target Keycloak version is `keycloak.version` in `pom.xml` (track latest release).

## Admin UI config properties

`ProviderConfigurationBuilder`:

- `.name(...)` = camelCase config key
- `.label(...)` = short English Admin UI label (Keycloak core providers use English labels)
- `.helpText(...)` = one-line explanation; can mention WeCom field names (`biz_mail`, `userid`)
- LIST options = enum `.name()` values

## Docs

- README official links: `developer.work.weixin.qq.com` document paths.
- When adding a flow step, add a row to the README “官方文档” table and a unit test.

## Do not

- Name types `EmailSource` / `UsernameSource` (ambiguous).
- Use `javax.*` (Keycloak 26+ is `jakarta.*`).
- Mix personal WeChat (`api.weixin.qq.com` sns) APIs into this provider.
- Commit secrets (CorpSecret) or live tokens in tests.

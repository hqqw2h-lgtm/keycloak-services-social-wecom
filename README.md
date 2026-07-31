# keycloak-services-social-wecom

Keycloak **企业微信（WeCom）** Social Identity Provider。

业务系统只对接 Keycloak OIDC；本插件作为 Broker，把企业微信网页授权 / 扫码登录适配成联邦登录。

| 项 | 值 |
|----|-----|
| Provider ID | `wecom` |
| 控制台名称 | 企业微信 |
| 包名 | `org.keycloak.social.wecom` |
| 目标 Keycloak | **26.7.0**（见 `pom.xml` → `keycloak.version`，跟踪官方最新 release） |
| JDK | **21**（与 Keycloak 官方镜像一致；见 `pom.xml` → `maven.compiler.release`） |

---

## 状态

登录主链路已实现（与 Keycloak `AbstractOAuth2IdentityProvider` 风格对齐）：

1. 企业微信内网页授权（UA 含 `wxwork`）/ 浏览器 Web 登录（`wwlogin`，可配 legacy qrConnect）
2. 回调 `WecomEndpoint`：`gettoken` → `auth/getuserinfo` → `user/get`；若有 `user_ticket` 再调 `auth/getuserdetail` 合并邮箱/手机等敏感字段
3. 默认 scope = `snsapi_privateinfo`（需企微后台勾选敏感字段；成员授权确认后才返回）
4. 姓名 / 手机等也可通过 Admin **IdP Mapper** 从 profile JSON 导入；**不做**部门入组 / 通讯录全量同步

本地跑测试：

```bash
mvn test
```

---

## 如何使用

```bash
mvn -DskipTests package
cp target/keycloak-services-social-wecom-*.jar $KEYCLOAK_HOME/providers/
$KEYCLOAK_HOME/bin/kc.sh build
$KEYCLOAK_HOME/bin/kc.sh start
```

Maven Central（坐标 `io.github.hqqw2h-lgtm:keycloak-services-social-wecom`）：

```xml
<dependency>
  <groupId>io.github.hqqw2h-lgtm</groupId>
  <artifactId>keycloak-services-social-wecom</artifactId>
  <version>0.1.0</version>
</dependency>
```

管理控制台 → **Identity providers** → 添加 **企业微信**，填写：

| 配置项 | 含义 |
|--------|------|
| Client ID | 企业 CorpID |
| Client Secret | 应用 CorpSecret |
| Agent ID | 自建应用 AgentId |
| API base URL | `qyapi` 主机（私有化可改）；路径固定 `/cgi-bin/...` |
| Web login URL | 浏览器登录地址（默认 wwlogin；旧版可填 legacy qrConnect） |
| Username attribute | 企业微信哪个字段 → Keycloak **username**：`USERID` / `BIZ_MAIL` / `EMAIL` / `MOBILE`（**联邦 ID 固定为 userid**） |
| Email attribute | 企业微信哪个字段 → Keycloak **email**：`BIZ_MAIL` / `EMAIL` / `NONE` |
| Fallback username to userid | 所选 username 字段为空时回退 userid（默认开） |

回调地址（企业微信后台「授权回调域」需能覆盖 Keycloak 域名）：

```text
https://<keycloak-host>/realms/<realm>/broker/wecom/endpoint
```

### Broker 字段与 IdP Mapper

插件写入 `BrokeredIdentityContext` 的内容刻意很少：

| 写入 | 来源 |
|------|------|
| 联邦 `id` | 企微 `userid`（固定） |
| `username` | IdP 配置 `usernameAttribute` |
| `email` | IdP 配置 `emailAttribute` |
| 完整 profile JSON | 挂在 `WecomIdentity.profile` / Mapper context（动态；不进 Java 字段） |

`WecomIdentity` **不是**动态扩字段的 DTO：类型上只有 userid/username/email；其余全在 `JsonNode` 里给 Mapper。

单元测试写法（无需起 Keycloak）：

```text
JSON fixture → WecomProfileMapper → WecomBrokerMapper.toBrokeredContext
  → assert id/username/email
  → assert firstName == null
  → assert context 里仍有完整 profile JSON
```

见 `WecomBrokerMapperTest`。

**Identity providers → 企业微信 → Mappers → Add mapper**

示例（Attribute Importer）：

| Name | Mapper type | Claim / JSON path | User Attribute Name |
|------|-------------|-------------------|---------------------|
| wecom-name-as-firstName | Attribute Importer | `name` | `firstName` |
| wecom-mobile | Attribute Importer | `mobile` | `wecom.mobile`（或 `phone`） |
| wecom-userid-attr | Attribute Importer | `userid` | `wecom.userid` |

`Claim` 对应企微 [读取成员](https://developer.work.weixin.qq.com/document/path/90196) JSON 字段名（如 `name` / `mobile` / `email` / `biz_mail`）。同步模式按需选 `import` / `force`。

本地开发：

```bash
mvn clean test
```

插件无独立 Main，需随 Keycloak 进程调试。

---

## 原理与官方依据

通用三步：跳转授权 → 拿 `code` → 换身份并建联邦用户。企业微信与标准 OAuth2 的差异：应用级 `access_token` 用 `corpid` + `corpsecret` 单独获取并缓存，再用 `code` 换 `UserId`。

```mermaid
flowchart LR
  App["业务应用"]
  KC["Keycloak OIDC"]
  Plugin["本插件 wecom"]
  WW["企业微信"]

  App -->|"OIDC 登录"| KC
  KC -->|"Broker"| Plugin
  Plugin -->|"OAuth / qyapi"| WW
  WW -->|"code / UserId"| Plugin
  Plugin -->|"BrokeredIdentityContext"| KC
  KC -->|"Token"| App
```

### 登录分流

企业微信登录有 **两条拿 `code` 的入口**，插件按 User-Agent 选一条；拿到 `code` 之后步骤相同。

| 场景 | 什么时候用 | 官方文档 |
|------|------------|----------|
| **网页授权** | 用户已经在 **企业微信 App / 桌面端内置浏览器** 里打开登录页（UA 含 `wxwork`） | [构造网页授权链接](https://developer.work.weixin.qq.com/document/path/91022) |
| **扫码 / Web 登录** | 用户在 **普通浏览器（Chrome 等）**，用企业微信扫码或登录面板 | [Web 登录组件 / 构造登录链接](https://developer.work.weixin.qq.com/document/path/98152) |

#### 1）网页授权（企业微信内）

官方示例（文档 [91022](https://developer.work.weixin.qq.com/document/path/91022)）：

```text
https://open.weixin.qq.com/connect/oauth2/authorize
  ?appid=CORPID
  &redirect_uri=REDIRECT_URI
  &response_type=code
  &scope=snsapi_base
  &state=STATE
  &agentid=AGENTID
  #wechat_redirect
```

| 参数 | 含义（官方） |
|------|----------------|
| `appid` | 企业 **CorpID**（不是个人微信 AppId） |
| `redirect_uri` | 授权后回调，须为应用可信域名，需 URLEncode |
| `scope=snsapi_privateinfo` | 默认：成员授权后可拿邮箱/手机（需后台勾选敏感字段 + AgentId） |
| `scope=snsapi_base` | 静默授权，只拿到 UserId（可在 IdP Default Scopes 改回） |
| `agentid` | 自建应用 **AgentId**（`snsapi_privateinfo` 必填） |
| `state` | 防 CSRF，回调原样带回 |

说明：域名是 `open.weixin.qq.com`，但这是 **企业微信网页授权文档** 规定的地址，不是个人微信开放平台登录。

#### 2）扫码 / Web 登录（普通浏览器）

官方当前推荐构造链接（文档 [98152](https://developer.work.weixin.qq.com/document/path/98152)）：

```text
https://login.work.weixin.qq.com/wwlogin/sso/login
  ?login_type=CorpApp
  &appid=CORPID
  &agentid=AGENTID
  &redirect_uri=REDIRECT_URI
  &state=STATE
```

| 参数 | 含义（官方） |
|------|----------------|
| `login_type=CorpApp` | 企业自建 / 代开发应用登录 |
| `appid` | 企业 **CorpID** |
| `agentid` | 自建应用 **AgentId**（`CorpApp` 时填写） |
| `redirect_uri` | 登录成功回调，域名须为可信域名 |

旧版扫码链接（社区插件里常见，官方建议迁移到上面的新方式）：

```text
https://open.work.weixin.qq.com/wwopen/sso/qrConnect
  ?appid=CORPID
  &agentid=AGENTID
  &redirect_uri=REDIRECT_URI
  &state=STATE
```

本仓库实现时优先走 **新版 `wwlogin/sso/login`**；`appid` + `agentid` 就是「哪家企业 + 哪个自建应用」。

```mermaid
flowchart TD
  Start["用户选择企业微信登录"] --> UA{"UA 是否含 wxwork?"}
  UA -->|是| Inner["网页授权 91022<br/>open.weixin.qq.com/.../authorize<br/>appid=CorpID · agentid · snsapi_base"]
  UA -->|否| QR["Web 登录 98152<br/>login.work.weixin.qq.com/wwlogin/sso/login<br/>login_type=CorpApp · appid · agentid"]
  Inner --> CB["/broker/wecom/endpoint?code=&state="]
  QR --> CB
  CB --> Token["gettoken corpid + corpsecret"]
  Token --> Info["getuserinfo → UserId"]
  Info --> Detail["user/get → 成员详情"]
  Detail --> Fed["联邦用户 userid"]
```

### 每一步官方文档

| 步骤 | 接口 / 行为 | 官方文档 |
|------|-------------|----------|
| 前置 | 自建应用：CorpID / Secret / AgentId；可信域名与回调 | [企业内部开发](https://developer.work.weixin.qq.com/document/path/90664) |
| 企业微信内授权 | `oauth2/authorize`，`appid=CorpID`，`snsapi_base`，建议带 `agentid` | [构造网页授权链接](https://developer.work.weixin.qq.com/document/path/91022) |
| 浏览器扫码 / Web 登录 | `wwlogin/sso/login`（新）或旧版 `qrConnect` | [Web 登录组件](https://developer.work.weixin.qq.com/document/path/98152) |
| 应用凭证 | `GET /cgi-bin/gettoken` | [获取 access_token](https://developer.work.weixin.qq.com/document/path/91039) |
| code → 身份 | `GET /cgi-bin/auth/getuserinfo`（userid + 可选 user_ticket） | [获取访问用户身份](https://developer.work.weixin.qq.com/document/path/91023) |
| 敏感信息 | `POST /cgi-bin/auth/getuserdetail`（需 `snsapi_privateinfo` + user_ticket） | [获取访问用户敏感信息](https://developer.work.weixin.qq.com/document/path/95833) |
| 成员详情 | `GET /cgi-bin/user/get`（非敏感字段；邮箱手机需上一步合并） | [读取成员](https://developer.work.weixin.qq.com/document/path/90196) |
| Keycloak 侧 | JAR → `providers/` → `kc.sh build`；Identity Brokering | [Providers](https://www.keycloak.org/docs/latest/server_development/#_providers)、[Identity Brokering](https://www.keycloak.org/docs/latest/server_admin/#_identity_broker) |

插件范围：**只**做登录身份 + 当前成员基本信息（profile / Mapper）。不做部门 → Group 入组，也不做通讯录全量同步。

建议 IdP 配置项（camelCase）：

| 配置项 | 含义 | 默认 |
|--------|------|------|
| `apiBaseUrl` | `qyapi` 主机（私有化）；token/user 路径拼在后面 | SaaS 默认 |
| `webLoginUrl` | 浏览器登录入口 | `DEFAULT_WEB_LOGIN_URL` |
| `authorizationUrl` | 企业微信内授权（OAuth2 已有字段，空才填默认） | `DEFAULT_AUTHORIZATION_URL` |
| `tokenUrl` | 显式 token（空则 `apiBaseUrl + /cgi-bin/gettoken`） | 推导 |
| `usernameAttribute` | Keycloak username 取自哪个企业微信字段 | `USERID` |
| `emailAttribute` | Keycloak email 取自哪个企业微信字段 | `BIZ_MAIL` |
| `fallbackToUserId` | username 字段为空时回退 userid | 开 |

命名对齐 Keycloak（参考 LDAP 的 `usernameLDAPAttribute` / `emailLDAPAttribute`）：用 **Attribute**，不用 Source。项目约定见 `.cursor/skills/keycloak-wecom-conventions/SKILL.md`。

**姓名 / 手机等属性**：用 IdP Mapper 从 `user/get` profile JSON 映射，不在 Provider 里硬编码。

---

## 工程结构

```text
src/main/java/org/keycloak/social/wecom/
  WecomConstants.java
  WecomIdentityProviderFactory.java
  WecomIdentityProviderConfig.java
  WecomIdentityProvider.java
  WecomApiClient.java
  WecomAuthorizationUrlBuilder.java
  WecomProfileMapper.java
  WecomBrokerMapper.java
  WecomUserAttributeResolver.java
  UsernameAttribute.java / EmailAttribute.java
src/test/java/org/keycloak/social/wecom/
  *Test.java
.cursor/skills/keycloak-wecom-conventions/SKILL.md
```

---

## 版本

| 版本 | 说明 |
|------|------|
| `0.1.0` | Keycloak **26.7.0**；登录 + 当前用户 profile；Maven Central `io.github.hqqw2h-lgtm` |

```bash
mvn versions:set -DnewVersion=0.1.1
```

---

## License

MIT（见 `LICENSE`）

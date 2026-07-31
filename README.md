# keycloak-services-social-wecom

Keycloak **企业微信（WeCom）** Social Identity Provider。

业务系统只对接 Keycloak OIDC；本插件作为 Broker，把企业微信网页授权 / 扫码登录适配成联邦登录。

| 项 | 值 |
|----|-----|
| Provider ID | `wecom` |
| 控制台名称 | 企业微信 |
| 包名 | `org.keycloak.social.wecom` |
| 目标 Keycloak | **26**（见 `pom.xml` → `keycloak.version`） |
| JDK | 17+ |

> **不是**个人微信。个人微信请用独立仓库（如 `keycloak-services-social-weixin`）。本仓库只用企业微信开放平台：`developer.work.weixin.qq.com` / `qyapi.weixin.qq.com`。

---

## 状态

脚手架已就绪（`pom` / SPI 注册 / 空实现骨架）。**登录流程实现中**，尚未可生产使用。

计划实现：

1. 企业微信内网页授权（UA 含 `wxwork`）
2. PC / 浏览器扫码登录（`qrConnect`）
3. `gettoken` → `getuserinfo` → `user/get` → `BrokeredIdentityContext`（userid）

---

## 如何使用（实现完成后）

```bash
mvn -DskipTests package
cp target/keycloak-services-social-wecom-*.jar $KEYCLOAK_HOME/providers/
$KEYCLOAK_HOME/bin/kc.sh build
$KEYCLOAK_HOME/bin/kc.sh start
```

管理控制台 → **Identity providers** → 添加 **企业微信**，填写：

| 配置项 | 含义 |
|--------|------|
| Client ID | 企业 CorpID |
| Client Secret | 应用 CorpSecret |
| Agent ID | 自建应用 AgentId |

回调地址（企业微信后台「授权回调域」需能覆盖 Keycloak 域名）：

```text
https://<keycloak-host>/realms/<realm>/broker/wecom/endpoint
```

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

```mermaid
flowchart TD
  Start["用户选择企业微信登录"] --> UA{"UA 是否含 wxwork?"}
  UA -->|是| Inner["网页授权<br/>open.weixin.qq.com/connect/oauth2/authorize<br/>scope=snsapi_base"]
  UA -->|否| QR["扫码登录<br/>open.work.weixin.qq.com/wwopen/sso/qrConnect<br/>appid + agentid"]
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
| 企业微信内授权 | `oauth2/authorize`，`appid=corpid`，`snsapi_base` | [网页授权登录](https://developer.work.weixin.qq.com/document/path/91022) |
| PC 扫码 | `qrConnect` + `agentid` | [扫码登录](https://developer.work.weixin.qq.com/document/path/98152) |
| 应用凭证 | `GET /cgi-bin/gettoken` | [获取 access_token](https://developer.work.weixin.qq.com/document/path/91039) |
| code → 身份 | `GET /cgi-bin/user/getuserinfo` | [获取访问用户身份](https://developer.work.weixin.qq.com/document/path/91023) |
| 成员详情 | `GET /cgi-bin/user/get` | [读取成员](https://developer.work.weixin.qq.com/document/path/90196) |
| Keycloak 侧 | JAR → `providers/` → `kc.sh build`；Identity Brokering | [Providers](https://www.keycloak.org/docs/latest/server_development/#_providers)、[Identity Brokering](https://www.keycloak.org/docs/latest/server_admin/#_identity_broker) |

域名对照：

| | 企业微信（本仓库） | 个人微信（勿混用） |
|--|-------------------|-------------------|
| 授权 / 文档 | `open.work.weixin.qq.com` / `developer.work.weixin.qq.com` | `open.weixin.qq.com` / `developers.weixin.qq.com` |
| API | `qyapi.weixin.qq.com` | `api.weixin.qq.com` |
| 主体标识 | `corpid` / `userid` | `appid` / `openid` / `unionid` |

---

## 工程结构（规划）

```text
src/main/java/org/keycloak/social/wecom/
  WecomIdentityProviderFactory.java   # SPI：provider id = wecom
  WecomIdentityProviderConfig.java    # CorpID / Secret / AgentId
  WecomIdentityProvider.java          # 授权 URL、换票、拉用户
src/main/resources/META-INF/services/
  org.keycloak.broker.social.SocialIdentityProviderFactory
```

---

## 版本

| 版本 | 说明 |
|------|------|
| `0.1.x` | 脚手架 + Keycloak 26 适配；登录实现推进中 |

```bash
mvn versions:set -DnewVersion=0.1.1
```

---

## License

MIT（见 `LICENSE`）

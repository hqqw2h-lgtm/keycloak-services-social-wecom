package org.keycloak.social.wecom;

/**
 * WeCom-specific constants only.
 *
 * <p><b>Do not duplicate Keycloak / JAX-RS / OAuth2 names.</b> Reuse:
 * <ul>
 *   <li>{@link org.keycloak.OAuth2Constants} — {@code code}, {@code state}, {@code scope},
 *       {@code redirect_uri}, {@code response_type}, {@code access_token}, {@code expires_in}, …</li>
 *   <li>{@link jakarta.ws.rs.core.HttpHeaders#USER_AGENT}</li>
 *   <li>{@link org.keycloak.broker.oidc.AbstractOAuth2IdentityProvider} OAuth2 broker helpers</li>
 *   <li>{@link org.keycloak.broker.oidc.OAuth2IdentityProviderConfig} — {@code authorizationUrl},
 *       {@code tokenUrl}, client id/secret</li>
 * </ul>
 *
 * <p>Hosts/bases may be overridden via IdP config (private deployments). Path suffixes are fixed
 * protocol contracts and are not configurable.
 *
 * @see <a href="https://developer.work.weixin.qq.com/document/path/90196">读取成员</a>
 * @see <a href="https://developer.work.weixin.qq.com/document/path/91022">网页授权</a>
 * @see <a href="https://developer.work.weixin.qq.com/document/path/98152">Web 登录</a>
 */
public final class WecomConstants {

    private WecomConstants() {
    }

    // --- Provider / defaults ---

    public static final String PROVIDER_ID = "wecom";
    public static final String SCOPE_BASE = "snsapi_base";
    /** privateinfo required for email/mobile via user_ticket. */
    public static final String SCOPE_PRIVATE_INFO = "snsapi_privateinfo";
    /** WeCom OAuth default scope. */
    public static final String DEFAULT_SCOPE = SCOPE_PRIVATE_INFO;
    /** Substring in User-Agent when running inside WeCom client. */
    public static final String WECOM_USER_AGENT_TOKEN = "wxwork";

    /** Default qyapi host (SaaS). Override with {@code apiBaseUrl} for private WeCom. */
    public static final String DEFAULT_API_BASE_URL = "https://qyapi.weixin.qq.com";

    /** Default in-WeCom OAuth authorize URL. Doc path/91022. */
    public static final String DEFAULT_AUTHORIZATION_URL =
            "https://open.weixin.qq.com/connect/oauth2/authorize";

    /** Default browser Web login URL. Doc path/98152. */
    public static final String DEFAULT_WEB_LOGIN_URL =
            "https://login.work.weixin.qq.com/wwlogin/sso/login";

    /**
     * Legacy QR connect URL. Prefer {@link #DEFAULT_WEB_LOGIN_URL}; set as {@code webLoginUrl} if needed.
     */
    public static final String LEGACY_QRCODE_AUTH_URL =
            "https://open.work.weixin.qq.com/wwopen/sso/qrConnect";

    /** Path marker to detect legacy qrConnect query shape when webLoginUrl is customized. */
    public static final String LEGACY_QRCONNECT_MARKER = "qrConnect";

    // --- Fixed API path suffixes (not configurable) ---

    public static final String PATH_GET_TOKEN = "/cgi-bin/gettoken";
    /** Doc path/91023 / 96442 — returns userid + optional user_ticket. */
    public static final String PATH_AUTH_GET_USER_INFO = "/cgi-bin/auth/getuserinfo";
    /** Doc path/95833 — sensitive fields via user_ticket. */
    public static final String PATH_AUTH_GET_USER_DETAIL = "/cgi-bin/auth/getuserdetail";
    public static final String PATH_GET_USER = "/cgi-bin/user/get";

    /** Default SaaS token URL = apiBase + {@link #PATH_GET_TOKEN}. */
    public static final String TOKEN_URL = DEFAULT_API_BASE_URL + PATH_GET_TOKEN;

    public static final String GET_USER_INFO_URL = DEFAULT_API_BASE_URL + PATH_AUTH_GET_USER_INFO;

    public static final String GET_USER_DETAIL_URL = DEFAULT_API_BASE_URL + PATH_AUTH_GET_USER_DETAIL;

    public static final String GET_USER_URL = DEFAULT_API_BASE_URL + PATH_GET_USER;

    /**
     * Joins API base and a fixed path. Trailing slash on base is stripped.
     */
    public static String joinApiUrl(String apiBaseUrl, String path) {
        String base =
                apiBaseUrl == null || apiBaseUrl.isBlank() ? DEFAULT_API_BASE_URL : apiBaseUrl.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        String p = path == null ? "" : path.trim();
        if (!p.startsWith("/")) {
            p = "/" + p;
        }
        return base + p;
    }

    // --- WeCom-only query / fragment params (not in OAuth2Constants) ---

    /** WeCom uses {@code appid} (= CorpID), not OAuth2 {@code client_id}. */
    public static final String PARAM_APPID = "appid";
    public static final String PARAM_AGENTID = "agentid";
    public static final String PARAM_LOGIN_TYPE = "login_type";
    public static final String LOGIN_TYPE_CORP_APP = "CorpApp";
    public static final String FRAGMENT_WECHAT_REDIRECT = "wechat_redirect";
    public static final String PARAM_CORPID = "corpid";
    public static final String PARAM_CORPSECRET = "corpsecret";

    // --- WeCom JSON profile / API fields ---

    public static final String PROFILE_USERID = "userid";
    /** getuserinfo historically returns {@code UserId}. */
    public static final String PROFILE_USER_ID_PASCAL = "UserId";
    public static final String PROFILE_USER_TICKET = "user_ticket";
    public static final String PROFILE_NAME = "name";
    public static final String PROFILE_MOBILE = "mobile";
    public static final String PROFILE_EMAIL = "email";
    public static final String PROFILE_BIZ_MAIL = "biz_mail";
    public static final String PROFILE_DEPARTMENT = "department";
    public static final String PROFILE_STATUS = "status";
    public static final String PROFILE_ENABLE = "enable";
    public static final String PROFILE_GENDER = "gender";
    public static final String PROFILE_AVATAR = "avatar";
    public static final String PROFILE_ADDRESS = "address";
    public static final String PROFILE_QR_CODE = "qr_code";

    public static final String JSON_ERRCODE = "errcode";
    public static final String JSON_ERRMSG = "errmsg";

    // --- Suggested UserModel attribute names when using IdP Mappers (not set by provider code) ---

    public static final String USER_ATTR_USERID = "wecom.userid";
    public static final String USER_ATTR_MOBILE = "wecom.mobile";
}

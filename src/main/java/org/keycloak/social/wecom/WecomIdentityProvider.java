package org.keycloak.social.wecom;

import org.keycloak.broker.oidc.AbstractOAuth2IdentityProvider;
import org.keycloak.broker.provider.BrokeredIdentityContext;
import org.keycloak.broker.social.SocialIdentityProvider;
import org.keycloak.events.EventBuilder;
import org.keycloak.models.KeycloakSession;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * WeCom (企业微信) Social Identity Provider.
 *
 * <p>Flow (to be implemented):
 * <ul>
 *   <li>In-app: oauth2/authorize (UA contains {@code wxwork})</li>
 *   <li>Browser: qrConnect + agentid</li>
 *   <li>gettoken → getuserinfo → user/get → BrokeredIdentityContext(userid)</li>
 * </ul>
 *
 * @see <a href="https://developer.work.weixin.qq.com/document/path/91022">网页授权登录</a>
 * @see <a href="https://developer.work.weixin.qq.com/document/path/98152">扫码登录</a>
 */
public class WecomIdentityProvider
        extends AbstractOAuth2IdentityProvider<WecomIdentityProviderConfig>
        implements SocialIdentityProvider<WecomIdentityProviderConfig> {

    /** Web authorization inside WeCom client. */
    public static final String AUTH_URL = "https://open.weixin.qq.com/connect/oauth2/authorize";

    /** QR login outside WeCom client. */
    public static final String QRCODE_AUTH_URL = "https://open.work.weixin.qq.com/wwopen/sso/qrConnect";

    /** Application access_token (corpid + corpsecret). */
    public static final String TOKEN_URL = "https://qyapi.weixin.qq.com/cgi-bin/gettoken";

    /** code → UserId. */
    public static final String PROFILE_URL = "https://qyapi.weixin.qq.com/cgi-bin/user/getuserinfo";

    /** userid → member detail. */
    public static final String PROFILE_DETAIL_URL = "https://qyapi.weixin.qq.com/cgi-bin/user/get";

    public static final String DEFAULT_SCOPE = "snsapi_base";
    public static final String WECOM_UA_FLAG = "wxwork";

    public WecomIdentityProvider(KeycloakSession session, WecomIdentityProviderConfig config) {
        super(session, config);
        config.setAuthorizationUrl(AUTH_URL);
        config.setTokenUrl(TOKEN_URL);
    }

    @Override
    protected String getDefaultScopes() {
        return DEFAULT_SCOPE;
    }

    @Override
    protected BrokeredIdentityContext extractIdentityFromProfile(EventBuilder event, JsonNode profile) {
        // TODO: map userid / name / email / mobile from WeCom user/get response
        throw new UnsupportedOperationException("WeCom identity extraction not implemented yet");
    }
}

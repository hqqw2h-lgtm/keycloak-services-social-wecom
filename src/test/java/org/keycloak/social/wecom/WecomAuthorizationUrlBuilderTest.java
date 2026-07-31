package org.keycloak.social.wecom;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.keycloak.OAuth2Constants;

import java.net.URI;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Test cases: WeCom authorization URL construction (official 91022 / 98152).
 */
class WecomAuthorizationUrlBuilderTest {

    /** Fake CorpID / AgentId for URL shape assertions only — not real credentials. */
    private static final String TEST_CORP_ID = "ww-test-corp";
    private static final String TEST_AGENT_ID = "1000002";
    private static final String REDIRECT = "https://sso.example.com/realms/ops/broker/wecom/endpoint";
    private static final String STATE = "kc-state-1";

    @Test
    @DisplayName("TC-A1 in-WeCom client uses oauth2 authorize")
    void inAppAuthorizeUrl() {
        assertTrue(WecomAuthorizationUrlBuilder.isWecomClient("Mozilla/5.0 wxwork/4.1.0"));

        URI uri =
                WecomAuthorizationUrlBuilder.buildInAppAuthorizeUrl(
                        WecomConstants.DEFAULT_AUTHORIZATION_URL,
                        TEST_CORP_ID,
                        TEST_AGENT_ID,
                        REDIRECT,
                        STATE,
                        WecomConstants.DEFAULT_SCOPE);

        String s = uri.toString();
        assertTrue(s.startsWith(WecomConstants.DEFAULT_AUTHORIZATION_URL));
        assertTrue(s.contains(WecomConstants.PARAM_APPID + "=" + TEST_CORP_ID));
        assertTrue(s.contains(WecomConstants.PARAM_AGENTID + "=" + TEST_AGENT_ID));
        assertTrue(s.contains(OAuth2Constants.SCOPE + "=" + WecomConstants.DEFAULT_SCOPE));
        assertTrue(s.contains(OAuth2Constants.RESPONSE_TYPE + "=" + OAuth2Constants.CODE));
        assertTrue(s.contains(OAuth2Constants.STATE + "=" + STATE));
        assertTrue(s.endsWith("#" + WecomConstants.FRAGMENT_WECHAT_REDIRECT));
        assertTrue(s.contains(OAuth2Constants.REDIRECT_URI + "="));
    }

    @Test
    @DisplayName("TC-A2 browser uses wwlogin CorpApp")
    void webLoginUrl() {
        assertFalse(WecomAuthorizationUrlBuilder.isWecomClient("Mozilla/5.0 Chrome/120.0"));

        URI uri =
                WecomAuthorizationUrlBuilder.buildWebLoginUrl(
                        WecomConstants.DEFAULT_WEB_LOGIN_URL,
                        TEST_CORP_ID,
                        TEST_AGENT_ID,
                        REDIRECT,
                        STATE);
        String s = uri.toString();
        assertTrue(s.startsWith(WecomConstants.DEFAULT_WEB_LOGIN_URL));
        assertTrue(s.contains(WecomConstants.PARAM_LOGIN_TYPE + "=" + WecomConstants.LOGIN_TYPE_CORP_APP));
        assertTrue(s.contains(WecomConstants.PARAM_APPID + "=" + TEST_CORP_ID));
        assertTrue(s.contains(WecomConstants.PARAM_AGENTID + "=" + TEST_AGENT_ID));
        assertTrue(s.contains(OAuth2Constants.STATE + "=" + STATE));
    }

    @Test
    @DisplayName("TC-A2b dispatch by UA")
    void dispatchByUserAgent() {
        URI inApp =
                WecomAuthorizationUrlBuilder.buildAuthorizationUrl(
                        WecomConstants.WECOM_USER_AGENT_TOKEN,
                        WecomConstants.DEFAULT_AUTHORIZATION_URL,
                        WecomConstants.DEFAULT_WEB_LOGIN_URL,
                        TEST_CORP_ID,
                        TEST_AGENT_ID,
                        REDIRECT,
                        STATE,
                        null);
        assertTrue(inApp.toString().startsWith(WecomConstants.DEFAULT_AUTHORIZATION_URL));

        URI web =
                WecomAuthorizationUrlBuilder.buildAuthorizationUrl(
                        "Chrome",
                        WecomConstants.DEFAULT_AUTHORIZATION_URL,
                        WecomConstants.DEFAULT_WEB_LOGIN_URL,
                        TEST_CORP_ID,
                        TEST_AGENT_ID,
                        REDIRECT,
                        STATE,
                        null);
        assertTrue(web.toString().startsWith(WecomConstants.DEFAULT_WEB_LOGIN_URL));
    }

    @Test
    @DisplayName("TC-A3 browser requires agentId")
    void webLoginRequiresAgentId() {
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        WecomAuthorizationUrlBuilder.buildWebLoginUrl(
                                WecomConstants.DEFAULT_WEB_LOGIN_URL,
                                TEST_CORP_ID,
                                null,
                                REDIRECT,
                                STATE));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        WecomAuthorizationUrlBuilder.buildWebLoginUrl(
                                WecomConstants.DEFAULT_WEB_LOGIN_URL,
                                TEST_CORP_ID,
                                "  ",
                                REDIRECT,
                                STATE));
    }

    @Test
    @DisplayName("TC-A4 legacy qrConnect query shape")
    void legacyQrConnect() {
        URI uri =
                WecomAuthorizationUrlBuilder.buildWebLoginUrl(
                        WecomConstants.LEGACY_QRCODE_AUTH_URL,
                        TEST_CORP_ID,
                        TEST_AGENT_ID,
                        REDIRECT,
                        STATE);
        String s = uri.toString();
        assertTrue(s.startsWith(WecomConstants.LEGACY_QRCODE_AUTH_URL));
        assertFalse(s.contains(WecomConstants.PARAM_LOGIN_TYPE));
        assertTrue(s.contains(WecomConstants.PARAM_APPID + "=" + TEST_CORP_ID));
        assertTrue(s.contains(WecomConstants.PARAM_AGENTID + "=" + TEST_AGENT_ID));
    }

    @Test
    void equalsExpectedOfficialShapeForWebLogin() {
        URI uri =
                WecomAuthorizationUrlBuilder.buildWebLoginUrl(
                        WecomConstants.DEFAULT_WEB_LOGIN_URL,
                        TEST_CORP_ID,
                        TEST_AGENT_ID,
                        REDIRECT,
                        STATE);
        assertEquals(
                WecomConstants.DEFAULT_WEB_LOGIN_URL
                        + "?"
                        + WecomConstants.PARAM_LOGIN_TYPE
                        + "="
                        + WecomConstants.LOGIN_TYPE_CORP_APP
                        + "&"
                        + WecomConstants.PARAM_APPID
                        + "="
                        + TEST_CORP_ID
                        + "&"
                        + WecomConstants.PARAM_AGENTID
                        + "="
                        + TEST_AGENT_ID
                        + "&"
                        + OAuth2Constants.REDIRECT_URI
                        + "=https%3A%2F%2Fsso.example.com%2Frealms%2Fops%2Fbroker%2Fwecom%2Fendpoint"
                        + "&"
                        + OAuth2Constants.STATE
                        + "=kc-state-1",
                uri.toString());
    }

    @Test
    @DisplayName("TC-A5 blank scope uses default privateinfo")
    void blankScope_usesDefault() {
        URI uri =
                WecomAuthorizationUrlBuilder.buildInAppAuthorizeUrl(
                        WecomConstants.DEFAULT_AUTHORIZATION_URL,
                        TEST_CORP_ID,
                        TEST_AGENT_ID,
                        REDIRECT,
                        STATE,
                        "  ");
        assertTrue(uri.toString().contains(OAuth2Constants.SCOPE + "=" + WecomConstants.DEFAULT_SCOPE));
    }

    @Test
    @DisplayName("TC-A6 blank agentId omitted for in-app authorize")
    void blankAgentId_omittedInApp() {
        URI uri =
                WecomAuthorizationUrlBuilder.buildInAppAuthorizeUrl(
                        WecomConstants.DEFAULT_AUTHORIZATION_URL,
                        TEST_CORP_ID,
                        "  ",
                        REDIRECT,
                        STATE,
                        WecomConstants.SCOPE_BASE);
        assertFalse(uri.toString().contains(WecomConstants.PARAM_AGENTID + "="));
    }
}

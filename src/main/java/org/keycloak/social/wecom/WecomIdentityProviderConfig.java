package org.keycloak.social.wecom;

import org.keycloak.broker.oidc.OAuth2IdentityProviderConfig;
import org.keycloak.models.IdentityProviderModel;

/**
 * WeCom IdP config: Client ID = CorpID, Client Secret = CorpSecret, plus Agent ID, attribute mapping,
 * and optional endpoint overrides ({@code apiBaseUrl}, {@code webLoginUrl}).
 *
 * <p>{@code authorizationUrl} / {@code tokenUrl} reuse Keycloak OAuth2 fields; defaults applied only
 * when blank (private WeCom / proxy friendly).
 */
public class WecomIdentityProviderConfig extends OAuth2IdentityProviderConfig {

    public static final String AGENT_ID_KEY = "agentId";
    public static final String USERNAME_ATTRIBUTE_KEY = "usernameAttribute";
    public static final String EMAIL_ATTRIBUTE_KEY = "emailAttribute";
    public static final String FALLBACK_TO_USERID_KEY = "fallbackToUserId";
    public static final String API_BASE_URL_KEY = "apiBaseUrl";
    public static final String WEB_LOGIN_URL_KEY = "webLoginUrl";

    public WecomIdentityProviderConfig() {
    }

    public WecomIdentityProviderConfig(IdentityProviderModel model) {
        super(model);
    }

    /**
     * Fills blank OAuth2 / WeCom endpoint settings with SaaS defaults. Does not overwrite admin values.
     *
     * <p>Does <b>not</b> materialize {@code tokenUrl}: leave it blank so {@link #resolveTokenUrl()}
     * continues to follow {@code apiBaseUrl} unless the admin set an explicit override.
     */
    public void applyEndpointDefaults() {
        if (isBlank(getAuthorizationUrl())) {
            setAuthorizationUrl(WecomConstants.DEFAULT_AUTHORIZATION_URL);
        }
        if (isBlank(getConfig().get(WEB_LOGIN_URL_KEY))) {
            setWebLoginUrl(WecomConstants.DEFAULT_WEB_LOGIN_URL);
        }
        if (isBlank(getConfig().get(API_BASE_URL_KEY))) {
            setApiBaseUrl(WecomConstants.DEFAULT_API_BASE_URL);
        }
        if (isBlank(getDefaultScope())) {
            setDefaultScope(WecomConstants.DEFAULT_SCOPE);
        }
    }

    public String getAgentId() {
        return getConfig().get(AGENT_ID_KEY);
    }

    public void setAgentId(String agentId) {
        getConfig().put(AGENT_ID_KEY, agentId);
    }

    public UsernameAttribute getUsernameAttribute() {
        return UsernameAttribute.fromConfig(getConfig().get(USERNAME_ATTRIBUTE_KEY));
    }

    public void setUsernameAttribute(UsernameAttribute attribute) {
        getConfig().put(USERNAME_ATTRIBUTE_KEY, attribute.name());
    }

    public EmailAttribute getEmailAttribute() {
        return EmailAttribute.fromConfig(getConfig().get(EMAIL_ATTRIBUTE_KEY));
    }

    public void setEmailAttribute(EmailAttribute attribute) {
        getConfig().put(EMAIL_ATTRIBUTE_KEY, attribute.name());
    }

    public boolean isFallbackToUserId() {
        return readBool(FALLBACK_TO_USERID_KEY, true);
    }

    public void setFallbackToUserId(boolean value) {
        getConfig().put(FALLBACK_TO_USERID_KEY, Boolean.toString(value));
    }

    public String getApiBaseUrl() {
        String base = getConfig().get(API_BASE_URL_KEY);
        return isBlank(base) ? WecomConstants.DEFAULT_API_BASE_URL : base.trim();
    }

    public void setApiBaseUrl(String apiBaseUrl) {
        getConfig().put(API_BASE_URL_KEY, apiBaseUrl);
    }

    public String getWebLoginUrl() {
        String url = getConfig().get(WEB_LOGIN_URL_KEY);
        return isBlank(url) ? WecomConstants.DEFAULT_WEB_LOGIN_URL : url.trim();
    }

    public void setWebLoginUrl(String webLoginUrl) {
        getConfig().put(WEB_LOGIN_URL_KEY, webLoginUrl);
    }

    /** Effective in-app authorize URL (OAuth2 {@code authorizationUrl} or default). */
    public String resolveAuthorizationUrl() {
        String url = getAuthorizationUrl();
        return isBlank(url) ? WecomConstants.DEFAULT_AUTHORIZATION_URL : url.trim();
    }

    /**
     * Effective token URL: explicit OAuth2 {@code tokenUrl}, else {@code apiBaseUrl + PATH_GET_TOKEN}.
     */
    public String resolveTokenUrl() {
        String url = getTokenUrl();
        if (!isBlank(url)) {
            return url.trim();
        }
        return WecomConstants.joinApiUrl(getApiBaseUrl(), WecomConstants.PATH_GET_TOKEN);
    }

    public String resolveGetUserInfoUrl() {
        return WecomConstants.joinApiUrl(getApiBaseUrl(), WecomConstants.PATH_AUTH_GET_USER_INFO);
    }

    public String resolveGetUserDetailUrl() {
        return WecomConstants.joinApiUrl(getApiBaseUrl(), WecomConstants.PATH_AUTH_GET_USER_DETAIL);
    }

    public String resolveGetUserUrl() {
        return WecomConstants.joinApiUrl(getApiBaseUrl(), WecomConstants.PATH_GET_USER);
    }

    private boolean readBool(String key, boolean defaultValue) {
        String raw = getConfig().get(key);
        if (isBlank(raw)) {
            return defaultValue;
        }
        return Boolean.parseBoolean(raw);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}

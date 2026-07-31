package org.keycloak.social.wecom;

import org.keycloak.OAuth2Constants;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Objects;

/**
 * Builds WeCom authorization URLs per official docs 91022 / 98152.
 * Authorize / web-login bases are passed in (from IdP config).
 * Standard OAuth2 query names come from {@link OAuth2Constants}.
 */
public final class WecomAuthorizationUrlBuilder {

    private WecomAuthorizationUrlBuilder() {
    }

    public static boolean isWecomClient(String userAgent) {
        return userAgent != null
                && userAgent.toLowerCase(Locale.ROOT).contains(WecomConstants.WECOM_USER_AGENT_TOKEN);
    }

    /**
     * In-WeCom web OAuth link. Official path/91022.
     *
     * @param authorizationUrl effective authorize endpoint (often {@link WecomConstants#DEFAULT_AUTHORIZATION_URL})
     */
    public static URI buildInAppAuthorizeUrl(
            String authorizationUrl,
            String corpId,
            String agentId,
            String redirectUri,
            String state,
            String scope) {
        Objects.requireNonNull(authorizationUrl, "authorizationUrl");
        Objects.requireNonNull(corpId, "corpId");
        Objects.requireNonNull(redirectUri, "redirectUri");
        Objects.requireNonNull(state, "state");
        String effectiveScope =
                scope == null || scope.isBlank() ? WecomConstants.DEFAULT_SCOPE : scope;
        StringBuilder sb = new StringBuilder(authorizationUrl);
        appendQuery(sb, true, WecomConstants.PARAM_APPID, corpId);
        appendQuery(sb, false, OAuth2Constants.REDIRECT_URI, redirectUri);
        appendQuery(sb, false, OAuth2Constants.RESPONSE_TYPE, OAuth2Constants.CODE);
        appendQuery(sb, false, OAuth2Constants.SCOPE, effectiveScope);
        appendQuery(sb, false, OAuth2Constants.STATE, state);
        if (agentId != null && !agentId.isBlank()) {
            appendQuery(sb, false, WecomConstants.PARAM_AGENTID, agentId);
        }
        sb.append('#').append(WecomConstants.FRAGMENT_WECHAT_REDIRECT);
        return URI.create(sb.toString());
    }

    /**
     * Browser Web login link. Official path/98152 (or legacy QR URL if configured).
     */
    public static URI buildWebLoginUrl(
            String webLoginUrl,
            String corpId,
            String agentId,
            String redirectUri,
            String state) {
        Objects.requireNonNull(webLoginUrl, "webLoginUrl");
        Objects.requireNonNull(corpId, "corpId");
        Objects.requireNonNull(redirectUri, "redirectUri");
        Objects.requireNonNull(state, "state");
        if (agentId == null || agentId.isBlank()) {
            throw new IllegalArgumentException("WeCom web login requires agentId");
        }
        StringBuilder sb = new StringBuilder(webLoginUrl);
        boolean legacyQr = webLoginUrl.contains(WecomConstants.LEGACY_QRCONNECT_MARKER);
        if (legacyQr) {
            appendQuery(sb, true, WecomConstants.PARAM_APPID, corpId);
            appendQuery(sb, false, WecomConstants.PARAM_AGENTID, agentId);
            appendQuery(sb, false, OAuth2Constants.REDIRECT_URI, redirectUri);
            appendQuery(sb, false, OAuth2Constants.STATE, state);
        } else {
            appendQuery(sb, true, WecomConstants.PARAM_LOGIN_TYPE, WecomConstants.LOGIN_TYPE_CORP_APP);
            appendQuery(sb, false, WecomConstants.PARAM_APPID, corpId);
            appendQuery(sb, false, WecomConstants.PARAM_AGENTID, agentId);
            appendQuery(sb, false, OAuth2Constants.REDIRECT_URI, redirectUri);
            appendQuery(sb, false, OAuth2Constants.STATE, state);
        }
        return URI.create(sb.toString());
    }

    public static URI buildAuthorizationUrl(
            String userAgent,
            String authorizationUrl,
            String webLoginUrl,
            String corpId,
            String agentId,
            String redirectUri,
            String state,
            String scope) {
        if (isWecomClient(userAgent)) {
            return buildInAppAuthorizeUrl(
                    authorizationUrl, corpId, agentId, redirectUri, state, scope);
        }
        return buildWebLoginUrl(webLoginUrl, corpId, agentId, redirectUri, state);
    }

    private static void appendQuery(StringBuilder sb, boolean first, String name, String value) {
        sb.append(first ? '?' : '&').append(name).append('=').append(encode(value));
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}

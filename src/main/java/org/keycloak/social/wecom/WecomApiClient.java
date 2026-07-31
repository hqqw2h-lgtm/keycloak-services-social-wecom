package org.keycloak.social.wecom;

import com.fasterxml.jackson.databind.JsonNode;
import org.jboss.logging.Logger;
import org.keycloak.OAuth2Constants;
import org.keycloak.broker.provider.IdentityBrokerException;
import org.keycloak.http.simple.SimpleHttp;
import org.keycloak.http.simple.SimpleHttpRequest;
import org.keycloak.models.KeycloakSession;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * WeCom qyapi client using Keycloak {@link SimpleHttp}.
 *
 * <p>Corp {@code access_token} is cached in-process (keyed by apiBase + corpid) until near expiry.
 *
 * <p>Login profile: {@code auth/getuserinfo} → {@code user/get}, then optional
 * {@code auth/getuserdetail} when {@code user_ticket} is present ({@code snsapi_privateinfo}).
 */
public class WecomApiClient {

    private static final Logger logger = Logger.getLogger(WecomApiClient.class);
    private static final long TOKEN_SKEW_SECONDS = 60L;
    private static final long DEFAULT_EXPIRES_IN = 7200L;

    private static final ConcurrentMap<String, CachedToken> TOKEN_CACHE = new ConcurrentHashMap<>();

    private final WecomIdentityProviderConfig config;
    private final Transport transport;

    public WecomApiClient(KeycloakSession session, WecomIdentityProviderConfig config) {
        this(config, new SimpleHttpTransport(session));
    }

    /** Visible for tests — inject a fake HTTP transport. */
    WecomApiClient(WecomIdentityProviderConfig config, Transport transport) {
        this.config = config;
        this.transport = transport;
    }

    /** Visible for tests. */
    static void clearTokenCache() {
        TOKEN_CACHE.clear();
    }

    /** Visible for tests. */
    static String tokenCacheKey(WecomIdentityProviderConfig config) {
        return config.getApiBaseUrl() + "|" + String.valueOf(config.getClientId());
    }

    /** Visible for tests — seed cache with a known expiry. */
    static void putCachedToken(String cacheKey, String token, long expiresAtMillis) {
        TOKEN_CACHE.put(cacheKey, new CachedToken(token, expiresAtMillis));
    }

    /** Visible for tests. */
    static boolean hasCachedKey(String cacheKey) {
        return TOKEN_CACHE.containsKey(cacheKey);
    }

    public String getAccessToken(boolean forceRefresh) {
        String cacheKey = tokenCacheKey(config);
        if (!forceRefresh) {
            CachedToken cached = TOKEN_CACHE.get(cacheKey);
            if (cached != null && !cached.isExpired()) {
                return cached.token();
            }
        }
        JsonNode node = fetchTokenJson();
        String token = WecomJsonResponse.requireAccessToken(node);
        long expiresIn = WecomJsonResponse.readExpiresInSeconds(node, DEFAULT_EXPIRES_IN);
        long expiresAtMillis =
                System.currentTimeMillis() + Math.max(0, expiresIn - TOKEN_SKEW_SECONDS) * 1000L;
        evictExpiredEntries();
        TOKEN_CACHE.put(cacheKey, new CachedToken(token, expiresAtMillis));
        return token;
    }

    /** Drops expired entries so stale keys (e.g. after apiBase/corpid changes) don't accumulate. */
    private static void evictExpiredEntries() {
        TOKEN_CACHE.values().removeIf(CachedToken::isExpired);
    }

    public JsonNode getUserInfoByCode(String accessToken, String authorizationCode) {
        JsonNode node = getUserInfoJson(accessToken, authorizationCode);
        if (WecomJsonResponse.isAccessTokenInvalid(node)) {
            String refreshed = getAccessToken(true);
            node = getUserInfoJson(refreshed, authorizationCode);
        }
        WecomJsonResponse.requireUserId(node);
        return node;
    }

    public JsonNode getUserProfile(String accessToken, String userId) {
        JsonNode node = getUserJson(accessToken, userId);
        if (WecomJsonResponse.isAccessTokenInvalid(node)) {
            String refreshed = getAccessToken(true);
            node = getUserJson(refreshed, userId);
        }
        WecomJsonResponse.requireOk(node, "user/get");
        return node;
    }

    public JsonNode getUserDetail(String accessToken, String userTicket) {
        JsonNode node = getUserDetailJson(accessToken, userTicket);
        if (WecomJsonResponse.isAccessTokenInvalid(node)) {
            String refreshed = getAccessToken(true);
            node = getUserDetailJson(refreshed, userTicket);
        }
        WecomJsonResponse.requireOk(node, "auth/getuserdetail");
        return node;
    }

    /**
     * Full login: corp token → auth/getuserinfo(code) → user/get → optional getuserdetail(ticket).
     */
    public JsonNode authenticateAndFetchProfile(String authorizationCode) {
        String token = getAccessToken(false);
        JsonNode identity = getUserInfoByCode(token, authorizationCode);
        String userId = WecomJsonResponse.requireUserId(identity);
        String userTicket = WecomJsonResponse.optionalUserTicket(identity);

        token = getAccessToken(false);
        JsonNode profile = getUserProfile(token, userId);

        if (userTicket != null && !userTicket.isBlank()) {
            logger.debugf("WeCom user_ticket present; calling auth/getuserdetail");
            token = getAccessToken(false);
            JsonNode detail = getUserDetail(token, userTicket);
            return WecomJsonResponse.mergeSensitiveFields(profile, detail);
        }
        logger.debugf(
                "WeCom user_ticket absent (scope may be snsapi_base, or wwlogin/QR without privateinfo); skip getuserdetail");
        return profile;
    }

    private JsonNode fetchTokenJson() {
        String url = config.resolveTokenUrl();
        try {
            Map<String, String> params = new LinkedHashMap<>();
            params.put(WecomConstants.PARAM_CORPID, config.getClientId());
            params.put(WecomConstants.PARAM_CORPSECRET, config.getClientSecret());
            return transport.getJson(url, params);
        } catch (IOException e) {
            throw new IdentityBrokerException("WeCom gettoken request failed", e);
        }
    }

    private JsonNode getUserInfoJson(String accessToken, String code) {
        String url = config.resolveGetUserInfoUrl();
        try {
            Map<String, String> params = new LinkedHashMap<>();
            params.put(OAuth2Constants.ACCESS_TOKEN, accessToken);
            params.put(OAuth2Constants.CODE, code);
            return transport.getJson(url, params);
        } catch (IOException e) {
            throw new IdentityBrokerException("WeCom auth/getuserinfo request failed", e);
        }
    }

    private JsonNode getUserJson(String accessToken, String userId) {
        String url = config.resolveGetUserUrl();
        try {
            Map<String, String> params = new LinkedHashMap<>();
            params.put(OAuth2Constants.ACCESS_TOKEN, accessToken);
            params.put(WecomConstants.PROFILE_USERID, userId);
            return transport.getJson(url, params);
        } catch (IOException e) {
            throw new IdentityBrokerException("WeCom user/get request failed", e);
        }
    }

    private JsonNode getUserDetailJson(String accessToken, String userTicket) {
        String url = config.resolveGetUserDetailUrl();
        try {
            Map<String, String> query = Map.of(OAuth2Constants.ACCESS_TOKEN, accessToken);
            Map<String, Object> body = Map.of(WecomConstants.PROFILE_USER_TICKET, userTicket);
            return transport.postJson(url, query, body);
        } catch (IOException e) {
            throw new IdentityBrokerException("WeCom auth/getuserdetail request failed", e);
        }
    }

    /** Minimal HTTP seam so unit tests can fake qyapi without Keycloak SimpleHttp. */
    interface Transport {
        JsonNode getJson(String url, Map<String, String> params) throws IOException;

        JsonNode postJson(String url, Map<String, String> queryParams, Map<String, ?> body)
                throws IOException;
    }

    private static final class SimpleHttpTransport implements Transport {
        private final KeycloakSession session;

        SimpleHttpTransport(KeycloakSession session) {
            this.session = session;
        }

        @Override
        public JsonNode getJson(String url, Map<String, String> params) throws IOException {
            SimpleHttpRequest request = SimpleHttp.create(session).doGet(url);
            for (Map.Entry<String, String> e : params.entrySet()) {
                request.param(e.getKey(), e.getValue());
            }
            return request.asJson();
        }

        /**
         * WeCom POST APIs (e.g. {@code auth/getuserdetail}) take {@code access_token} as a URL query
         * param and the payload as a JSON body. Keycloak {@link SimpleHttp} drops the JSON body when
         * {@code param()} is used on a POST (params become the form entity), so query params are
         * appended to the URL directly and only the JSON body is set via {@code json()}.
         */
        @Override
        public JsonNode postJson(String url, Map<String, String> queryParams, Map<String, ?> body)
                throws IOException {
            return SimpleHttp.create(session).doPost(appendQuery(url, queryParams)).json(body).asJson();
        }

        private static String appendQuery(String url, Map<String, String> queryParams) {
            if (queryParams == null || queryParams.isEmpty()) {
                return url;
            }
            StringBuilder sb = new StringBuilder(url);
            boolean first = url.indexOf('?') < 0;
            for (Map.Entry<String, String> e : queryParams.entrySet()) {
                sb.append(first ? '?' : '&');
                first = false;
                sb.append(URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8))
                        .append('=')
                        .append(URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8));
            }
            return sb.toString();
        }
    }

    private record CachedToken(String token, long expiresAtMillis) {
        boolean isExpired() {
            return System.currentTimeMillis() >= expiresAtMillis;
        }
    }
}

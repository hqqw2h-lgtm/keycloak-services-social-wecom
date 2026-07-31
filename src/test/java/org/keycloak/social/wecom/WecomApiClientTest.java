package org.keycloak.social.wecom;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.keycloak.OAuth2Constants;
import org.keycloak.broker.provider.IdentityBrokerException;
import org.keycloak.models.IdentityProviderModel;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * WeCom API client: token cache, retry-on-invalid-token, privateinfo merge.
 */
class WecomApiClientTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private WecomIdentityProviderConfig config;
    private RecordingTransport transport;
    private WecomApiClient client;

    @BeforeEach
    void setUp() {
        WecomApiClient.clearTokenCache();
        config = new WecomIdentityProviderConfig(new IdentityProviderModel());
        config.setClientId("wwcorp");
        config.setClientSecret("secret-a");
        config.setApiBaseUrl("https://qyapi.test");
        transport = new RecordingTransport();
        client = new WecomApiClient(config, transport);
    }

    @AfterEach
    void tearDown() {
        WecomApiClient.clearTokenCache();
    }

    @Test
    @DisplayName("TC-API1 cache hit does not refetch gettoken")
    void getAccessToken_cacheHit() throws Exception {
        transport.onGet(url -> tokenJson("tok-1", 7200));

        assertEquals("tok-1", client.getAccessToken(false));
        assertEquals("tok-1", client.getAccessToken(false));
        assertEquals(1, transport.getCount(config.resolveTokenUrl()));
    }

    @Test
    @DisplayName("TC-API2 expired cache refetches")
    void getAccessToken_expired_refetches() throws Exception {
        String key = WecomApiClient.tokenCacheKey(config);
        WecomApiClient.putCachedToken(key, "stale", System.currentTimeMillis() - 1);
        transport.onGet(url -> tokenJson("tok-fresh", 7200));

        assertEquals("tok-fresh", client.getAccessToken(false));
        assertEquals(1, transport.getCount(config.resolveTokenUrl()));
    }

    @Test
    @DisplayName("TC-API3 forceRefresh bypasses cache")
    void getAccessToken_forceRefresh() throws Exception {
        AtomicInteger n = new AtomicInteger();
        transport.onGet(url -> tokenJson("tok-" + n.incrementAndGet(), 7200));

        assertEquals("tok-1", client.getAccessToken(false));
        assertEquals("tok-2", client.getAccessToken(true));
        assertEquals(2, transport.getCount(config.resolveTokenUrl()));
    }

    @Test
    @DisplayName("TC-API4 cache key excludes corpsecret")
    void cacheKey_excludesSecret() throws Exception {
        transport.onGet(url -> tokenJson("shared", 7200));
        assertEquals("shared", client.getAccessToken(false));

        config.setClientSecret("secret-rotated");
        WecomApiClient other = new WecomApiClient(config, transport);
        assertEquals("shared", other.getAccessToken(false));
        assertEquals(1, transport.getCount(config.resolveTokenUrl()));
        assertFalse(WecomApiClient.tokenCacheKey(config).contains("secret"));
    }

    @Test
    @DisplayName("TC-API5 invalid token on getuserinfo refreshes once")
    void getUserInfo_invalidToken_retries() throws Exception {
        WecomApiClient.putCachedToken(
                WecomApiClient.tokenCacheKey(config),
                "bad-tok",
                System.currentTimeMillis() + 60_000);

        AtomicInteger infoCalls = new AtomicInteger();
        transport.onGet(
                url -> {
                    if (url.contains(WecomConstants.PATH_GET_TOKEN)) {
                        return tokenJson("good-tok", 7200);
                    }
                    if (url.contains(WecomConstants.PATH_AUTH_GET_USER_INFO)) {
                        if (infoCalls.getAndIncrement() == 0) {
                            return MAPPER.readTree("{\"errcode\":42001,\"errmsg\":\"expired\"}");
                        }
                        return MAPPER.readTree(
                                "{\"errcode\":0,\"UserId\":\"zhangsan\",\"user_ticket\":\"t1\"}");
                    }
                    throw new IOException("unexpected GET " + url);
                });

        JsonNode node = client.getUserInfoByCode("bad-tok", "code-1");
        assertEquals("zhangsan", WecomJsonResponse.requireUserId(node));
        assertEquals(2, infoCalls.get());
        assertEquals(1, transport.getCount(config.resolveTokenUrl()));
    }

    @Test
    @DisplayName("TC-API6 second getuserinfo failure still throws")
    void getUserInfo_secondFailure_throws() throws Exception {
        WecomApiClient.putCachedToken(
                WecomApiClient.tokenCacheKey(config),
                "bad-tok",
                System.currentTimeMillis() + 60_000);
        transport.onGet(
                url -> {
                    if (url.contains(WecomConstants.PATH_GET_TOKEN)) {
                        return tokenJson("still-bad", 7200);
                    }
                    return MAPPER.readTree("{\"errcode\":42001,\"errmsg\":\"expired\"}");
                });

        assertThrows(
                IdentityBrokerException.class,
                () -> client.getUserInfoByCode("bad-tok", "code-1"));
    }

    @Test
    @DisplayName("TC-API7 authenticate merges sensitive fields when user_ticket present")
    void authenticate_withUserTicket_merges() throws Exception {
        transport.onGet(
                url -> {
                    if (url.contains(WecomConstants.PATH_GET_TOKEN)) {
                        return tokenJson("tok", 7200);
                    }
                    if (url.contains(WecomConstants.PATH_AUTH_GET_USER_INFO)) {
                        return MAPPER.readTree(
                                "{\"errcode\":0,\"userid\":\"a\",\"user_ticket\":\"ticket\"}");
                    }
                    if (url.contains(WecomConstants.PATH_GET_USER)) {
                        return MAPPER.readTree(
                                "{\"errcode\":0,\"userid\":\"a\",\"name\":\"张三\",\"department\":[1]}");
                    }
                    throw new IOException("unexpected GET " + url);
                });
        transport.onPost(
                (url, body) ->
                        MAPPER.readTree(
                                "{\"errcode\":0,\"email\":\"a@qq.com\",\"biz_mail\":\"a@corp.com\",\"mobile\":\"138\"}"));

        JsonNode profile = client.authenticateAndFetchProfile("auth-code");
        assertEquals("张三", profile.get("name").asText());
        assertEquals("a@qq.com", profile.get("email").asText());
        assertEquals("a@corp.com", profile.get("biz_mail").asText());
        assertEquals("138", profile.get("mobile").asText());
        assertEquals(1, transport.postCount());
    }

    @Test
    @DisplayName("TC-API8 authenticate skips getuserdetail without user_ticket")
    void authenticate_withoutUserTicket_skipsDetail() throws Exception {
        transport.onGet(
                url -> {
                    if (url.contains(WecomConstants.PATH_GET_TOKEN)) {
                        return tokenJson("tok", 7200);
                    }
                    if (url.contains(WecomConstants.PATH_AUTH_GET_USER_INFO)) {
                        return MAPPER.readTree("{\"errcode\":0,\"userid\":\"a\"}");
                    }
                    if (url.contains(WecomConstants.PATH_GET_USER)) {
                        return MAPPER.readTree("{\"errcode\":0,\"userid\":\"a\",\"name\":\"李四\"}");
                    }
                    throw new IOException("unexpected GET " + url);
                });

        JsonNode profile = client.authenticateAndFetchProfile("auth-code");
        assertEquals("李四", profile.get("name").asText());
        assertFalse(profile.has("email"));
        assertEquals(0, transport.postCount());
    }

    @Test
    @DisplayName("TC-API9 clearTokenCache allows cold fetch")
    void clearTokenCache_allowsColdFetch() throws Exception {
        AtomicInteger n = new AtomicInteger();
        transport.onGet(url -> tokenJson("tok-" + n.incrementAndGet(), 7200));

        assertEquals("tok-1", client.getAccessToken(false));
        WecomApiClient.clearTokenCache();
        assertEquals("tok-2", client.getAccessToken(false));
    }

    @Test
    @DisplayName("TC-API10 stale keys evicted on next fetch")
    void staleKeys_evictedOnFetch() throws Exception {
        String staleKey = "https://qyapi.stale|old-corp";
        WecomApiClient.putCachedToken(staleKey, "old", System.currentTimeMillis() - 1);
        transport.onGet(url -> tokenJson("tok", 7200));

        // fetching for the current config triggers eviction of the unrelated expired entry
        client.getAccessToken(false);

        assertFalse(WecomApiClient.hasCachedKey(staleKey));
        assertTrue(WecomApiClient.hasCachedKey(WecomApiClient.tokenCacheKey(config)));
    }

    private static JsonNode tokenJson(String token, long expiresIn) throws IOException {
        return MAPPER.readTree(
                "{\"errcode\":0,\"errmsg\":\"ok\",\""
                        + OAuth2Constants.ACCESS_TOKEN
                        + "\":\""
                        + token
                        + "\",\"expires_in\":"
                        + expiresIn
                        + "}");
    }

    private static final class RecordingTransport implements WecomApiClient.Transport {
        private GetHandler getHandler =
                url -> {
                    throw new IOException("no GET handler for " + url);
                };
        private PostHandler postHandler =
                (url, body) -> {
                    throw new IOException("no POST handler for " + url);
                };
        private final List<String> gets = new ArrayList<>();
        private final List<String> posts = new ArrayList<>();

        void onGet(GetHandler handler) {
            this.getHandler = handler;
        }

        void onPost(PostHandler handler) {
            this.postHandler = handler;
        }

        int getCount(String url) {
            return (int) gets.stream().filter(url::equals).count();
        }

        int postCount() {
            return posts.size();
        }

        @Override
        public JsonNode getJson(String url, Map<String, String> params) throws IOException {
            gets.add(url);
            return getHandler.apply(url);
        }

        @Override
        public JsonNode postJson(String url, Map<String, String> queryParams, Map<String, ?> body)
                throws IOException {
            posts.add(url);
            return postHandler.apply(url, body);
        }
    }

    @FunctionalInterface
    private interface GetHandler {
        JsonNode apply(String url) throws IOException;
    }

    @FunctionalInterface
    private interface PostHandler {
        JsonNode apply(String url, Map<String, ?> body) throws IOException;
    }
}

package org.keycloak.social.wecom;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.keycloak.OAuth2Constants;
import org.keycloak.broker.provider.IdentityBrokerException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WecomJsonResponseTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    @DisplayName("TC-J1 gettoken success")
    void accessTokenOk() throws Exception {
        JsonNode node =
                MAPPER.readTree(
                        """
                        {"errcode":0,"errmsg":"ok","access_token":"tok-1","expires_in":7200}
                        """);
        assertEquals("tok-1", WecomJsonResponse.requireAccessToken(node));
        assertEquals(7200L, WecomJsonResponse.readExpiresInSeconds(node, 1));
    }

    @Test
    @DisplayName("TC-J2 gettoken errcode")
    void accessTokenError() throws Exception {
        JsonNode node = MAPPER.readTree("{\"errcode\":40013,\"errmsg\":\"invalid corpid\"}");
        assertThrows(IdentityBrokerException.class, () -> WecomJsonResponse.requireAccessToken(node));
    }

    @Test
    @DisplayName("TC-J3 getuserinfo UserId")
    void userIdPascal() throws Exception {
        JsonNode node =
                MAPPER.readTree("{\"errcode\":0,\"errmsg\":\"ok\",\"UserId\":\"ZhangSan\",\"DeviceId\":\"x\"}");
        assertEquals("ZhangSan", WecomJsonResponse.requireUserId(node));
    }

    @Test
    @DisplayName("TC-J4 getuserinfo userid lowercase")
    void userIdLower() throws Exception {
        JsonNode node = MAPPER.readTree("{\"errcode\":0,\"userid\":\"lisi\"}");
        assertEquals("lisi", WecomJsonResponse.requireUserId(node));
    }

    @Test
    @DisplayName("TC-J5 token invalid codes")
    void tokenInvalid() throws Exception {
        assertTrue(WecomJsonResponse.isAccessTokenInvalid(MAPPER.readTree("{\"errcode\":42001}")));
        assertTrue(WecomJsonResponse.isAccessTokenInvalid(MAPPER.readTree("{\"errcode\":40014}")));
        assertFalse(WecomJsonResponse.isAccessTokenInvalid(MAPPER.readTree("{\"errcode\":0}")));
    }

    @Test
    void requireOkOnUserGet() throws Exception {
        JsonNode node =
                MAPPER.readTree(
                        "{\"errcode\":0,\"userid\":\"a\",\"name\":\"n\",\"department\":[1]}");
        WecomJsonResponse.requireOk(node, "user/get");
        assertEquals("tok", WecomJsonResponse.requireAccessToken(
                MAPPER.readTree("{\"" + OAuth2Constants.ACCESS_TOKEN + "\":\"tok\",\"errcode\":0}")));
    }

    @Test
    @DisplayName("TC-J6 user_ticket + merge sensitive fields")
    void mergeSensitive() throws Exception {
        JsonNode info =
                MAPPER.readTree(
                        "{\"errcode\":0,\"userid\":\"a\",\"user_ticket\":\"ticket-1\"}");
        assertEquals("ticket-1", WecomJsonResponse.optionalUserTicket(info));

        JsonNode profile =
                MAPPER.readTree(
                        "{\"errcode\":0,\"userid\":\"a\",\"name\":\"张三\",\"department\":[1]}");
        JsonNode detail =
                MAPPER.readTree(
                        """
                        {"errcode":0,"email":"a@qq.com","biz_mail":"a@corp.com","mobile":"13800000000"}
                        """);
        var merged = WecomJsonResponse.mergeSensitiveFields(profile, detail);
        assertEquals("张三", merged.get("name").asText());
        assertEquals("a@qq.com", merged.get("email").asText());
        assertEquals("a@corp.com", merged.get("biz_mail").asText());
        assertEquals("13800000000", merged.get("mobile").asText());
        // original profile not mutated
        assertFalse(profile.has("email"));
    }

    @Test
    @DisplayName("TC-J7 requireOk null body")
    void requireOk_nullBody() {
        assertThrows(IdentityBrokerException.class, () -> WecomJsonResponse.requireOk(null, "op"));
    }

    @Test
    @DisplayName("TC-J8 missing access_token")
    void requireAccessToken_missing() throws Exception {
        JsonNode node = MAPPER.readTree("{\"errcode\":0,\"errmsg\":\"ok\"}");
        assertThrows(IdentityBrokerException.class, () -> WecomJsonResponse.requireAccessToken(node));
    }

    @Test
    @DisplayName("TC-J9 readExpiresIn null / non-numeric")
    void readExpiresIn_safe() throws Exception {
        assertEquals(99L, WecomJsonResponse.readExpiresInSeconds(null, 99L));
        assertEquals(
                99L,
                WecomJsonResponse.readExpiresInSeconds(
                        MAPPER.readTree("{\"expires_in\":\"x\"}"), 99L));
        assertEquals(0L, WecomJsonResponse.readExpiresInSeconds(MAPPER.readTree("{\"expires_in\":0}"), 99L));
    }

    @Test
    @DisplayName("TC-J10 prefer UserId when both present")
    void preferPascalUserId() throws Exception {
        JsonNode node =
                MAPPER.readTree("{\"errcode\":0,\"UserId\":\"Pascal\",\"userid\":\"lower\"}");
        assertEquals("Pascal", WecomJsonResponse.requireUserId(node));
    }

    @Test
    @DisplayName("TC-J11 OpenId-only throws")
    void openIdOnly() throws Exception {
        JsonNode node = MAPPER.readTree("{\"errcode\":0,\"OpenId\":\"openid-only\"}");
        assertThrows(IdentityBrokerException.class, () -> WecomJsonResponse.requireUserId(node));
    }

    @Test
    @DisplayName("TC-J12 merge null profile / blank detail fields")
    void mergeEdgeCases() throws Exception {
        var fromNull = WecomJsonResponse.mergeSensitiveFields(null, MAPPER.readTree("{\"email\":\"a@x\"}"));
        assertEquals("a@x", fromNull.get("email").asText());

        JsonNode profile = MAPPER.readTree("{\"userid\":\"a\",\"email\":\"keep@x\"}");
        JsonNode detail = MAPPER.readTree("{\"email\":\"  \",\"mobile\":\"138\"}");
        var merged = WecomJsonResponse.mergeSensitiveFields(profile, detail);
        assertEquals("keep@x", merged.get("email").asText());
        assertEquals("138", merged.get("mobile").asText());
    }

    @Test
    @DisplayName("TC-J13 blank user_ticket is null")
    void blankUserTicket() throws Exception {
        assertEquals(
                null,
                WecomJsonResponse.optionalUserTicket(
                        MAPPER.readTree("{\"errcode\":0,\"user_ticket\":\"  \"}")));
    }
}

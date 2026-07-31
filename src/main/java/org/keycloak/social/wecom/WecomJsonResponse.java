package org.keycloak.social.wecom;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.keycloak.OAuth2Constants;
import org.keycloak.broker.provider.IdentityBrokerException;

/**
 * Parses WeCom qyapi JSON bodies (HTTP 200 with {@code errcode} semantics).
 */
public final class WecomJsonResponse {

    private static final String[] SENSITIVE_FIELDS = {
        WecomConstants.PROFILE_MOBILE,
        WecomConstants.PROFILE_EMAIL,
        WecomConstants.PROFILE_BIZ_MAIL,
        WecomConstants.PROFILE_GENDER,
        WecomConstants.PROFILE_AVATAR,
        WecomConstants.PROFILE_ADDRESS,
        WecomConstants.PROFILE_QR_CODE
    };

    private WecomJsonResponse() {
    }

    public static void requireOk(JsonNode node, String operation) {
        if (node == null || node.isNull()) {
            throw new IdentityBrokerException("WeCom " + operation + " returned empty body");
        }
        JsonNode err = node.get(WecomConstants.JSON_ERRCODE);
        if (err != null && !err.isNull() && err.asInt() != 0) {
            String msg = text(node, WecomConstants.JSON_ERRMSG);
            throw new IdentityBrokerException(
                    "WeCom " + operation + " failed: errcode=" + err.asInt() + ", errmsg=" + msg);
        }
    }

    public static boolean isAccessTokenInvalid(JsonNode node) {
        JsonNode err = node == null ? null : node.get(WecomConstants.JSON_ERRCODE);
        if (err == null || err.isNull()) {
            return false;
        }
        int code = err.asInt();
        // 40014 invalid access_token; 42001 access_token expired
        return code == 40014 || code == 42001;
    }

    public static String requireAccessToken(JsonNode node) {
        requireOk(node, "gettoken");
        String token = text(node, OAuth2Constants.ACCESS_TOKEN);
        if (token == null || token.isBlank()) {
            throw new IdentityBrokerException("WeCom gettoken missing access_token");
        }
        return token;
    }

    public static long readExpiresInSeconds(JsonNode node, long defaultSeconds) {
        if (node == null || node.isNull()) {
            return defaultSeconds;
        }
        JsonNode exp = node.get(OAuth2Constants.EXPIRES_IN);
        if (exp == null || !exp.isNumber()) {
            return defaultSeconds;
        }
        return Math.max(0, exp.asLong());
    }

    /**
     * getuserinfo / auth/getuserinfo may return {@code UserId} or {@code userid}.
     */
    public static String requireUserId(JsonNode node) {
        requireOk(node, "getuserinfo");
        String userId = text(node, WecomConstants.PROFILE_USER_ID_PASCAL);
        if (userId == null) {
            userId = text(node, WecomConstants.PROFILE_USERID);
        }
        if (userId == null || userId.isBlank()) {
            // External user / not in corp may return OpenId instead — not supported for corp login
            throw new IdentityBrokerException("WeCom getuserinfo missing UserId (not a corp member?)");
        }
        return userId;
    }

    /**
     * Present when authorize scope was {@code snsapi_privateinfo} and member is in app visibility.
     */
    public static String optionalUserTicket(JsonNode getUserInfoNode) {
        return text(getUserInfoNode, WecomConstants.PROFILE_USER_TICKET);
    }

    /**
     * Copies non-blank sensitive fields from {@code detail} onto a mutable copy of {@code profile}.
     */
    public static ObjectNode mergeSensitiveFields(JsonNode profile, JsonNode detail) {
        ObjectNode merged =
                profile != null && profile.isObject()
                        ? ((ObjectNode) profile).deepCopy()
                        : JsonNodeFactory.instance.objectNode();
        if (detail == null || !detail.isObject()) {
            return merged;
        }
        for (String field : SENSITIVE_FIELDS) {
            String value = text(detail, field);
            if (value != null) {
                merged.put(field, value);
            }
        }
        return merged;
    }

    private static String text(JsonNode node, String field) {
        if (node == null) {
            return null;
        }
        JsonNode v = node.get(field);
        if (v == null || v.isNull()) {
            return null;
        }
        String s = v.asText();
        return s == null || s.isBlank() ? null : s;
    }
}

package org.keycloak.social.wecom;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.Locale;

/**
 * Maps WeCom {@code user/get} JSON to {@link WecomIdentity} (core fields only).
 *
 * <p>Full profile (name, mobile, email, …) stays on {@link WecomIdentity#getProfile()} for IdP Mappers.
 *
 * @see <a href="https://developer.work.weixin.qq.com/document/path/90196">读取成员</a>
 */
public final class WecomProfileMapper {

    private WecomProfileMapper() {
    }

    public static WecomIdentity fromUserGet(
            JsonNode profile,
            UsernameAttribute usernameAttribute,
            EmailAttribute emailAttribute,
            boolean fallbackToUserId) {
        if (profile == null || profile.isNull()) {
            throw new IllegalArgumentException("WeCom user profile is null");
        }
        String userId = text(profile, WecomConstants.PROFILE_USERID);
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("WeCom user profile missing userid");
        }
        userId = userId.toLowerCase(Locale.ROOT);

        String bizMail = text(profile, WecomConstants.PROFILE_BIZ_MAIL);
        String email = text(profile, WecomConstants.PROFILE_EMAIL);
        String mobile = text(profile, WecomConstants.PROFILE_MOBILE);
        String name = text(profile, WecomConstants.PROFILE_NAME);

        String username =
                WecomUserAttributeResolver.resolveUsername(
                        usernameAttribute, fallbackToUserId, userId, bizMail, email, mobile);
        String resolvedEmail = WecomUserAttributeResolver.resolveEmail(emailAttribute, bizMail, email);

        return new WecomIdentity(userId, username, resolvedEmail, name, profile);
    }

    private static String text(JsonNode node, String field) {
        JsonNode v = node.get(field);
        if (v == null || v.isNull()) {
            return null;
        }
        String s = v.asText();
        return s == null || s.isBlank() ? null : s;
    }
}

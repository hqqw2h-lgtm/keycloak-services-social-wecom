package org.keycloak.social.wecom;

import java.util.Locale;

/**
 * Resolves Keycloak username / email from WeCom profile fields.
 */
public final class WecomUserAttributeResolver {

    private WecomUserAttributeResolver() {
    }

    public static String resolveUsername(
            UsernameAttribute attribute,
            boolean fallbackToUserId,
            String userId,
            String bizMail,
            String email,
            String mobile) {
        String chosen =
                switch (attribute) {
                    case USERID -> blankToNull(userId);
                    case BIZ_MAIL -> blankToNull(bizMail);
                    case EMAIL -> blankToNull(email);
                    case MOBILE -> blankToNull(mobile);
                };
        if (chosen != null) {
            return chosen.toLowerCase(Locale.ROOT);
        }
        if (fallbackToUserId && userId != null && !userId.isBlank()) {
            return userId.toLowerCase(Locale.ROOT);
        }
        throw new IllegalArgumentException(
                "Cannot resolve username from attribute "
                        + attribute
                        + " (empty) and fallback disabled");
    }

    public static String resolveEmail(EmailAttribute attribute, String bizMail, String email) {
        return switch (attribute) {
            case NONE -> null;
            case BIZ_MAIL -> {
                String v = blankToNull(bizMail);
                yield v != null ? v : blankToNull(email);
            }
            case EMAIL -> {
                String v = blankToNull(email);
                yield v != null ? v : blankToNull(bizMail);
            }
        };
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}

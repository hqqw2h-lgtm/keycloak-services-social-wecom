package org.keycloak.social.wecom;

import java.util.Locale;

/**
 * WeCom profile field used as the Keycloak {@code email} user attribute.
 */
public enum EmailAttribute {
    BIZ_MAIL(WecomConstants.PROFILE_BIZ_MAIL),
    EMAIL(WecomConstants.PROFILE_EMAIL),
    NONE(null);

    private final String wecomField;

    EmailAttribute(String wecomField) {
        this.wecomField = wecomField;
    }

    /**
     * JSON field name on WeCom {@code user/get}, or {@code null} when email is not mapped.
     */
    public String wecomField() {
        return wecomField;
    }

    public static EmailAttribute fromConfig(String raw) {
        if (raw == null || raw.isBlank()) {
            return BIZ_MAIL;
        }
        return EmailAttribute.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    }
}

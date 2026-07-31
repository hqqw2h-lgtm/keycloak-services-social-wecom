package org.keycloak.social.wecom;

import java.util.Locale;

/**
 * WeCom profile field used as the Keycloak username.
 * Federated identity id remains {@link WecomConstants#PROFILE_USERID} regardless of this setting.
 */
public enum UsernameAttribute {
    USERID(WecomConstants.PROFILE_USERID),
    BIZ_MAIL(WecomConstants.PROFILE_BIZ_MAIL),
    EMAIL(WecomConstants.PROFILE_EMAIL),
    MOBILE(WecomConstants.PROFILE_MOBILE);

    private final String wecomField;

    UsernameAttribute(String wecomField) {
        this.wecomField = wecomField;
    }

    /** JSON field name on WeCom {@code user/get} response. */
    public String wecomField() {
        return wecomField;
    }

    public static UsernameAttribute fromConfig(String raw) {
        if (raw == null || raw.isBlank()) {
            return USERID;
        }
        return UsernameAttribute.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    }
}

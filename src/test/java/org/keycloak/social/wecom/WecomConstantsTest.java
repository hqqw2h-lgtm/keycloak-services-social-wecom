package org.keycloak.social.wecom;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class WecomConstantsTest {

    @Test
    void usernameAttributesPointAtProfileFields() {
        assertEquals(WecomConstants.PROFILE_USERID, UsernameAttribute.USERID.wecomField());
        assertEquals(WecomConstants.PROFILE_BIZ_MAIL, UsernameAttribute.BIZ_MAIL.wecomField());
        assertEquals(WecomConstants.PROFILE_EMAIL, UsernameAttribute.EMAIL.wecomField());
        assertEquals(WecomConstants.PROFILE_MOBILE, UsernameAttribute.MOBILE.wecomField());
    }

    @Test
    void emailAttributesPointAtProfileFields() {
        assertEquals(WecomConstants.PROFILE_BIZ_MAIL, EmailAttribute.BIZ_MAIL.wecomField());
        assertEquals(WecomConstants.PROFILE_EMAIL, EmailAttribute.EMAIL.wecomField());
        assertNull(EmailAttribute.NONE.wecomField());
    }
}

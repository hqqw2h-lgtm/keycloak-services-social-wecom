package org.keycloak.social.wecom;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Test cases: username / email attribute mapping for Keycloak user creation.
 *
 * <ul>
 *   <li>TC-U1: default username attribute is userid</li>
 *   <li>TC-U2: biz_mail / email / mobile as username</li>
 *   <li>TC-U3: empty preferred field falls back to userid when enabled</li>
 *   <li>TC-U4: empty preferred field throws when fallback disabled</li>
 *   <li>TC-E1: email prefers biz_mail then email</li>
 *   <li>TC-E2: email attribute NONE returns null</li>
 * </ul>
 */
class WecomUserAttributeResolverTest {

    @Nested
    @DisplayName("TC-U username")
    class Username {

        @Test
        void useridAttribute() {
            assertEquals(
                    "zhangsan",
                    WecomUserAttributeResolver.resolveUsername(
                            UsernameAttribute.USERID, true, "ZhangSan", "a@corp.com", "b@qq.com", "13800000000"));
        }

        @Test
        void bizMailAttribute() {
            assertEquals(
                    "a@corp.com",
                    WecomUserAttributeResolver.resolveUsername(
                            UsernameAttribute.BIZ_MAIL, true, "zhangsan", "a@corp.com", "b@qq.com", "13800000000"));
        }

        @Test
        void emailAttribute() {
            assertEquals(
                    "b@qq.com",
                    WecomUserAttributeResolver.resolveUsername(
                            UsernameAttribute.EMAIL, true, "zhangsan", "a@corp.com", "b@qq.com", "13800000000"));
        }

        @Test
        void mobileAttribute() {
            assertEquals(
                    "13800000000",
                    WecomUserAttributeResolver.resolveUsername(
                            UsernameAttribute.MOBILE, true, "zhangsan", "a@corp.com", "b@qq.com", "13800000000"));
        }

        @Test
        void fallsBackToUserIdWhenPreferredEmpty() {
            assertEquals(
                    "zhangsan",
                    WecomUserAttributeResolver.resolveUsername(
                            UsernameAttribute.BIZ_MAIL, true, "ZhangSan", "  ", null, null));
        }

        @Test
        void trimsWhitespaceBeforeLowercasing() {
            assertEquals(
                    "a@corp.com",
                    WecomUserAttributeResolver.resolveUsername(
                            UsernameAttribute.BIZ_MAIL, true, "zhangsan", "  A@Corp.COM  ", null, null));
        }

        @Test
        void throwsWhenPreferredEmptyAndFallbackDisabled() {
            assertThrows(
                    IllegalArgumentException.class,
                    () ->
                            WecomUserAttributeResolver.resolveUsername(
                                    UsernameAttribute.BIZ_MAIL, false, "zhangsan", null, null, null));
        }
    }

    @Nested
    @DisplayName("TC-E email")
    class Email {

        @Test
        void prefersBizMail() {
            assertEquals(
                    "a@corp.com",
                    WecomUserAttributeResolver.resolveEmail(EmailAttribute.BIZ_MAIL, "a@corp.com", "b@qq.com"));
        }

        @Test
        void bizMailFallsBackToEmail() {
            assertEquals(
                    "b@qq.com", WecomUserAttributeResolver.resolveEmail(EmailAttribute.BIZ_MAIL, null, "b@qq.com"));
        }

        @Test
        void emailAttributeFallsBackToBizMail() {
            assertEquals(
                    "a@corp.com",
                    WecomUserAttributeResolver.resolveEmail(EmailAttribute.EMAIL, "a@corp.com", null));
        }

        @Test
        void prefersEmail() {
            assertEquals(
                    "b@qq.com",
                    WecomUserAttributeResolver.resolveEmail(EmailAttribute.EMAIL, "a@corp.com", "b@qq.com"));
        }

        @Test
        void noneReturnsNull() {
            assertEquals(
                    null, WecomUserAttributeResolver.resolveEmail(EmailAttribute.NONE, "a@corp.com", "b@qq.com"));
        }
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "userid", "USERID"})
    void parseUsernameAttribute(String raw) {
        if (raw != null && raw.trim().equalsIgnoreCase("userid")) {
            assertEquals(UsernameAttribute.USERID, UsernameAttribute.fromConfig(raw));
        } else if (raw == null || raw.isBlank()) {
            assertEquals(UsernameAttribute.USERID, UsernameAttribute.fromConfig(raw));
        }
    }

    @ParameterizedTest
    @EnumSource(UsernameAttribute.class)
    void roundTripUsernameAttribute(UsernameAttribute attribute) {
        assertEquals(attribute, UsernameAttribute.fromConfig(attribute.name()));
    }

    @ParameterizedTest
    @CsvSource({"BIZ_MAIL,BIZ_MAIL", "email,EMAIL", "'',BIZ_MAIL"})
    void parseEmailAttribute(String raw, EmailAttribute expected) {
        assertEquals(expected, EmailAttribute.fromConfig(raw.isEmpty() ? "" : raw));
    }
}

package org.keycloak.social.wecom;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Test cases: map WeCom user/get JSON → WecomIdentity (core + dynamic profile).
 */
class WecomProfileMapperTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final String SAMPLE =
            """
            {
              "userid": "ZhangSan",
              "name": "张三",
              "department": [1, 2],
              "mobile": "13800000000",
              "email": "zhangsan@qq.com",
              "biz_mail": "zhangsan@amperun.com",
              "status": 1,
              "errcode": 0
            }
            """;

    @Test
    @DisplayName("TC-P1 core fields + profile retained")
    void mapsCoreAndKeepsProfile() throws Exception {
        JsonNode profile = MAPPER.readTree(SAMPLE);
        WecomIdentity identity =
                WecomProfileMapper.fromUserGet(
                        profile, UsernameAttribute.BIZ_MAIL, EmailAttribute.BIZ_MAIL, true);

        assertEquals("zhangsan", identity.getUserId());
        assertEquals("zhangsan@amperun.com", identity.getUsername());
        assertEquals("zhangsan@amperun.com", identity.getEmail());
        assertEquals("张三", identity.getFirstName());
        assertSame(profile, identity.getProfile());
        assertEquals("张三", identity.getProfile().get(WecomConstants.PROFILE_NAME).asText());
        assertEquals("13800000000", identity.getProfile().get(WecomConstants.PROFILE_MOBILE).asText());
    }

    @Test
    @DisplayName("TC-P2 default username is userid")
    void defaultUsernameIsUserId() throws Exception {
        WecomIdentity identity =
                WecomProfileMapper.fromUserGet(
                        MAPPER.readTree(SAMPLE), UsernameAttribute.USERID, EmailAttribute.EMAIL, true);
        assertEquals("zhangsan", identity.getUsername());
        assertEquals("zhangsan@qq.com", identity.getEmail());
    }

    @Test
    @DisplayName("TC-P3 email attribute NONE")
    void emailNone() throws Exception {
        WecomIdentity identity =
                WecomProfileMapper.fromUserGet(
                        MAPPER.readTree(SAMPLE), UsernameAttribute.USERID, EmailAttribute.NONE, true);
        assertNull(identity.getEmail());
        assertTrue(identity.getProfile().has(WecomConstants.PROFILE_BIZ_MAIL));
    }

    @Test
    @DisplayName("TC-P5 missing userid")
    void missingUserId() throws Exception {
        JsonNode profile = MAPPER.readTree("{\"name\":\"x\"}");
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        WecomProfileMapper.fromUserGet(
                                profile, UsernameAttribute.USERID, EmailAttribute.BIZ_MAIL, true));
    }

    @Test
    @DisplayName("TC-P6 null profile")
    void nullProfile() {
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        WecomProfileMapper.fromUserGet(
                                null, UsernameAttribute.USERID, EmailAttribute.BIZ_MAIL, true));
    }

    @Test
    @DisplayName("TC-P7 mobile username; fallback disabled throws")
    void mobileUsername_andFallbackDisabled() throws Exception {
        JsonNode withMobile = MAPPER.readTree(SAMPLE);
        WecomIdentity identity =
                WecomProfileMapper.fromUserGet(
                        withMobile, UsernameAttribute.MOBILE, EmailAttribute.NONE, true);
        assertEquals("13800000000", identity.getUsername());

        JsonNode noMobile =
                MAPPER.readTree("{\"userid\":\"ZhangSan\",\"name\":\"张三\"}");
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        WecomProfileMapper.fromUserGet(
                                noMobile, UsernameAttribute.MOBILE, EmailAttribute.NONE, false));
    }
}

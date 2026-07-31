package org.keycloak.social.wecom;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.keycloak.broker.oidc.mappers.AbstractJsonUserAttributeMapper;
import org.keycloak.broker.provider.BrokeredIdentityContext;
import org.keycloak.models.IdentityProviderModel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * How to unit-test broker mapping without a running Keycloak:
 *
 * <ol>
 *   <li>Parse fixture JSON → {@link WecomProfileMapper}</li>
 *   <li>Build {@link BrokeredIdentityContext} via {@link WecomBrokerMapper} (no session)</li>
 *   <li>Assert only core fields; profile JSON remains for Admin Mappers</li>
 * </ol>
 *
 * <p>Assert id/username/email/firstName; profile JSON remains for Admin Mappers (e.g. mobile).
 */
class WecomBrokerMapperTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final String SAMPLE =
            """
            {
              "userid": "ZhangSan",
              "name": "张三",
              "department": [1, 2],
              "mobile": "13800000000",
              "email": "zhangsan@qq.com",
              "biz_mail": "zhangsan@amperun.com"
            }
            """;

    @Test
    @DisplayName("TC-B1 context has id/username/email/firstName; profile kept for mappers")
    void minimalBrokerContext() throws Exception {
        JsonNode profile = MAPPER.readTree(SAMPLE);
        WecomIdentity identity =
                WecomProfileMapper.fromUserGet(
                        profile, UsernameAttribute.BIZ_MAIL, EmailAttribute.BIZ_MAIL, true);

        WecomIdentityProviderConfig config = new WecomIdentityProviderConfig(new IdentityProviderModel());
        config.setAlias("wecom");
        config.setEnabled(true);

        BrokeredIdentityContext ctx = WecomBrokerMapper.toBrokeredContext(identity, config, null);

        assertEquals("zhangsan", ctx.getId());
        assertEquals("zhangsan@amperun.com", ctx.getUsername());
        assertEquals("zhangsan@amperun.com", ctx.getEmail());
        assertEquals("张三", ctx.getFirstName());
        assertNull(ctx.getLastName());

        assertTrue(WecomBrokerMapper.hasProfileForMappers(ctx));
        Object stored = ctx.getContextData().get(AbstractJsonUserAttributeMapper.CONTEXT_JSON_NODE);
        assertSame(profile, stored);
        assertEquals("张三", ((JsonNode) stored).get(WecomConstants.PROFILE_NAME).asText());
        assertEquals("13800000000", ((JsonNode) stored).get(WecomConstants.PROFILE_MOBILE).asText());
    }

    @Test
    @DisplayName("TC-B2 WecomIdentity is not a growing DTO — extras live on profile JSON")
    void identityHoldsDynamicProfile() throws Exception {
        JsonNode profile = MAPPER.readTree(SAMPLE);
        WecomIdentity identity =
                WecomProfileMapper.fromUserGet(
                        profile, UsernameAttribute.USERID, EmailAttribute.NONE, true);

        assertEquals("zhangsan", identity.getUserId());
        assertEquals("zhangsan", identity.getUsername());
        assertNull(identity.getEmail());
        assertSame(profile, identity.getProfile());
        assertFalse(identity.getProfile().path(WecomConstants.PROFILE_NAME).isMissingNode());
        assertEquals("13800000000", identity.getProfile().get(WecomConstants.PROFILE_MOBILE).asText());
    }

    @Test
    @DisplayName("TC-B3 email NONE still stores profile for mappers")
    void emailNoneKeepsProfile() throws Exception {
        JsonNode profile = MAPPER.readTree(SAMPLE);
        WecomIdentity identity =
                WecomProfileMapper.fromUserGet(
                        profile, UsernameAttribute.USERID, EmailAttribute.NONE, true);
        WecomIdentityProviderConfig config = new WecomIdentityProviderConfig(new IdentityProviderModel());
        config.setAlias("wecom");
        config.setEnabled(true);

        BrokeredIdentityContext ctx = WecomBrokerMapper.toBrokeredContext(identity, config, null);
        assertNull(ctx.getEmail());
        assertTrue(WecomBrokerMapper.hasProfileForMappers(ctx));
    }

    @Test
    @DisplayName("TC-B4 null alias uses provider id for mapper store")
    void nullAlias_usesProviderId() throws Exception {
        JsonNode profile = MAPPER.readTree(SAMPLE);
        WecomIdentity identity =
                WecomProfileMapper.fromUserGet(
                        profile, UsernameAttribute.USERID, EmailAttribute.NONE, true);
        WecomIdentityProviderConfig config = new WecomIdentityProviderConfig(new IdentityProviderModel());
        config.setEnabled(true);
        // alias left null

        BrokeredIdentityContext ctx = WecomBrokerMapper.toBrokeredContext(identity, config, null);
        assertTrue(WecomBrokerMapper.hasProfileForMappers(ctx));
        assertNull(ctx.getIdp());
    }

    @Test
    @DisplayName("TC-B5 null profile skips mapper store")
    void nullProfile_skipsMapperStore() {
        WecomIdentity identity = new WecomIdentity("zhangsan", "zhangsan", null, null, null);
        WecomIdentityProviderConfig config = new WecomIdentityProviderConfig(new IdentityProviderModel());
        config.setAlias("wecom");
        config.setEnabled(true);

        BrokeredIdentityContext ctx = WecomBrokerMapper.toBrokeredContext(identity, config, null);
        assertFalse(WecomBrokerMapper.hasProfileForMappers(ctx));
        assertNull(ctx.getFirstName());
    }
}

package org.keycloak.social.wecom;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.keycloak.models.IdentityProviderModel;
import org.keycloak.provider.ProviderConfigProperty;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Test cases: IdP config keys and admin-visible properties (Keycloak camelCase keys).
 */
class WecomIdentityProviderConfigTest {

    @Test
    @DisplayName("TC-C1 config round-trip")
    void configRoundTrip() {
        WecomIdentityProviderConfig config = new WecomIdentityProviderConfig(new IdentityProviderModel());
        config.setAgentId("1000002");
        config.setUsernameAttribute(UsernameAttribute.BIZ_MAIL);
        config.setEmailAttribute(EmailAttribute.EMAIL);
        config.setFallbackToUserId(false);

        assertEquals("1000002", config.getAgentId());
        assertEquals(UsernameAttribute.BIZ_MAIL, config.getUsernameAttribute());
        assertEquals(EmailAttribute.EMAIL, config.getEmailAttribute());
        assertEquals(false, config.isFallbackToUserId());
    }

    @Test
    @DisplayName("TC-C1 defaults")
    void defaults() {
        WecomIdentityProviderConfig config = new WecomIdentityProviderConfig();
        assertEquals(UsernameAttribute.USERID, config.getUsernameAttribute());
        assertEquals(EmailAttribute.BIZ_MAIL, config.getEmailAttribute());
        assertEquals(true, config.isFallbackToUserId());
    }

    @Test
    @DisplayName("TC-C2 factory properties")
    void factoryProperties() {
        List<ProviderConfigProperty> props = new WecomIdentityProviderFactory().getConfigProperties();
        Set<String> names = props.stream().map(ProviderConfigProperty::getName).collect(Collectors.toSet());

        assertTrue(names.contains(WecomIdentityProviderConfig.AGENT_ID_KEY));
        assertTrue(names.contains(WecomIdentityProviderConfig.USERNAME_ATTRIBUTE_KEY));
        assertTrue(names.contains(WecomIdentityProviderConfig.EMAIL_ATTRIBUTE_KEY));
        assertTrue(names.contains(WecomIdentityProviderConfig.FALLBACK_TO_USERID_KEY));
        assertFalse(names.contains("syncMembershipOnLogin"));
        assertFalse(names.contains("groupPathPrefix"));
    }

    @Test
    @DisplayName("TC-C3 applyDefaults sets defaultScope; blank apiBase falls back")
    void applyDefaults_scopeAndBlankApiBase() {
        WecomIdentityProviderConfig config = new WecomIdentityProviderConfig(new IdentityProviderModel());
        config.applyEndpointDefaults();
        assertEquals(WecomConstants.DEFAULT_SCOPE, config.getDefaultScope());

        config.setApiBaseUrl("   ");
        assertEquals(WecomConstants.DEFAULT_API_BASE_URL, config.getApiBaseUrl());
    }

    @Test
    @DisplayName("TC-C4 explicit tokenUrl wins over apiBase")
    void explicitTokenUrl_wins() {
        WecomIdentityProviderConfig config = new WecomIdentityProviderConfig(new IdentityProviderModel());
        config.setApiBaseUrl("https://qyapi.private.example.com");
        config.setTokenUrl("https://proxy.example/token");
        assertEquals("https://proxy.example/token", config.resolveTokenUrl());
    }

    @Test
    @DisplayName("TC-C5 invalid enum config throws")
    void invalidEnumConfig_throws() {
        assertThrows(IllegalArgumentException.class, () -> UsernameAttribute.fromConfig("not-a-field"));
        assertThrows(IllegalArgumentException.class, () -> EmailAttribute.fromConfig("bogus"));
    }
}

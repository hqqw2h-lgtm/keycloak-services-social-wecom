package org.keycloak.social.wecom;

import org.junit.jupiter.api.Test;
import org.keycloak.broker.oidc.OAuth2IdentityProviderConfig;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class WecomIdentityProviderFactoryTest {

    @Test
    void providerIdIsWecom() {
        assertEquals(WecomConstants.PROVIDER_ID, WecomIdentityProviderFactory.PROVIDER_ID);
        assertEquals("企业微信", new WecomIdentityProviderFactory().getName());
        assertEquals(WecomConstants.PROVIDER_ID, new WecomIdentityProviderFactory().getId());
    }

    @Test
    void createConfig_isWecomConfig() {
        OAuth2IdentityProviderConfig config = new WecomIdentityProviderFactory().createConfig();
        assertInstanceOf(WecomIdentityProviderConfig.class, config);
    }
}

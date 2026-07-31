package org.keycloak.social.wecom;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WecomIdentityProviderFactoryTest {

    @Test
    void providerIdIsWecom() {
        assertEquals("wecom", WecomIdentityProviderFactory.PROVIDER_ID);
        assertEquals("企业微信", new WecomIdentityProviderFactory().getName());
    }
}

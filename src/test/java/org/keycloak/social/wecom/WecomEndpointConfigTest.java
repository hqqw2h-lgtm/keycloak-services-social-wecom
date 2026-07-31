package org.keycloak.social.wecom;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.keycloak.models.IdentityProviderModel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Endpoint resolution: hosts configurable, paths fixed; defaults only when blank.
 */
class WecomEndpointConfigTest {

    @Test
    @DisplayName("TC-EP1 SaaS defaults")
    void saasDefaults() {
        WecomIdentityProviderConfig config = new WecomIdentityProviderConfig(new IdentityProviderModel());
        config.applyEndpointDefaults();

        assertEquals(WecomConstants.DEFAULT_AUTHORIZATION_URL, config.resolveAuthorizationUrl());
        assertEquals(WecomConstants.DEFAULT_WEB_LOGIN_URL, config.getWebLoginUrl());
        assertEquals(WecomConstants.DEFAULT_API_BASE_URL, config.getApiBaseUrl());
        assertEquals(WecomConstants.TOKEN_URL, config.resolveTokenUrl());
        assertEquals(WecomConstants.GET_USER_INFO_URL, config.resolveGetUserInfoUrl());
        assertEquals(WecomConstants.GET_USER_DETAIL_URL, config.resolveGetUserDetailUrl());
        assertEquals(WecomConstants.GET_USER_URL, config.resolveGetUserUrl());
    }

    @Test
    @DisplayName("TC-EP2 custom apiBaseUrl rewrites API paths only")
    void customApiBase() {
        WecomIdentityProviderConfig config = new WecomIdentityProviderConfig(new IdentityProviderModel());
        config.setApiBaseUrl("https://qyapi.private.example.com/");
        // no explicit tokenUrl → derived
        assertEquals(
                "https://qyapi.private.example.com/cgi-bin/gettoken", config.resolveTokenUrl());
        assertEquals(
                "https://qyapi.private.example.com/cgi-bin/auth/getuserinfo",
                config.resolveGetUserInfoUrl());
        assertEquals(
                "https://qyapi.private.example.com/cgi-bin/auth/getuserdetail",
                config.resolveGetUserDetailUrl());
        assertEquals(
                "https://qyapi.private.example.com/cgi-bin/user/get", config.resolveGetUserUrl());
    }

    @Test
    @DisplayName("TC-EP2b applyDefaults then change apiBase — tokenUrl still follows apiBase")
    void applyDefaults_thenCustomApiBase_tokenUrlTracksApiBase() {
        WecomIdentityProviderConfig config = new WecomIdentityProviderConfig(new IdentityProviderModel());
        config.applyEndpointDefaults();
        assertEquals(WecomConstants.TOKEN_URL, config.resolveTokenUrl());

        config.setApiBaseUrl("https://qyapi.private.example.com");
        assertEquals(
                "https://qyapi.private.example.com/cgi-bin/gettoken", config.resolveTokenUrl());
        assertEquals(
                "https://qyapi.private.example.com/cgi-bin/auth/getuserinfo",
                config.resolveGetUserInfoUrl());
    }

    @Test
    @DisplayName("TC-EP3 applyDefaults does not overwrite admin values")
    void doesNotOverwrite() {
        WecomIdentityProviderConfig config = new WecomIdentityProviderConfig(new IdentityProviderModel());
        config.setAuthorizationUrl("https://open.proxy.example/oauth");
        config.setTokenUrl("https://api.proxy.example/token");
        config.setWebLoginUrl(WecomConstants.LEGACY_QRCODE_AUTH_URL);
        config.setApiBaseUrl("https://qyapi.private.example.com");

        config.applyEndpointDefaults();

        assertEquals("https://open.proxy.example/oauth", config.resolveAuthorizationUrl());
        assertEquals("https://api.proxy.example/token", config.resolveTokenUrl());
        assertEquals(WecomConstants.LEGACY_QRCODE_AUTH_URL, config.getWebLoginUrl());
        assertEquals("https://qyapi.private.example.com", config.getApiBaseUrl());
    }

    @Test
    @DisplayName("TC-EP4 joinApiUrl")
    void joinApiUrl() {
        assertEquals(
                WecomConstants.TOKEN_URL,
                WecomConstants.joinApiUrl(WecomConstants.DEFAULT_API_BASE_URL, WecomConstants.PATH_GET_TOKEN));
        assertEquals(
                "https://x.example/cgi-bin/gettoken",
                WecomConstants.joinApiUrl("https://x.example/", WecomConstants.PATH_GET_TOKEN));
    }

    @Test
    @DisplayName("TC-EP5 factory exposes endpoint keys")
    void factoryKeys() {
        var names =
                new WecomIdentityProviderFactory()
                        .getConfigProperties()
                        .stream()
                        .map(p -> p.getName())
                        .toList();
        assertTrue(names.contains(WecomIdentityProviderConfig.API_BASE_URL_KEY));
        assertTrue(names.contains(WecomIdentityProviderConfig.WEB_LOGIN_URL_KEY));
    }
}

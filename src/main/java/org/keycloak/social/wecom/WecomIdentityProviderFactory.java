package org.keycloak.social.wecom;

import org.keycloak.broker.oidc.OAuth2IdentityProviderConfig;
import org.keycloak.broker.provider.AbstractIdentityProviderFactory;
import org.keycloak.broker.social.SocialIdentityProviderFactory;
import org.keycloak.models.IdentityProviderModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.provider.ProviderConfigProperty;
import org.keycloak.provider.ProviderConfigurationBuilder;

import java.util.List;

public class WecomIdentityProviderFactory
        extends AbstractIdentityProviderFactory<WecomIdentityProvider>
        implements SocialIdentityProviderFactory<WecomIdentityProvider> {

    public static final String PROVIDER_ID = "wecom";

    @Override
    public String getName() {
        return "企业微信";
    }

    @Override
    public String getId() {
        return PROVIDER_ID;
    }

    @Override
    public WecomIdentityProvider create(KeycloakSession session, IdentityProviderModel model) {
        return new WecomIdentityProvider(session, new WecomIdentityProviderConfig(model));
    }

    @Override
    public OAuth2IdentityProviderConfig createConfig() {
        return new WecomIdentityProviderConfig();
    }

    @Override
    public List<ProviderConfigProperty> getConfigProperties() {
        return ProviderConfigurationBuilder.create()
                .property()
                .name(WecomIdentityProviderConfig.AGENT_ID)
                .label("Agent ID")
                .helpText("企业微信自建应用的 AgentId（PC 扫码登录必填）")
                .type(ProviderConfigProperty.STRING_TYPE)
                .add()
                .build();
    }
}

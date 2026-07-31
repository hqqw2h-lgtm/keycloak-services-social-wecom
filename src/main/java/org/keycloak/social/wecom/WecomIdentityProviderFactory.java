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

    public static final String PROVIDER_ID = WecomConstants.PROVIDER_ID;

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
                .name(WecomIdentityProviderConfig.AGENT_ID_KEY)
                .label("Agent ID")
                .helpText(
                        "WeCom self-built application AgentId (required for snsapi_privateinfo and Web login)")
                .type(ProviderConfigProperty.STRING_TYPE)
                .add()
                .property()
                .name(WecomIdentityProviderConfig.USERNAME_ATTRIBUTE_KEY)
                .label("Username attribute")
                .helpText(
                        "WeCom field used as Keycloak username: USERID / BIZ_MAIL / EMAIL / MOBILE. Federated id is always userid.")
                .type(ProviderConfigProperty.LIST_TYPE)
                .options(
                        UsernameAttribute.USERID.name(),
                        UsernameAttribute.BIZ_MAIL.name(),
                        UsernameAttribute.EMAIL.name(),
                        UsernameAttribute.MOBILE.name())
                .defaultValue(UsernameAttribute.USERID.name())
                .add()
                .property()
                .name(WecomIdentityProviderConfig.EMAIL_ATTRIBUTE_KEY)
                .label("Email attribute")
                .helpText("WeCom field used as Keycloak email: BIZ_MAIL / EMAIL / NONE")
                .type(ProviderConfigProperty.LIST_TYPE)
                .options(EmailAttribute.BIZ_MAIL.name(), EmailAttribute.EMAIL.name(), EmailAttribute.NONE.name())
                .defaultValue(EmailAttribute.BIZ_MAIL.name())
                .add()
                .property()
                .name(WecomIdentityProviderConfig.FALLBACK_TO_USERID_KEY)
                .label("Fallback username to userid")
                .helpText("When the selected username attribute is empty, use userid")
                .type(ProviderConfigProperty.BOOLEAN_TYPE)
                .defaultValue("true")
                .add()
                .property()
                .name(WecomIdentityProviderConfig.API_BASE_URL_KEY)
                .label("API base URL")
                .helpText(
                        "WeCom qyapi host for gettoken/user APIs. Default SaaS; set for private/proxy deployments. Paths are fixed.")
                .type(ProviderConfigProperty.STRING_TYPE)
                .defaultValue(WecomConstants.DEFAULT_API_BASE_URL)
                .add()
                .property()
                .name(WecomIdentityProviderConfig.WEB_LOGIN_URL_KEY)
                .label("Web login URL")
                .helpText(
                        "Browser login endpoint (default wwlogin). For legacy QR, set to "
                                + WecomConstants.LEGACY_QRCODE_AUTH_URL)
                .type(ProviderConfigProperty.STRING_TYPE)
                .defaultValue(WecomConstants.DEFAULT_WEB_LOGIN_URL)
                .add()
                .build();
    }
}

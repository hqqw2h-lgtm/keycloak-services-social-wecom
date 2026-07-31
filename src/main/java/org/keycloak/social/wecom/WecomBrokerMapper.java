package org.keycloak.social.wecom;

import com.fasterxml.jackson.databind.JsonNode;
import org.keycloak.broker.oidc.mappers.AbstractJsonUserAttributeMapper;
import org.keycloak.broker.provider.BrokeredIdentityContext;
import org.keycloak.broker.social.SocialIdentityProvider;

/**
 * Builds a minimal {@link BrokeredIdentityContext} from {@link WecomIdentity}.
 * Pure enough for unit tests without a live Keycloak server.
 */
public final class WecomBrokerMapper {

    private WecomBrokerMapper() {
    }

    /**
     * @param idp may be {@code null} in unit tests (production always passes the provider)
     */
    public static BrokeredIdentityContext toBrokeredContext(
            WecomIdentity identity,
            WecomIdentityProviderConfig config,
            SocialIdentityProvider<WecomIdentityProviderConfig> idp) {
        // id: federated subject — stable WeCom userid
        BrokeredIdentityContext context = new BrokeredIdentityContext(identity.getUserId(), config);

        // username / email / firstName: enough for first-broker auto create
        context.setUsername(identity.getUsername());
        context.setEmail(identity.getEmail());
        if (identity.getFirstName() != null) {
            context.setFirstName(identity.getFirstName());
        }

        if (idp != null) {
            context.setIdp(idp);
        }

        JsonNode profile = identity.getProfile();
        if (profile != null) {
            // Full profile for Admin Mappers (mobile, …)
            String alias = config.getAlias() != null ? config.getAlias() : WecomConstants.PROVIDER_ID;
            AbstractJsonUserAttributeMapper.storeUserProfileForMapper(context, profile, alias);
        }
        return context;
    }

    /** Whether the broker context still carries the raw WeCom JSON for mappers. */
    public static boolean hasProfileForMappers(BrokeredIdentityContext context) {
        return context.getContextData().get(AbstractJsonUserAttributeMapper.CONTEXT_JSON_NODE) != null;
    }
}

package org.keycloak.social.wecom;

import org.keycloak.broker.oidc.OAuth2IdentityProviderConfig;
import org.keycloak.models.IdentityProviderModel;

/**
 * WeCom IdP config: Client ID = CorpID, Client Secret = CorpSecret, plus Agent ID.
 */
public class WecomIdentityProviderConfig extends OAuth2IdentityProviderConfig {

    public static final String AGENT_ID = "agentId";

    public WecomIdentityProviderConfig() {
    }

    public WecomIdentityProviderConfig(IdentityProviderModel model) {
        super(model);
    }

    public String getAgentId() {
        return getConfig().get(AGENT_ID);
    }

    public void setAgentId(String agentId) {
        getConfig().put(AGENT_ID, agentId);
    }
}

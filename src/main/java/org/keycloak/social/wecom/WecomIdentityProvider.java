package org.keycloak.social.wecom;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriBuilder;
import org.jboss.logging.Logger;
import org.keycloak.OAuth2Constants;
import org.keycloak.OAuthErrorException;
import org.keycloak.broker.oidc.AbstractOAuth2IdentityProvider;
import org.keycloak.broker.oidc.OAuth2IdentityProviderConfig;
import org.keycloak.broker.provider.AuthenticationRequest;
import org.keycloak.broker.provider.BrokeredIdentityContext;
import org.keycloak.broker.provider.IdentityBrokerException;
import org.keycloak.broker.social.SocialIdentityProvider;
import org.keycloak.events.Errors;
import org.keycloak.events.EventBuilder;
import org.keycloak.events.EventType;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.services.ErrorPage;
import org.keycloak.services.messages.Messages;
import org.keycloak.sessions.AuthenticationSessionModel;

import java.net.URI;

/**
 * WeCom (企业微信) Social Identity Provider.
 *
 * <p>Authorization uses WeCom-specific URLs; the callback does <b>not</b> use standard OAuth2
 * code→token exchange. Instead: {@code gettoken} → {@code auth/getuserinfo(code)} →
 * {@code user/get}, then {@code auth/getuserdetail} when {@code user_ticket} is present
 * ({@code snsapi_privateinfo}).
 *
 * <p>Broker context is minimal (federated id + configured username/email + name); other fields via IdP Mappers.
 *
 * @see <a href="https://developer.work.weixin.qq.com/document/path/91022">网页授权登录</a>
 * @see <a href="https://developer.work.weixin.qq.com/document/path/98152">Web 登录</a>
 * @see <a href="https://developer.work.weixin.qq.com/document/path/91023">获取访问用户身份</a>
 */
public class WecomIdentityProvider
        extends AbstractOAuth2IdentityProvider<WecomIdentityProviderConfig>
        implements SocialIdentityProvider<WecomIdentityProviderConfig> {

    private static final Logger logger = Logger.getLogger(WecomIdentityProvider.class);

    public WecomIdentityProvider(KeycloakSession session, WecomIdentityProviderConfig config) {
        super(session, config);
        config.applyEndpointDefaults();
    }

    @Override
    protected String getDefaultScopes() {
        return WecomConstants.DEFAULT_SCOPE;
    }

    @Override
    public Object callback(RealmModel realm, AuthenticationCallback callback, EventBuilder event) {
        return new WecomEndpoint(callback, realm, event, this);
    }

    @Override
    protected UriBuilder createAuthorizationUrl(AuthenticationRequest request) {
        String ua = request.getHttpRequest().getHttpHeaders().getHeaderString(HttpHeaders.USER_AGENT);
        WecomIdentityProviderConfig cfg = getConfig();
        URI uri =
                WecomAuthorizationUrlBuilder.buildAuthorizationUrl(
                        ua,
                        cfg.resolveAuthorizationUrl(),
                        cfg.getWebLoginUrl(),
                        cfg.getClientId(),
                        cfg.getAgentId(),
                        request.getRedirectUri(),
                        request.getState().getEncoded(),
                        cfg.getDefaultScope());
        return UriBuilder.fromUri(uri);
    }

    @Override
    protected BrokeredIdentityContext extractIdentityFromProfile(EventBuilder event, JsonNode profile) {
        WecomIdentityProviderConfig cfg = getConfig();
        WecomIdentity identity =
                WecomProfileMapper.fromUserGet(
                        profile,
                        cfg.getUsernameAttribute(),
                        cfg.getEmailAttribute(),
                        cfg.isFallbackToUserId());
        return WecomBrokerMapper.toBrokeredContext(identity, cfg, this);
    }

    /**
     * WeCom login after browser/app redirect with {@code code} (not standard OAuth2 token response).
     */
    public BrokeredIdentityContext authenticateWecom(String authorizationCode) {
        if (authorizationCode == null || authorizationCode.isBlank()) {
            throw new IdentityBrokerException("Missing WeCom authorization code");
        }
        WecomApiClient client = new WecomApiClient(session, getConfig());
        JsonNode profile = client.authenticateAndFetchProfile(authorizationCode);
        logger.debugf(
                "WeCom profile fields present: userid=%s name=%s email=%s biz_mail=%s mobile=%s",
                profile.hasNonNull(WecomConstants.PROFILE_USERID),
                profile.hasNonNull(WecomConstants.PROFILE_NAME),
                profile.hasNonNull(WecomConstants.PROFILE_EMAIL),
                profile.hasNonNull(WecomConstants.PROFILE_BIZ_MAIL),
                profile.hasNonNull(WecomConstants.PROFILE_MOBILE));
        return extractIdentityFromProfile(null, profile);
    }

    /**
     * Callback endpoint: same shape as {@link AbstractOAuth2IdentityProvider.Endpoint}, but exchanges
     * WeCom {@code code} via qyapi instead of OAuth2 token endpoint.
     */
    protected static class WecomEndpoint extends Endpoint {

        private final WecomIdentityProvider wecom;

        public WecomEndpoint(
                AuthenticationCallback callback,
                RealmModel realm,
                EventBuilder event,
                WecomIdentityProvider provider) {
            super(callback, realm, event, provider);
            this.wecom = provider;
        }

        @GET
        @Override
        public Response authResponse(
                @QueryParam(AbstractOAuth2IdentityProvider.OAUTH2_PARAMETER_STATE) String state,
                @QueryParam(AbstractOAuth2IdentityProvider.OAUTH2_PARAMETER_CODE) String authorizationCode,
                @QueryParam(OAuth2Constants.ERROR) String error,
                @QueryParam(OAuth2Constants.ERROR_DESCRIPTION) String errorDescription) {
            OAuth2IdentityProviderConfig providerConfig = wecom.getConfig();

            if (state == null) {
                logger.errorf(
                        "WeCom redirect missing state. providerId=%s", providerConfig.getProviderId());
                return errorIdentityProviderLogin(
                        Response.Status.BAD_REQUEST, Messages.IDENTITY_PROVIDER_MISSING_STATE_ERROR);
            }

            try {
                AuthenticationSessionModel authSession = this.callback.getAndVerifyAuthenticationSession(state);
                session.getContext().setAuthenticationSession(authSession);

                if (error != null) {
                    logger.errorf(
                            "WeCom redirect error=%s description=%s providerId=%s",
                            error, errorDescription, providerConfig.getProviderId());
                    if (ACCESS_DENIED.equals(error)) {
                        return callback.cancelled(providerConfig);
                    } else if (OAuthErrorException.LOGIN_REQUIRED.equals(error)
                            || OAuthErrorException.INTERACTION_REQUIRED.equals(error)) {
                        return callback.error(providerConfig, error);
                    } else {
                        return callback.error(providerConfig, Messages.IDENTITY_PROVIDER_UNEXPECTED_ERROR);
                    }
                }

                if (authorizationCode == null || authorizationCode.isBlank()) {
                    logger.errorf(
                            "WeCom redirect missing code. providerId=%s", providerConfig.getProviderId());
                    return errorIdentityProviderLogin(
                            Response.Status.BAD_REQUEST,
                            Messages.IDENTITY_PROVIDER_MISSING_CODE_OR_ERROR_ERROR);
                }

                BrokeredIdentityContext federatedIdentity = wecom.authenticateWecom(authorizationCode);
                federatedIdentity.setIdp(wecom);
                federatedIdentity.setAuthenticationSession(authSession);
                return callback.authenticated(federatedIdentity);
            } catch (WebApplicationException e) {
                return e.getResponse();
            } catch (IdentityBrokerException e) {
                logger.error("WeCom identity broker callback failed", e);
                if (e.getMessageCode() != null) {
                    return errorIdentityProviderLogin(Response.Status.BAD_GATEWAY, e.getMessageCode());
                }
                return errorIdentityProviderLogin(
                        Response.Status.BAD_GATEWAY, Messages.IDENTITY_PROVIDER_UNEXPECTED_ERROR);
            } catch (Exception e) {
                logger.error("WeCom identity broker callback failed", e);
                return errorIdentityProviderLogin(
                        Response.Status.INTERNAL_SERVER_ERROR, Messages.IDENTITY_PROVIDER_UNEXPECTED_ERROR);
            }
        }

        private Response errorIdentityProviderLogin(Response.Status status, String message) {
            event.event(EventType.IDENTITY_PROVIDER_LOGIN);
            event.error(Errors.IDENTITY_PROVIDER_LOGIN_FAILURE);
            return ErrorPage.error(session, null, status, message);
        }
    }
}

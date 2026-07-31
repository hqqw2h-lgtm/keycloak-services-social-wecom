package org.keycloak.social.wecom;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.Objects;

/**
 * Provider-owned identity after WeCom {@code user/get}.
 *
 * <p>Core broker fields only; remaining WeCom JSON stays on {@link #getProfile()} for IdP Mappers.
 */
public final class WecomIdentity {

    private final String userId;
    private final String username;
    private final String email;
    private final String firstName;
    private final JsonNode profile;

    public WecomIdentity(
            String userId, String username, String email, String firstName, JsonNode profile) {
        this.userId = Objects.requireNonNull(userId, "userId");
        this.username = Objects.requireNonNull(username, "username");
        this.email = email;
        this.firstName = firstName;
        this.profile = profile;
    }

    /** Federated subject id (WeCom userid, lowercased). */
    public String getUserId() {
        return userId;
    }

    /** Keycloak username after {@link UsernameAttribute} resolution. */
    public String getUsername() {
        return username;
    }

    /** Keycloak email after {@link EmailAttribute} resolution; may be null. */
    public String getEmail() {
        return email;
    }

    /** Display name from WeCom {@code name}; may be null. */
    public String getFirstName() {
        return firstName;
    }

    /**
     * Raw WeCom {@code user/get} JSON (dynamic bag for Admin IdP Mappers).
     */
    public JsonNode getProfile() {
        return profile;
    }
}

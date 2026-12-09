package com.elicitsoftware.author.security;

/*-
 * ***LICENSE_START***
 * Elicit Author
 * %%
 * Copyright (C) 2025 - 2026 Elicit Software LLC
 * %%
 * PolyForm Noncommercial License 1.0.0
 * <https://polyformproject.org/licenses/noncommercial/1.0.0>
 * ***LICENSE_END***
 */

import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * The {@code elicit.authorization.mode} setting ({@code ELICIT_AUTHORIZATION}), the same one the
 * Admin console reads: whether an identity the provider gave no Author role may take its roles
 * from {@code author.user_roles} (UC-056 BR-002). A role from the provider takes precedence in
 * either mode.
 */
@ApplicationScoped
public class AuthorizationModeConfig {

    /** Where Author's roles may come from. */
    public enum AuthorizationMode {
        /** Only from the identity provider; the local assignments are never read. */
        OIDC,
        /** From the local assignments when the provider supplies no Author role. */
        DATABASE
    }

    @ConfigProperty(name = "elicit.authorization.mode", defaultValue = "OIDC")
    AuthorizationMode mode;

    /**
     * The configured mode.
     *
     * @return {@code elicit.authorization.mode}, {@link AuthorizationMode#OIDC} by default
     */
    public AuthorizationMode getMode() {
        return mode;
    }

    /**
     * Whether the local role fallback is on.
     *
     * @return {@code true} in {@link AuthorizationMode#DATABASE} mode
     */
    public boolean isDatabaseMode() {
        return mode == AuthorizationMode.DATABASE;
    }
}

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

import io.quarkus.logging.Log;
import io.quarkus.security.identity.AuthenticationRequestContext;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.identity.SecurityIdentityAugmentor;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/**
 * Settles where an authenticated identity's Author roles come from, as the Admin console's
 * augmentor does. A role the identity provider assigned for the {@code elicit-author} client
 * always stands (UC-001 BR-001, UC-056 BR-001). Only an identity carrying neither
 * {@code elicit_author} nor {@code elicit_author_admin}, and only in the {@code DATABASE}
 * authorization mode, takes its roles from {@code author.user_roles} (UC-056 BR-002). Nothing is
 * implied from one role to another, whatever the source (UC-002 BR-001).
 *
 * <p>Every authenticated identity is stamped with a {@value #ROLE_SOURCE_ATTRIBUTE} attribute,
 * {@value #ROLE_SOURCE_OIDC} or {@value #ROLE_SOURCE_DATABASE}, which System &gt; OIDC shows
 * (UC-038 BR-002).</p>
 */
@ApplicationScoped
public class RoleSecurityIdentityAugmentor implements SecurityIdentityAugmentor {

    public static final String ROLE_SOURCE_ATTRIBUTE = "roleSource";
    public static final String ROLE_SOURCE_OIDC = "oidc";
    public static final String ROLE_SOURCE_DATABASE = "database";

    @Inject
    UserRoleDatabaseLookup userRoleDatabaseLookup;

    @Inject
    AuthorizationModeConfig authorizationMode;

    @Override
    public Uni<SecurityIdentity> augment(SecurityIdentity identity, AuthenticationRequestContext context) {
        if (identity.isAnonymous()) {
            return Uni.createFrom().item(identity);
        }
        String principal = identity.getPrincipal().getName();
        if (identity.getRoles().stream().anyMatch(AuthorRoles.ALL::contains)) {
            Log.debugf("Principal %s has an Author role from the identity provider (roles: %s)",
                    principal, identity.getRoles());
            return Uni.createFrom().item(withRoleSource(identity, ROLE_SOURCE_OIDC));
        }
        if (!authorizationMode.isDatabaseMode()) {
            Log.debugf("Principal %s has no Author role (roles: %s); authorization mode is OIDC, so none is granted",
                    principal, identity.getRoles());
            return Uni.createFrom().item(withRoleSource(identity, ROLE_SOURCE_OIDC));
        }
        Log.debugf("Principal %s has no Author role from the identity provider; reading the local assignments",
                principal);
        return context.runBlocking(() -> userRoleDatabaseLookup.augment(identity));
    }

    static SecurityIdentity withRoleSource(SecurityIdentity identity, String source) {
        return QuarkusSecurityIdentity.builder(identity)
                .addAttribute(ROLE_SOURCE_ATTRIBUTE, source)
                .build();
    }
}

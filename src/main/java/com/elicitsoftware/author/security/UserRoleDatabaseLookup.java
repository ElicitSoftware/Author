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
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.control.ActivateRequestContext;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Reads a user's locally assigned roles from {@code author.user_roles} (UC-056), as the Admin
 * console's lookup of the same name reads {@code survey.user_roles}.
 *
 * <p>The lookup runs in a request context it activates itself, which only takes effect when the
 * method is called through this bean's proxy: the augmentor runs before the request's own context
 * exists, and the injected {@link EntityManager} needs one.</p>
 */
@ApplicationScoped
public class UserRoleDatabaseLookup {

    @Inject
    EntityManager entityManager;

    /**
     * Grants the identity the roles assigned to the active user whose username is its principal
     * name, matched exactly (UC-056 BR-003, BR-004), and nothing beyond them (BR-005).
     *
     * @param identity an identity the provider gave no Author role
     * @return a copy holding the assigned roles and the database role source, or, when no active
     *         user matches or none is assigned, a copy with no added role and the OIDC role source
     */
    @ActivateRequestContext
    @SuppressWarnings("unchecked")
    public SecurityIdentity augment(SecurityIdentity identity) {
        String username = identity.getPrincipal().getName();
        List<String> assigned = entityManager.createNativeQuery("""
                        SELECT ur.role_name FROM author.user_roles ur
                        JOIN author.users u ON u.id = ur.user_id
                        WHERE u.username = :username AND u.active = true
                        """, String.class)
                .setParameter("username", username)
                .getResultList();
        Set<String> roles = new HashSet<>(assigned);
        roles.retainAll(AuthorRoles.ALL);
        if (roles.isEmpty()) {
            Log.debugf("No local role for principal %s (no active user, or none assigned)", username);
            return RoleSecurityIdentityAugmentor.withRoleSource(identity,
                    RoleSecurityIdentityAugmentor.ROLE_SOURCE_OIDC);
        }
        Log.debugf("Principal %s takes local roles %s", username, roles);
        return QuarkusSecurityIdentity.builder(identity)
                .addRoles(roles)
                .addAttribute(RoleSecurityIdentityAugmentor.ROLE_SOURCE_ATTRIBUTE,
                        RoleSecurityIdentityAugmentor.ROLE_SOURCE_DATABASE)
                .build();
    }
}

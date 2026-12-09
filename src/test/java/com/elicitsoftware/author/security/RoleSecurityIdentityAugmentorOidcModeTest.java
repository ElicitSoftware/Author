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

import com.elicitsoftware.author.access.BootstrapAdmin;
import com.elicitsoftware.test.AuthorUsers;
import com.elicitsoftware.test.PostgresTestResource;
import io.quarkus.security.identity.AuthenticationRequestContext;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.runtime.QuarkusPrincipal;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * UC-001 BR-001 / UC-002 BR-001: roles are taken verbatim from the identity provider; nothing is
 * implied. In the default OIDC authorization mode nothing comes from the local database (UC-056 A2).
 */
@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class RoleSecurityIdentityAugmentorOidcModeTest {

    private static final AuthenticationRequestContext SYNC_CONTEXT =
            supplier -> Uni.createFrom().item(supplier.get());

    @Inject
    RoleSecurityIdentityAugmentor augmentor;

    @Inject
    BootstrapAdmin bootstrapAdmin;

    @Test
    void authorRolePassesThroughAndIsStampedAsOidc() {
        SecurityIdentity identity = QuarkusSecurityIdentity.builder()
                .setPrincipal(new QuarkusPrincipal("author"))
                .addRole(AuthorRoles.AUTHOR)
                .build();
        SecurityIdentity augmented = augmentor.augment(identity, SYNC_CONTEXT).await().indefinitely();
        assertTrue(augmented.hasRole(AuthorRoles.AUTHOR));
        assertEquals(RoleSecurityIdentityAugmentor.ROLE_SOURCE_OIDC,
                augmented.getAttribute(RoleSecurityIdentityAugmentor.ROLE_SOURCE_ATTRIBUTE));
    }

    @Test
    void adminRoleDoesNotImplyAuthor() {
        SecurityIdentity identity = QuarkusSecurityIdentity.builder()
                .setPrincipal(new QuarkusPrincipal("admin"))
                .addRole(AuthorRoles.AUTHOR_ADMIN)
                .build();
        SecurityIdentity augmented = augmentor.augment(identity, SYNC_CONTEXT).await().indefinitely();
        assertFalse(augmented.hasRole(AuthorRoles.AUTHOR));
    }

    /** UC-056 A2 / BR-002: in the default OIDC mode the local assignments are never read. */
    @Test
    void localAssignmentsAreNotReadInOidcMode() {
        AuthorUsers.put("oidc.mode.local", true, AuthorRoles.AUTHOR);
        SecurityIdentity identity = QuarkusSecurityIdentity.builder()
                .setPrincipal(new QuarkusPrincipal("oidc.mode.local"))
                .build();
        SecurityIdentity augmented = augmentor.augment(identity, SYNC_CONTEXT).await().indefinitely();
        assertTrue(augmented.getRoles().isEmpty());
        assertEquals(RoleSecurityIdentityAugmentor.ROLE_SOURCE_OIDC,
                augmented.getAttribute(RoleSecurityIdentityAugmentor.ROLE_SOURCE_ATTRIBUTE));
    }

    /** UC-056 BR-007: the first-administrator setting is ignored in OIDC mode. */
    @Test
    void firstAdministratorSettingIsIgnoredInOidcMode() {
        assertFalse(bootstrapAdmin.apply("oidc.mode.bootstrap"));
        assertNull(AuthorUsers.find("oidc.mode.bootstrap"));
    }

    @Test
    void anonymousIdentityIsLeftAlone() {
        SecurityIdentity anonymous = QuarkusSecurityIdentity.builder().setAnonymous(true).build();
        SecurityIdentity augmented = augmentor.augment(anonymous, SYNC_CONTEXT).await().indefinitely();
        assertTrue(augmented.isAnonymous());
        assertTrue(augmented.getRoles().isEmpty());
    }
}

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

import com.elicitsoftware.test.AuthorUsers;
import com.elicitsoftware.test.DatabaseAuthorizationTestProfile;
import com.elicitsoftware.test.PostgresTestResource;
import io.quarkus.security.identity.AuthenticationRequestContext;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.runtime.QuarkusPrincipal;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * UC-056: in the {@code DATABASE} authorization mode an identity the provider gave no Author role
 * takes its roles from {@code author.user_roles}.
 */
@QuarkusTest
@TestProfile(DatabaseAuthorizationTestProfile.class)
@QuarkusTestResource(PostgresTestResource.class)
class RoleSecurityIdentityAugmentorDatabaseModeTest {

    private static final AuthenticationRequestContext SYNC_CONTEXT =
            supplier -> Uni.createFrom().item(supplier.get());

    @Inject
    RoleSecurityIdentityAugmentor augmentor;

    private SecurityIdentity signIn(String principal, String... providerRoles) {
        SecurityIdentity identity = QuarkusSecurityIdentity.builder()
                .setPrincipal(new QuarkusPrincipal(principal))
                .addRoles(Set.of(providerRoles))
                .build();
        return augmentor.augment(identity, SYNC_CONTEXT).await().indefinitely();
    }

    private static String roleSource(SecurityIdentity identity) {
        return identity.getAttribute(RoleSecurityIdentityAugmentor.ROLE_SOURCE_ATTRIBUTE);
    }

    /** UC-056 steps 4 and 5: the assigned role is granted and the source reads as the database. */
    @Test
    void rolelessIdentityTakesItsLocalRole() {
        AuthorUsers.put("local.author", true, AuthorRoles.AUTHOR);
        SecurityIdentity session = signIn("local.author");
        assertTrue(session.hasRole(AuthorRoles.AUTHOR));
        assertEquals(RoleSecurityIdentityAugmentor.ROLE_SOURCE_DATABASE, roleSource(session));
    }

    /** UC-056 BR-005: the administrator role does not include the authoring role. */
    @Test
    void localAdministratorRoleImpliesNothing() {
        AuthorUsers.put("local.admin", true, AuthorRoles.AUTHOR_ADMIN);
        SecurityIdentity session = signIn("local.admin");
        assertTrue(session.hasRole(AuthorRoles.AUTHOR_ADMIN));
        assertFalse(session.hasRole(AuthorRoles.AUTHOR));
    }

    /** UC-056 step 1: a user may hold both roles. */
    @Test
    void bothLocalRolesAreGranted() {
        AuthorUsers.put("local.both", true, AuthorRoles.AUTHOR, AuthorRoles.AUTHOR_ADMIN);
        SecurityIdentity session = signIn("local.both");
        assertEquals(Set.of(AuthorRoles.AUTHOR, AuthorRoles.AUTHOR_ADMIN), session.getRoles());
    }

    /** UC-056 A1 / BR-001: a role from the provider stands and the local assignments are not read. */
    @Test
    void providerRoleTakesPrecedence() {
        AuthorUsers.put("provider.admin", true, AuthorRoles.AUTHOR);
        SecurityIdentity session = signIn("provider.admin", AuthorRoles.AUTHOR_ADMIN);
        assertEquals(Set.of(AuthorRoles.AUTHOR_ADMIN), session.getRoles());
        assertEquals(RoleSecurityIdentityAugmentor.ROLE_SOURCE_OIDC, roleSource(session));
    }

    /** UC-056 BR-001: a role of another application is not an Author role, so the lookup runs. */
    @Test
    void anotherApplicationsRoleDoesNotCountAsAnAuthorRole() {
        AuthorUsers.put("site.admin", true, AuthorRoles.AUTHOR);
        SecurityIdentity session = signIn("site.admin", "elicit_admin", "offline_access");
        assertTrue(session.hasRole(AuthorRoles.AUTHOR));
        assertEquals(RoleSecurityIdentityAugmentor.ROLE_SOURCE_DATABASE, roleSource(session));
    }

    /** UC-056 A3 / BR-004: an inactive user's assignments grant nothing. */
    @Test
    void inactiveUserReceivesNoRole() {
        AuthorUsers.put("local.inactive", false, AuthorRoles.AUTHOR);
        SecurityIdentity session = signIn("local.inactive");
        assertTrue(session.getRoles().isEmpty());
        assertEquals(RoleSecurityIdentityAugmentor.ROLE_SOURCE_OIDC, roleSource(session));
    }

    /** UC-056 A3: an unknown person, and a user with nothing assigned, receive no role. */
    @Test
    void unknownOrUnassignedUserReceivesNoRole() {
        AuthorUsers.put("local.unassigned", true);
        assertTrue(signIn("local.unassigned").getRoles().isEmpty());
        assertTrue(signIn("nobody.at.all").getRoles().isEmpty());
    }

    /** UC-056 BR-003: the username is matched exactly, as the Admin console matches it. */
    @Test
    void usernameIsMatchedExactly() {
        AuthorUsers.put("Case.Sensitive", true, AuthorRoles.AUTHOR);
        assertTrue(signIn("Case.Sensitive").hasRole(AuthorRoles.AUTHOR));
        assertFalse(signIn("case.sensitive").hasRole(AuthorRoles.AUTHOR));
    }
}

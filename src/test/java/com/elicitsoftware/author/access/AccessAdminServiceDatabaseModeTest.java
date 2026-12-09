package com.elicitsoftware.author.access;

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

import com.elicitsoftware.author.AuthoringException;
import com.elicitsoftware.author.security.AuthorRoles;
import com.elicitsoftware.test.AuthorUsers;
import com.elicitsoftware.test.DatabaseAuthorizationTestProfile;
import com.elicitsoftware.test.PostgresTestResource;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** UC-056 steps 1 and 2, A6: an author administrator assigns roles in the DATABASE mode. */
@QuarkusTest
@TestProfile(DatabaseAuthorizationTestProfile.class)
@QuarkusTestResource(PostgresTestResource.class)
class AccessAdminServiceDatabaseModeTest {

    @Inject
    AccessAdminService access;

    private long user(String username, boolean active, String... roles) {
        AuthorUsers.put(username, active, roles);
        return AuthorUsers.find(username).id;
    }

    /** UC-056 step 2: the choice replaces what was assigned before; a user may hold both roles. */
    @Test
    void theChosenRolesReplaceTheAssignedOnes() {
        long id = user("dbsvc.replace", true, AuthorRoles.AUTHOR);
        access.update(id, true, Set.of(AuthorRoles.AUTHOR, AuthorRoles.AUTHOR_ADMIN));
        assertEquals(Set.of(AuthorRoles.AUTHOR, AuthorRoles.AUTHOR_ADMIN), access.find(id).orElseThrow().roles());

        user("dbsvc.other.admin", true, AuthorRoles.AUTHOR_ADMIN);
        access.update(id, true, Set.of());
        assertTrue(access.find(id).orElseThrow().roles().isEmpty(), "neither role is a valid choice");
    }

    /** UC-056 BR-006: only Author's two roles can be assigned. */
    @Test
    void anotherRoleIsRefused() {
        long id = user("dbsvc.foreign", true);
        assertThrows(AuthoringException.class, () -> access.update(id, true, Set.of("elicit_admin")));
        assertTrue(access.find(id).orElseThrow().roles().isEmpty());
    }

    /** UC-056 A6 / BR-009: the only active administrator keeps the role and stays active. */
    @Test
    void theLastAdministratorCanNeitherLoseTheRoleNorBeDeactivated() {
        AuthorUsers.removeEveryAdministrator();
        long id = user("dbsvc.last.admin", true, AuthorRoles.AUTHOR_ADMIN);

        assertThrows(AuthoringException.class, () -> access.update(id, true, Set.of(AuthorRoles.AUTHOR)));
        assertThrows(AuthoringException.class, () -> access.update(id, false, Set.of(AuthorRoles.AUTHOR_ADMIN)));
        assertTrue(access.find(id).orElseThrow().active());
        assertTrue(access.find(id).orElseThrow().roles().contains(AuthorRoles.AUTHOR_ADMIN));

        // Adding a role beside it is no loss.
        access.update(id, true, Set.of(AuthorRoles.AUTHOR, AuthorRoles.AUTHOR_ADMIN));
    }

    /** UC-056 BR-009: with a second active administrator, the first can be demoted. */
    @Test
    void anAdministratorCanBeDemotedWhileAnotherRemains() {
        AuthorUsers.removeEveryAdministrator();
        long first = user("dbsvc.first.admin", true, AuthorRoles.AUTHOR_ADMIN);
        user("dbsvc.second.admin", true, AuthorRoles.AUTHOR_ADMIN);
        access.update(first, false, Set.of());
        assertFalse(access.find(first).orElseThrow().active());
    }

    /** UC-056 BR-009: an inactive administrator does not count as the one that remains. */
    @Test
    void anInactiveAdministratorIsNotTheOneThatRemains() {
        AuthorUsers.removeEveryAdministrator();
        long id = user("dbsvc.only.active", true, AuthorRoles.AUTHOR_ADMIN);
        user("dbsvc.inactive.admin", false, AuthorRoles.AUTHOR_ADMIN);
        assertThrows(AuthoringException.class, () -> access.update(id, true, Set.of()));
    }
}

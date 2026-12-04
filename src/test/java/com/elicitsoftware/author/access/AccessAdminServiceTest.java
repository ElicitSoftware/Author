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
import com.elicitsoftware.author.access.AccessAdminService.UserRow;
import com.elicitsoftware.author.security.AuthorRoles;
import com.elicitsoftware.test.AuthorUsers;
import com.elicitsoftware.test.PostgresTestResource;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** UC-055: an author administrator lists, adds and deactivates users (default OIDC mode). */
@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class AccessAdminServiceTest {

    @Inject
    AccessAdminService access;

    /** UC-055 steps 3 and 4: an added user is active, unnamed and not yet seen. */
    @Test
    void addedUserIsActiveAndNotYetSeen() {
        AuthorUsers.remove("svc.added");
        long id = access.add("  svc.added ");
        UserRow user = access.find(id).orElseThrow();
        assertEquals("svc.added", user.username(), "surrounding spaces are not part of a username");
        assertTrue(user.active());
        assertEquals("", user.name());
        assertNull(user.email());
        assertNull(user.lastSeenAt());
        assertTrue(user.roles().isEmpty());
    }

    /** UC-055 step 2: the list holds every user, by username. */
    @Test
    void usersAreListedByUsername() {
        AuthorUsers.put("svc.list.b", true);
        AuthorUsers.put("svc.list.a", false);
        List<String> names = access.users().stream().map(UserRow::username).toList();
        assertTrue(names.indexOf("svc.list.a") >= 0 && names.indexOf("svc.list.a") < names.indexOf("svc.list.b"));
    }

    /** UC-055 A3: one username names one user. */
    @Test
    void aTakenUsernameIsRefused() {
        AuthorUsers.put("svc.taken", true);
        AuthoringException refused = assertThrows(AuthoringException.class, () -> access.add("svc.taken"));
        assertEquals("username", refused.field());
        assertTrue(refused.getMessage().contains("svc.taken"));
    }

    /** UC-055 A6: a username is required and has at most 255 characters. */
    @Test
    void aMissingOrOverlongUsernameIsRefused() {
        assertThrows(AuthoringException.class, () -> access.add("   "));
        assertThrows(AuthoringException.class, () -> access.add(null));
        assertThrows(AuthoringException.class, () -> access.add("x".repeat(256)));
    }

    /** UC-055 A4: deactivating keeps the user and everything else about it. */
    @Test
    void deactivatingKeepsTheUser() {
        AuthorUsers.put("svc.deactivate", true);
        long id = AuthorUsers.find("svc.deactivate").id;
        access.update(id, false, Set.of());
        assertFalse(access.find(id).orElseThrow().active());
    }

    /** UC-056 A2: in OIDC mode the roles are not offered, so a save leaves them as they are. */
    @Test
    void rolesAreLeftAloneInOidcMode() {
        AuthorUsers.put("svc.oidc.roles", true, AuthorRoles.AUTHOR);
        long id = AuthorUsers.find("svc.oidc.roles").id;
        access.update(id, true, Set.of(AuthorRoles.AUTHOR_ADMIN));
        assertEquals(Set.of(AuthorRoles.AUTHOR), access.find(id).orElseThrow().roles());
    }

    /** UC-055: a user that is gone is reported, not created. */
    @Test
    void aMissingUserIsReported() {
        assertTrue(access.find(-1).isEmpty());
        assertThrows(AuthoringException.class, () -> access.update(-1, true, Set.of()));
    }
}

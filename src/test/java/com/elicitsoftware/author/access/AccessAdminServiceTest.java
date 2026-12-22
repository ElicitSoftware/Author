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

    /** UC-055 steps 3 and 4: a user can be added with a name and an email address. */
    @Test
    void aUserIsAddedWithNameAndEmail() {
        AuthorUsers.remove("svc.named");
        long id = access.add("svc.named", " Ada ", "Lovelace", "  ");
        UserRow user = access.find(id).orElseThrow();
        assertEquals("Ada", user.firstName());
        assertEquals("Lovelace", user.lastName());
        assertEquals("Ada Lovelace", user.name());
        assertNull(user.email(), "blank is stored as none");
    }

    /** UC-055 A8: the name and email address are changed and cleared, in OIDC mode too. */
    @Test
    void nameAndEmailAreChangedAndCleared() {
        AuthorUsers.put("svc.describe", true, AuthorRoles.AUTHOR);
        long id = AuthorUsers.find("svc.describe").id;
        access.describe(id, "Grace", "Hopper", "grace@example.org");
        UserRow user = access.find(id).orElseThrow();
        assertEquals("Grace Hopper", user.name());
        assertEquals("grace@example.org", user.email());
        assertEquals(Set.of(AuthorRoles.AUTHOR), user.roles(), "nothing else about the user changes");

        access.describe(id, null, "Hopper", "");
        user = access.find(id).orElseThrow();
        assertNull(user.firstName());
        assertEquals("Hopper", user.lastName());
        assertNull(user.email());
    }

    /** UC-055 A9: a name or email address over 255 characters is refused and nothing is stored. */
    @Test
    void anOverlongNameOrEmailIsRefused() {
        AuthorUsers.remove("svc.long");
        String tooLong = "x".repeat(256);
        AuthoringException refused = assertThrows(AuthoringException.class,
                () -> access.add("svc.long", tooLong, null, null));
        assertEquals("firstName", refused.field());
        assertNull(AuthorUsers.find("svc.long"));

        long id = access.add("svc.long", "Short", null, null);
        refused = assertThrows(AuthoringException.class, () -> access.describe(id, "Changed", null, tooLong));
        assertEquals("email", refused.field());
        assertEquals("Short", access.find(id).orElseThrow().firstName());
        assertThrows(AuthoringException.class, () -> access.describe(-1, "A", "B", null));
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

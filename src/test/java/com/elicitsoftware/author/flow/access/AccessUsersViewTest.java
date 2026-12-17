package com.elicitsoftware.author.flow.access;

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

import com.elicitsoftware.author.access.AccessAdminService.UserRow;
import com.elicitsoftware.author.access.model.AuthorUser;
import com.elicitsoftware.test.AuthorUsers;
import com.elicitsoftware.test.PostgresTestResource;
import com.vaadin.browserless.quarkus.QuarkusBrowserlessTest;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** UC-055: the Access pages in the default OIDC mode, where Author assigns no roles. */
@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class AccessUsersViewTest extends QuarkusBrowserlessTest {

    private AccessUserView open(String username) {
        return navigate(AccessUserView.class,
                java.util.Map.of(AccessUserView.USER_ID, String.valueOf(AuthorUsers.find(username).id)));
    }

    /** UC-055 step 2, UC-056 A2: the list shows the users, and no roles column in OIDC mode. */
    @Test
    @TestSecurity(user = "access.admin", roles = {"elicit_author_admin"})
    void listShowsUsersAndNoRolesInOidcMode() {
        AuthorUsers.put("view.listed", true);
        AccessUsersView view = navigate(AccessUsersView.class);
        var names = view.grid.getGenericDataView().getItems().map(UserRow::username).toList();
        assertTrue(names.contains("view.listed"), "listed: " + names);
        assertEquals(6, view.grid.getColumns().size(), "username, name, email, active, last seen, surveys");
    }

    /** UC-055 A1: the administrator who is looking at the list was recorded by signing in. */
    @Test
    @TestSecurity(user = "access.self", roles = {"elicit_author_admin"})
    void theSignedInAdministratorIsListed() {
        AccessUsersView view = navigate(AccessUsersView.class);
        assertTrue(view.grid.getGenericDataView().getItems().map(UserRow::username).anyMatch("access.self"::equals));
    }

    /** UC-055 steps 3 and 4: adding a user by username. */
    @Test
    @TestSecurity(user = "access.admin", roles = {"elicit_author_admin"})
    void addingAUser() {
        AuthorUsers.remove("view.added");
        test(navigate(AccessUsersView.class).addUser).click();
        AccessUserView form = find(AccessUserView.class).single();
        assertFalse(form.name.isVisible(), "a new user has no name yet");
        assertFalse(form.roleSection.isVisible(), "UC-056 A2: no roles to choose in OIDC mode");
        assertTrue(form.rolesElsewhere.isVisible());

        test(form.username).setValue("view.added");
        test(form.save).click();

        AuthorUser added = AuthorUsers.find("view.added");
        assertNotNull(added);
        assertTrue(added.active);
        assertNull(added.lastSeenAt);
        assertTrue(find(AccessUsersView.class).exists(), "saving returns to the list");
    }

    /** UC-055 A3, A6: a taken or missing username is refused on the field and nothing is added. */
    @Test
    @TestSecurity(user = "access.admin", roles = {"elicit_author_admin"})
    void aTakenOrMissingUsernameIsRefused() {
        AuthorUsers.put("view.taken", true);
        AccessUserView form = navigate(AccessUserView.class);
        test(form.save).click();
        assertTrue(form.username.isInvalid(), "a username is required");

        test(form.username).setValue("view.taken");
        test(form.save).click();
        assertTrue(form.username.isInvalid());
        assertTrue(form.username.getErrorMessage().contains("view.taken"));
        assertTrue(find(AccessUserView.class).exists(), "the form stays open");
    }

    /** UC-055 A4, BR-007, BR-008: an existing user's username is fixed; only active is edited. */
    @Test
    @TestSecurity(user = "access.admin", roles = {"elicit_author_admin"})
    void deactivatingAUser() {
        AuthorUsers.put("view.deactivate", true);
        AccessUserView form = open("view.deactivate");
        assertTrue(form.username.isReadOnly());
        assertTrue(form.name.isReadOnly());
        assertEquals("view.deactivate", form.username.getValue());

        test(form.active).click();
        test(form.save).click();
        assertFalse(AuthorUsers.find("view.deactivate").active);
    }

    /** UC-055: a user that no longer exists leads back to the list. */
    @Test
    @TestSecurity(user = "access.admin", roles = {"elicit_author_admin"})
    void aMissingUserLeadsBackToTheList() {
        navigate("access/user/-1", AccessUsersView.class);
    }
}

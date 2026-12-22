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

import com.elicitsoftware.author.access.AccessAdminService;
import com.elicitsoftware.author.access.AccessAdminService.UserRow;
import com.elicitsoftware.author.access.model.AuthorUser;
import com.elicitsoftware.test.AuthorUsers;
import com.elicitsoftware.test.PostgresTestResource;
import com.vaadin.browserless.quarkus.QuarkusBrowserlessTest;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import jakarta.inject.Inject;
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

    @Inject
    AccessAdminService access;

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

    /** UC-055 steps 3 and 4: adding a user by username, with a name and an email address. */
    @Test
    @TestSecurity(user = "access.admin", roles = {"elicit_author_admin"})
    void addingAUser() {
        AuthorUsers.remove("view.added");
        test(navigate(AccessUsersView.class).addUser).click();
        AccessUserView form = find(AccessUserView.class).single();
        assertFalse(form.roleSection.isVisible(), "UC-056 A2: no roles to choose in OIDC mode");
        assertTrue(form.rolesElsewhere.isVisible());

        test(form.username).setValue("view.added");
        test(form.firstName).setValue("Ada");
        test(form.lastName).setValue("Lovelace");
        test(form.email).setValue("ada@example.org");
        test(form.save).click();

        AuthorUser added = AuthorUsers.find("view.added");
        assertNotNull(added);
        assertEquals("Ada", added.firstName);
        assertEquals("Lovelace", added.lastName);
        assertEquals("ada@example.org", added.email);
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

    /** UC-055 A8, BR-007: an existing user's name and email address are shown, changed and cleared. */
    @Test
    @TestSecurity(user = "access.admin", roles = {"elicit_author_admin"})
    void editingNameAndEmail() {
        AuthorUsers.remove("view.named");
        access.add("view.named", "Grace", "Hopper", "grace@example.org");
        AccessUserView form = open("view.named");
        assertEquals("Grace", form.firstName.getValue());
        assertEquals("Hopper", form.lastName.getValue());
        assertEquals("grace@example.org", form.email.getValue());

        test(form.firstName).setValue("Grace B.");
        test(form.email).setValue("");
        test(form.save).click();

        AuthorUser saved = AuthorUsers.find("view.named");
        assertEquals("Grace B.", saved.firstName);
        assertEquals("Hopper", saved.lastName);
        assertNull(saved.email);
    }

    /** UC-055 A9: something that is not an email address is refused on the field; nothing is stored. */
    @Test
    @TestSecurity(user = "access.admin", roles = {"elicit_author_admin"})
    void anInvalidEmailIsRefused() {
        AuthorUsers.remove("view.bademail");
        AccessUserView form = navigate(AccessUserView.class);
        test(form.username).setValue("view.bademail");
        test(form.email).setValue("not an address");
        test(form.save).click();
        assertTrue(form.email.isInvalid());
        assertNull(AuthorUsers.find("view.bademail"));
        assertTrue(find(AccessUserView.class).exists(), "the form stays open");
    }

    /** UC-055 A4, BR-008: an existing user's username is fixed. */
    @Test
    @TestSecurity(user = "access.admin", roles = {"elicit_author_admin"})
    void deactivatingAUser() {
        AuthorUsers.put("view.deactivate", true);
        AccessUserView form = open("view.deactivate");
        assertTrue(form.username.isReadOnly());
        assertFalse(form.firstName.isReadOnly());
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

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

import com.elicitsoftware.author.security.AuthorRoles;
import com.elicitsoftware.test.AuthorUsers;
import com.elicitsoftware.test.DatabaseAuthorizationTestProfile;
import com.elicitsoftware.test.PostgresTestResource;
import com.vaadin.browserless.quarkus.QuarkusBrowserlessTest;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import io.quarkus.test.security.TestSecurity;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * UC-056 steps 1 and 2: in the DATABASE mode an author administrator chooses a user's roles on
 * the user's page, as the Admin console's administrator does on Edit User.
 */
@QuarkusTest
@TestProfile(DatabaseAuthorizationTestProfile.class)
@QuarkusTestResource(PostgresTestResource.class)
class AccessUserViewDatabaseModeTest extends QuarkusBrowserlessTest {

    private AccessUserView open(String username) {
        return navigate(AccessUserView.class,
                java.util.Map.of(AccessUserView.USER_ID, String.valueOf(AuthorUsers.find(username).id)));
    }

    /** UC-056 step 1: both roles are offered and the user's current ones are ticked. */
    @Test
    @TestSecurity(user = "dbview.admin", roles = {"elicit_author_admin"})
    void theRolesAreOfferedAndShowTheCurrentAssignment() {
        AuthorUsers.put("dbview.current", true, AuthorRoles.AUTHOR);
        AccessUserView form = open("dbview.current");
        assertTrue(form.roleSection.isVisible());
        assertFalse(form.rolesElsewhere.isVisible());
        assertEquals(Set.of(AuthorRoles.AUTHOR), form.roles.getValue());
    }

    /** UC-056 step 2: saving stores the choice; a user may hold both roles (BR-005). */
    @Test
    @TestSecurity(user = "dbview.admin", roles = {"elicit_author_admin"})
    void savingStoresTheChosenRoles() {
        AuthorUsers.put("dbview.assign", true);
        AccessUserView form = open("dbview.assign");
        test(form.roles).selectItem(AuthorRoles.AUTHOR);
        test(form.roles).selectItem(AuthorRoles.AUTHOR_ADMIN);
        test(form.save).click();
        assertTrue(AuthorUsers.holds("dbview.assign", AuthorRoles.AUTHOR));
        assertTrue(AuthorUsers.holds("dbview.assign", AuthorRoles.AUTHOR_ADMIN));
    }

    /** UC-056 steps 1 and 2 on a new user: added and given a role in one save. */
    @Test
    @TestSecurity(user = "dbview.admin", roles = {"elicit_author_admin"})
    void aNewUserCanBeGivenARoleAtOnce() {
        AuthorUsers.remove("dbview.new");
        AccessUserView form = navigate(AccessUserView.class);
        test(form.username).setValue("dbview.new");
        test(form.roles).selectItem(AuthorRoles.AUTHOR);
        test(form.save).click();
        assertTrue(AuthorUsers.holds("dbview.new", AuthorRoles.AUTHOR));
    }

    /** UC-056 A6 / BR-009: the last administrator's role cannot be unticked away. */
    @Test
    @TestSecurity(user = "dbview.admin", roles = {"elicit_author_admin"})
    void theLastAdministratorKeepsTheRole() {
        AuthorUsers.removeEveryAdministrator();
        AuthorUsers.put("dbview.last", true, AuthorRoles.AUTHOR_ADMIN);
        AccessUserView form = open("dbview.last");
        test(form.roles).deselectItem(AuthorRoles.AUTHOR_ADMIN);
        test(form.save).click();
        assertTrue(AuthorUsers.holds("dbview.last", AuthorRoles.AUTHOR_ADMIN));
        assertTrue(find(AccessUserView.class).exists(), "the form stays open with the refusal");
    }

    /** UC-055 step 2: in this mode the list shows the roles assigned in Author. */
    @Test
    @TestSecurity(user = "dbview.admin", roles = {"elicit_author_admin"})
    void theListShowsTheRolesColumn() {
        assertEquals(6, navigate(AccessUsersView.class).grid.getColumns().size());
    }
}

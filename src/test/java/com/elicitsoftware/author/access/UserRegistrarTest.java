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

import com.elicitsoftware.author.access.model.AuthorUser;
import com.elicitsoftware.author.security.AuthorRoles;
import com.elicitsoftware.test.AuthorUsers;
import com.elicitsoftware.test.PostgresTestResource;
import com.vaadin.browserless.quarkus.QuarkusBrowserlessTest;
import com.vaadin.flow.component.UI;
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

/** UC-055: the people who use Author are recorded in {@code author.users} as they sign in. */
@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class UserRegistrarTest extends QuarkusBrowserlessTest {

    @Inject
    UserRegistrar registrar;

    @Inject
    UserRegistrationInitializer initializer;

    @Inject
    AccessAdminService access;

    /** UC-055 A1: an unknown person is added as active, with what the provider sent. */
    @Test
    void firstSignInAddsTheUser() {
        registrar.recordSignIn("registrar.new", "Ada", "Lovelace", "ada@example.org");
        AuthorUser user = AuthorUsers.find("registrar.new");
        assertNotNull(user);
        assertTrue(user.active);
        assertEquals("Ada", user.firstName);
        assertEquals("Lovelace", user.lastName);
        assertEquals("ada@example.org", user.email);
        assertNotNull(user.createdAt);
        assertNotNull(user.lastSeenAt);
    }

    /** UC-055 A2 / BR-004: a later sign-in keeps what is stored, whatever the provider sends. */
    @Test
    void laterSignInKeepsWhatIsStored() {
        registrar.recordSignIn("registrar.again", "Grace", "Hopper", "grace@example.org");
        Long id = AuthorUsers.find("registrar.again").id;
        registrar.recordSignIn("registrar.again", null, " ", "g.hopper@example.org");
        AuthorUser user = AuthorUsers.find("registrar.again");
        assertEquals(id, user.id, "one username names one user");
        assertEquals("Grace", user.firstName);
        assertEquals("Hopper", user.lastName);
        assertEquals("grace@example.org", user.email, "a stored value is not replaced");
    }

    /** UC-055 A2 / BR-007: a sign-in fills only what is empty, so what an administrator typed stays. */
    @Test
    void signInFillsOnlyWhatIsEmpty() {
        AuthorUsers.remove("registrar.typed");
        long id = access.add("registrar.typed", "Katherine", null, null);
        registrar.recordSignIn("registrar.typed", "Kathy", "Johnson", "kj@example.org");
        AuthorUser user = AuthorUsers.find("registrar.typed");
        assertEquals("Katherine", user.firstName, "the administrator's value wins");
        assertEquals("Johnson", user.lastName);
        assertEquals("kj@example.org", user.email);

        access.describe(id, " ", "Johnson", "kj@example.org");
        registrar.recordSignIn("registrar.typed", "Kathy", "Jones", null);
        user = AuthorUsers.find("registrar.typed");
        assertEquals("Kathy", user.firstName, "a cleared field is the provider's again");
        assertEquals("Johnson", user.lastName);
    }

    /** UC-055 step 6: a user added beforehand gets a last-seen time at the first sign-in. */
    @Test
    void aUserAddedBeforehandIsSeenAtFirstSignIn() {
        AuthorUsers.put("registrar.preadded", true);
        assertNull(AuthorUsers.find("registrar.preadded").lastSeenAt);
        registrar.recordSignIn("registrar.preadded", null, null, null);
        assertNotNull(AuthorUsers.find("registrar.preadded").lastSeenAt);
    }

    /** UC-055 BR-005: signing in never makes an inactive user active. */
    @Test
    void signingInDoesNotReactivate() {
        AuthorUsers.put("registrar.inactive", false);
        registrar.recordSignIn("registrar.inactive", null, null, null);
        assertFalse(AuthorUsers.find("registrar.inactive").active);
    }

    /** UC-055 A1 / BR-003: opening the first page of a session records its user, once. */
    @Test
    @TestSecurity(user = "registrar.session", roles = {AuthorRoles.AUTHOR})
    void openingASessionRecordsItsUser() {
        var session = UI.getCurrent().getSession();
        session.setAttribute(UserRegistrationInitializer.RECORDED_ATTRIBUTE, null);
        initializer.recordOnce(session);
        AuthorUser user = AuthorUsers.find("registrar.session");
        assertNotNull(user);
        assertNotNull(session.getAttribute(UserRegistrationInitializer.RECORDED_ATTRIBUTE));

        var firstSeen = user.lastSeenAt;
        initializer.recordOnce(session);
        assertEquals(firstSeen, AuthorUsers.find("registrar.session").lastSeenAt, "recorded once per session");
    }

    /** UC-055 A5 / BR-002: a person holding no Author role is not recorded. */
    @Test
    @TestSecurity(user = "registrar.roleless", roles = {"elicit_admin"})
    void aPersonWithoutAnAuthorRoleIsNotRecorded() {
        var session = UI.getCurrent().getSession();
        session.setAttribute(UserRegistrationInitializer.RECORDED_ATTRIBUTE, null);
        initializer.recordOnce(session);
        assertNull(AuthorUsers.find("registrar.roleless"));
    }
}

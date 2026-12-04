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

import com.elicitsoftware.author.security.AuthorRoles;
import com.elicitsoftware.test.AuthorUsers;
import com.elicitsoftware.test.DatabaseAuthorizationTestProfile;
import com.elicitsoftware.test.PostgresTestResource;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** UC-056 A4, A5 and BR-007: the first author administrator in the {@code DATABASE} mode. */
@QuarkusTest
@TestProfile(DatabaseAuthorizationTestProfile.class)
@QuarkusTestResource(PostgresTestResource.class)
class BootstrapAdminTest {

    private static final String NAMED = DatabaseAuthorizationTestProfile.BOOTSTRAP_ADMIN;

    @Inject
    BootstrapAdmin bootstrap;

    @Inject
    EntityManager entityManager;

    /** Leaves no active administrator, as on a database nobody has administered yet. */
    private void removeEveryAdministrator() {
        QuarkusTransaction.requiringNew().run(() -> entityManager
                .createNativeQuery("DELETE FROM author.user_roles WHERE role_name = :role")
                .setParameter("role", AuthorRoles.AUTHOR_ADMIN).executeUpdate());
    }

    /** UC-056 A4: the start itself made the named user an active administrator. */
    @Test
    void theNamedUserIsAnAdministratorAfterTheStart() {
        removeEveryAdministrator();
        assertTrue(bootstrap.apply(NAMED));
        assertNotNull(AuthorUsers.find(NAMED));
        assertTrue(AuthorUsers.find(NAMED).active);
        assertTrue(AuthorUsers.holds(NAMED, AuthorRoles.AUTHOR_ADMIN));
        assertFalse(AuthorUsers.holds(NAMED, AuthorRoles.AUTHOR), "the administrator role implies nothing (BR-005)");
    }

    /** UC-056 A4: at a real start, with no test having touched the table, the setting was applied. */
    @Test
    void theSettingIsAppliedWhenAuthorStarts() {
        assertNotNull(AuthorUsers.find(NAMED), "the StartupEvent observer adds the named user");
    }

    /** UC-056 BR-007: once an active administrator exists the setting changes nothing. */
    @Test
    void nothingChangesWhileAnAdministratorExists() {
        AuthorUsers.put("existing.admin", true, AuthorRoles.AUTHOR_ADMIN);
        assertFalse(bootstrap.apply("someone.else"));
        assertNull(AuthorUsers.find("someone.else"));
    }

    /** UC-056 A4 step 2: a known but inactive user is made active and given the role. */
    @Test
    void anInactiveNamedUserIsMadeActive() {
        removeEveryAdministrator();
        AuthorUsers.put("returning.admin", false);
        assertTrue(bootstrap.apply("returning.admin"));
        assertTrue(AuthorUsers.find("returning.admin").active);
        assertTrue(AuthorUsers.holds("returning.admin", AuthorRoles.AUTHOR_ADMIN));
    }

    /** UC-056 BR-007: an inactive administrator does not count, so the setting still applies. */
    @Test
    void anInactiveAdministratorDoesNotCount() {
        removeEveryAdministrator();
        AuthorUsers.put("retired.admin", false, AuthorRoles.AUTHOR_ADMIN);
        assertTrue(bootstrap.apply("fresh.admin"));
        assertTrue(AuthorUsers.holds("fresh.admin", AuthorRoles.AUTHOR_ADMIN));
    }

    /** UC-056 A5: with no administrator and none named, Author starts and gives the role to nobody. */
    @Test
    void withNobodyNamedNothingIsGiven() {
        removeEveryAdministrator();
        assertFalse(bootstrap.apply(null));
    }
}

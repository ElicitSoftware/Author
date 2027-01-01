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

import com.elicitsoftware.test.PostgresTestResource;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * C-005 and C-029: Author's own migrations create the {@code author} schema, as the schema owner,
 * and give the role Author connects as what it needs there. The tests' own connection is a
 * superuser, so the privileges are asked of the catalog rather than exercised.
 */
@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class AuthorSchemaGrantsTest {

    @Inject
    EntityManager entityManager;

    private Object scalar(String sql) {
        return entityManager.createNativeQuery(sql).getSingleResult();
    }

    /** UC-055 / UC-056: the working role may read and write each table of the schema. */
    @ParameterizedTest
    @ValueSource(strings = {"author.users", "author.user_roles", "author.user_surveys"})
    void surveyUserHasFullDmlOn(String table) {
        assertEquals(true, scalar("SELECT has_schema_privilege('survey_db_user', 'author', 'USAGE')"));
        for (String privilege : new String[]{"SELECT", "INSERT", "UPDATE", "DELETE"}) {
            assertEquals(true, scalar("SELECT has_table_privilege('survey_db_user', '" + table + "', '" + privilege + "')"),
                    privilege + " on " + table);
        }
    }

    /** C-005: the migrations ran as the schema owner and keep a history of their own. */
    @Test
    void theSchemaBelongsToTheOwnerAndHasItsOwnHistory() {
        assertEquals("survey_db_owner", scalar(
                "SELECT tableowner FROM pg_tables WHERE schemaname = 'author' AND tablename = 'users'"));
        assertTrue(((Number) scalar("SELECT count(*) FROM author.flyway_author_history WHERE success")).intValue() >= 1);
    }

    /** C-005: Author's migrations leave the survey schema's history alone. */
    @Test
    void authorsMigrationsAreNotInTheSurveyHistory() {
        assertEquals(0, ((Number) scalar(
                "SELECT count(*) FROM survey.flyway_schema_history WHERE script LIKE '%Author_Schema%'")).intValue());
    }

    /** UC-056 BR-006: only Author's two roles can be assigned. */
    @Test
    void anotherRoleNameIsRefused() {
        assertThrows(RuntimeException.class, () -> QuarkusTransaction.requiringNew().run(() -> {
            entityManager.createNativeQuery("INSERT INTO author.users (username) VALUES ('grants.check')")
                    .executeUpdate();
            entityManager.createNativeQuery("INSERT INTO author.user_roles (user_id, role_name) "
                    + "SELECT id, 'survey_admin' FROM author.users WHERE username = 'grants.check'").executeUpdate();
        }));
    }
}

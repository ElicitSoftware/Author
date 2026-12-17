package com.elicitsoftware.test;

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

import io.quarkus.arc.Arc;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.callback.QuarkusTestBeforeEachCallback;
import io.quarkus.test.junit.callback.QuarkusTestMethodContext;
import io.quarkus.test.security.TestSecurity;
import jakarta.persistence.EntityManager;

/**
 * Grants every survey already in the test database to the author a test signs in as (UC-053), so a
 * test written before surveys were restricted still reaches the fixture surveys. A survey the
 * test itself makes through the services is granted to its maker by the services; a test about
 * a refusal takes the grant away again ({@link AuthorUsers}).
 */
public class FixtureGrantCallback implements QuarkusTestBeforeEachCallback {

    @Override
    public void beforeEach(QuarkusTestMethodContext context) {
        TestSecurity security = context.getTestMethod().getAnnotation(TestSecurity.class);
        if (security == null) {
            security = context.getTestInstance().getClass().getAnnotation(TestSecurity.class);
        }
        // Only an author: a test about someone without the role must find no user recorded.
        if (security == null || security.user().isEmpty()
                || !java.util.Arrays.asList(security.roles()).contains("elicit_author")) {
            return;
        }
        String username = security.user();
        QuarkusTransaction.requiringNew().run(() -> {
            EntityManager em = Arc.container().instance(EntityManager.class).get();
            em.createNativeQuery("INSERT INTO author.users (username) VALUES (:u) ON CONFLICT (username) DO NOTHING")
                    .setParameter("u", username).executeUpdate();
            em.createNativeQuery("""
                            INSERT INTO author.user_surveys (user_id, survey_key, granted_by)
                            SELECT u.id, s.survey_key, 'fixture' FROM author.users u, survey.surveys s
                            WHERE u.username = :u
                            ON CONFLICT (user_id, survey_key) DO NOTHING
                            """)
                    .setParameter("u", username).executeUpdate();
        });
    }
}

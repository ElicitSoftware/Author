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

import com.elicitsoftware.author.security.CurrentUser;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

import java.util.UUID;

/**
 * Grants a survey to the author who made it (UC-054 A2, A3): whoever creates or imports a survey
 * is recorded in {@code author.user_surveys} in the transaction that stores the survey (BR-002).
 * The grants an author administrator gives and removes are {@link AccessAdminService}'s.
 */
@ApplicationScoped
public class SurveyGrants {

    @Inject
    EntityManager entityManager;

    @Inject
    CurrentUser currentUser;

    @Inject
    SurveyAccess access;

    /**
     * Grants the signed-in author on a survey just created or imported, joining the caller's
     * transaction so the grant stands or falls with the survey (UC-054 BR-002). An author Author
     * does not know yet is added as a user first; a grant already there is left as it was given
     * (BR-007). Does nothing when nobody is signed in, which only a caller outside the
     * role-gated pages can be.
     *
     * @param surveyKey the new survey's key
     */
    @Transactional
    public void grantCreator(UUID surveyKey) {
        String username = currentUser.name();
        if (username == null) {
            return;
        }
        entityManager.createNativeQuery("""
                        INSERT INTO author.users (username) VALUES (:username)
                        ON CONFLICT (username) DO NOTHING
                        """)
                .setParameter("username", username)
                .executeUpdate();
        entityManager.createNativeQuery("""
                        INSERT INTO author.user_surveys (user_id, survey_key, granted_by)
                        SELECT id, :surveyKey, :username FROM author.users WHERE username = :username
                        ON CONFLICT (user_id, survey_key) DO NOTHING
                        """)
                .setParameter("surveyKey", surveyKey)
                .setParameter("username", username)
                .executeUpdate();
        access.forget();
    }
}

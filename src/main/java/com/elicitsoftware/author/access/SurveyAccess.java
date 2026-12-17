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
import com.elicitsoftware.author.i18n.Translations;
import com.elicitsoftware.author.security.CurrentUser;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Which surveys the signed-in author may see and alter (UC-053): the ones an active user of that
 * name is granted on, and only while the session holds the authoring role (BR-001, BR-005). An
 * answer of "yes" is remembered for the rest of the request, so the many checks one page makes
 * cost one query a survey; whatever changes grants calls {@link #forget()}.
 */
@RequestScoped
public class SurveyAccess {

    @Inject
    EntityManager entityManager;

    @Inject
    CurrentUser currentUser;

    private final Set<Integer> granted = new HashSet<>();

    /**
     * Whether the signed-in user holds the authoring role, without which no survey is open
     * (UC-053 BR-001).
     *
     * @return {@code true} for an author
     */
    public boolean isAuthor() {
        return currentUser.name() != null && currentUser.isAuthor();
    }

    /**
     * Whether the signed-in author is granted on the survey.
     *
     * @param surveyId the survey's id
     * @return {@code true} when the survey exists and is open to the author
     */
    public boolean canAlter(int surveyId) {
        if (granted.contains(surveyId)) {
            return true;
        }
        if (!isAuthor()) {
            return false;
        }
        boolean open = !entityManager.createNativeQuery("""
                        SELECT 1 FROM survey.surveys s
                        JOIN author.user_surveys g ON g.survey_key = s.survey_key
                        JOIN author.users u ON u.id = g.user_id
                        WHERE s.id = :surveyId AND u.username = :username AND u.active
                        """)
                .setParameter("surveyId", surveyId)
                .setParameter("username", currentUser.name())
                .getResultList().isEmpty();
        if (open) {
            granted.add(surveyId);
        }
        return open;
    }

    /**
     * Lets the call go on only for a survey the signed-in author is granted on. The refusal is
     * the one a survey that does not exist gets, so nothing tells the two apart (UC-053 BR-002).
     *
     * @param surveyId the survey's id
     * @throws AuthoringException when the survey is not open to the author
     */
    public void require(int surveyId) {
        if (!canAlter(surveyId)) {
            throw new AuthoringException(Translations.get("error.survey.gone", String.valueOf(surveyId)));
        }
    }

    /**
     * The ids of the surveys open to the signed-in author (UC-053 step 2).
     *
     * @return the ids; empty for anyone who is not an active, granted author
     */
    public Set<Integer> surveyIds() {
        if (!isAuthor()) {
            return Set.of();
        }
        @SuppressWarnings("unchecked")
        List<Number> ids = entityManager.createNativeQuery("""
                        SELECT s.id FROM survey.surveys s
                        JOIN author.user_surveys g ON g.survey_key = s.survey_key
                        JOIN author.users u ON u.id = g.user_id
                        WHERE u.username = :username AND u.active
                        """)
                .setParameter("username", currentUser.name())
                .getResultList();
        Set<Integer> open = new HashSet<>();
        ids.forEach(id -> open.add(id.intValue()));
        return open;
    }

    /** Drops what this request remembers, after grants or a user's state changed (UC-053 BR-006). */
    public void forget() {
        granted.clear();
    }
}

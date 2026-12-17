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

import com.elicitsoftware.author.access.model.AuthorUser;
import com.elicitsoftware.author.access.model.AuthorUserRole;
import com.elicitsoftware.author.access.model.UserSurveyGrant;
import io.quarkus.narayana.jta.QuarkusTransaction;

/** Puts users and local role assignments into {@code author.users} for a test (UC-055, UC-056). */
public final class AuthorUsers {

    private AuthorUsers() {
    }

    /**
     * Adds a user with the given roles, replacing any user of that name.
     *
     * @param username the username
     * @param active   whether the user is active
     * @param roles    the roles to assign
     */
    public static void put(String username, boolean active, String... roles) {
        QuarkusTransaction.requiringNew().run(() -> {
            removeNow(username);
            AuthorUser user = new AuthorUser();
            user.username = username;
            user.active = active;
            user.persistAndFlush();
            for (String role : roles) {
                new AuthorUserRole(user.id, role).persist();
            }
        });
    }

    /**
     * The user of that name, read in a transaction of its own.
     *
     * @param username the username
     * @return the user, or {@code null}
     */
    public static AuthorUser find(String username) {
        return QuarkusTransaction.requiringNew().call(() -> AuthorUser.findByUsername(username));
    }

    /**
     * Whether the user holds the role locally.
     *
     * @param username the username
     * @param role     the role
     * @return {@code true} when the assignment exists
     */
    public static boolean holds(String username, String role) {
        return QuarkusTransaction.requiringNew().call(() -> {
            AuthorUser user = AuthorUser.findByUsername(username);
            return user != null && AuthorUserRole.findById(new AuthorUserRole.Key(user.id, role)) != null;
        });
    }

    /**
     * The grant a user holds on a survey, read in a transaction of its own (UC-054).
     *
     * @param username  the username
     * @param surveyKey the survey's key
     * @return the grant, or {@code null} when the user is unknown or holds none
     */
    public static UserSurveyGrant grant(String username, java.util.UUID surveyKey) {
        return QuarkusTransaction.requiringNew().call(() -> {
            AuthorUser user = AuthorUser.findByUsername(username);
            return user == null ? null : UserSurveyGrant.findById(new UserSurveyGrant.Key(user.id, surveyKey));
        });
    }

    /**
     * Gives a user a grant on a survey, when the user holds none (UC-054).
     *
     * @param username  the username
     * @param surveyKey the survey's key
     * @param grantedBy who is recorded as having given it
     */
    public static void grantTo(String username, java.util.UUID surveyKey, String grantedBy) {
        QuarkusTransaction.requiringNew().run(() -> {
            AuthorUser user = AuthorUser.findByUsername(username);
            if (UserSurveyGrant.findById(new UserSurveyGrant.Key(user.id, surveyKey)) == null) {
                new UserSurveyGrant(user.id, surveyKey, grantedBy).persist();
            }
        });
    }

    /**
     * Takes a user's grant on a survey away, when the user holds one (UC-054).
     *
     * @param username  the username
     * @param surveyKey the survey's key
     */
    public static void revoke(String username, java.util.UUID surveyKey) {
        QuarkusTransaction.requiringNew().run(() -> {
            AuthorUser user = AuthorUser.findByUsername(username);
            if (user != null) {
                UserSurveyGrant.deleteById(new UserSurveyGrant.Key(user.id, surveyKey));
            }
        });
    }

    /**
     * Assigns a reporting tag in a survey, as an import that reuses another survey's tag leaves
     * it (UC-005 A4): the row points at no real question.
     *
     * @param surveyId   the survey the assignment belongs to
     * @param ontologyId the tag
     */
    public static void assignTagIn(int surveyId, int ontologyId) {
        QuarkusTransaction.requiringNew().run(() -> {
            com.elicitsoftware.model.Metadata m = new com.elicitsoftware.model.Metadata();
            m.surveyId = surveyId;
            m.metadataKey = java.util.UUID.randomUUID();
            m.stepsSectionsId = 0;
            m.questionId = 999999;
            m.sectionsQuestionId = 0;
            m.ontology = com.elicitsoftware.model.Ontology.findById(ontologyId);
            m.persist();
        });
    }

    /**
     * Makes a user active or inactive (UC-055 A4).
     *
     * @param username the username
     * @param active   the new state
     */
    public static void setActive(String username, boolean active) {
        QuarkusTransaction.requiringNew().run(() -> AuthorUser.update("active = ?1 where username = ?2", active, username));
    }

    /**
     * Removes the user of that name with its role assignments and grants, when there is one.
     *
     * @param username the username
     */
    public static void remove(String username) {
        QuarkusTransaction.joiningExisting().run(() -> removeNow(username));
    }

    /** Leaves no user holding the administrator role, as on a database nobody has administered yet. */
    public static void removeEveryAdministrator() {
        QuarkusTransaction.requiringNew().run(() -> AuthorUserRole.delete("id.roleName", "elicit_author_admin"));
    }

    private static void removeNow(String username) {
        // Bulk deletes run at once, so a user put back in the same transaction does not collide
        // with the row being replaced (Hibernate would otherwise flush the insert first).
        AuthorUser existing = AuthorUser.findByUsername(username);
        if (existing != null) {
            AuthorUserRole.delete("id.userId", existing.id);
            UserSurveyGrant.delete("id.userId", existing.id);
            AuthorUser.delete("id", existing.id);
            AuthorUser.getEntityManager().clear();
        }
    }
}

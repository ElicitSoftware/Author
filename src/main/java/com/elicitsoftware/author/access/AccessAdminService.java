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
import com.elicitsoftware.author.access.model.AuthorUser;
import com.elicitsoftware.author.access.model.AuthorUserRole;
import com.elicitsoftware.author.access.model.UserSurveyGrant;
import com.elicitsoftware.author.i18n.Translations;
import com.elicitsoftware.author.security.AuthorRoles;
import com.elicitsoftware.author.security.AuthorizationModeConfig;
import com.elicitsoftware.author.security.CurrentUser;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * What an author administrator does with the users Author knows (UC-055) and the roles assigned
 * to them in Author (UC-056): list, add, name, deactivate, and choose roles. The counterpart of the
 * Admin console's user and role services over {@code author.users} and {@code author.user_roles}.
 * It also keeps the survey grants an author administrator gives and removes (UC-054), reading
 * {@code survey.surveys} itself: it never goes through the authoring services, so it shows every
 * survey whoever is granted on it (UC-054 BR-006) and nothing of a survey's content (BR-005).
 */
@ApplicationScoped
public class AccessAdminService {

    /** The longest username {@code author.users} holds. */
    public static final int USERNAME_MAX_LENGTH = 255;

    /** The longest first name, last name or email address {@code author.users} holds. */
    public static final int DETAIL_MAX_LENGTH = 255;

    /**
     * A user as the access screens show one.
     *
     * @param id         the user's id
     * @param username   the identity provider's principal name
     * @param firstName  the given name, or {@code null}
     * @param lastName   the family name, or {@code null}
     * @param email      the email address, or {@code null}
     * @param active     whether the user receives locally assigned roles
     * @param lastSeenAt when the user last opened a session, or {@code null} before the first
     * @param roles      the roles assigned in Author, sorted
     * @param surveys    how many surveys in the authoring database the user is granted on (UC-054)
     */
    public record UserRow(long id, String username, String firstName, String lastName, String email,
                          boolean active, OffsetDateTime lastSeenAt, Set<String> roles, int surveys) {

        /**
         * The user's name as one string.
         *
         * @return given and family name, whichever are known; empty when neither is
         */
        public String name() {
            return ((firstName == null ? "" : firstName) + " " + (lastName == null ? "" : lastName)).strip();
        }
    }

    @Inject
    EntityManager entityManager;

    /**
     * A survey as the access screens show one (UC-054 BR-005): what names it, and who is granted.
     *
     * @param surveyKey the survey's key, which a grant names it by (UC-054 BR-001)
     * @param name      the survey's name
     * @param title     the survey's title, or {@code null}
     * @param authors   the usernames of the users granted on it, sorted; empty when there are none
     */
    public record SurveyRow(UUID surveyKey, String name, String title, List<String> authors) {
    }

    @Inject
    AuthorizationModeConfig authorizationMode;

    @Inject
    CurrentUser currentUser;

    @Inject
    SurveyAccess surveyAccess;

    /**
     * Every user Author knows, by username (UC-055 step 2).
     *
     * @return the users with their locally assigned roles
     */
    @Transactional
    public List<UserRow> users() {
        List<AuthorUser> users = AuthorUser.list("order by lower(username), username");
        Map<Long, Integer> surveys = surveyCounts();
        return users.stream().map(u -> row(u, surveys.getOrDefault(u.id, 0))).toList();
    }

    /**
     * One user.
     *
     * @param id the user's id
     * @return the user, or empty when there is none
     */
    @Transactional
    public Optional<UserRow> find(long id) {
        return AuthorUser.<AuthorUser>findByIdOptional(id).map(u -> row(u, surveysOf(id).size()));
    }

    /**
     * Adds a user ahead of their first sign-in (UC-055 steps 3 and 4), active, with no role and
     * with no name or email address.
     *
     * @param username the name the identity provider will sign the person in with, kept exactly
     *                 as given but for surrounding spaces (UC-056 BR-003)
     * @return the new user's id
     * @throws AuthoringException when the username is missing, too long (UC-055 A6) or taken (A3)
     */
    @Transactional
    public long add(String username) {
        return add(username, null, null, null);
    }

    /**
     * Adds a user ahead of their first sign-in (UC-055 steps 3 and 4), active and with no role.
     *
     * @param username  the name the identity provider will sign the person in with, kept exactly
     *                  as given but for surrounding spaces (UC-056 BR-003)
     * @param firstName the given name; blank or {@code null} for none
     * @param lastName  the family name; blank or {@code null} for none
     * @param email     the email address; blank or {@code null} for none
     * @return the new user's id
     * @throws AuthoringException when the username is missing, too long (UC-055 A6) or taken
     *                            (A3), or a name or the email address is too long (A9)
     */
    @Transactional
    public long add(String username, String firstName, String lastName, String email) {
        String name = username == null ? "" : username.strip();
        if (name.isEmpty()) {
            throw new AuthoringException(Translations.get("error.access.usernameRequired"), "username");
        }
        if (name.length() > USERNAME_MAX_LENGTH) {
            throw new AuthoringException(Translations.get("error.access.usernameTooLong",
                    String.valueOf(USERNAME_MAX_LENGTH)), "username");
        }
        if (AuthorUser.findByUsername(name) != null) {
            throw new AuthoringException(Translations.get("error.access.usernameTaken", name), "username");
        }
        AuthorUser user = new AuthorUser();
        user.username = name;
        user.firstName = detail(firstName, "firstName");
        user.lastName = detail(lastName, "lastName");
        user.email = detail(email, "email");
        user.persistAndFlush();
        return user.id;
    }

    /**
     * Stores a user's name and email address as the author administrator gave them (UC-055 A8),
     * in either authorization mode. A value left blank is stored as none, which the user's next
     * sign-in fills from the identity provider (BR-007).
     *
     * @param id        the user's id
     * @param firstName the given name; blank or {@code null} for none
     * @param lastName  the family name; blank or {@code null} for none
     * @param email     the email address; blank or {@code null} for none
     * @throws AuthoringException when the user is gone, or a value is too long (UC-055 A9);
     *                            nothing is stored then
     */
    @Transactional
    public void describe(long id, String firstName, String lastName, String email) {
        AuthorUser user = AuthorUser.findById(id);
        if (user == null) {
            throw new AuthoringException(Translations.get("error.access.userGone"));
        }
        String first = detail(firstName, "firstName");
        String last = detail(lastName, "lastName");
        String mail = detail(email, "email");
        user.firstName = first;
        user.lastName = last;
        user.email = mail;
    }

    /** A name or email address as it is stored: stripped, {@code null} when blank, at most 255. */
    private static String detail(String value, String field) {
        String stripped = value == null ? "" : value.strip();
        if (stripped.length() > DETAIL_MAX_LENGTH) {
            throw new AuthoringException(Translations.get("error.access.detailTooLong",
                    String.valueOf(DETAIL_MAX_LENGTH)), field);
        }
        return stripped.isEmpty() ? null : stripped;
    }

    /**
     * Stores whether a user is active and, in the {@code DATABASE} authorization mode, which roles
     * the user holds in Author, replacing what was assigned before (UC-055 A4, UC-056 steps 1 and
     * 2). In the {@code OIDC} mode the roles are left as they are: they are not offered there
     * (UC-056 A2).
     *
     * @param id     the user's id
     * @param active whether the user is active
     * @param roles  the roles the user is to hold; anything but Author's two is refused
     * @throws AuthoringException when the user is gone, a role is not one of Author's (UC-056
     *                            BR-006), or the change would leave no author administrator
     *                            (UC-056 BR-009)
     */
    @Transactional
    public void update(long id, boolean active, Set<String> roles) {
        AuthorUser user = AuthorUser.findById(id);
        if (user == null) {
            throw new AuthoringException(Translations.get("error.access.userGone"));
        }
        Set<String> current = rolesOf(id);
        Set<String> wanted = current;
        if (authorizationMode.isDatabaseMode()) {
            wanted = roles == null ? Set.of() : new HashSet<>(roles);
            if (!AuthorRoles.ALL.containsAll(wanted)) {
                throw new AuthoringException(Translations.get("error.access.unknownRole"));
            }
            boolean administersNow = user.active && current.contains(AuthorRoles.AUTHOR_ADMIN);
            boolean administersAfter = active && wanted.contains(AuthorRoles.AUTHOR_ADMIN);
            if (administersNow && !administersAfter && otherActiveAdministrators(id) == 0) {
                throw new AuthoringException(Translations.get("error.access.lastAdministrator"));
            }
        }
        user.active = active;
        surveyAccess.forget();
        for (String role : current) {
            if (!wanted.contains(role)) {
                AuthorUserRole.deleteById(new AuthorUserRole.Key(id, role));
            }
        }
        for (String role : wanted) {
            if (!current.contains(role)) {
                new AuthorUserRole(id, role).persist();
            }
        }
    }

    /**
     * Every survey in the authoring database with its authors, in the order of the Surveys list
     * (UC-054 step 2, BR-006).
     *
     * @return the surveys; a survey nobody is granted on has no authors
     */
    @Transactional
    public List<SurveyRow> surveys() {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                        SELECT s.survey_key, s.name, s.title, u.username
                        FROM survey.surveys s
                        LEFT JOIN author.user_surveys g ON g.survey_key = s.survey_key
                        LEFT JOIN author.users u ON u.id = g.user_id
                        ORDER BY s.display_order, s.id, lower(u.username), u.username
                        """).getResultList();
        Map<UUID, SurveyRow> surveys = new LinkedHashMap<>();
        for (Object[] row : rows) {
            SurveyRow survey = surveys.computeIfAbsent((UUID) row[0],
                    key -> new SurveyRow(key, (String) row[1], (String) row[2], new ArrayList<>()));
            if (row[3] != null) {
                survey.authors().add((String) row[3]);
            }
        }
        return List.copyOf(surveys.values());
    }

    /**
     * The users granted on a survey (UC-054 step 3).
     *
     * @param surveyKey the survey's key
     * @return the ids of its authors
     */
    @Transactional
    public Set<Long> authorsOf(UUID surveyKey) {
        Set<Long> users = new HashSet<>();
        UserSurveyGrant.<UserSurveyGrant>list("id.surveyKey", surveyKey).forEach(g -> users.add(g.id.userId));
        return users;
    }

    /**
     * The surveys a user is granted on (UC-054 A4). A grant on a survey that is no longer in the
     * authoring database is not among them.
     *
     * @param userId the user's id
     * @return the keys of the user's surveys
     */
    @Transactional
    public Set<UUID> surveysOf(long userId) {
        @SuppressWarnings("unchecked")
        List<UUID> keys = entityManager.createNativeQuery("""
                        SELECT g.survey_key FROM author.user_surveys g
                        JOIN survey.surveys s ON s.survey_key = g.survey_key
                        WHERE g.user_id = :id
                        """)
                .setParameter("id", userId)
                .getResultList();
        return new HashSet<>(keys);
    }

    /**
     * Makes the given users the survey's authors (UC-054 step 4): a user without a grant gets one
     * in the signed-in administrator's name, a user left out loses theirs, and a grant that stays
     * keeps who gave it and when (BR-007).
     *
     * @param surveyKey the survey's key
     * @param userIds   the users who are to be its authors
     * @throws AuthoringException when the survey or one of the users is gone (UC-054 A5); nothing
     *                            is stored then
     */
    @Transactional
    public void setAuthors(UUID surveyKey, Set<Long> userIds) {
        requireSurvey(surveyKey);
        Set<Long> wanted = userIds == null ? Set.of() : userIds;
        for (Long userId : wanted) {
            if (AuthorUser.findById(userId) == null) {
                throw new AuthoringException(Translations.get("error.access.userGone"));
            }
        }
        Set<Long> current = authorsOf(surveyKey);
        for (Long userId : current) {
            if (!wanted.contains(userId)) {
                UserSurveyGrant.deleteById(new UserSurveyGrant.Key(userId, surveyKey));
            }
        }
        String by = currentUser.name();
        for (Long userId : wanted) {
            if (!current.contains(userId)) {
                new UserSurveyGrant(userId, surveyKey, by).persist();
            }
        }
        entityManager.flush();
        surveyAccess.forget();
    }

    /**
     * Makes the given surveys the ones a user is granted on (UC-054 A4), by the same rules as
     * {@link #setAuthors}. Grants on surveys no longer in the authoring database are left alone.
     *
     * @param userId     the user's id
     * @param surveyKeys the surveys the user is to be granted on
     * @throws AuthoringException when the user or one of the surveys is gone (UC-054 A5); nothing
     *                            is stored then
     */
    @Transactional
    public void setSurveys(long userId, Set<UUID> surveyKeys) {
        if (AuthorUser.findById(userId) == null) {
            throw new AuthoringException(Translations.get("error.access.userGone"));
        }
        Set<UUID> wanted = surveyKeys == null ? Set.of() : surveyKeys;
        wanted.forEach(this::requireSurvey);
        Set<UUID> current = surveysOf(userId);
        for (UUID surveyKey : current) {
            if (!wanted.contains(surveyKey)) {
                UserSurveyGrant.deleteById(new UserSurveyGrant.Key(userId, surveyKey));
            }
        }
        String by = currentUser.name();
        for (UUID surveyKey : wanted) {
            if (!current.contains(surveyKey)) {
                new UserSurveyGrant(userId, surveyKey, by).persist();
            }
        }
        entityManager.flush();
        surveyAccess.forget();
    }

    private void requireSurvey(UUID surveyKey) {
        Number found = (Number) entityManager.createNativeQuery(
                        "SELECT count(*) FROM survey.surveys WHERE survey_key = :key")
                .setParameter("key", surveyKey)
                .getSingleResult();
        if (found.longValue() == 0) {
            throw new AuthoringException(Translations.get("error.access.surveyGone"));
        }
    }

    /** How many surveys in the authoring database each user is granted on, by user id. */
    private Map<Long, Integer> surveyCounts() {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                        SELECT g.user_id, count(*) FROM author.user_surveys g
                        JOIN survey.surveys s ON s.survey_key = g.survey_key
                        GROUP BY g.user_id
                        """).getResultList();
        Map<Long, Integer> counts = new HashMap<>();
        rows.forEach(r -> counts.put(((Number) r[0]).longValue(), ((Number) r[1]).intValue()));
        return counts;
    }

    private UserRow row(AuthorUser user, int surveys) {
        return new UserRow(user.id, user.username, user.firstName, user.lastName, user.email,
                user.active, user.lastSeenAt, rolesOf(user.id), surveys);
    }

    private Set<String> rolesOf(long userId) {
        Set<String> roles = new TreeSet<>();
        AuthorUserRole.<AuthorUserRole>list("id.userId", userId).forEach(r -> roles.add(r.id.roleName));
        return roles;
    }

    private long otherActiveAdministrators(long exceptUserId) {
        return ((Number) entityManager.createNativeQuery("""
                        SELECT count(*) FROM author.user_roles ur
                        JOIN author.users u ON u.id = ur.user_id
                        WHERE ur.role_name = :role AND u.active = true AND u.id <> :id
                        """)
                .setParameter("role", AuthorRoles.AUTHOR_ADMIN)
                .setParameter("id", exceptUserId)
                .getSingleResult()).longValue();
    }
}

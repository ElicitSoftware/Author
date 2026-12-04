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
import com.elicitsoftware.author.i18n.Translations;
import com.elicitsoftware.author.security.AuthorRoles;
import com.elicitsoftware.author.security.AuthorizationModeConfig;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * What an author administrator does with the users Author knows (UC-055) and the roles assigned
 * to them in Author (UC-056): list, add, deactivate, and choose roles. The counterpart of the
 * Admin console's user and role services over {@code author.users} and {@code author.user_roles}.
 */
@ApplicationScoped
public class AccessAdminService {

    /** The longest username {@code author.users} holds. */
    public static final int USERNAME_MAX_LENGTH = 255;

    /**
     * A user as the access screens show one.
     *
     * @param id         the user's id
     * @param username   the identity provider's principal name
     * @param firstName  the given name the provider last sent, or {@code null}
     * @param lastName   the family name the provider last sent, or {@code null}
     * @param email      the email address the provider last sent, or {@code null}
     * @param active     whether the user receives locally assigned roles
     * @param lastSeenAt when the user last opened a session, or {@code null} before the first
     * @param roles      the roles assigned in Author, sorted
     */
    public record UserRow(long id, String username, String firstName, String lastName, String email,
                          boolean active, OffsetDateTime lastSeenAt, Set<String> roles) {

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

    @Inject
    AuthorizationModeConfig authorizationMode;

    /**
     * Every user Author knows, by username (UC-055 step 2).
     *
     * @return the users with their locally assigned roles
     */
    @Transactional
    public List<UserRow> users() {
        List<AuthorUser> users = AuthorUser.list("order by lower(username), username");
        return users.stream().map(this::row).toList();
    }

    /**
     * One user.
     *
     * @param id the user's id
     * @return the user, or empty when there is none
     */
    @Transactional
    public Optional<UserRow> find(long id) {
        return AuthorUser.<AuthorUser>findByIdOptional(id).map(this::row);
    }

    /**
     * Adds a user ahead of their first sign-in (UC-055 steps 3 and 4), active and with no role.
     *
     * @param username the name the identity provider will sign the person in with, kept exactly
     *                 as given but for surrounding spaces (UC-056 BR-003)
     * @return the new user's id
     * @throws AuthoringException when the username is missing, too long (UC-055 A6) or taken (A3)
     */
    @Transactional
    public long add(String username) {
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
        user.persistAndFlush();
        return user.id;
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

    private UserRow row(AuthorUser user) {
        return new UserRow(user.id, user.username, user.firstName, user.lastName, user.email,
                user.active, user.lastSeenAt, rolesOf(user.id));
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

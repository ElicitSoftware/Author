package com.elicitsoftware.author.access.model;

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

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.util.Objects;

/**
 * A role assigned to a user locally ({@code author.user_roles}; UC-056). The sign-in lookup reads
 * this table with a native query (see {@code UserRoleDatabaseLookup}); the entity is for
 * assigning roles and for the mapping check at every boot.
 */
@Entity
@Table(name = "user_roles", schema = "author")
public class AuthorUserRole extends PanacheEntityBase {

    @EmbeddedId
    public Key id;

    /** For JPA. */
    public AuthorUserRole() {
    }

    /**
     * Assigns a role to a user.
     *
     * @param userId   the user's id
     * @param roleName {@code elicit_author} or {@code elicit_author_admin} (UC-056 BR-006)
     */
    public AuthorUserRole(long userId, String roleName) {
        this.id = new Key(userId, roleName);
    }

    /** The (user, role) pair. */
    @Embeddable
    public static class Key implements Serializable {

        @Column(name = "user_id")
        public long userId;

        @Column(name = "role_name")
        public String roleName;

        /** For JPA. */
        public Key() {
        }

        /**
         * Names one assignment.
         *
         * @param userId   the user's id
         * @param roleName the role
         */
        public Key(long userId, String roleName) {
            this.userId = userId;
            this.roleName = roleName;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key other && userId == other.userId && Objects.equals(roleName, other.roleName);
        }

        @Override
        public int hashCode() {
            return Objects.hash(userId, roleName);
        }
    }
}

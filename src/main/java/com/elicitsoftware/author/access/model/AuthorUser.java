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
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;

/**
 * A person Author knows ({@code author.users}; UC-055): recorded when someone holding an Author
 * role first signs in, or added beforehand. {@code username} is the identity provider's principal
 * name (UC-055 BR-001). Local to the authoring database (C-029).
 */
@Entity
@Table(name = "users", schema = "author")
public class AuthorUser extends PanacheEntityBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false, unique = true)
    public String username;

    @Column(name = "first_name")
    public String firstName;

    @Column(name = "last_name")
    public String lastName;

    public String email;

    /** Whether the user receives locally assigned roles (UC-056 BR-004). */
    @Column(nullable = false)
    public boolean active = true;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    public OffsetDateTime createdAt;

    @Column(name = "last_seen_at")
    public OffsetDateTime lastSeenAt;

    /**
     * Finds a user by the provider's principal name, matched exactly (UC-056 BR-003).
     *
     * @param username the principal name
     * @return the user, or {@code null} when Author knows none by that name
     */
    public static AuthorUser findByUsername(String username) {
        return find("username", username).firstResult();
    }
}

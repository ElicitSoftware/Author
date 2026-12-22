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

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

/**
 * Records the people who use Author in {@code author.users} (UC-055): a person holding an Author
 * role is added at their first sign-in and their last-seen time refreshed at each later one.
 */
@ApplicationScoped
public class UserRegistrar {

    @Inject
    EntityManager entityManager;

    /**
     * Adds the user when Author knows none by that name, otherwise refreshes the last-seen time.
     * A name or email address that is already stored is kept, whether an earlier sign-in or an
     * author administrator put it there; the provider's value fills only what is empty (UC-055
     * BR-004, BR-007). An inactive user stays inactive (BR-005). One statement, so two sessions
     * opening at once cannot add the same user twice.
     *
     * @param username  the provider's principal name (UC-055 BR-001)
     * @param firstName the given name, or {@code null} when the provider sent none
     * @param lastName  the family name, or {@code null} when the provider sent none
     * @param email     the email address, or {@code null} when the provider sent none
     */
    @Transactional
    public void recordSignIn(String username, String firstName, String lastName, String email) {
        entityManager.createNativeQuery("""
                        INSERT INTO author.users (username, first_name, last_name, email, last_seen_at)
                        VALUES (:username, :firstName, :lastName, :email, now())
                        ON CONFLICT (username) DO UPDATE SET
                            first_name = COALESCE(NULLIF(btrim(author.users.first_name), ''), EXCLUDED.first_name),
                            last_name = COALESCE(NULLIF(btrim(author.users.last_name), ''), EXCLUDED.last_name),
                            email = COALESCE(NULLIF(btrim(author.users.email), ''), EXCLUDED.email),
                            last_seen_at = now()
                        """)
                .setParameter("username", username)
                .setParameter("firstName", blankToNull(firstName))
                .setParameter("lastName", blankToNull(lastName))
                .setParameter("email", blankToNull(email))
                .executeUpdate();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}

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
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * A user's grant on one survey ({@code author.user_surveys}), named by the survey's element key
 * and carrying no foreign key into the {@code survey} schema. Mapped so the table is checked at
 * every boot; nothing reads or writes it until the access screens arrive (#96).
 */
@Entity
@Table(name = "user_surveys", schema = "author")
public class UserSurveyGrant extends PanacheEntityBase {

    @EmbeddedId
    public Key id;

    @Column(name = "granted_by", nullable = false)
    public String grantedBy;

    @Column(name = "granted_at", nullable = false, insertable = false, updatable = false)
    public OffsetDateTime grantedAt;

    /** The (user, survey) pair. */
    @Embeddable
    public static class Key implements Serializable {

        @Column(name = "user_id")
        public long userId;

        @Column(name = "survey_key")
        public UUID surveyKey;

        /** For JPA. */
        public Key() {
        }

        /**
         * Names one grant.
         *
         * @param userId    the user's id
         * @param surveyKey the survey's element key
         */
        public Key(long userId, UUID surveyKey) {
            this.userId = userId;
            this.surveyKey = surveyKey;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key other && userId == other.userId && Objects.equals(surveyKey, other.surveyKey);
        }

        @Override
        public int hashCode() {
            return Objects.hash(userId, surveyKey);
        }
    }
}

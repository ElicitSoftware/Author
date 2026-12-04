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

import com.elicitsoftware.author.security.AuthorRoles;
import com.elicitsoftware.author.security.AuthorizationModeConfig;
import io.quarkus.logging.Log;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.Optional;

/**
 * Names the first author administrator in {@code DATABASE} authorization mode (UC-056 A4, A5,
 * BR-007). Without it nobody could hold {@code elicit_author_admin} at a site whose identity
 * provider sends no Elicit role, because the role is assigned by someone who already holds it.
 */
@ApplicationScoped
public class BootstrapAdmin {

    /** The environment variable the packaged configuration reads the setting from. */
    static final String VARIABLE = "ELICIT_AUTHOR_BOOTSTRAP_ADMIN";

    @Inject
    EntityManager entityManager;

    @Inject
    AuthorizationModeConfig authorizationMode;

    @ConfigProperty(name = "elicit.author.bootstrap-admin")
    Optional<String> configured;

    void onStart(@Observes StartupEvent event) {
        apply(configured.map(String::trim).filter(name -> !name.isEmpty()).orElse(null));
    }

    /**
     * Applies the setting: in {@code DATABASE} mode, while no active user holds
     * {@code elicit_author_admin}, the named user is added when unknown, made active and given
     * the role. With an administrator already there, or in {@code OIDC} mode, nothing changes.
     *
     * @param username the configured first administrator, or {@code null} when none is named
     * @return whether the role was given
     */
    @Transactional
    public boolean apply(String username) {
        if (!authorizationMode.isDatabaseMode()) {
            if (username != null) {
                Log.infof("%s is set but elicit.authorization.mode is OIDC; it is ignored", VARIABLE);
            }
            return false;
        }
        long administrators = ((Number) entityManager.createNativeQuery("""
                        SELECT count(*) FROM author.user_roles ur
                        JOIN author.users u ON u.id = ur.user_id
                        WHERE ur.role_name = :role AND u.active = true
                        """)
                .setParameter("role", AuthorRoles.AUTHOR_ADMIN)
                .getSingleResult()).longValue();
        if (administrators > 0) {
            return false;
        }
        if (username == null) {
            Log.warnf("elicit.authorization.mode is DATABASE and no active user holds %s: nobody can "
                    + "administer Author. Name the first administrator in %s and restart.",
                    AuthorRoles.AUTHOR_ADMIN, VARIABLE);
            return false;
        }
        entityManager.createNativeQuery("""
                        INSERT INTO author.users (username) VALUES (:username)
                        ON CONFLICT (username) DO UPDATE SET active = true
                        """)
                .setParameter("username", username)
                .executeUpdate();
        entityManager.createNativeQuery("""
                        INSERT INTO author.user_roles (user_id, role_name)
                        SELECT id, :role FROM author.users WHERE username = :username
                        ON CONFLICT DO NOTHING
                        """)
                .setParameter("role", AuthorRoles.AUTHOR_ADMIN)
                .setParameter("username", username)
                .executeUpdate();
        Log.infof("%s: %s is now an author administrator", VARIABLE, username);
        return true;
    }
}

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
import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinServiceInitListener;
import com.vaadin.flow.server.VaadinSession;
import io.quarkus.logging.Log;
import io.quarkus.oidc.IdToken;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import org.eclipse.microprofile.jwt.JsonWebToken;

/**
 * Records the signed-in user once per Vaadin session, when the session opens its first page
 * (UC-055 BR-003). Only a holder of an Author role is recorded (BR-002), and a failure is logged
 * and never stops the page from opening (BR-006).
 */
@ApplicationScoped
public class UserRegistrationInitializer implements VaadinServiceInitListener {

    /** Session attribute set once the session's user has been recorded. */
    static final String RECORDED_ATTRIBUTE = UserRegistrationInitializer.class.getName() + ".recorded";

    @Inject
    SecurityIdentity identity;

    @Inject
    @IdToken
    Instance<JsonWebToken> idToken;

    @Inject
    UserRegistrar registrar;

    @Override
    public void serviceInit(@Observes ServiceInitEvent event) {
        event.getSource().addUIInitListener(uiEvent -> recordOnce(uiEvent.getUI().getSession()));
    }

    void recordOnce(VaadinSession session) {
        if (session.getAttribute(RECORDED_ATTRIBUTE) != null) {
            return;
        }
        try {
            if (identity.isAnonymous() || identity.getRoles().stream().noneMatch(AuthorRoles.ALL::contains)) {
                return;
            }
            registrar.recordSignIn(identity.getPrincipal().getName(),
                    claim("given_name"), claim("family_name"), claim("email"));
            session.setAttribute(RECORDED_ATTRIBUTE, Boolean.TRUE);
        } catch (RuntimeException e) {
            Log.warnf(e, "Could not record the signed-in user in author.users; the session continues");
        }
    }

    /** A claim of the ID token, or {@code null} when there is no token or it carries none. */
    private String claim(String name) {
        try {
            if (!idToken.isResolvable()) {
                return null;
            }
            Object value = idToken.get().getClaim(name);
            return value == null ? null : value.toString();
        } catch (RuntimeException e) {
            return null;
        }
    }
}

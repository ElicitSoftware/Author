package com.elicitsoftware.author.flow;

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

import com.elicitsoftware.author.flow.access.AccessUsersView;
import com.elicitsoftware.author.security.AuthorRoles;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.inject.Inject;
import com.vaadin.flow.router.AccessDeniedException;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.ErrorParameter;
import com.vaadin.flow.router.HasErrorParameter;
import jakarta.annotation.security.PermitAll;

/**
 * Overrides Vaadin's built-in {@code RouteAccessDeniedError} so that when
 * {@link com.vaadin.flow.server.auth.NavigationAccessControl} denies an
 * authenticated user access to a {@code @RolesAllowed}-guarded view, the
 * user sees the existing "Access Restricted" UI (from {@link UnauthorizedView})
 * instead of Vaadin's default reroute to a generic 404 page.
 * <p>
 * {@code @PermitAll} is declared explicitly here rather than relying on Vaadin's
 * {@code AccessAnnotationChecker} walking up to the inherited annotation on
 * {@link UnauthorizedView} - correct either way today, but an explicit annotation keeps
 * this view reachable even if {@code UnauthorizedView}'s own annotation ever changes.
 * <p>
 * Someone holding only {@code elicit_author_admin} is forwarded to the user list instead
 * (UC-002 A4).
 */
@PermitAll
public class AccessDeniedErrorView extends UnauthorizedView
        implements HasErrorParameter<AccessDeniedException> {

    /** The signed-in identity; null when the view is built outside CDI. */
    @Inject
    SecurityIdentity identity;

    /** Creates the view, delegating to {@link UnauthorizedView}'s default layout. */
    public AccessDeniedErrorView() {
    }

    @Override
    public int setErrorParameter(BeforeEnterEvent event, ErrorParameter<AccessDeniedException> parameter) {
        // UC-002 A4: an author administrator without the authoring role has somewhere to go -- the
        // user list, where that role is given -- rather than a page that only offers sign-out.
        if (event != null && identity != null
                && identity.hasRole(AuthorRoles.AUTHOR_ADMIN) && !identity.hasRole(AuthorRoles.AUTHOR)
                && event.getNavigationTarget() != AccessUsersView.class) {
            event.forwardTo(AccessUsersView.class);
            return 302;
        }
        return 403;
    }
}

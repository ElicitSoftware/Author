package com.elicitsoftware.author.flow.access;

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

import com.elicitsoftware.author.access.AccessAdminService;
import com.elicitsoftware.author.access.AccessAdminService.UserRow;
import com.elicitsoftware.author.flow.MainLayout;
import com.elicitsoftware.author.security.AuthorRoles;
import com.elicitsoftware.author.security.AuthorizationModeConfig;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteParameters;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;

/**
 * The users Author knows (UC-055): everyone who signed in holding an Author role and everyone an
 * author administrator added. In the {@code DATABASE} authorization mode it also shows the roles
 * assigned in Author (UC-056), and for each user how many surveys the user is granted on (UC-054).
 * Opening a user leads to {@link AccessUserView}.
 */
@Route(value = "access/users", layout = MainLayout.class)
@RolesAllowed(AuthorRoles.AUTHOR_ADMIN)
public class AccessUsersView extends VerticalLayout implements HasDynamicTitle, BeforeEnterObserver {

    static final String GRID_ID = "access-users";

    @Inject
    AccessAdminService access;

    @Inject
    AuthorizationModeConfig authorizationMode;

    final Grid<UserRow> grid = new Grid<>();
    final Button addUser = new Button();

    /** Creates the page's layout; its content is added once the injected services are available. */
    public AccessUsersView() {
        setWidthFull();
        setPadding(true);
    }

    @PostConstruct
    void init() {
        boolean databaseMode = authorizationMode.isDatabaseMode();
        add(new H3(getTranslation("accessUsersView.title")));
        add(new Paragraph(getTranslation(databaseMode ? "accessUsersView.intro.database" : "accessUsersView.intro.oidc")));

        addUser.setText(getTranslation("accessUsersView.add"));
        addUser.setIcon(VaadinIcon.PLUS.create());
        addUser.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        addUser.addClickListener(e -> getUI().ifPresent(ui -> ui.navigate(AccessUserView.class)));
        add(addUser);

        DateTimeFormatter seen = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                .withLocale(getLocale()).withZone(ZoneId.systemDefault());
        grid.setId(GRID_ID);
        grid.addColumn(UserRow::username).setHeader(getTranslation("accessUsersView.grid.username")).setAutoWidth(true);
        grid.addColumn(UserRow::name).setHeader(getTranslation("accessUsersView.grid.name")).setAutoWidth(true);
        grid.addColumn(u -> u.email() == null ? "" : u.email()).setHeader(getTranslation("accessUsersView.grid.email")).setAutoWidth(true);
        grid.addColumn(u -> getTranslation(u.active() ? "accessUsersView.active.yes" : "accessUsersView.active.no"))
                .setHeader(getTranslation("accessUsersView.grid.active")).setAutoWidth(true);
        grid.addColumn(u -> u.lastSeenAt() == null ? getTranslation("accessUsersView.lastSeen.never") : seen.format(u.lastSeenAt()))
                .setHeader(getTranslation("accessUsersView.grid.lastSeen")).setAutoWidth(true);
        grid.addColumn(UserRow::surveys).setHeader(getTranslation("accessUsersView.grid.surveys")).setAutoWidth(true);
        if (databaseMode) {
            grid.addColumn(u -> String.join(", ", u.roles()))
                    .setHeader(getTranslation("accessUsersView.grid.roles")).setFlexGrow(1);
        }
        grid.addThemeVariants(GridVariant.LUMO_COMPACT);
        grid.setAllRowsVisible(true);
        grid.addItemClickListener(e -> open(e.getItem()));
        add(grid);
    }

    /**
     * Reads the users every time the page is entered, so coming back to it -- after saving a user,
     * or by the forward that takes an author administrator here (UC-002 A4) -- shows them as they
     * are now (UC-055 step 2).
     */
    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        grid.setItems(access.users());
    }

    private void open(UserRow user) {
        getUI().ifPresent(ui -> ui.navigate(AccessUserView.class,
                new RouteParameters(AccessUserView.USER_ID, String.valueOf(user.id()))));
    }

    @Override
    public String getPageTitle() {
        return getTranslation("accessUsersView.pageTitle");
    }
}

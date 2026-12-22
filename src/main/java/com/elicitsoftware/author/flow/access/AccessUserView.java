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

import com.elicitsoftware.author.AuthoringException;
import com.elicitsoftware.author.access.AccessAdminService;
import com.elicitsoftware.author.access.AccessAdminService.SurveyRow;
import com.elicitsoftware.author.access.AccessAdminService.UserRow;
import com.elicitsoftware.author.flow.MainLayout;
import com.elicitsoftware.author.security.AuthorRoles;
import com.elicitsoftware.author.security.AuthorizationModeConfig;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.checkbox.CheckboxGroup;
import com.vaadin.flow.component.checkbox.CheckboxGroupVariant;
import com.vaadin.flow.component.combobox.MultiSelectComboBox;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * One user (UC-055, UC-056): add a user by username ahead of their first sign-in, or open one to
 * say whether the user is active and, in the {@code DATABASE} authorization mode, which of
 * Author's two roles the user holds. The counterpart of the Admin console's Edit User screen;
 * the roles are a multiple choice here because neither includes the other (UC-056 BR-005). The
 * surveys the user is granted on are chosen here too (UC-054 A4).
 */
@Route(value = "access/user/:" + AccessUserView.USER_ID + "?", layout = MainLayout.class)
@RolesAllowed(AuthorRoles.AUTHOR_ADMIN)
public class AccessUserView extends VerticalLayout implements BeforeEnterObserver, HasDynamicTitle {

    /** Route parameter: the user's id; absent when adding a user. */
    public static final String USER_ID = "userId";

    @Inject
    AccessAdminService access;

    @Inject
    AuthorizationModeConfig authorizationMode;

    final H3 title = new H3();
    final TextField username = new TextField();
    final Paragraph detailsInfo = new Paragraph();
    final TextField firstName = new TextField();
    final TextField lastName = new TextField();
    final EmailField email = new EmailField();
    final Checkbox active = new Checkbox();
    final CheckboxGroup<String> roles = new CheckboxGroup<>();
    final VerticalLayout roleSection = new VerticalLayout();
    final Paragraph rolesElsewhere = new Paragraph();
    final MultiSelectComboBox<SurveyRow> surveys = new MultiSelectComboBox<>();
    final Button save = new Button();
    final Button cancel = new Button();

    /** The user being edited, or {@code null} while adding one. */
    private Long userId;

    /** Creates the form; it is filled when the route is entered. */
    public AccessUserView() {
        setWidthFull();
        setPadding(true);

        username.setLabel(getTranslation("accessUserView.username"));
        username.setHelperText(getTranslation("accessUserView.username.helper"));
        username.setMaxLength(AccessAdminService.USERNAME_MAX_LENGTH);
        username.setRequiredIndicatorVisible(true);
        username.setWidth("28em");
        // UC-055 BR-007: optional, and what is typed here is kept over what the provider sends.
        detailsInfo.setText(getTranslation("accessUserView.details.info"));
        firstName.setLabel(getTranslation("accessUserView.firstName"));
        firstName.setMaxLength(AccessAdminService.DETAIL_MAX_LENGTH);
        firstName.setWidth("28em");
        lastName.setLabel(getTranslation("accessUserView.lastName"));
        lastName.setMaxLength(AccessAdminService.DETAIL_MAX_LENGTH);
        lastName.setWidth("28em");
        email.setLabel(getTranslation("accessUserView.email"));
        email.setMaxLength(AccessAdminService.DETAIL_MAX_LENGTH);
        email.setI18n(new EmailField.EmailFieldI18n()
                .setPatternErrorMessage(getTranslation("accessUserView.email.invalid")));
        email.setWidth("28em");
        active.setLabel(getTranslation("accessUserView.active"));
        active.setHelperText(getTranslation("accessUserView.active.helper"));

        roles.setLabel(getTranslation("accessUserView.roles"));
        roles.setItems(List.of(AuthorRoles.AUTHOR, AuthorRoles.AUTHOR_ADMIN));
        roles.addThemeVariants(CheckboxGroupVariant.LUMO_VERTICAL);
        roleSection.add(new H4(getTranslation("accessUserView.roles.heading")),
                new Paragraph(getTranslation("accessUserView.roles.info")), roles);
        roleSection.setPadding(false);
        rolesElsewhere.setText(getTranslation("accessUserView.roles.oidc"));

        surveys.setLabel(getTranslation("accessUserView.surveys"));
        surveys.setHelperText(getTranslation("accessUserView.surveys.helper"));
        surveys.setItemLabelGenerator(SurveyRow::name);
        surveys.setWidth("28em");
        // The chosen surveys are shown by name, which is authored content.
        surveys.getElement().setAttribute("data-i18n-content", "");

        save.setText(getTranslation("common.save"));
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        save.addClickListener(e -> save());
        cancel.setText(getTranslation("common.cancel"));
        cancel.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        cancel.addClickListener(e -> backToList());

        add(title, username, detailsInfo, firstName, lastName, email, active, roleSection, rolesElsewhere, surveys,
                new HorizontalLayout(save, cancel));
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        boolean databaseMode = authorizationMode.isDatabaseMode();
        roleSection.setVisible(databaseMode);
        rolesElsewhere.setVisible(!databaseMode);

        List<SurveyRow> everySurvey = access.surveys();
        surveys.setItems(everySurvey);

        Optional<String> id = event.getRouteParameters().get(USER_ID);
        if (id.isEmpty()) {
            userId = null;
            title.setText(getTranslation("accessUserView.title.new"));
            active.setValue(true);
            return;
        }
        Optional<UserRow> found = parse(id.get()).flatMap(access::find);
        if (found.isEmpty()) {
            Notification.show(getTranslation("error.access.userGone"));
            event.forwardTo(AccessUsersView.class);
            return;
        }
        UserRow user = found.get();
        userId = user.id();
        title.setText(getTranslation("accessUserView.title.edit"));
        // UC-055 BR-008: roles and grants hang on the username, so it is fixed once added.
        username.setValue(user.username());
        username.setReadOnly(true);
        username.setHelperText(null);
        firstName.setValue(user.firstName() == null ? "" : user.firstName());
        lastName.setValue(user.lastName() == null ? "" : user.lastName());
        email.setValue(user.email() == null ? "" : user.email());
        active.setValue(user.active());
        roles.setValue(user.roles());
        Set<UUID> granted = access.surveysOf(user.id());
        surveys.setValue(everySurvey.stream().filter(s -> granted.contains(s.surveyKey())).collect(Collectors.toSet()));
    }

    private static Optional<Long> parse(String id) {
        try {
            return Optional.of(Long.parseLong(id));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    void save() {
        username.setInvalid(false);
        firstName.setInvalid(false);
        lastName.setInvalid(false);
        if (email.isInvalid()) {
            // Not an email address: the field says so, and nothing is stored.
            email.focus();
            return;
        }
        try {
            long id;
            if (userId != null) {
                id = userId;
                access.describe(id, firstName.getValue(), lastName.getValue(), email.getValue());
            } else {
                id = access.add(username.getValue(), firstName.getValue(), lastName.getValue(), email.getValue());
            }
            userId = id;
            access.update(id, active.getValue(), roles.getValue());
            // UC-054 A4: the surveys this user is granted on.
            access.setSurveys(id, surveys.getValue().stream().map(SurveyRow::surveyKey).collect(Collectors.toSet()));
        } catch (AuthoringException e) {
            if (e.field() != null) {
                switch (e.field()) {
                    case "username" -> mark(username, e.getMessage());
                    case "firstName" -> mark(firstName, e.getMessage());
                    case "lastName" -> mark(lastName, e.getMessage());
                    case "email" -> {
                        email.setInvalid(true);
                        email.setErrorMessage(e.getMessage());
                    }
                    default -> { }
                }
            }
            Notification.show(e.getMessage(), 6000, Notification.Position.MIDDLE)
                    .addThemeVariants(NotificationVariant.LUMO_ERROR);
            return;
        }
        Notification.show(getTranslation("accessUserView.saved")).addThemeVariants(NotificationVariant.LUMO_SUCCESS);
        backToList();
    }

    private static void mark(TextField field, String message) {
        field.setInvalid(true);
        field.setErrorMessage(message);
    }

    private void backToList() {
        getUI().ifPresent(ui -> ui.navigate(AccessUsersView.class));
    }

    @Override
    public String getPageTitle() {
        return getTranslation(userId == null ? "accessUserView.pageTitle.new" : "accessUserView.pageTitle.edit");
    }
}

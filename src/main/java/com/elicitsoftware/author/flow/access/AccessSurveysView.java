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
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.MultiSelectComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Every survey in the authoring database with the authors granted on it (UC-054). Opening a
 * survey chooses its authors among the users Author knows; a filter leaves only the surveys
 * nobody is granted on (A1). The page shows what names a survey and leads into none (BR-005).
 */
@Route(value = "access/surveys", layout = MainLayout.class)
@RolesAllowed(AuthorRoles.AUTHOR_ADMIN)
public class AccessSurveysView extends VerticalLayout implements HasDynamicTitle, BeforeEnterObserver {

    static final String GRID_ID = "access-surveys";

    @Inject
    AccessAdminService access;

    final Grid<SurveyRow> grid = new Grid<>();
    final Checkbox onlyUnassigned = new Checkbox();

    final Dialog dialog = new Dialog();
    final MultiSelectComboBox<UserRow> authors = new MultiSelectComboBox<>();
    final Button saveAuthors = new Button();
    final Button cancelAuthors = new Button();

    /** The survey whose authors the dialog is choosing. */
    private SurveyRow editing;

    /** Creates the page; the surveys are read when the route is entered. */
    public AccessSurveysView() {
        setWidthFull();
        setPadding(true);
        add(new H3(getTranslation("accessSurveysView.title")));
        add(new Paragraph(getTranslation("accessSurveysView.intro")));

        onlyUnassigned.setLabel(getTranslation("accessSurveysView.onlyUnassigned"));
        onlyUnassigned.addValueChangeListener(e -> refresh());
        add(onlyUnassigned);

        grid.setId(GRID_ID);
        grid.addColumn(SurveyRow::name).setHeader(getTranslation("accessSurveysView.grid.name")).setAutoWidth(true);
        grid.addColumn(s -> s.title() == null ? "" : s.title())
                .setHeader(getTranslation("accessSurveysView.grid.title")).setAutoWidth(true);
        grid.addColumn(this::authorsText).setHeader(getTranslation("accessSurveysView.grid.authors")).setFlexGrow(1);
        grid.addThemeVariants(GridVariant.LUMO_COMPACT);
        grid.setAllRowsVisible(true);
        grid.addItemClickListener(e -> openAuthors(e.getItem()));
        add(grid);

        authors.setLabel(getTranslation("accessSurveysView.dialog.authors"));
        authors.setHelperText(getTranslation("accessSurveysView.dialog.helper"));
        authors.setItemLabelGenerator(this::userLabel);
        authors.setWidth("28em");
        saveAuthors.setText(getTranslation("common.save"));
        saveAuthors.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        saveAuthors.addClickListener(e -> saveAuthors());
        cancelAuthors.setText(getTranslation("common.cancel"));
        cancelAuthors.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        cancelAuthors.addClickListener(e -> dialog.close());
        dialog.add(authors);
        dialog.getFooter().add(cancelAuthors, saveAuthors);
        // The heading carries the survey's name, which is authored content.
        dialog.getElement().setAttribute("data-i18n-content", "");
    }

    /** Reads the surveys every time the page is entered (UC-054 step 2). */
    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        refresh();
    }

    private void refresh() {
        List<SurveyRow> surveys = access.surveys();
        // UC-054 A1: the surveys nobody is granted on.
        grid.setItems(onlyUnassigned.getValue()
                ? surveys.stream().filter(s -> s.authors().isEmpty()).toList()
                : surveys);
    }

    private String authorsText(SurveyRow survey) {
        return survey.authors().isEmpty()
                ? getTranslation("accessSurveysView.noAuthors")
                : String.join(", ", survey.authors());
    }

    private String userLabel(UserRow user) {
        String named = user.name().isEmpty()
                ? user.username()
                : getTranslation("accessSurveysView.user.named", user.username(), user.name());
        return user.active() ? named : getTranslation("accessSurveysView.user.inactive", named);
    }

    /**
     * Opens the survey's authors for choosing (UC-054 step 3).
     *
     * @param survey the survey
     */
    void openAuthors(SurveyRow survey) {
        editing = survey;
        List<UserRow> users = access.users();
        Set<Long> granted = access.authorsOf(survey.surveyKey());
        authors.setItems(users);
        authors.setValue(users.stream().filter(u -> granted.contains(u.id())).collect(Collectors.toSet()));
        dialog.setHeaderTitle(getTranslation("accessSurveysView.dialog.title", survey.name()));
        dialog.open();
    }

    private void saveAuthors() {
        try {
            access.setAuthors(editing.surveyKey(),
                    authors.getValue().stream().map(UserRow::id).collect(Collectors.toSet()));
            Notification.show(getTranslation("accessSurveysView.saved"))
                    .addThemeVariants(NotificationVariant.LUMO_SUCCESS);
        } catch (AuthoringException e) {
            // UC-054 A5: the survey or a user is gone; nothing was stored.
            Notification.show(e.getMessage(), 6000, Notification.Position.MIDDLE)
                    .addThemeVariants(NotificationVariant.LUMO_ERROR);
        }
        dialog.close();
        refresh();
    }

    @Override
    public String getPageTitle() {
        return getTranslation("accessSurveysView.pageTitle");
    }
}

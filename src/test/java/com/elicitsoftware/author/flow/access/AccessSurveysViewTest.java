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
import com.elicitsoftware.author.access.AccessAdminService.SurveyRow;
import com.elicitsoftware.author.access.AccessAdminService.UserRow;
import com.elicitsoftware.author.survey.SurveyService;
import com.elicitsoftware.model.Survey;
import com.elicitsoftware.test.AuthorUsers;
import com.elicitsoftware.test.PostgresTestResource;
import com.vaadin.browserless.quarkus.QuarkusBrowserlessTest;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** UC-054: the Access pages that show and change who is granted which survey. */
@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class AccessSurveysViewTest extends QuarkusBrowserlessTest {

    @Inject
    SurveyService surveys;

    @Inject
    AccessAdminService access;

    private Survey newSurvey() {
        Survey draft = new Survey();
        draft.name = "AccessView " + UUID.randomUUID();
        draft.title = "Access view";
        return surveys.create(draft);
    }

    private static SurveyRow row(AccessSurveysView view, UUID surveyKey) {
        return view.grid.getGenericDataView().getItems().filter(s -> s.surveyKey().equals(surveyKey))
                .findFirst().orElse(null);
    }

    /** UC-054 step 2, A1: every survey with its authors, and the filter for those with none. */
    @Test
    @TestSecurity(user = "surveysview.admin", roles = {"elicit_author_admin", "elicit_author"})
    void listShowsEverySurveyAndFiltersThoseWithNoAuthors() {
        Survey granted = newSurvey();
        Survey orphan = newSurvey();
        access.setAuthors(orphan.surveyKey, Set.of());

        AccessSurveysView view = navigate(AccessSurveysView.class);
        assertEquals(List.of("surveysview.admin"), row(view, granted.surveyKey).authors());
        assertTrue(row(view, orphan.surveyKey).authors().isEmpty());

        test(view.onlyUnassigned).click();
        assertNull(row(view, granted.surveyKey), "a survey with an author is filtered out");
        assertNotNull(row(view, orphan.surveyKey));
    }

    /** UC-054 steps 3 to 5: choosing a survey's authors stores the grants and refreshes the list. */
    @Test
    @TestSecurity(user = "surveysview.admin", roles = {"elicit_author_admin", "elicit_author"})
    void choosingAuthorsStoresTheGrants() {
        AuthorUsers.put("surveysview.second", true);
        Survey survey = newSurvey();
        AccessSurveysView view = navigate(AccessSurveysView.class);

        view.openAuthors(row(view, survey.surveyKey));
        assertTrue(view.dialog.isOpened());
        assertEquals(Set.of("surveysview.admin"),
                view.authors.getValue().stream().map(UserRow::username).collect(Collectors.toSet()),
                "the dialog opens on the current authors");
        UserRow second = view.authors.getGenericDataView().getItems()
                .filter(u -> u.username().equals("surveysview.second")).findFirst().orElseThrow();
        view.authors.setValue(Set.of(second));
        view.saveAuthors.click();

        assertFalse(view.dialog.isOpened());
        assertEquals(List.of("surveysview.second"), row(view, survey.surveyKey).authors());
        assertEquals("surveysview.admin", AuthorUsers.grant("surveysview.second", survey.surveyKey).grantedBy);
        assertNull(AuthorUsers.grant("surveysview.admin", survey.surveyKey));
    }

    /** UC-054 A6: closing the dialog changes nothing. */
    @Test
    @TestSecurity(user = "surveysview.admin", roles = {"elicit_author_admin", "elicit_author"})
    void cancellingChangesNothing() {
        Survey survey = newSurvey();
        AccessSurveysView view = navigate(AccessSurveysView.class);
        view.openAuthors(row(view, survey.surveyKey));
        view.authors.setValue(Set.of());
        view.cancelAuthors.click();
        assertNotNull(AuthorUsers.grant("surveysview.admin", survey.surveyKey));
    }

    /** UC-054 A4: a user's page shows the user's surveys and saves a changed choice. */
    @Test
    @TestSecurity(user = "surveysview.admin", roles = {"elicit_author_admin", "elicit_author"})
    void aUsersSurveysAreChosenOnTheUserPage() {
        AuthorUsers.put("surveysview.user", true);
        Survey survey = newSurvey();
        AccessUserView form = navigate(AccessUserView.class,
                Map.of(AccessUserView.USER_ID, String.valueOf(AuthorUsers.find("surveysview.user").id)));
        assertTrue(form.surveys.getValue().isEmpty());

        SurveyRow offered = form.surveys.getGenericDataView().getItems()
                .filter(s -> s.surveyKey().equals(survey.surveyKey)).findFirst().orElseThrow();
        form.surveys.setValue(Set.of(offered));
        test(form.save).click();

        assertNotNull(AuthorUsers.grant("surveysview.user", survey.surveyKey));
        AccessUsersView list = find(AccessUsersView.class).single();
        assertEquals(1, list.grid.getGenericDataView().getItems()
                .filter(u -> u.username().equals("surveysview.user")).findFirst().orElseThrow().surveys());
    }

    /** UC-054 BR-003: the page is the author administrator's; an author is turned away. */
    @Test
    @TestSecurity(user = "surveysview.author", roles = {"elicit_author"})
    void anAuthorCannotOpenThePage() {
        navigate("access/surveys", com.elicitsoftware.author.flow.AccessDeniedErrorView.class);
    }
}

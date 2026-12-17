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

import com.elicitsoftware.author.flow.actions.PostSurveyActionsView;
import com.elicitsoftware.author.flow.designer.SurveyDesignerView;
import com.elicitsoftware.author.flow.reporting.ReportingView;
import com.elicitsoftware.author.flow.reports.ReportsView;
import com.elicitsoftware.author.flow.translations.TranslationsView;
import com.elicitsoftware.model.Survey;
import com.elicitsoftware.test.PostgresTestResource;
import com.vaadin.browserless.quarkus.QuarkusBrowserlessTest;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * UC-028 BR-006: every page that works on one survey offers Preview in Survey, the same link, at
 * the end of the row it sits in; UC-028 A2: it is hidden without a preview address.
 */
@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class PreviewInSurveyLinkTest extends QuarkusBrowserlessTest {

    /** The six pages that work on one survey (UC-028 BR-006). */
    private static final List<Class<? extends Component>> PAGES = List.of(
            SurveyEditorView.class, SurveyDesignerView.class, ReportingView.class, ReportsView.class,
            PostSurveyActionsView.class, TranslationsView.class);

    /** Every Preview in Survey link in the component tree under {@code root}. */
    private static List<PreviewInSurveyLink> linksIn(Component root) {
        return Stream.concat(Stream.of(root), root.getChildren().flatMap(c -> linksIn(c).stream()))
                .filter(PreviewInSurveyLink.class::isInstance).map(PreviewInSurveyLink.class::cast)
                .distinct().toList();
    }

    @Test
    @TestSecurity(user = "preview.author", roles = {"elicit_author"})
    void everyPageOfASurveyOffersThePreviewAtTheEndOfItsToolbar() {
        Survey survey = Survey.find("name", "AuthorFixture").firstResult();
        for (Class<? extends Component> pageClass : PAGES) {
            Component view = navigate(pageClass, Map.of(SurveyEditorView.SURVEY_ID, String.valueOf(survey.id)));
            String page = pageClass.getSimpleName();
            List<PreviewInSurveyLink> links = linksIn(view);
            assertEquals(1, links.size(), page + ": one Preview in Survey link");
            PreviewInSurveyLink link = links.get(0);
            assertTrue(link.isVisible(), page + ": the test profile sets author.preview.survey.url");
            // UC-028 BR-004: the link leads to Author, which issues the preview when it is followed.
            assertEquals("api/preview/" + survey.id, link.getHref(), page);
            assertEquals("_blank", link.getTarget().orElse(""), page + ": opens in a new tab");
            assertEquals("noopener", link.getElement().getAttribute("rel"), page);
            assertTrue(link.getElement().getText().isEmpty() && link.getElement().getTextRecursively().contains("Preview in Survey"),
                    page + ": the label is in the link's own span");
            // The same place on every page: the last component of the row that holds it.
            HorizontalLayout row = assertInstanceOf(HorizontalLayout.class, link.getParent().orElseThrow(), page);
            assertEquals(row.getComponentCount() - 1, row.indexOf(link), page + ": at the end of its row");
        }
    }

    @Test
    @TestSecurity(user = "preview.author", roles = {"elicit_author"})
    void isHiddenWithoutAPreviewAddress() {
        PreviewInSurveyLink link = new PreviewInSurveyLink();
        assertFalse(link.isVisible(), "hidden until a page shows it");
        link.show(7, false);
        assertFalse(link.isVisible(), "UC-028 A2: no preview address, no link");
        link.show(7, true);
        assertTrue(link.isVisible());
        assertEquals("api/preview/7", link.getHref());
    }
}

package com.elicitsoftware.author.flow.translations;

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

import com.elicitsoftware.author.flow.SurveyEditorView;
import com.elicitsoftware.author.survey.ListService;
import com.elicitsoftware.author.survey.ListService.OptionDraft;
import com.elicitsoftware.author.survey.SurveyService;
import com.elicitsoftware.author.survey.TranslationHandoff;
import com.elicitsoftware.author.survey.TranslationService.Row;
import com.elicitsoftware.author.survey.TranslationService.Status;
import com.elicitsoftware.model.SelectGroup;
import com.elicitsoftware.model.Survey;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.elicitsoftware.test.PostgresTestResource;
import com.vaadin.browserless.quarkus.QuarkusBrowserlessTest;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import io.quarkus.test.TestTransaction;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * UC-043 step 2 on the Translations page: the picker offers languages the survey does not publish
 * yet, and choosing one publishes it (UC-044 step 4).
 */
@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class TranslationsViewTest extends QuarkusBrowserlessTest {

    @Inject
    SurveyService surveys;

    @Inject
    TranslationHandoff handoff;

    @Inject
    ListService lists;

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private Survey survey(String contentLanguages) {
        Survey bean = new Survey();
        bean.name = "TV " + UUID.randomUUID();
        bean.title = "Translations view fixture";
        bean.description = "Something for the grid to list.";
        bean.contentLanguages = contentLanguages;
        return surveys.create(bean);
    }

    private TranslationsView open(Survey s) {
        return navigate(TranslationsView.class,
                Map.of(SurveyEditorView.SURVEY_ID, String.valueOf(s.id)));
    }

    /** The full label as the dropdown sends it, e.g. {@code fr — French · not published yet}. */
    private String suggestionFor(TranslationsView view, String tag) {
        return test(view.language).getSuggestions().stream()
                .filter(label -> label.startsWith(tag + " "))
                .findFirst().orElseThrow(() -> new AssertionError(
                        tag + " is not offered; offered: " + test(view.language).getSuggestions()));
    }

    @Test
    @TestTransaction
    @TestSecurity(user = "translations.author", roles = {"elicit_author"})
    void aSurveyThatPublishesNothingStillGetsAPicker() {
        TranslationsView view = open(survey(null));

        List<String> offered = test(view.language).getSuggestionItems();
        assertEquals(List.of("ar", "es-419"), offered,
                "the curated set, less the base language");
        assertFalse(offered.contains("en"), "UC-044 BR-005: the base language is not a target");
        assertFalse(offered.contains("fr"), "UC-044 BR-004: Elicit carries no French");

        assertEquals(view.getTranslation("translationsView.language.option", "ar", "Arabic"),
                suggestionFor(view, "ar"),
                "with nothing published, the 'not published yet' note would sit on every row alike");
        assertNull(view.language.getValue(), "nothing to preselect");
        assertEquals(view.getTranslation("translationsView.noLanguages"), view.counts.getText(),
                "UC-043 A4: an invitation rather than the dead end it replaced");
        assertFalse(view.request.isVisible(), "nothing to hand a translator yet");
        assertEquals(0, view.grid.getGenericDataView().getItems().count());
    }

    /** UC-046 A4, NFR-023: the upload refuses a file over the accepted size before sending it. */
    @Test
    @TestTransaction
    @TestSecurity(user = "translations.author", roles = {"elicit_author"})
    void theUploadCarriesTheAcceptedSize() {
        TranslationsView view = open(survey("es-419"));

        assertEquals(TranslationHandoff.MAX_FILE_BYTES, view.upload.getMaxFileSize());
    }

    @Test
    @TestTransaction
    @TestSecurity(user = "translations.author", roles = {"elicit_author"})
    void aPublishedLanguageIsPreselectedAndItsStringsListed() {
        TranslationsView view = open(survey("es-419"));

        assertEquals("es-419", view.language.getValue());
        assertTrue(view.request.isVisible());
        assertTrue(view.grid.getGenericDataView().getItems().count() > 0, "UC-043 step 3");
        assertTrue(suggestionFor(view, "es-419").contains("Spanish"),
                "named, not just tagged: " + suggestionFor(view, "es-419"));
    }

    /** A survey past 500 strings, which is where one page of everything stopped listing (#210). */
    private Survey longSurvey() {
        Survey s = survey("es-419");
        SelectGroup list = new SelectGroup();
        list.name = "Long list";
        list.dataType = "Text";
        lists.create(s.id, list, IntStream.rangeClosed(1, 520)
                .mapToObj(i -> new OptionDraft(null, "Option " + i, "O" + i)).toList());
        return s;
    }

    private List<Row> pageOf(TranslationsView view) {
        return view.grid.getGenericDataView().getItems().toList();
    }

    private String range(TranslationsView view, int from, int to, int total) {
        return view.getTranslation("translationsView.pager.range",
                String.valueOf(from), String.valueOf(to), String.valueOf(total));
    }

    /** UC-043 BR-009: the page opens on the first 50 strings and offers 25, 50 and 100. */
    @Test
    @TestTransaction
    @TestSecurity(user = "translations.author", roles = {"elicit_author"})
    void theListOpensOnAPageOfFifty() {
        TranslationsView view = open(longSurvey());

        int total = view.rows.size();
        assertTrue(total > 500, "the fixture is past Vaadin's ten default pages: " + total);
        assertEquals(List.of(25, 50, 100), view.pageSize.getListDataView().getItems().toList());
        assertEquals(50, view.pageSize.getValue());
        assertEquals(view.rows.subList(0, 50), pageOf(view));
        assertEquals(range(view, 1, 50, total), view.range.getText());
        assertTrue(view.pager.isVisible());
        assertFalse(view.first.isEnabled(), "nothing before the first page");
        assertFalse(view.previous.isEnabled());
        assertTrue(view.next.isEnabled());
        assertTrue(view.last.isEnabled());
    }

    /** UC-043 BR-009, step 3: every string is reachable, however many there are. */
    @Test
    @TestTransaction
    @TestSecurity(user = "translations.author", roles = {"elicit_author"})
    void everyStringIsReachedByPaging() {
        TranslationsView view = open(longSurvey());
        int total = view.rows.size();

        List<Row> seen = new ArrayList<>(pageOf(view));
        while (view.next.isEnabled()) {
            test(view.next).click();
            seen.addAll(pageOf(view));
        }
        assertEquals(view.rows, seen, "the pages are the whole list, in order, each string once");
        assertEquals((total - 1) / 50, view.page);
        assertEquals(range(view, view.page * 50 + 1, total, total), view.range.getText());
        assertFalse(view.last.isEnabled(), "nothing after the last page");

        test(view.previous).click();
        assertEquals(50, pageOf(view).size());
        test(view.first).click();
        assertEquals(0, view.page);
        test(view.last).click();
        assertEquals((total - 1) / 50, view.page);
        assertEquals(view.rows.get(total - 1), pageOf(view).getLast());
    }

    /** UC-043 BR-009: another page size or filter starts again at the first page. */
    @Test
    @TestTransaction
    @TestSecurity(user = "translations.author", roles = {"elicit_author"})
    void aNewPageSizeOrFilterReturnsToTheFirstPage() {
        TranslationsView view = open(longSurvey());
        int total = view.rows.size();

        test(view.next).click();
        view.pageSize.setValue(25);
        assertEquals(0, view.page);
        assertEquals(view.rows.subList(0, 25), pageOf(view));
        assertEquals(range(view, 1, 25, total), view.range.getText());

        test(view.next).click();
        view.pageSize.setValue(100);
        assertEquals(0, view.page);
        assertEquals(view.rows.subList(0, 100), pageOf(view));

        test(view.next).click();
        test(view.onlyOutstanding).click();
        assertEquals(0, view.page, "the filter changed what is listed");
        assertEquals(100, pageOf(view).size());
    }

    /** UC-043 BR-009: a save reloads the list and leaves the author on the page being worked on. */
    @Test
    @TestTransaction
    @TestSecurity(user = "translations.author", roles = {"elicit_author"})
    void savingATranslationKeepsThePage() {
        TranslationsView view = open(longSurvey());
        test(view.next).click();
        Row row = pageOf(view).get(3);

        view.save(row, "ES: " + row.baseText());

        assertEquals(1, view.page);
        Row saved = pageOf(view).get(3);
        assertEquals(row.targetKey(), saved.targetKey());
        assertEquals(Status.TRANSLATED, saved.status());
        assertEquals(range(view, 51, 100, view.rows.size()), view.range.getText());
    }

    /** UC-043 BR-009: a page the filtered list no longer reaches gives way to the last one. */
    @Test
    @TestTransaction
    @TestSecurity(user = "translations.author", roles = {"elicit_author"})
    void aPageThatEmptiesGivesWayToTheLastOne() {
        TranslationsView view = open(longSurvey());
        test(view.onlyOutstanding).click();
        view.pageSize.setValue(100);
        test(view.last).click();
        int lastPage = view.page;
        assertTrue(lastPage > 0);

        for (Row row : pageOf(view)) {
            view.save(row, "ES: " + row.baseText());
        }

        assertEquals(lastPage - 1, view.page);
        assertEquals(100, pageOf(view).size());
        assertFalse(view.next.isEnabled());
    }

    /** UC-043 A4, BR-009: with no language chosen there is nothing to page through. */
    @Test
    @TestTransaction
    @TestSecurity(user = "translations.author", roles = {"elicit_author"})
    void thePagerIsHiddenUntilALanguageIsChosen() {
        TranslationsView view = open(survey(null));

        assertFalse(view.pager.isVisible());
    }

    @Test
    @TestTransaction
    @TestSecurity(user = "translations.author", roles = {"elicit_author"})
    void choosingAnUnpublishedLanguagePublishesItAndShowsItsStrings() {
        Survey s = survey("ar");
        TranslationsView view = open(s);
        String spanish = suggestionFor(view, "es-419");
        assertEquals(view.getTranslation("translationsView.language.option.new", "es-419", "Spanish (Latin America)"), spanish,
                "offered, and marked as one the survey does not publish yet");
        assertEquals(view.getTranslation("translationsView.language.option", "ar", "Arabic"),
                suggestionFor(view, "ar"), "while a published one carries no note");

        test(view.language).selectItem(spanish);

        assertEquals("es-419", view.language.getValue());
        assertEquals("ar,es-419", Survey.<Survey>findById(s.id).contentLanguages,
                "UC-044 step 4: recorded with the survey, beside the one it already published");
        assertTrue(view.publishedTags.contains("es-419"));
        assertTrue(view.request.isVisible(), "UC-045 is reachable straight away");
        assertTrue(view.grid.getGenericDataView().getItems().count() > 0);
        assertEquals(view.getTranslation("translationsView.language.option", "es-419", "Spanish (Latin America)"),
                suggestionFor(view, "es-419"), "the label drops the 'not published yet' note");
    }

    @Test
    @TestTransaction
    @TestSecurity(user = "translations.author", roles = {"elicit_author"})
    void withdrawingALanguageAsksFirstAndOffersItAgain() {
        Survey s = survey("ar,es-419");
        TranslationsView view = open(s);
        assertEquals("ar", view.language.getValue());
        assertTrue(view.withdraw.isVisible(), "UC-044 A2: offered for a published language");

        test(view.withdraw).click();

        assertTrue(view.withdrawConfirm.isOpened(), "UC-044 A2 step 1: explained before anything changes");
        assertEquals("ar,es-419", Survey.<Survey>findById(s.id).contentLanguages, "nothing withdrawn yet");

        ConfirmDialog confirm = view.withdrawConfirm;
        ComponentUtil.fireEvent(confirm, new ConfirmDialog.ConfirmEvent(confirm, true));

        assertEquals("es-419", Survey.<Survey>findById(s.id).contentLanguages, "UC-044 A2 step 2");
        assertEquals("es-419", view.language.getValue(), "the first language still published is shown");
        assertEquals(view.getTranslation("translationsView.language.option.new", "ar", "Arabic"),
                suggestionFor(view, "ar"), "offered again, as not published yet");
    }

    @Test
    @TestTransaction
    @TestSecurity(user = "translations.author", roles = {"elicit_author"})
    void withdrawingTheLastLanguageLeavesNothingSelected() {
        Survey s = survey("es-419");
        TranslationsView view = open(s);

        view.withdraw("es-419");

        assertNull(Survey.<Survey>findById(s.id).contentLanguages);
        assertNull(view.language.getValue());
        assertFalse(view.withdraw.isVisible(), "nothing left to withdraw");
        assertFalse(view.request.isVisible());
    }

    /**
     * UC-046 through the page: the bytes the upload handler collects go straight to the import,
     * the outcome dialog opens and the grid reloads. The handler itself is Vaadin's in-memory one
     * and is not simulated here; what the view does with the file is.
     */
    @Test
    @TestTransaction
    @TestSecurity(user = "translations.author", roles = {"elicit_author"})
    void aReturnedFileIsImportedFromItsBytesAndTheGridReloaded() throws Exception {
        Survey s = survey("es-419");
        TranslationsView view = open(s);
        assertTrue(view.rows.stream().allMatch(r -> r.status() == Status.MISSING), "nothing translated yet");

        ObjectNode file = (ObjectNode) MAPPER.readTree(handoff.export(s, "es-419", false));
        for (JsonNode item : file.path("items")) {
            ((ObjectNode) item).put("translation", "ES: " + item.path("source").asText());
        }

        view.importReturned(MAPPER.writeValueAsBytes(file));

        assertTrue(find(TranslationImportResultDialog.class).single().isOpened(), "the outcome is reported");
        assertTrue(view.rows.stream().allMatch(r -> r.status() == Status.TRANSLATED),
                "the grid reloaded with the imported translations");
    }

    @Test
    @TestTransaction
    @TestSecurity(user = "translations.author", roles = {"elicit_author"})
    void aTypedTagElicitDoesNotCarryIsRefused() {
        Survey s = survey("ar");
        TranslationsView view = open(s);
        assertFalse(test(view.language).getSuggestionItems().contains("fr"), "not one of the curated set");

        view.publish("  FR  ", "ar");

        assertEquals("ar", view.language.getValue(), "the previous selection is restored");
        assertEquals("ar", Survey.<Survey>findById(s.id).contentLanguages, "set unchanged");
        assertFalse(test(view.language).getSuggestionItems().contains("fr"),
                "custom values stay allowed only so a typed tag can be refused, not accepted");
    }

    @Test
    @TestTransaction
    @TestSecurity(user = "translations.author", roles = {"elicit_author"})
    void aTypedTagThatIsNotALanguageIsRefusedAndNothingIsPublished() {
        Survey s = survey("ar");
        TranslationsView view = open(s);

        view.publish("zzz", "ar");

        assertEquals("ar", view.language.getValue(), "the previous language is restored");
        assertEquals("ar", Survey.<Survey>findById(s.id).contentLanguages, "set unchanged");
        assertFalse(test(view.language).getSuggestionItems().contains("zzz"));
    }

    @Test
    @TestTransaction
    @TestSecurity(user = "translations.author", roles = {"elicit_author"})
    void theBaseLanguageIsRefusedWhenTyped() {
        Survey s = survey("ar");
        TranslationsView view = open(s);

        view.publish("en", "ar");

        assertEquals("ar", view.language.getValue());
        assertEquals("ar", Survey.<Survey>findById(s.id).contentLanguages);
    }

    @Test
    @TestTransaction
    @TestSecurity(user = "translations.author", roles = {"elicit_author"})
    void typingALanguageTheSurveyAlreadyPublishesJustSelectsIt() {
        Survey s = survey("ar,es-419");
        TranslationsView view = open(s);

        view.publish("es-419", "ar");

        assertEquals("es-419", view.language.getValue());
        assertEquals("ar,es-419", Survey.<Survey>findById(s.id).contentLanguages, "set unchanged");
    }

    @Test
    @TestTransaction
    @TestSecurity(user = "translations.author", roles = {"elicit_author"})
    void aPublishedTagElicitDoesNotCarryIsStillOfferedAsUnsupported() {
        Survey s = survey("ar");
        // Seeded on the column directly: publishLanguage would refuse "fr" (UC-044 BR-004), but an
        // imported definition, or a survey published before the set was curated, can already carry it.
        s.contentLanguages = "ar,fr";

        TranslationsView view = open(s);

        assertTrue(test(view.language).getSuggestionItems().contains("fr"),
                "UC-044 BR-004: kept in the list so it can be seen and taken back out");
        assertEquals(view.getTranslation("translationsView.language.option.unsupported", "fr", "French"),
                suggestionFor(view, "fr"),
                "checked before the published/new distinction, so an unsupported tag never reads as new");
    }

    @Test
    @TestSecurity(user = "translations.admin", roles = {"elicit_author_admin"})
    void adminRoleAloneCannotOpenTheTranslationsPage() {
        Survey fixture = Survey.find("name", "AuthorFixture").firstResult();
        org.junit.jupiter.api.Assertions.assertThrows(RuntimeException.class,
                () -> open(fixture), "UC-002 BR-001");
    }
}

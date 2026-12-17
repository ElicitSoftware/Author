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

import com.elicitsoftware.author.AuthoringException;
import com.elicitsoftware.author.definition.DefinitionException;
import com.elicitsoftware.author.definition.ExportValidation;
import com.elicitsoftware.author.definition.SurveyDefinitionExporter;
import com.elicitsoftware.author.definition.SurveyDefinitionImporter;
import com.elicitsoftware.author.definition.ValidationTargets;
import com.elicitsoftware.author.i18n.Translations;
import com.elicitsoftware.author.survey.DesignerService;
import com.elicitsoftware.author.survey.ElementService;
import com.elicitsoftware.author.survey.ListService;
import com.elicitsoftware.author.survey.PostSurveyActionService;
import com.elicitsoftware.author.survey.RelationshipQuery;
import com.elicitsoftware.author.survey.ReportMarkService;
import com.elicitsoftware.author.survey.ReportService;
import com.elicitsoftware.author.survey.ReportingService;
import com.elicitsoftware.author.survey.RuleOrdering;
import com.elicitsoftware.author.survey.RuleService;
import com.elicitsoftware.author.survey.StructureNode;
import com.elicitsoftware.author.survey.SurveyService;
import com.elicitsoftware.author.survey.SurveyStructureQuery;
import com.elicitsoftware.author.survey.TranslationHandoff;
import com.elicitsoftware.author.survey.TranslationService;
import com.elicitsoftware.model.Step;
import com.elicitsoftware.model.Survey;
import com.elicitsoftware.test.AuthorUsers;
import com.elicitsoftware.test.PostgresTestResource;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * UC-053: a survey is open only to the authors granted on it. The signed-in author makes a survey
 * and so holds its grant; "another author's survey" is that survey after the grant has been moved
 * to someone else.
 */
@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
@TestSecurity(user = SurveyAccessTest.ME, roles = {"elicit_author"})
class SurveyAccessTest {

    static final String ME = "surveyaccess.me";
    static final String OTHER = "surveyaccess.other";

    @Inject SurveyService surveys;
    @Inject SurveyAccess access;
    @Inject SurveyStructureQuery structure;
    @Inject RelationshipQuery relationships;
    @Inject RuleOrdering ruleOrdering;
    @Inject DesignerService designer;
    @Inject ElementService elements;
    @Inject ListService lists;
    @Inject RuleService rules;
    @Inject ReportService reports;
    @Inject ReportMarkService marks;
    @Inject ReportingService reporting;
    @Inject TranslationService translations;
    @Inject TranslationHandoff handoff;
    @Inject PostSurveyActionService actions;
    @Inject ExportValidation validation;
    @Inject ValidationTargets targets;
    @Inject SurveyDefinitionExporter exporter;
    @Inject SurveyDefinitionImporter importer;
    @Inject SelfInvokingProbe probe;

    private Survey mine() {
        Survey draft = new Survey();
        draft.name = "Restricted " + UUID.randomUUID();
        draft.title = "Restricted";
        return surveys.create(draft);
    }

    /** Moves the signed-in author's grant on the survey to another author. */
    private void giveAway(Survey survey) {
        AuthorUsers.put(OTHER, true);
        AuthorUsers.grantTo(OTHER, survey.surveyKey, "test");
        AuthorUsers.revoke(ME, survey.surveyKey);
        access.forget();
    }

    private static InputStream definition(UUID key, String name) {
        return new ByteArrayInputStream(("# ELICIT_SURVEY_EXPORT_V1\n# survey_key: " + key + "\n\n"
                + "surveys: 1|" + key + "|" + name + "|1|" + name + "|||||\n").getBytes(StandardCharsets.UTF_8));
    }

    /** UC-053 steps 1 to 4: the author's own survey is listed and found. */
    @Test
    void aGrantedSurveyIsListedAndFound() {
        Survey survey = mine();
        assertTrue(surveys.list().stream().anyMatch(s -> s.id.equals(survey.id)));
        assertTrue(surveys.find(survey.id).isPresent());
        assertTrue(surveys.findByKey(survey.surveyKey).isPresent());
    }

    /** UC-053 A1, BR-002: another author's survey is absent from the list and not found. */
    @Test
    void anotherAuthorsSurveyIsHidden() {
        Survey survey = mine();
        giveAway(survey);
        assertFalse(surveys.list().stream().anyMatch(s -> s.id.equals(survey.id)), "absent from the list");
        assertTrue(surveys.find(survey.id).isEmpty(), "not found by id");
        assertTrue(surveys.findByKey(survey.surveyKey).isEmpty(), "not found by key");
    }

    /** UC-053 BR-003: every service family refuses another author's survey, as a survey that is gone. */
    @Test
    void everyServiceFamilyRefusesAnotherAuthorsSurvey() {
        Survey survey = mine();
        int id = survey.id;
        giveAway(survey);

        Map<String, Executable> calls = new LinkedHashMap<>();
        calls.put("structure", () -> structure.tree(id, false));
        calls.put("relationships", () -> relationships.edges(id, false));
        calls.put("rule ordering", () -> ruleOrdering.load(id));
        calls.put("designer", () -> designer.createStep(id, new Step(), 0));
        calls.put("elements", () -> elements.planRemoval(id, StructureNode.Kind.STEP, 1));
        calls.put("lists", () -> lists.lists(id));
        calls.put("rules", () -> rules.tokenSamples(id));
        calls.put("reports", () -> reports.reports(id));
        calls.put("preview", () -> surveys.preview(id)); // UC-028 A1
        calls.put("report marks", () -> marks.marks(id));
        calls.put("reporting", () -> reporting.tags(id));
        calls.put("translations", () -> translations.rows(id, "es-419"));
        calls.put("translation hand-off", () -> handoff.export(survey, "es-419", false));
        calls.put("post-survey actions", () -> actions.actions(id));
        calls.put("validation", () -> validation.validate(survey));
        calls.put("validation targets", () -> targets.forSurvey(id));
        calls.put("export", () -> exporter.export(survey));
        calls.put("backup", () -> exporter.backup(survey));
        calls.put("details", () -> surveys.updateMetadata(id, survey));
        calls.put("delete", () -> surveys.delete(id));
        String gone = Translations.get("error.survey.gone", String.valueOf(id));
        calls.forEach((family, call) -> assertEquals(gone,
                assertThrows(AuthoringException.class, call, family).getMessage(), family));
        assertTrue(AuthorUsers.grant(OTHER, survey.surveyKey) != null, "the survey was not deleted");
    }

    /** UC-053 BR-006, A2: a grant given or removed applies to the next action. */
    @Test
    void aGrantAppliesToTheNextAction() {
        Survey survey = mine();
        assertDoesNotThrow(() -> lists.lists(survey.id));
        AuthorUsers.revoke(ME, survey.surveyKey);
        access.forget();
        assertThrows(AuthoringException.class, () -> lists.lists(survey.id));
        AuthorUsers.grantTo(ME, survey.surveyKey, "test");
        assertDoesNotThrow(() -> lists.lists(survey.id));
    }

    /** UC-053 A5, BR-005: an inactive user's grants count for nothing, and count again when active. */
    @Test
    void anInactiveUsersGrantsCountForNothing() {
        Survey survey = mine();
        try {
            AuthorUsers.setActive(ME, false);
            access.forget();
            assertTrue(surveys.list().isEmpty());
            assertTrue(surveys.find(survey.id).isEmpty());
            assertThrows(AuthoringException.class, () -> lists.lists(survey.id));
        } finally {
            AuthorUsers.setActive(ME, true);
        }
        assertDoesNotThrow(() -> lists.lists(survey.id));
    }

    /** UC-053 BR-001: the administrator role opens no survey, whatever is granted. */
    @Test
    @TestSecurity(user = "surveyaccess.adminonly", roles = {"elicit_author_admin"})
    void theAdministratorRoleAloneOpensNoSurvey() {
        // Even with a grant on a survey, as an author administrator may give themselves.
        Integer any = Survey.<Survey>findAll().firstResult().id;
        AuthorUsers.put("surveyaccess.adminonly", true);
        AuthorUsers.grantTo("surveyaccess.adminonly", Survey.<Survey>findById(any).surveyKey, "test");
        assertThrows(AuthoringException.class, () -> surveys.list());
        assertFalse(access.canAlter(any));
        assertThrows(AuthoringException.class, () -> lists.lists(any));
    }

    /** UC-053 A3, UC-005 A2: importing a hidden survey's key says it exists and names nothing. */
    @Test
    void importingAHiddenSurveysKeyNamesNothing() {
        Survey survey = mine();
        DefinitionException open = assertThrows(DefinitionException.class,
                () -> importer.importFile(definition(survey.surveyKey, "Again")));
        assertTrue(open.getMessage().contains(survey.name), "the author's own survey is named: " + open.getMessage());

        giveAway(survey);
        DefinitionException hidden = assertThrows(DefinitionException.class,
                () -> importer.importFile(definition(survey.surveyKey, "Again")));
        assertTrue(hidden.getMessage().contains(Translations.get("error.import.alreadyPresentHidden")), hidden.getMessage());
        assertFalse(hidden.getMessage().contains(survey.name), "a hidden survey is not named");
        assertFalse(hidden.getMessage().contains("(id " + survey.id + ")"));
    }

    /** UC-047 BR-009: deleting a survey removes its grants. */
    @Test
    void deletingASurveyRemovesItsGrants() {
        Survey survey = mine();
        AuthorUsers.put(OTHER, true);
        AuthorUsers.grantTo(OTHER, survey.surveyKey, "test");
        surveys.delete(survey.id);
        assertNull(AuthorUsers.grant(ME, survey.surveyKey));
        assertNull(AuthorUsers.grant(OTHER, survey.surveyKey));
    }

    /** UC-023 BR-005, UC-053 A4: a tag another author's survey uses is not redefined; a count, no names. */
    @Test
    void aTagUsedByAHiddenSurveyIsNotRedefined() {
        Survey first = mine();
        Survey second = mine();
        var tag = reporting.createTag(first.id, "Shared" + Math.abs(first.surveyKey.hashCode()), null);
        AuthorUsers.assignTagIn(second.id, tag.id);

        assertDoesNotThrow(() -> reporting.updateTag(first.id, tag.id, tag.tag + "A", null), "both surveys are the author's");
        giveAway(second);
        AuthoringException refused = assertThrows(AuthoringException.class,
                () -> reporting.updateTag(first.id, tag.id, tag.tag + "B", null));
        assertEquals(Translations.get("error.tag.usedBeyondAccess", "1"), refused.getMessage());
        assertFalse(refused.getMessage().contains(second.name));
    }

    /** NFR-027: a guarded method called from inside its own bean is still checked. */
    @Test
    void aCallFromInsideTheBeanIsStillChecked() {
        Survey survey = mine();
        assertDoesNotThrow(() -> probe.outer(survey.id));
        giveAway(survey);
        assertThrows(AuthoringException.class, () -> probe.outer(survey.id),
                "outer() names no survey and is let through; inner() names one and is refused");
    }

    /** UC-053 BR-004: a guarded method that names no survey and has not opted out is refused. */
    @Test
    void aMethodThatNamesNoSurveyIsRefused() {
        assertThrows(IllegalStateException.class, () -> probe.forgotten(1));
    }
}

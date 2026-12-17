package com.elicitsoftware.author.survey;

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
import com.elicitsoftware.author.access.SurveyAccess;
import com.elicitsoftware.model.Survey;
import com.elicitsoftware.test.AuthorUsers;
import com.elicitsoftware.test.PostgresTestResource;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;

import java.util.Iterator;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * UC-028: a preview is a respondent Author registers for a granted survey, reached at the
 * survey's path with the access code Author issued.
 */
@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
@TestSecurity(user = PreviewIssueTest.ME, roles = {"elicit_author"})
class PreviewIssueTest {

    static final String ME = "previewissue.me";
    static final String OTHER = "previewissue.other";

    @Inject SurveyService surveys;
    @Inject SurveyAccess access;
    @Inject EntityManager em;

    private Survey mine() {
        Survey draft = new Survey();
        draft.name = "Previewed " + UUID.randomUUID();
        draft.title = "Previewed";
        return surveys.create(draft);
    }

    @SuppressWarnings("unchecked")
    private List<String> codes(int surveyId) {
        return em.createNativeQuery("SELECT access_code FROM survey.respondents WHERE survey_id = ?1 ORDER BY id")
                .setParameter(1, surveyId).getResultList();
    }

    /** UC-028 steps 2 and 3, BR-001, BR-004: one respondent, a 12-character code, the address ends in path and code. */
    @Test
    void given_aGrantedSurvey_when_previewed_then_aRespondentIsRegisteredAndTheAddressCarriesItsCode() {
        Survey survey = mine();

        String address = surveys.preview(survey.id);

        List<String> codes = codes(survey.id);
        assertEquals(1, codes.size());
        assertEquals(PreviewAddresses.CODE_LENGTH, codes.get(0).length());
        assertEquals("http://localhost:8085/" + survey.urlPath + "/" + codes.get(0), address);
        assertEquals(1, surveys.previewRespondents(survey.id), "counted in the delete confirmation (UC-047 A4)");
    }

    /** UC-028 A3, BR-002: previewing again registers another respondent with another code. */
    @Test
    void given_aPreviewedSurvey_when_previewedAgain_then_thereIsASecondRespondent() {
        Survey survey = mine();

        String first = surveys.preview(survey.id);
        String second = surveys.preview(survey.id);

        assertNotEquals(first, second);
        assertEquals(2, codes(survey.id).size());
    }

    /** UC-028 A1, UC-053 BR-003: another author's survey gets no preview and no respondent. */
    @Test
    void given_anotherAuthorsSurvey_when_previewed_then_itIsRefusedAndNobodyIsRegistered() {
        Survey survey = mine();
        AuthorUsers.put(OTHER, true);
        AuthorUsers.grantTo(OTHER, survey.surveyKey, "test");
        AuthorUsers.revoke(ME, survey.surveyKey);
        access.forget();

        assertThrows(AuthoringException.class, () -> surveys.preview(survey.id));
        assertTrue(codes(survey.id).isEmpty());
    }

    /** UC-028 BR-001: a code the survey already has is not issued again. */
    @Test
    void given_aCodeTheSurveyHas_when_drawnAgain_then_theNextOneIsIssued() {
        Survey survey = mine();
        String taken = codes(survey.id).isEmpty() ? surveys.preview(survey.id).replaceAll(".*/", "") : codes(survey.id).get(0);

        Iterator<String> drawn = List.of(taken, taken, "BCDFGHJK2456").iterator();
        assertEquals("BCDFGHJK2456", surveys.unusedPreviewCode(survey.id, drawn::next));

        assertThrows(AuthoringException.class, () -> surveys.unusedPreviewCode(survey.id, () -> taken));
    }
}

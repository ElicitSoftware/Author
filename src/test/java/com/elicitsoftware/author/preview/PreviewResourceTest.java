package com.elicitsoftware.author.preview;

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

import com.elicitsoftware.author.survey.SurveyService;
import com.elicitsoftware.model.Survey;
import com.elicitsoftware.test.PostgresTestResource;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import io.restassured.response.Response;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * UC-028: the Preview in Survey… link leads to Author, which issues the preview and redirects.
 */
@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class PreviewResourceTest {

    static final String ME = "previewresource.me";

    @Inject SurveyService surveys;

    /** UC-028 steps 2 and 3, BR-004: an uncached redirect to the survey's path and a new code. */
    @Test
    @TestSecurity(user = ME, roles = {"elicit_author"})
    void given_aGrantedSurvey_when_theLinkIsFollowed_then_theBrowserIsSentToTheIssuedPreview() {
        Survey draft = new Survey();
        draft.name = "Linked " + UUID.randomUUID();
        draft.title = "Linked";
        Survey survey = surveys.create(draft);

        Response response = given().redirects().follow(false).when().get("/api/preview/" + survey.id).then()
                .statusCode(303)
                .extract().response();

        String location = response.getHeader("Location");
        assertTrue(location.matches("http://localhost:8085/" + survey.urlPath + "/[A-Za-z0-9]{12}"), location);
        assertEquals("no-store", response.getHeader("Cache-Control"));
        assertEquals(1, surveys.previewRespondents(survey.id));
    }

    /** UC-028 A1: a survey that does not exist, or is not the author's, answers not found. */
    @Test
    @TestSecurity(user = ME, roles = {"elicit_author"})
    void given_noSuchSurvey_when_theLinkIsFollowed_then_itIsNotFound() {
        given().redirects().follow(false).when().get("/api/preview/2147483000").then().statusCode(404);
    }

    /** UC-028 precondition: previewing is authoring; an author administrator alone is refused. */
    @Test
    @TestSecurity(user = "previewresource.admin", roles = {"elicit_author_admin"})
    void given_noAuthorRole_when_theLinkIsFollowed_then_itIsForbidden() {
        given().redirects().follow(false).when().get("/api/preview/1").then().statusCode(403);
    }
}

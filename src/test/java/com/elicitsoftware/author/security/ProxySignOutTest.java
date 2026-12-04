package com.elicitsoftware.author.security;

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

import com.elicitsoftware.test.AuthorUsers;
import com.elicitsoftware.test.PostgresTestResource;
import com.elicitsoftware.test.ProxyHeaderTestProfile;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import io.restassured.response.Response;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** UC-058 A4 / BR-006, BR-007: signing out while a proxy keeps sending the header. */
@QuarkusTest
@TestProfile(ProxyHeaderTestProfile.class)
@QuarkusTestResource(PostgresTestResource.class)
class ProxySignOutTest {

    private static final String AUTHOR_ONLY = "/api/authoring-spec";

    /** A4 step 3: Sign out marks the browser and shows the signed-out page. */
    @Test
    void signingOutMarksTheBrowser() {
        Response response = given().redirects().follow(false)
                .header(ProxyHeaderTestProfile.HEADER, "signout.author")
                .when().get(ProxySignOutResource.SIGN_OUT_PATH);
        response.then().statusCode(303).header("Location", locatedAt(ProxySignOutResource.SIGNED_OUT_PATH));
        assertNotNull(response.getCookie(ProxyHeader.SIGNED_OUT_COOKIE), "the browser is marked signed out");
    }

    /** A4 step 4 / BR-006: while marked, the header is ignored and the signed-out page is shown. */
    @Test
    void aMarkedBrowserIsNotSignedInByTheHeader() {
        AuthorUsers.put("signout.author", true, AuthorRoles.AUTHOR);
        given().redirects().follow(false).header(ProxyHeaderTestProfile.HEADER, "signout.author")
                .when().get(AUTHOR_ONLY).then().statusCode(200);
        given().redirects().follow(false).header(ProxyHeaderTestProfile.HEADER, "signout.author")
                .cookie(ProxyHeader.SIGNED_OUT_COOKIE, "1")
                .when().get(AUTHOR_ONLY)
                .then().statusCode(303).header("Location", locatedAt(ProxySignOutResource.SIGNED_OUT_PATH));
    }

    /** A4 step 3 / BR-007: the page is reached without signing in, names no one, offers the way back. */
    @Test
    void theSignedOutPageOffersTheWayBackIn() {
        given().cookie(ProxyHeader.SIGNED_OUT_COOKIE, "1")
                .header(ProxyHeaderTestProfile.HEADER, "signout.author")
                .when().get(ProxySignOutResource.SIGNED_OUT_PATH)
                .then().statusCode(200)
                .body(containsString("Signed out"))
                .body(containsString("href=\"" + ProxySignOutResource.SIGN_IN_AGAIN_PATH + "\""))
                .body(not(containsString("signout.author")));
    }

    /** A4 step 5: signing in again removes the mark and returns to the start page. */
    @Test
    void signingInAgainRemovesTheMark() {
        Response response = given().redirects().follow(false).cookie(ProxyHeader.SIGNED_OUT_COOKIE, "1")
                .when().get(ProxySignOutResource.SIGN_IN_AGAIN_PATH);
        response.then().statusCode(303).header("Location", locatedAt("/"));
        assertTrue(response.getDetailedCookie(ProxyHeader.SIGNED_OUT_COOKIE).getMaxAge() == 0,
                "the mark is expired at once");
    }

    /** The page speaks the browser's first language, or English. */
    @Test
    void theLanguageComesFromTheBrowser() {
        assertEquals(Locale.forLanguageTag("es-419"), ProxySignOutResource.locale("es-419,es;q=0.9,en;q=0.8"));
        assertEquals(Locale.ENGLISH, ProxySignOutResource.locale(null));
        assertEquals(Locale.ENGLISH, ProxySignOutResource.locale("*"));
    }

    /** The redirect's path is exactly {@code path}, whether the Location is absolute or not. */
    private static org.hamcrest.Matcher<String> locatedAt(String path) {
        return org.hamcrest.Matchers.anyOf(org.hamcrest.Matchers.equalTo(path),
                org.hamcrest.Matchers.matchesPattern("^https?://[^/]+" + java.util.regex.Pattern.quote(path) + "$"));
    }
}

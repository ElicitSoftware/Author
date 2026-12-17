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
import com.elicitsoftware.author.access.AccessAdminService.SurveyRow;
import com.elicitsoftware.author.access.model.UserSurveyGrant;
import com.elicitsoftware.author.survey.SurveyService;
import com.elicitsoftware.model.Survey;
import com.elicitsoftware.test.AuthorUsers;
import com.elicitsoftware.test.PostgresTestResource;
import io.quarkus.test.TestTransaction;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** UC-054: an author administrator sees every survey's authors and gives and removes grants. */
@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
@TestSecurity(user = "grantsvc.admin", roles = {"elicit_author_admin", "elicit_author"})
class AccessAdminServiceGrantsTest {

    @Inject
    AccessAdminService access;

    @Inject
    SurveyService surveys;

    private Survey newSurvey() {
        Survey draft = new Survey();
        draft.name = "Access " + UUID.randomUUID();
        draft.title = "Access";
        return surveys.create(draft);
    }

    private SurveyRow row(UUID surveyKey) {
        return access.surveys().stream().filter(s -> s.surveyKey().equals(surveyKey)).findFirst().orElseThrow();
    }

    private static long id(String username) {
        return AuthorUsers.find(username).id;
    }

    /** UC-054 step 2, BR-006: every survey is listed, with its authors or with none. */
    @Test
    void everySurveyIsListedWithItsAuthors() {
        Survey survey = newSurvey();
        SurveyRow listed = row(survey.surveyKey);
        assertEquals(survey.name, listed.name());
        assertEquals("Access", listed.title());
        assertEquals(List.of("grantsvc.admin"), listed.authors(), "UC-054 A2: the creator");

        access.setAuthors(survey.surveyKey, Set.of());
        assertTrue(row(survey.surveyKey).authors().isEmpty(), "a survey nobody is granted on is still listed");
        long listedOnce = access.surveys().stream().filter(s -> s.surveyKey().equals(survey.surveyKey)).count();
        assertEquals(1, listedOnce);
    }

    /** UC-054 step 4, BR-007: a new author is granted in the administrator's name; a kept grant is untouched. */
    @Test
    void settingASurveysAuthorsAddsAndRemovesGrants() {
        AuthorUsers.put("grantsvc.b", true);
        AuthorUsers.put("grantsvc.a", false);
        Survey survey = newSurvey();
        OffsetDateTime creatorSince = AuthorUsers.grant("grantsvc.admin", survey.surveyKey).grantedAt;

        access.setAuthors(survey.surveyKey, Set.of(id("grantsvc.admin"), id("grantsvc.b"), id("grantsvc.a")));
        assertEquals(List.of("grantsvc.a", "grantsvc.admin", "grantsvc.b"), row(survey.surveyKey).authors(),
                "by username; UC-054 BR-004: an inactive user can be granted");
        UserSurveyGrant given = AuthorUsers.grant("grantsvc.b", survey.surveyKey);
        assertEquals("grantsvc.admin", given.grantedBy);
        assertNotNull(given.grantedAt);
        assertEquals(creatorSince, AuthorUsers.grant("grantsvc.admin", survey.surveyKey).grantedAt, "a grant that stays is not rewritten");
        assertEquals(Set.of(id("grantsvc.admin"), id("grantsvc.b"), id("grantsvc.a")), access.authorsOf(survey.surveyKey));

        access.setAuthors(survey.surveyKey, Set.of(id("grantsvc.b")));
        assertEquals(List.of("grantsvc.b"), row(survey.surveyKey).authors());
        assertNull(AuthorUsers.grant("grantsvc.a", survey.surveyKey));
    }

    /** UC-054 A4: the same from the user's side, and the user list counts the surveys. */
    @Test
    void settingAUsersSurveysAddsAndRemovesGrants() {
        AuthorUsers.put("grantsvc.user", true);
        long user = id("grantsvc.user");
        Survey first = newSurvey();
        Survey second = newSurvey();

        access.setSurveys(user, Set.of(first.surveyKey, second.surveyKey));
        assertEquals(Set.of(first.surveyKey, second.surveyKey), access.surveysOf(user));
        assertEquals(2, access.find(user).orElseThrow().surveys());
        assertEquals(2, access.users().stream().filter(u -> u.id() == user).findFirst().orElseThrow().surveys());
        assertEquals("grantsvc.admin", AuthorUsers.grant("grantsvc.user", first.surveyKey).grantedBy);

        access.setSurveys(user, Set.of(second.surveyKey));
        assertEquals(Set.of(second.surveyKey), access.surveysOf(user));
        assertTrue(row(first.surveyKey).authors().contains("grantsvc.admin"), "other users' grants are untouched");
    }

    /** UC-054 A5: a survey or a user that is gone is refused and nothing is stored. */
    @Test
    void aGoneSurveyOrUserIsRefused() {
        AuthorUsers.put("grantsvc.gone", true);
        long user = id("grantsvc.gone");
        Survey survey = newSurvey();
        UUID unknown = UUID.randomUUID();

        assertThrows(AuthoringException.class, () -> access.setAuthors(unknown, Set.of(user)));
        assertThrows(AuthoringException.class, () -> access.setAuthors(survey.surveyKey, Set.of(user, -1L)));
        assertThrows(AuthoringException.class, () -> access.setSurveys(user, Set.of(survey.surveyKey, unknown)));
        assertThrows(AuthoringException.class, () -> access.setSurveys(-1L, Set.of(survey.surveyKey)));
        assertTrue(access.surveysOf(user).isEmpty(), "nothing was stored");
        assertNull(AuthorUsers.grant("grantsvc.gone", unknown));
    }

    /** UC-054 Reference: a grant on a survey that is no longer there is not counted or shown. */
    @Test
    @TestTransaction
    void aGrantOnADeletedSurveyIsNotShown() {
        AuthorUsers.put("grantsvc.stale", true);
        long user = id("grantsvc.stale");
        new UserSurveyGrant(user, UUID.randomUUID(), "grantsvc.admin").persistAndFlush();
        assertTrue(access.surveysOf(user).isEmpty());
        assertEquals(0, access.find(user).orElseThrow().surveys());
    }
}

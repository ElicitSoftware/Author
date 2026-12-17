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

import com.elicitsoftware.author.access.model.AuthorUser;
import com.elicitsoftware.author.access.model.UserSurveyGrant;
import com.elicitsoftware.author.definition.DefinitionException;
import com.elicitsoftware.author.definition.ImportResult;
import com.elicitsoftware.author.definition.SurveyDefinitionImporter;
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

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** UC-054 A2, A3, BR-002: whoever creates or imports a survey is granted on it. */
@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class SurveyGrantsTest {

    @Inject
    SurveyService surveys;

    @Inject
    SurveyDefinitionImporter importer;

    @Inject
    SurveyGrants grants;

    private static InputStream definition(UUID key, String name) {
        return new ByteArrayInputStream(("# ELICIT_SURVEY_EXPORT_V1\n# survey_key: " + key + "\n\n"
                + "surveys: 1|" + key + "|" + name + "|1|" + name + "|||||\n").getBytes(StandardCharsets.UTF_8));
    }

    private static UserSurveyGrant grantOf(String username, UUID surveyKey) {
        AuthorUser user = AuthorUser.findByUsername(username);
        return user == null ? null : UserSurveyGrant.findById(new UserSurveyGrant.Key(user.id, surveyKey));
    }

    /** UC-003 BR-007, UC-054 A2: the creator is granted, in their own name, and becomes a known user. */
    @Test
    @TestTransaction
    @TestSecurity(user = "grants.creator", roles = {"elicit_author"})
    void creatingASurveyGrantsItsCreator() {
        Survey draft = new Survey();
        draft.name = "Granted " + UUID.randomUUID();
        draft.title = "Granted";
        Survey created = surveys.create(draft);

        UserSurveyGrant grant = grantOf("grants.creator", created.surveyKey);
        assertNotNull(grant, "the creator holds a grant on the new survey");
        assertEquals("grants.creator", grant.grantedBy, "UC-054 BR-007");
        assertNotNull(grant.grantedAt);
    }

    /** UC-005 BR-007, UC-054 A3: the importer is granted on the imported survey. */
    @Test
    @TestTransaction
    @TestSecurity(user = "grants.importer", roles = {"elicit_author"})
    void importingASurveyGrantsItsImporter() {
        UUID key = UUID.randomUUID();
        ImportResult imported = importer.importFile(definition(key, "Imported " + key));

        UserSurveyGrant grant = grantOf("grants.importer", imported.surveyKey());
        assertNotNull(grant, "the importer holds a grant on the imported survey");
        assertEquals("grants.importer", grant.grantedBy);
    }

    /** UC-054 BR-002, UC-005 BR-004: an import that fails leaves no grant, and no user either. */
    @Test
    @TestSecurity(user = "grants.failed", roles = {"elicit_author"})
    void aFailedImportLeavesNoGrant() {
        AuthorUsers.remove("grants.failed");
        UUID key = UUID.randomUUID();
        String file = "# ELICIT_SURVEY_EXPORT_V1\n# survey_key: " + key + "\n\n"
                + "surveys: 1|" + key + "|Failed " + key + "|1|Failed|||||\n"
                + "nonsense: 1|2\n";
        assertThrows(DefinitionException.class,
                () -> importer.importFile(new ByteArrayInputStream(file.getBytes(StandardCharsets.UTF_8))));
        assertNull(AuthorUsers.grant("grants.failed", key));
    }

    /** UC-054 BR-007: a grant already held is left as it was given. */
    @Test
    @TestTransaction
    @TestSecurity(user = "grants.twice", roles = {"elicit_author"})
    void aGrantAlreadyHeldIsKept() {
        UUID key = UUID.randomUUID();
        grants.grantCreator(key);
        grants.grantCreator(key);
        AuthorUser user = AuthorUser.findByUsername("grants.twice");
        assertEquals(1, UserSurveyGrant.count("id.userId = ?1 and id.surveyKey = ?2", user.id, key));
    }
}

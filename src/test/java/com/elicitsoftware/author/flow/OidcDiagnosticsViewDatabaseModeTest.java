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

import com.elicitsoftware.test.DatabaseAuthorizationTestProfile;
import com.elicitsoftware.test.PostgresTestResource;
import com.vaadin.browserless.quarkus.QuarkusBrowserlessTest;
import com.vaadin.flow.component.html.Pre;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import io.quarkus.test.security.TestSecurity;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * UC-038 BR-003: in the DATABASE mode the Authorization page says so, even for a session whose roles came
 * from the provider and so read {@code oidc} as their source (UC-056 BR-001).
 */
@QuarkusTest
@TestProfile(DatabaseAuthorizationTestProfile.class)
@QuarkusTestResource(PostgresTestResource.class)
class OidcDiagnosticsViewDatabaseModeTest extends QuarkusBrowserlessTest {

    @Test
    @TestSecurity(user = "oidc.dbmode.admin", roles = {"elicit_author_admin"})
    void theDatabaseModeIsNamed() {
        String info = find(Pre.class, navigate(OidcDiagnosticsView.class)).single().getText();
        assertTrue(info.contains("Authorization Mode: DATABASE"), info);
    }
}

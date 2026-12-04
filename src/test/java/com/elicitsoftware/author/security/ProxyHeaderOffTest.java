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
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.oneOf;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** UC-058 BR-004: with no header named, a request carrying one is not signed in by it. */
@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class ProxyHeaderOffTest {

    @Inject
    ProxyHeader proxyHeader;

    @Test
    void theHeaderIsIgnored() {
        assertFalse(proxyHeader.isEnabled());
        AuthorUsers.put("off.author", true, AuthorRoles.AUTHOR);
        given().redirects().follow(false).header("X-Forwarded-User", "off.author")
                .when().get("/api/authoring-spec").then().statusCode(not(oneOf(200, 403)));
    }
}

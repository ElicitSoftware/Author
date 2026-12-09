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
import io.restassured.specification.RequestSpecification;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.ConfigProvider;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * UC-058: a trusted proxy's {@code X-Forwarded-User} names the person; the roles come from
 * {@code author.user_roles} in the {@code DATABASE} mode.
 */
@QuarkusTest
@TestProfile(ProxyHeaderTestProfile.class)
@QuarkusTestResource(PostgresTestResource.class)
class ProxyHeaderSignInTest {

    /** A GET guarded by {@code @RolesAllowed(elicit_author)}. */
    private static final String AUTHOR_ONLY = "/api/authoring-spec";

    @Inject
    ProxyHeader proxyHeader;

    private RequestSpecification as(String username) {
        return given().redirects().follow(false).header(ProxyHeaderTestProfile.HEADER, username);
    }

    /** UC-058 steps 3 and 4: the header names the person and the database gives the role. */
    @Test
    void theHeaderNamesThePersonAndTheDatabaseGivesTheRole() {
        AuthorUsers.put("proxy.author", true, AuthorRoles.AUTHOR);
        as("proxy.author").when().get(AUTHOR_ONLY).then().statusCode(200);
    }

    /** UC-058 BR-001: the header grants no role by itself. */
    @Test
    void aNameWithoutAnAssignedRoleGetsNothing() {
        AuthorUsers.put("proxy.nobody", true);
        as("proxy.nobody").when().get(AUTHOR_ONLY).then().statusCode(403);
        as("proxy.unknown").when().get(AUTHOR_ONLY).then().statusCode(403);
    }

    /** UC-058 A2: no header, or an empty one, is no sign-in; the proxy is where people sign in. */
    @Test
    void noHeaderIsNoSignIn() {
        given().redirects().follow(false).when().get(AUTHOR_ONLY).then().statusCode(401);
        as("  ").when().get(AUTHOR_ONLY).then().statusCode(401);
    }

    /** UC-055: a person signed in through the proxy is recorded like any other. */
    @Test
    void theUsernameIsTheHeadersValue() {
        AuthorUsers.put("Proxy.Case", true, AuthorRoles.AUTHOR);
        as("Proxy.Case").when().get(AUTHOR_ONLY).then().statusCode(200);
        as("proxy.case").when().get(AUTHOR_ONLY).then().statusCode(403);
    }

    /** UC-058 BR-003 / BR-005: the identity provider is off, and the default trust list is reported. */
    @Test
    void namingTheHeaderTurnsTheIdentityProviderOff() {
        assertEquals("false", ConfigProvider.getConfig().getValue("quarkus.oidc.tenant-enabled", String.class));
        assertTrue(proxyHeader.isEnabled());
        assertTrue(proxyHeader.isTrustTooBroad(), "the test profile keeps the shipped trust list");
    }
}

package com.elicitsoftware.test;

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

import io.quarkus.test.junit.QuarkusTestProfile;

import java.util.Map;

/**
 * Runs Author in the {@code DATABASE} authorization mode with a first administrator named
 * (UC-056). Tests without this profile run in the default {@code OIDC} mode.
 */
public class DatabaseAuthorizationTestProfile implements QuarkusTestProfile {

    /** The first administrator the profile names (UC-056 A4). */
    public static final String BOOTSTRAP_ADMIN = "bootstrap.admin";

    @Override
    public Map<String, String> getConfigOverrides() {
        return Map.of(
                "elicit.authorization.mode", "DATABASE",
                "elicit.author.bootstrap-admin", BOOTSTRAP_ADMIN);
    }
}

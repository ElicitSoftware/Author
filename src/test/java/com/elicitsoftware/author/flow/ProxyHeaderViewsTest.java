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

import com.elicitsoftware.test.PostgresTestResource;
import com.elicitsoftware.test.ProxyHeaderTestProfile;
import com.vaadin.browserless.quarkus.QuarkusBrowserlessTest;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import io.quarkus.test.security.TestSecurity;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** UC-058 BR-005: with the header named and the shipped trust list, the System overview warns. */
@QuarkusTest
@TestProfile(ProxyHeaderTestProfile.class)
@QuarkusTestResource(PostgresTestResource.class)
class ProxyHeaderViewsTest extends QuarkusBrowserlessTest {

    @Test
    @TestSecurity(user = "proxy.admin", roles = {"elicit_author_admin"})
    void theOverviewWarnsAboutABroadTrustList() {
        navigate(SystemOverviewView.class);
        assertTrue(find(com.vaadin.flow.component.Component.class).all().stream()
                .anyMatch(c -> c.getId().filter(SystemOverviewView.PROXY_TRUST_WARNING_ID::equals).isPresent()));
    }
}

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
import com.elicitsoftware.author.i18n.Translations;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * UC-048 BR-004, UC-052 BR-004 (umbrella UC-020 BR-010): the form of an address that names a site
 * service, {@code {service:<name>}} followed by nothing or a path.
 */
class SiteServiceAddressesTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "{service:fhhs}/proband/report",
            "{service:fhhs}",
            "{service:fhhs}/",
            "{service:records-2}/notify?respondent={respondentId}",
            "{service:a}/x",
    })
    void accepted(String address) {
        assertTrue(SiteServiceAddresses.isReference(address));
        assertEquals(address.substring(address.indexOf('}') + 1), SiteServiceAddresses.check(address),
                "the rest is returned as written");
    }

    @Test
    void theLongestNameIs63Characters() {
        String name = "a" + "b".repeat(62);
        SiteServiceAddresses.check("{service:" + name + "}/r");
        assertEquals(Translations.get("error.siteService.nameInvalid"),
                assertThrows(AuthoringException.class, () -> SiteServiceAddresses.check("{service:" + name + "c}/r")).getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{service:}/r",              // no name
            "{service:FHHS}/r",          // upper case
            "{service:1fhhs}/r",         // starts with a digit
            "{service:-fhhs}/r",         // starts with a hyphen
            "{service:fh_hs}/r",         // underscore
            "{service:fh hs}/r",         // space
            "{service:fhhs/r",           // never closed
            "{Service:fhhs}/r",          // the prefix is lower case
            "{SERVICE:fhhs}/r",
    })
    void aBadNameIsRefused(String address) {
        assertTrue(SiteServiceAddresses.isReference(address), "an address beginning {service: is never read as another form");
        AuthoringException e = assertThrows(AuthoringException.class, () -> SiteServiceAddresses.check(address));
        assertEquals("url", e.field());
        assertEquals(Translations.get("error.siteService.nameInvalid"), e.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{service:fhhs}proband/report",   // no slash
            "{service:fhhs}:8080/report",     // a port is the site's
            "{service:fhhs}/pro band",        // a space
            "{service:fhhs}{service:pedigree}/svg",
    })
    void whatFollowsMustBeAPath(String address) {
        AuthoringException e = assertThrows(AuthoringException.class, () -> SiteServiceAddresses.check(address));
        assertEquals("url", e.field());
        assertEquals(Translations.get("error.siteService.pathInvalid"), e.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://fhhs/report", "/api/reports/respondent-summary", "x{service:fhhs}/r", ""})
    void theReferenceStandsOnlyAtTheStart(String address) {
        assertFalse(SiteServiceAddresses.isReference(address));
    }

    @Test
    void aReferenceAfterTheStartIsFound() {
        assertTrue(SiteServiceAddresses.referenceAfterStart("/x/{service:fhhs}/r"));
        assertTrue(SiteServiceAddresses.referenceAfterStart("{service:fhhs}/{SERVICE:pedigree}"));
        assertFalse(SiteServiceAddresses.referenceAfterStart("{service:fhhs}/r?q={respondentId}"));
    }
}

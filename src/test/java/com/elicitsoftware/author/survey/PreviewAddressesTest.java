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

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * UC-028 BR-001 and BR-004, UC-048 BR-007: the address of an issued preview and its access code.
 */
class PreviewAddressesTest {

    /** UC-048 BR-007: the browser-facing address wins over the one Author calls. */
    @Test
    void given_aPublicAddress_when_resolved_then_itIsUsed() {
        assertEquals("http://localhost:8085",
                PreviewAddresses.base(Optional.of(" http://localhost:8085 "), Optional.of("http://author-survey:8080")));
    }

    /** UC-048 BR-007: unset or blank, the address Author calls the preview at is used. */
    @Test
    void given_noPublicAddress_when_resolved_then_theCallAddressIsUsed() {
        assertEquals("http://localhost:8085", PreviewAddresses.base(Optional.empty(), Optional.of("http://localhost:8085")));
        assertEquals("http://localhost:8085", PreviewAddresses.base(Optional.of("  "), Optional.of("http://localhost:8085")));
        assertEquals("http://localhost:8085", PreviewAddresses.base(null, Optional.of("http://localhost:8085")));
    }

    /** UC-028 A2: with neither address set there is no preview. */
    @Test
    void given_noAddressAtAll_when_resolved_then_thereIsNone() {
        assertNull(PreviewAddresses.base(Optional.empty(), Optional.empty()));
        assertNull(PreviewAddresses.base(Optional.of(""), Optional.of(" ")));
        assertNull(PreviewAddresses.base(null, null));
    }

    /** UC-028 BR-004: the preview's address, then the survey's path, then the access code. */
    @Test
    void given_aPathAndACode_when_addressed_then_theyFollowThePreviewAddress() {
        assertEquals("http://localhost:8085/my-survey/BCDF2456GHJK",
                PreviewAddresses.of("http://localhost:8085", "my-survey", "BCDF2456GHJK"));
        assertEquals("https://preview.example.org/my-survey/BCDF2456GHJK",
                PreviewAddresses.of("https://preview.example.org/", "my-survey", "BCDF2456GHJK"));
    }

    /** UC-028 BR-001: twelve characters of the access code alphabet, and not the same code twice. */
    @Test
    void given_newCodes_when_drawn_then_theyAreTwelveCharactersOfTheAlphabetAndDiffer() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            String code = PreviewAddresses.newAccessCode();
            assertEquals(PreviewAddresses.CODE_LENGTH, code.length());
            assertTrue(code.chars().allMatch(c -> PreviewAddresses.ALPHABET.indexOf(c) >= 0), code);
            seen.add(code);
        }
        assertEquals(200, seen.size());
    }
}

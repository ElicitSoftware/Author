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

import java.security.SecureRandom;
import java.util.List;
import java.util.Optional;

/**
 * The addresses and access codes of an issued preview (UC-028): where an author's browser reaches
 * the preview Survey, the address of one preview, and the code Author issues for it.
 */
public final class PreviewAddresses {

    /** UC-028 BR-001: the longest access code the Survey login accepts. */
    public static final int CODE_LENGTH = 12;

    /**
     * UC-028 BR-001: letters and digits that are not mistaken for one another, the alphabet
     * Survey's own access codes use.
     */
    static final String ALPHABET = "BCDFGHJKLMNPQRSTVWXZbcdfghjklmnpqrstvwxz2456789"; // i18n:ignore an alphabet

    private static final SecureRandom RANDOM = new SecureRandom();

    private PreviewAddresses() {
    }

    /**
     * The preview Survey's address as a browser opens it (UC-048 BR-007): the browser-facing
     * address when one is set, else the address Author calls the preview at, else none.
     *
     * @param publicUrl {@code author.preview.survey.public-url}
     * @param url       {@code author.preview.survey.url}
     * @return the address, or {@code null} when neither is set
     */
    public static String base(Optional<String> publicUrl, Optional<String> url) {
        for (Optional<String> candidate : List.of(
                publicUrl == null ? Optional.<String>empty() : publicUrl,
                url == null ? Optional.<String>empty() : url)) {
            String address = candidate.map(String::strip).filter(u -> !u.isEmpty()).orElse(null);
            if (address != null) {
                return address;
            }
        }
        return null;
    }

    /**
     * UC-028 BR-004: the address of one preview, the preview Survey's address followed by the
     * survey's address path and the access code.
     *
     * @param base       the preview Survey's browser-facing address
     * @param urlPath    the survey's address path
     * @param accessCode the access code issued for this preview
     * @return the address the author's browser is sent to
     */
    public static String of(String base, String urlPath, String accessCode) {
        return (base.endsWith("/") ? base : base + "/") + urlPath + "/" + accessCode;
    }

    /**
     * UC-028 BR-001: a new access code, {@value #CODE_LENGTH} characters drawn at random.
     *
     * @return the code
     */
    public static String newAccessCode() {
        StringBuilder code = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            code.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }
}

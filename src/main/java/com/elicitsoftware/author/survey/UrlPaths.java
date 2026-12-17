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

import jakarta.persistence.EntityManager;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * A survey's address path (UC-004 BR-006): the Survey application serves the survey's login at
 * {@code /<path>} and an invitation link at {@code /<path>/<access code>} (Survey UC-001 BR-022).
 * The path is authored here, travels in the definition file as the last field of the
 * {@code surveys:} record, and is installed by Admin.
 */
public final class UrlPaths {

    private UrlPaths() {
    }

    /** The longest path the column holds. */
    public static final int MAX_LENGTH = 63;

    private static final Pattern VALID = Pattern.compile("[a-z0-9][a-z0-9_-]{0,62}");

    /**
     * Paths the Survey application serves itself, so no survey may have them (Survey UC-001
     * BR-023). The same list is in Admin's import and in Survey's V027 and V028.
     */
    public static final Set<String> RESERVED = Set.of(
            "section", "report", "review", "about", "version", "logout", "login",
            "api", "brand", "q", "vaadin", "icons", "images", "themes", "connect", "error",
            "aura", "lumo", "assets");

    /**
     * @param path a path, not null
     * @return whether it is lowercase letters, digits, {@code -} and {@code _}, starting with a
     *         letter or digit, at most {@value #MAX_LENGTH} characters
     */
    public static boolean isValid(String path) {
        return VALID.matcher(path).matches();
    }

    /**
     * The path a survey's name suggests: the name in lower case with every run of other
     * characters as one {@code -} ("Family History Survey" gives {@code family-history-survey}),
     * {@code survey} for a name with no letter or digit, and {@code -survey} appended to a
     * reserved word. Admin derives the same path for a file that carries none.
     *
     * @param name the survey's name, or null
     * @return a valid path that is not reserved
     */
    public static String slug(String name) {
        String slug = (name == null ? "" : name).toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        if (slug.isEmpty()) {
            slug = "survey";
        }
        if (slug.length() > 56) {
            slug = slug.substring(0, 56).replaceAll("-+$", "");
        }
        return RESERVED.contains(slug) ? slug + "-survey" : slug;
    }

    /**
     * @param em          the entity manager
     * @param path        a path
     * @param ownSurveyId the survey that may hold it already, or null
     * @return whether another survey in Author holds the path
     */
    public static boolean isTaken(EntityManager em, String path, Integer ownSurveyId) {
        return ((Number) em.createNativeQuery("SELECT count(*) FROM survey.surveys WHERE url_path = ?1 AND id <> ?2")
                .setParameter(1, path).setParameter(2, ownSurveyId == null ? -1 : ownSurveyId)
                .getSingleResult()).longValue() > 0;
    }

    /**
     * {@code base}, or {@code base-2}, {@code base-3} ... where another survey in Author holds it.
     *
     * @param em          the entity manager
     * @param base        a valid path
     * @param ownSurveyId the survey the path is for, or null for one not stored yet
     * @return a path no other survey in Author holds
     */
    public static String free(EntityManager em, String base, Integer ownSurveyId) {
        String candidate = base;
        for (int n = 2; isTaken(em, candidate, ownSurveyId); n++) {
            String suffix = "-" + n;
            candidate = base.substring(0, Math.min(base.length(), MAX_LENGTH - suffix.length())) + suffix;
        }
        return candidate;
    }
}

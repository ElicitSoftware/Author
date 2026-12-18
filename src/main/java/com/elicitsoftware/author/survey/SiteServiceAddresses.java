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

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * An address that names a site service (umbrella UC-020 BR-010; UC-048 BR-004, UC-052 BR-004):
 * {@code {service:<name>}} in place of a scheme and host, followed by nothing or a path. Each site
 * maps the name in the configuration of the modules that call it; Author only checks the form and
 * stores and exports the address exactly as entered. It never resolves a name or calls the address.
 */
public final class SiteServiceAddresses {

    private SiteServiceAddresses() {
    }

    /** How a site service reference begins. */
    public static final String PREFIX = "{service:";

    /** The name: lower-case letters, digits and hyphens, beginning with a letter, at most 63 characters. */
    public static final Pattern NAME = Pattern.compile("[a-z][a-z0-9-]{0,62}");

    private static final Pattern REFERENCE = Pattern.compile("^\\{service:([^}]*)}(.*)$", Pattern.DOTALL);

    /** What may follow the reference: nothing, or a path beginning with {@code /} without whitespace. */
    private static final Pattern REST = Pattern.compile("(/\\S*)?");

    /**
     * Whether the address is meant as a site service reference: it begins with {@link #PREFIX}, in
     * any case. Such an address is either valid or refused by {@link #check(String)}, never read
     * as some other form.
     *
     * @param address the address as entered, already stripped
     * @return true when it begins with the reference's prefix
     */
    public static boolean isReference(String address) {
        return address != null && address.regionMatches(true, 0, PREFIX, 0, PREFIX.length());
    }

    /**
     * Whether a reference stands anywhere but at the start, where the form does not allow it.
     *
     * @param address the address as entered, already stripped
     * @return true when {@link #PREFIX} appears, in any case, after the first character
     */
    public static boolean referenceAfterStart(String address) {
        return address != null && address.toLowerCase(Locale.ROOT).indexOf(PREFIX, 1) >= 0;
    }

    /**
     * Checks a site service address and returns the part after the reference, where a post-survey
     * action's placeholders may stand (UC-052 BR-010).
     *
     * @param address an address for which {@link #isReference(String)} holds
     * @return what follows the reference: empty, or a path beginning with {@code /}
     * @throws AuthoringException on the {@code url} field when the name or what follows it is wrong
     */
    public static String check(String address) {
        Matcher m = REFERENCE.matcher(address);
        if (!m.matches() || !address.startsWith(PREFIX) || !NAME.matcher(m.group(1)).matches()) {
            throw new AuthoringException(Translations.get("error.siteService.nameInvalid"), "url");
        }
        String rest = m.group(2);
        if (!REST.matcher(rest).matches()) {
            throw new AuthoringException(Translations.get("error.siteService.pathInvalid"), "url");
        }
        return rest;
    }
}

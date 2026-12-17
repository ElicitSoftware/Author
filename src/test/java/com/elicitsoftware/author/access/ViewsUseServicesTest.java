package com.elicitsoftware.author.access;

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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * NFR-027, UC-053 BR-003: no page reads or writes survey data itself. Everything under
 * {@code flow} goes through the guarded services, so a page cannot show a survey its author is
 * not granted on.
 */
class ViewsUseServicesTest {

    /** A Panache call on an entity that belongs to a survey, an entity manager, or the unguarded loader. */
    private static final Pattern DIRECT_ACCESS = Pattern.compile(
            "\\b(Survey|Step|Section|Question|StepsSections|SectionsQuestion|Relationship|SelectGroup|SelectItem"
                    + "|Ontology|Metadata|Report|ReportItem|Translation|PostSurveyAction|Respondent)"
                    + "\\s*\\.\\s*(<[^>]+>\\s*)?(find|list|count|stream|delete|update|persist|getEntityManager)\\w*\\s*\\("
                    + "|\\bEntityManager\\b|\\bTokenSamples\\s*\\.\\s*load\\s*\\(|\\.persist(AndFlush)?\\s*\\(");

    @Test
    void noViewReadsSurveyDataItself() throws IOException {
        Path flow = SurveyGuardCoverageTest.moduleRoot().resolve("src/main/java/com/elicitsoftware/author/flow");
        List<String> problems = new ArrayList<>();
        int scanned = 0;
        try (Stream<Path> files = Files.walk(flow)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).sorted().toList()) {
                scanned++;
                List<String> lines = Files.readAllLines(file);
                for (int i = 0; i < lines.size(); i++) {
                    String code = lines.get(i).replaceAll("//.*$", "").replaceAll("^\\s*\\*.*$", "");
                    Matcher m = DIRECT_ACCESS.matcher(code);
                    if (m.find()) {
                        problems.add(flow.relativize(file) + ":" + (i + 1) + "  " + m.group());
                    }
                }
            }
        }
        assertTrue(scanned > 30, "the scan found the views: " + scanned);
        assertTrue(problems.isEmpty(), "Pages must reach survey data through the guarded services:\n"
                + String.join("\n", problems));
    }
}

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
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * NFR-027, UC-053 BR-003 and BR-004: every bean of the survey and definition packages is guarded
 * or on the reviewed list below, and every method of a guarded bean names its survey or says it
 * concerns none. A bean or method added without thought fails here before it can expose a survey.
 */
class SurveyGuardCoverageTest {

    private static final List<String> PACKAGES = List.of(
            "com.elicitsoftware.author.survey", "com.elicitsoftware.author.definition");

    /** Beans that reach no survey's data on their own, each with the reason it is left unguarded. */
    private static final Map<String, String> UNGUARDED = Map.of(
            "ContentLanguages", "the configured language list; no survey data",
            "DisplayOrdering", "ordering arithmetic used only by guarded services, some of it over rows already loaded",
            "RenameLedger", "in-memory notes written by guarded services; holds no database access",
            "ReportingChangeLedger", "in-memory notes written by guarded services; holds no database access",
            "StaleTranslationLedger", "in-memory notes written by guarded services; holds no database access",
            "PreviewSurveyClient", "calls the preview Survey for SurveyService.delete, which is guarded");

    static Path moduleRoot() {
        Path dir = Path.of("").toAbsolutePath();
        while (dir != null && !Files.exists(dir.resolve("pom.xml"))) {
            dir = dir.getParent();
        }
        if (dir == null) {
            throw new IllegalStateException("pom.xml not found above " + Path.of("").toAbsolutePath());
        }
        return dir;
    }

    private static List<Class<?>> beans() throws IOException, ClassNotFoundException {
        Path root = moduleRoot().resolve("src/main/java");
        List<Class<?>> beans = new ArrayList<>();
        for (String pkg : PACKAGES) {
            try (Stream<Path> files = Files.list(root.resolve(pkg.replace('.', '/')))) {
                for (Path file : files.filter(f -> f.toString().endsWith(".java")).sorted().toList()) {
                    String name = file.getFileName().toString().replace(".java", "");
                    Class<?> type = Class.forName(pkg + "." + name);
                    if (type.isAnnotationPresent(jakarta.enterprise.context.ApplicationScoped.class)
                            || type.isAnnotationPresent(jakarta.enterprise.context.RequestScoped.class)
                            || type.isAnnotationPresent(jakarta.enterprise.context.Dependent.class)
                            || type.isAnnotationPresent(jakarta.inject.Singleton.class)) {
                        beans.add(type);
                    }
                }
            }
        }
        return beans;
    }

    @Test
    void everyBeanIsGuardedOrOnTheReviewedList() throws Exception {
        List<String> problems = new ArrayList<>();
        for (Class<?> bean : beans()) {
            boolean guarded = bean.isAnnotationPresent(SurveyGuarded.class);
            boolean listed = UNGUARDED.containsKey(bean.getSimpleName());
            if (guarded == listed) {
                problems.add(bean.getSimpleName() + (guarded ? " is guarded and also listed as unguarded"
                        : " is neither @SurveyGuarded nor on the reviewed list"));
            }
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    @Test
    void everyMethodOfAGuardedBeanNamesItsSurveyOrOptsOut() throws Exception {
        List<String> problems = new ArrayList<>();
        int checked = 0;
        for (Class<?> bean : beans()) {
            if (!bean.isAnnotationPresent(SurveyGuarded.class)) {
                continue;
            }
            for (Method method : bean.getDeclaredMethods()) {
                int modifiers = method.getModifiers();
                if (Modifier.isPrivate(modifiers) || Modifier.isStatic(modifiers) || method.isSynthetic()) {
                    continue; // not intercepted: reachable only through a method that is
                }
                checked++;
                if (SurveyGuardInterceptor.bindingOf(method) == null) {
                    problems.add(bean.getSimpleName() + "." + method.getName()
                            + java.util.Arrays.toString(method.getParameterTypes()));
                }
            }
        }
        assertTrue(checked > 100, "the scan found the services' methods: " + checked);
        assertTrue(problems.isEmpty(), "These methods name no survey (@SurveyId, a Survey or element parameter) and do"
                + " not carry @NotSurveyBound (UC-053 BR-004):\n" + String.join("\n", problems));
    }
}

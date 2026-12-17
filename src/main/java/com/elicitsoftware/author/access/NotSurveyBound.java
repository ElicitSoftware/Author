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

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares that a method of a {@link SurveyGuarded} bean concerns no single survey, so no grant
 * is asked of it (UC-053 BR-004): it lists the caller's own surveys, makes a new one, or reads
 * what every survey shares. The authoring role is still required. The reason is for the reader
 * and the reviewer; without this annotation such a method is refused.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface NotSurveyBound {

    /**
     * Why the method needs no survey.
     *
     * @return the reason
     */
    String value();
}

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

import jakarta.enterprise.context.ApplicationScoped;

/** A guarded bean for {@link SurveyAccessTest}: what the guard does with calls of each kind. */
@ApplicationScoped
@SurveyGuarded
public class SelfInvokingProbe {

    /**
     * Names no survey and calls a method that does.
     *
     * @param surveyId the survey
     */
    @NotSurveyBound("the probe's way in; the method it calls names the survey")
    public void outer(int surveyId) {
        inner(surveyId);
    }

    /**
     * Names its survey.
     *
     * @param surveyId the survey
     */
    public void inner(@SurveyId int surveyId) {
    }

    /**
     * Neither names a survey nor opts out.
     *
     * @param surveyId not marked
     */
    public void forgotten(int surveyId) {
    }
}

package com.elicitsoftware.author.preview;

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

import com.elicitsoftware.author.security.AuthorRoles;
import com.elicitsoftware.author.survey.SurveyService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.core.Response;

import java.net.URI;

/**
 * Where the Preview in Survey link leads, from every page of a survey (UC-028, BR-006): Author issues a preview of the survey and
 * sends the browser on to it. The link is an address of Author's own, so the preview's address,
 * which carries the access code, is built only when an author asks and is on no page (BR-004).
 */
@Path("/preview")
public class PreviewResource {

    @Inject
    SurveyService surveys;

    /** Creates the resource; CDI injects the service. */
    public PreviewResource() {
        // CDI managed bean
    }

    /**
     * Issues a preview of the survey and redirects to it.
     *
     * @param surveyId the survey's id
     * @return 303 to the preview; 404 when the survey does not exist, the author is not granted
     *         on it (UC-028 A1, the same answer for both) or no preview address is configured (A2)
     */
    @GET
    @Path("/{surveyId}")
    @RolesAllowed(AuthorRoles.AUTHOR)
    public Response preview(@PathParam("surveyId") int surveyId) {
        // UC-053 BR-002: hidden, not refused.
        if (!surveys.previewAvailable() || surveys.find(surveyId).isEmpty()) {
            return Response.status(Response.Status.NOT_FOUND).header("Cache-Control", "no-store").build();
        }
        return Response.seeOther(URI.create(surveys.preview(surveyId)))
                .header("Cache-Control", "no-store")
                .build();
    }
}

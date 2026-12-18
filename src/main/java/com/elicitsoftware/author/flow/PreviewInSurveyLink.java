package com.elicitsoftware.author.flow;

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

import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.shared.Tooltip;
import com.vaadin.flow.theme.lumo.LumoUtility;

/**
 * Preview in Survey, as every page of one survey shows it (UC-028 BR-006): drawn as a button at
 * the end of the page's toolbar, the same on every page.
 *
 * <p>It is a plain link to Author's own {@code /api/preview/<survey id>}, which issues the preview
 * when it is followed (UC-028 BR-001, BR-004), opened in a new tab with {@code rel="noopener"}: a
 * link the browser follows itself is not stopped by a pop-up blocker, as a tab opened from a
 * server round trip would be. It is hidden until {@link #show} is given a survey and a preview
 * address is configured (UC-028 A2).</p>
 */
public class PreviewInSurveyLink extends Anchor {

    /** Builds the link, hidden; {@link #show} points it at a survey. */
    public PreviewInSurveyLink() {
        Icon icon = VaadinIcon.EXTERNAL_LINK.create();
        icon.setSize("var(--lumo-icon-size-s)"); // i18n:ignore CSS; the size of a button's icon
        add(icon, new Span(getTranslation("previewInSurveyLink.label")));
        setTarget("_blank");
        setRouterIgnore(true);
        getElement().setAttribute("rel", "noopener"); // i18n:ignore an attribute value
        Tooltip.forComponent(this).setText(getTranslation("previewInSurveyLink.tooltip"));
        // A button's look (UC-028 BR-006); margin-inline-start:auto puts it at the toolbar's end.
        addClassNames(LumoUtility.Display.INLINE_FLEX, LumoUtility.AlignItems.CENTER, LumoUtility.Gap.SMALL,
                LumoUtility.Padding.Horizontal.MEDIUM, LumoUtility.Height.MEDIUM, LumoUtility.BorderRadius.MEDIUM,
                LumoUtility.Background.CONTRAST_5, LumoUtility.TextColor.PRIMARY, LumoUtility.FontWeight.SEMIBOLD,
                LumoUtility.FontSize.MEDIUM, LumoUtility.Whitespace.NOWRAP);
        getStyle().set("margin-inline-start", "auto").set("text-decoration", "none"); // i18n:ignore CSS
        setVisible(false);
    }

    /**
     * Points the link at the survey's preview, or hides it when no preview address is configured
     * (UC-028 A2).
     *
     * @param surveyId the survey the page works on
     * @param available whether a preview address is configured ({@code SurveyService.previewAvailable()})
     */
    public void show(int surveyId, boolean available) {
        setVisible(available);
        if (available) {
            setHref("api/preview/" + surveyId); // i18n:ignore an address
        }
    }
}

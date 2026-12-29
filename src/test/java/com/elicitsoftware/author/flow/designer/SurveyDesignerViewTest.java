package com.elicitsoftware.author.flow.designer;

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

import com.elicitsoftware.author.flow.MainLayout;
import com.elicitsoftware.author.flow.StructureNavigationTree;
import com.elicitsoftware.author.flow.SurveyEditorView;
import com.elicitsoftware.author.flow.SurveysView;
import com.elicitsoftware.author.survey.DisplayOrdering;
import com.elicitsoftware.author.survey.RuleService;
import com.elicitsoftware.author.survey.StructureNode;
import com.elicitsoftware.model.ActionType;
import com.elicitsoftware.model.OperatorType;
import com.elicitsoftware.model.Relationship;
import com.elicitsoftware.model.SectionsQuestion;
import com.elicitsoftware.model.Step;
import com.elicitsoftware.model.StructuralElement;
import com.elicitsoftware.model.Question;
import com.elicitsoftware.model.QuestionType;
import com.elicitsoftware.model.Survey;
import com.elicitsoftware.test.PostgresTestResource;
import com.vaadin.browserless.quarkus.QuarkusBrowserlessTest;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.Html;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.dnd.DragStartEvent;
import com.vaadin.flow.component.dnd.DropEvent;
import io.quarkus.test.TestTransaction;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class SurveyDesignerViewTest extends QuarkusBrowserlessTest {

    @Inject
    DisplayOrdering ordering;

    @Inject
    EntityManager em;

    @Inject
    RuleService rules;

    @Inject
    com.elicitsoftware.author.survey.SurveyStructureQuery structureQuery;

    private Survey fixture() {
        return Survey.find("name", "AuthorFixture").firstResult();
    }

    private SurveyDesignerView open(Survey s) {
        return navigate(SurveyDesignerView.class, Map.of(SurveyEditorView.SURVEY_ID, String.valueOf(s.id)));
    }

    private MainLayout layout() {
        return (MainLayout) UI.getCurrent().getChildren().filter(MainLayout.class::isInstance).findFirst().orElseThrow();
    }

    private DropZone zone(SurveyDesignerView view, StructureNode container, int index, StructureNode.Kind accepts) {
        return find(DropZone.class, view).all().stream()
                .filter(z -> z.spot().accepts() == accepts && z.spot().index() == index
                        && (container == null ? z.spot().container() == null
                        : z.spot().container() != null && z.spot().container().durableId().equals(container.durableId())))
                .findFirst().orElseThrow();
    }

    @Test
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void drawsLanesWithClosedCardsAndKeepsTheTreeInTheDrawer() {
        SurveyDesignerView view = open(fixture());

        assertEquals(2, view.lanes.size(), "UC-006/UC-016: one lane per step in display order");
        assertEquals("Fixture Step One", view.lanes.get(0).node().label());
        assertTrue(view.lanes.stream().noneMatch(StepLane::isOpen), "steps start collapsed");
        // Expand both steps so their sections (and section-level insertion zones) render.
        view.toggleAndSelect(view.lanes.get(0).node());
        view.toggleAndSelect(view.lanes.get(1).node());

        StepLane first = view.lanes.get(0);
        assertEquals(2, first.cards.size());
        assertTrue(first.cards.stream().noneMatch(SectionCard::isOpen), "cards start closed");
        assertEquals("1", first.glyph.getText(), "the step glyph shows its order");
        assertNotNull(view.palette.questionChip(), "palette carries a draggable question glyph");

        StructureNavigationTree tree = find(StructureNavigationTree.class, layout()).single();
        assertEquals(fixture().id, tree.surveyId(), "UC-029 / user: the structure tree stays in the drawer");
        assertTrue(find(DropZone.class, view).all().size() >= 3 + 3 + 2, "insertion zones between steps and sections");
    }

    @Test
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void clickingACardOpensItSelectsItAndUpdatesTheBreadcrumb() {
        SurveyDesignerView view = open(fixture());
        SectionCard card = view.lanes.get(0).cards.get(0);

        view.toggleAndSelect(card.node());

        SectionCard reopened = view.lanes.get(0).cards.get(0);
        assertTrue(reopened.isOpen(), "the card reveals its questions");
        assertEquals(2, reopened.rows.size());
        assertTrue(view.isSelected(reopened.node()));
        String crumbs = view.breadcrumb.getChildren().map(c -> c.getElement().getText()).reduce("", String::concat);
        assertTrue(crumbs.contains(view.getTranslation("surveyDesignerView.crumb.step", "Fixture Step One"))
                && crumbs.contains(view.getTranslation("surveyDesignerView.crumb.section", "Fixture Section A")), crumbs);

        view.select(reopened.rows.get(1).node());
        crumbs = view.breadcrumb.getChildren().map(c -> c.getElement().getText()).reduce("", String::concat);
        assertTrue(crumbs.contains(view.getTranslation("surveyDesignerView.crumb.question", "FixtureQ2")), crumbs);
        assertTrue(view.lanes.get(0).cards.get(0).isOpen(), "the selected question's card stays open");
    }

    @Test
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void aQuestionRowSelectsOnTheFirstClickAndEditsOnTheSecond() {
        // UC-011 trigger, #181: a click on a question row selects it at once, with no wait to rule
        // out a double click; the second click of a double click opens the question's editor.
        SurveyDesignerView view = open(fixture());
        view.toggleAndSelect(view.lanes.get(0).node());
        view.toggleAndSelect(view.lanes.get(0).cards.get(0).node());
        QuestionRow row = view.lanes.get(0).cards.get(0).rows.get(1);

        ComponentUtil.fireEvent(row, click(row, 1));
        assertTrue(view.isSelected(row.node()), "the first click selects the row");
        assertEquals("true", row.getElement().getAttribute("aria-selected"));
        assertTrue(find(QuestionDialog.class).all().isEmpty(), "a single click opens no editor");

        ComponentUtil.fireEvent(row, click(row, 2));
        QuestionDialog dialog = find(QuestionDialog.class).single();
        assertTrue(dialog.isOpened(), "the second click of a double click opens the question's editor");
        assertTrue(view.isSelected(row.node()), "the row stays selected behind the editor");
    }

    /** A browser click on {@code component}; {@code count} is the click's place in a double click. */
    private static ClickEvent<Component> click(Component component, int count) {
        return new ClickEvent<>(component, true, 0, 0, 0, 0, count, 0, false, false, false, false);
    }

    @Test
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void selectingAndExpandingRedrawNothingAndReadNothing() {
        // UC-006 BR-003, Author#179: a selection or an expand/collapse changes the board in place,
        // and the breadcrumb, preview and drawer follow it without reading the survey again.
        SurveyDesignerView view = open(fixture());
        StepLane lane = view.lanes.get(0);
        SectionCard card = lane.cards.get(0);

        Statistics statistics = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        boolean wasEnabled = statistics.isStatisticsEnabled();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        try {
            view.toggleAndSelect(lane.node());
            assertTrue(lane.isOpen() && lane.hasClassName("open"), "the lane opens in place");
            assertEquals("true", lane.header.getElement().getAttribute("aria-expanded"));
            assertEquals("true", lane.getElement().getAttribute("aria-selected"));

            view.toggleAndSelect(card.node());
            assertTrue(card.isOpen(), "the card opens in place");
            assertNull(lane.getElement().getAttribute("aria-selected"), "the selection mark leaves the lane");
            assertEquals("true", card.getElement().getAttribute("aria-selected"));

            QuestionRow row = card.rows.get(1);
            view.select(row.node());
            assertEquals("true", row.getElement().getAttribute("aria-selected"));
            assertNull(card.getElement().getAttribute("aria-selected"));
            String crumbs = view.breadcrumb.getChildren().map(c -> c.getElement().getText()).reduce("", String::concat);
            assertTrue(crumbs.contains(view.getTranslation("surveyDesignerView.crumb.question", "FixtureQ2")), crumbs);

            view.toggleAndSelect(lane.node());
            assertFalse(lane.isOpen() || lane.hasClassName("open"), "the lane closes in place");
            assertEquals("false", lane.header.getElement().getAttribute("aria-expanded"));

            assertSame(lane, view.lanes.get(0), "no lane was rebuilt");
            assertSame(card, view.lanes.get(0).cards.get(0), "no card was rebuilt");
            assertEquals(0, statistics.getPrepareStatementCount(), "nothing was read from the survey");
        } finally {
            statistics.setStatisticsEnabled(wasEnabled);
        }
    }

    @Test
    @TestTransaction
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void draggingAStepGlyphOntoTheFirstZoneReordersTheSteps() {
        Survey s = fixture();
        SurveyDesignerView view = open(s);
        StepLane second = view.lanes.get(1);

        ComponentUtil.fireEvent(second.header, new DragStartEvent<>(second.header, true, 0, 0, 0, 0)); // the whole header drags; the glyph is its handle
        assertTrue(view.board.getClassNames().contains("dragging"), "zones expand while a drag is in progress");
        DropZone target = zone(view, null, 0, StructureNode.Kind.STEP);
        ComponentUtil.fireEvent(target, new DropEvent<>(target, true, "move", 0, 0, 0, 0));

        assertEquals(List.of("Fixture Step Two", "Fixture Step One"),
                view.lanes.stream().map(l -> l.node().label()).toList(), "UC-016: the board reflects the new order");
        List<Step> steps = ordering.currentSteps(s.id);
        assertEquals("Fixture Step Two", steps.get(0).name);
        assertEquals(DisplayOrdering.displayKey(s.id, 1, 1), ordering.currentLane(s.id, steps.get(0).stepId).get(0).displayKey,
                "UC-016 BR-001: keys were recomputed");
        assertTrue(view.isSelected(view.lanes.get(0).node()), "the moved step stays selected");
    }

    @Test
    @TestTransaction
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void droppingASectionIntoAnotherLaneMountsIt() {
        Survey s = fixture();
        SurveyDesignerView view = open(s);
        // Expand Step Two so its section-level insertion zone is rendered (drop target).
        view.toggleAndSelect(view.lanes.get(1).node());
        SectionCard sectionA = view.lanes.get(0).cards.get(0);
        StructureNode stepTwo = view.lanes.get(1).node();

        ComponentUtil.fireEvent(sectionA.header, new DragStartEvent<>(sectionA.header, true, 0, 0, 0, 0));
        DropZone target = zone(view, stepTwo, 0, StructureNode.Kind.SECTION);
        ComponentUtil.fireEvent(target, new DropEvent<>(target, true, "move", 0, 0, 0, 0));

        assertEquals(2, view.lanes.get(0).cards.size(), "UC-015 BR-001: the original stays");
        assertEquals(2, view.lanes.get(1).cards.size());
        SectionCard mount = view.lanes.get(1).cards.get(0);
        assertEquals("Fixture Section A", mount.node().label());
        assertEquals(sectionA.node().durableId(), mount.node().durableId(), "UC-015 BR-001: the same section, not a copy");
        assertNotEquals(sectionA.node().assignmentId(), mount.node().assignmentId(), "a second assignment");
        assertTrue(mount.mountBadge.isVisible(), "both cards say 'in 2 steps'");
        assertTrue(view.isSelected(mount.node()), "the new mount is selected");
    }

    @Test
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void paletteDropOpensTheDialogAndCancelCreatesNothing() {
        SurveyDesignerView view = open(fixture());
        int lanesBefore = view.lanes.size();

        ComponentUtil.fireEvent(view.palette.stepChip, new DragStartEvent<>(view.palette.stepChip, true, 0, 0, 0, 0));
        DropZone target = zone(view, null, lanesBefore, StructureNode.Kind.STEP);
        ComponentUtil.fireEvent(target, new DropEvent<>(target, true, "copy", 0, 0, 0, 0));

        ElementDialog<?> dialog = find(ElementDialog.class).single();
        assertTrue(dialog.isOpened(), "UC-015 A4 / UC-016: a palette drop opens the dialog first");
        assertFalse(dialog.renameWarningShown(), "no rename warning when creating");
        test(dialog.cancel).click();
        assertEquals(lanesBefore, view.lanes.size(), "cancel creates nothing");
    }

    @Test
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void aNewQuestionStartsAsTextAndItsTypeIsChosenInTheDialog_UC011BR006() {
        SurveyDesignerView view = open(fixture());
        assertTrue(find(ComboBox.class, view.palette).all().isEmpty(), "UC-011 BR-006: the palette picks no type");
        assertEquals("vaadin:input", find(Icon.class, view.palette.questionChip()).single().getElement().getAttribute("icon"),
                "the question glyph is drawn as the TEXT question a new one starts as");
        view.toggleAndSelect(view.lanes.get(0).node());

        view.addChild(view.lanes.get(0).cards.get(0).node());

        QuestionDialog dialog = find(QuestionDialog.class).single();
        assertEquals("TEXT", dialog.questionType.getValue().name, "a new question opens on TEXT");
        QuestionType other = dialog.questionType.getListDataView().getItems()
                .filter(t -> !"TEXT".equals(t.name)).findFirst().orElseThrow();
        test(dialog.questionType).selectItem(other.name);
        assertEquals(other, dialog.questionType.getValue(), "the author changes the type in the dialog");
        test(dialog.cancel).click();
    }

    @Test
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void renamingAStepShowsTheRetroactiveWarningAndGatesSave() {
        SurveyDesignerView view = open(fixture());
        StructureNode stepOne = view.lanes.get(0).node();

        view.edit(stepOne);
        ElementDialog<?> dialog = find(ElementDialog.class).single();
        assertTrue(dialog.isOpened());
        assertFalse(dialog.renameWarningShown(), "UC-018 A2: no warning until the name changes");
        assertTrue(dialog.save.isEnabled());

        test(dialog.name).setValue("Fixture Step Uno");
        assertTrue(dialog.renameWarningShown(), "UC-018 step 4: renaming is retroactive");
        assertFalse(dialog.save.isEnabled(), "UC-018 step 4: Save waits for the acknowledgement");
        test(dialog.acknowledge).click();
        assertTrue(dialog.save.isEnabled(), "UC-018 step 5");

        test(dialog.name).setValue("Fixture Step One");
        assertFalse(dialog.renameWarningShown(), "back to the stored name: no warning");
        test(dialog.cancel).click();
    }

    @Test
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void selectingASectionPreviewsItAsARespondentSeesIt() {
        SurveyDesignerView view = open(fixture());
        assertTrue(view.preview.isVisible(), "the preview pane is on by default");
        assertTrue(view.preview.titles().isEmpty(), "nothing selected: nothing previewed");
        assertEquals(view.getTranslation("sectionPreview.hint.select"), view.preview.hint.getText());

        view.toggleAndSelect(view.lanes.get(0).node()); // Fixture Step One: Section A, Section B
        assertEquals(List.of("Fixture Section A", "Fixture Section B"), view.preview.titles(),
                "a step previews its sections as the pages the respondent walks through");
        assertEquals(4, view.preview.blocks().size(), "every current question of the step, in order");

        SectionCard sectionA = view.lanes.get(0).cards.get(0);
        view.toggleAndSelect(sectionA.node());
        assertEquals(List.of("Fixture Section A"), view.preview.titles(), "the section name is the page title");
        List<SectionPreview.Block> blocks = view.preview.blocks();
        assertEquals(2, blocks.size());
        assertTrue(blocks.get(0).field() instanceof Html, "FixtureQ1 is HTML: rendered, not an input");
        TextField name = (TextField) blocks.get(1).field();
        assertEquals("What is your name?", name.getLabel(), "the respondent reads the full text, not the short name");
        assertTrue(name.isRequiredIndicatorVisible(), "FixtureQ2 is required");
        assertTrue(blocks.stream().noneMatch(b -> "true".equals(b.box().getElement().getAttribute("aria-selected"))));

        view.select(view.lanes.get(0).cards.get(0).rows.get(1).node());
        blocks = view.preview.blocks();
        assertEquals(List.of("Fixture Section A"), view.preview.titles(), "a question previews its section");
        assertEquals("true", blocks.get(1).box().getElement().getAttribute("aria-selected"), "with that question highlighted");

        view.toggleAndSelect(view.lanes.get(0).cards.get(1).node()); // Section B: FixtureQ3 radio on FixtureYesNo
        @SuppressWarnings("unchecked")
        RadioButtonGroup<String> children = (RadioButtonGroup<String>) view.preview.blocks().get(0).field();
        assertEquals(List.of("Yes", "No"), children.getListDataView().getItems().toList(), "choice fields carry the real list options");

        view.showPreview.setValue(false);
        assertFalse(view.preview.isVisible(), "the pane can be hidden to give the board the whole width");
    }

    /**
     * UC-011 BR-004 / ElicitSoftware/Author#22: a sample answer reaches the preview escaped, because
     * it stands in for words the respondent typed and the runtime escapes those. Splicing it raw
     * previewed markup as markup where the site renders the tag itself, which is the one direction
     * of divergence that matters -- the author signs off on a page the respondent never sees.
     */
    @Test
    @TestTransaction
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void aSampleAnswerIsPreviewedEscapedAsTheSiteRendersIt() {
        Survey s = fixture();
        setSample(s, "FixtureQ2", "<b>Bob</b>");
        // Section C's one question, so the display-only path the issue is about has something to draw.
        setColumn(s, "FixtureQ5", "type_id", "(SELECT id FROM survey.question_types WHERE name = 'HTML')");
        setText(s, "FixtureQ5", "<p>Hello {<NAME>|friend}.</p>");
        textRuleOntoStepTwo(s, "NAME");

        SurveyDesignerView view = open(s);
        view.toggleAndSelect(view.lanes.get(1).cards.get(0).node()); // Fixture Step Two: Section C
        List<SectionPreview.Block> blocks = view.preview.blocks();
        assertEquals(1, blocks.size());

        assertEquals("<p>Hello &lt;b&gt;Bob&lt;/b&gt;.</p>", ((Html) blocks.get(0).field()).getInnerHtml(),
                "the respondent reads the literal tag, so the author must see the literal tag");
    }

    private void setSample(Survey s, String shortText, String sample) {
        em.createNativeQuery("UPDATE survey.questions SET sample = ?1 WHERE short_text = ?2 AND survey_id = ?3")
                .setParameter(1, sample).setParameter(2, shortText).setParameter(3, s.id).executeUpdate();
        em.flush();
        em.clear();
    }

    private void setText(Survey s, String shortText, String text) {
        em.createNativeQuery("UPDATE survey.questions SET text = ?1 WHERE short_text = ?2 AND survey_id = ?3")
                .setParameter(1, text).setParameter(2, shortText).setParameter(3, s.id).executeUpdate();
        em.flush();
        em.clear();
    }

    /** @param valueExpression inlined SQL, not a parameter: this is test-only and the callers are literals. */
    private void setColumn(Survey s, String shortText, String column, String valueExpression) {
        em.createNativeQuery("UPDATE survey.questions SET " + column + " = " + valueExpression
                        + " WHERE short_text = ?1 AND survey_id = ?2")
                .setParameter(1, shortText).setParameter(2, s.id).executeUpdate();
        em.flush();
        em.clear();
    }

    /** A Text rule reading FixtureQ2 and landing on every question of step two. */
    private void textRuleOntoStepTwo(Survey s, String token) {
        SectionsQuestion upstream = SectionsQuestion.find(
                "questionId = (select q.questionId from Question q where q.shortText = ?1 and q.surveyId = ?2 and q.effectiveTo = ?3) and effectiveTo = ?3",
                "FixtureQ2", s.id, StructuralElement.SENTINEL).firstResult();
        Step one = Step.find("name = ?1 and effectiveTo = ?2", "Fixture Step One", StructuralElement.SENTINEL).firstResult();
        Step two = Step.find("name = ?1 and effectiveTo = ?2", "Fixture Step Two", StructuralElement.SENTINEL).firstResult();
        Relationship draft = new Relationship();
        draft.upstreamSqId = upstream.sectionsQuestionId;
        draft.upstreamStepId = one.stepId;
        draft.downstreamStepId = two.stepId;
        draft.operatorType = OperatorType.find("name", "FIELD_EXIST").firstResult();
        draft.actionType = ActionType.find("name", "TEXT").firstResult();
        draft.token = token;
        rules.create(s.id, draft);
        em.flush();
        em.clear();
    }

    @Test
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void everyDragHasAMenuEquivalent() {
        SurveyDesignerView view = open(fixture());
        StepLane lane = view.lanes.get(0);
        assertNotNull(lane.menu.find(view.getTranslation("designer.menu.moveDown")), "NFR-012: steps reorder from the menu");
        assertFalse(lane.menu.find(view.getTranslation("designer.menu.moveUp")).isEnabled(), "first step cannot move up");
        SectionCard card = lane.cards.get(0);
        for (String key : List.of("designer.menu.edit", "sectionCard.menu.addQuestion", "sectionCard.menu.copyToStep", "sectionCard.menu.alsoMountInStep",
                "designer.menu.reportingTags", "designer.menu.moveDown", "designer.menu.openDetails", "sectionCard.menu.removeFromStep")) {
            String label = view.getTranslation(key);
            assertNotNull(card.menu.find(label), "NFR-012: section menu has " + label);
        }
        view.toggleAndSelect(card.node());
        QuestionRow row = view.lanes.get(0).cards.get(0).rows.get(0);
        for (String key : List.of("designer.menu.edit", "questionRow.menu.alsoAddToSection", "designer.menu.reportingTags", "designer.menu.moveDown",
                "designer.menu.openDetails", "questionRow.menu.removeFromSection")) {
            String label = view.getTranslation(key);
            assertNotNull(row.menu.find(label), "NFR-012: question menu has " + label);
        }
        assertFalse(row.menu.find(view.getTranslation("designer.menu.moveUp")).isEnabled(), "first question cannot move up");
    }

    @Test
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void drawerToolboxHasCollapsiblePanelsWithListsSectionsAndQuestions() {
        SurveyDesignerView view = open(fixture());
        DesignerToolbox toolbox = view.toolbox();
        assertEquals(List.of(view.getTranslation("designerToolbox.controls"), view.getTranslation("designerToolbox.lists"),
                        view.getTranslation("designerToolbox.sections"), view.getTranslation("designerToolbox.questions")),
                List.of(toolbox.controlsPanel.getSummaryText(), toolbox.listsPanel.getSummaryText(),
                        toolbox.sectionsPanel.getSummaryText(), toolbox.questionsPanel.getSummaryText()));
        assertTrue(toolbox.controlsPanel.isOpened(), "the palette stays open by default");
        assertEquals(1, toolbox.lists.items.size(), "UC-014 step 1: the fixture's one list");
        assertEquals("FixtureYesNo", toolbox.lists.items.get(0).group().name);
        assertFalse(toolbox.lists.items.get(0).menu.find(view.getTranslation("common.remove")).isEnabled(), "UC-014 A2: in use by FixtureQ3");
        assertEquals(5, toolbox.questions.items.size(), "UC-011 A6: every current question once");
        assertNotNull(toolbox.questions.items.get(0).menu.find(view.getTranslation("questionBankPanel.menu.addToSection")), "NFR-012: keyboard route");
        assertEquals(List.of("Fixture Section A", "Fixture Section B", "Fixture Section C"),
                toolbox.sections.items.stream().map(r -> r.node().label()).toList(), "UC-015 A6: every current section once");
        assertEquals(view.getTranslation("sectionBankPanel.uses.one"), toolbox.sections.items.get(0).uses.getText());
        assertNotNull(toolbox.sections.items.get(0).menu.find(view.getTranslation("sectionBankPanel.menu.mountInStep")), "NFR-012: keyboard route");
    }

    @Test
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void panelSearchesFilterOnlyTheirOwnPanel() {
        SurveyDesignerView view = open(fixture());
        DesignerToolbox toolbox = view.toolbox();
        test(toolbox.questions.search).setValue("children");
        List<String> shown = toolbox.questions.items.stream().filter(Component::isVisible).map(r -> r.node().label()).toList();
        assertEquals(List.of("FixtureQ3", "FixtureQ4"), shown, "matches the question text, not only the short name");
        assertEquals(view.getTranslation("designerToolbox.questionsCount", 2), toolbox.questionsPanel.getSummaryText());
        assertEquals(view.getTranslation("designerToolbox.lists"), toolbox.listsPanel.getSummaryText(), "the Lists panel is untouched by the Questions search");
        assertEquals(1, toolbox.lists.items.stream().filter(Component::isVisible).count());
        test(toolbox.lists.search).setValue("yes");
        assertEquals(1, toolbox.lists.items.stream().filter(Component::isVisible).count(), "matches an option text of FixtureYesNo");
        assertEquals(view.getTranslation("designerToolbox.listsCount", 1), toolbox.listsPanel.getSummaryText());
        test(toolbox.lists.search).setValue("zzz");
        assertTrue(toolbox.lists.empty.isVisible(), "no list matches: the hint says so");
        assertEquals(view.getTranslation("designerToolbox.listsCount", 0), toolbox.listsPanel.getSummaryText());
        test(toolbox.questions.search).setValue("");
        assertEquals(5, toolbox.questions.items.stream().filter(Component::isVisible).count(), "cleared: everything back");
        assertEquals(view.getTranslation("designerToolbox.questions"), toolbox.questionsPanel.getSummaryText());
        test(toolbox.sections.search).setValue("section b");
        assertEquals(List.of("Fixture Section B"),
                toolbox.sections.items.stream().filter(Component::isVisible).map(r -> r.node().label()).toList());
        assertEquals(view.getTranslation("designerToolbox.sectionsCount", 1), toolbox.sectionsPanel.getSummaryText());
        assertEquals(view.getTranslation("designerToolbox.questions"), toolbox.questionsPanel.getSummaryText(), "the Questions panel is untouched by the Sections search");
        test(toolbox.sections.search).setValue("");
        assertEquals(view.getTranslation("designerToolbox.sections"), toolbox.sectionsPanel.getSummaryText());
    }

    @Test
    @TestTransaction
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void droppingAListOnAChoiceQuestionAssignsItAndOnATextQuestionIsRefused() {
        Survey s = fixture();
        SurveyDesignerView view = open(s);
        view.toggleAndSelect(view.lanes.get(0).cards.get(1).node());
        QuestionRow q3 = view.lanes.get(0).cards.get(1).rows.get(0); // RADIO
        ListPanel.Row list = view.toolbox().lists.items.get(0);
        view.useList(q3.node(), new PaletteList(list.group().selectGroupId, list.group().name));
        assertEquals(list.group().selectGroupId, Question.<Question>find("shortText", "FixtureQ3").firstResult().selectGroupId, "UC-014 step 7");
        view.toggleAndSelect(view.lanes.get(0).cards.get(0).node());
        QuestionRow q2 = view.lanes.get(0).cards.get(0).rows.get(1); // TEXT
        view.useList(q2.node(), new PaletteList(list.group().selectGroupId, list.group().name));
        assertNull(Question.<Question>find("shortText", "FixtureQ2").firstResult().selectGroupId, "UC-014 A3: refused, nothing changed");
    }

    @Test
    @TestTransaction
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void droppingABankQuestionIntoACardReusesIt() {
        Survey s = fixture();
        SurveyDesignerView view = open(s);
        StructureNode sectionC = view.lanes.get(1).cards.get(0).node();
        QuestionBankPanel.Row q2 = view.toolbox().questions.items.stream().filter(r -> r.node().label().equals("FixtureQ2")).findFirst().orElseThrow();
        view.onDrop(new BankQuestion(q2.node().durableId(), q2.node().label(), q2.node().detail()),
                new DropSpot(sectionC, 0, StructureNode.Kind.QUESTION));
        List<String> labels = view.childrenOf(view.lanes.get(1).cards.get(0).node()).stream().map(StructureNode::label).toList();
        assertEquals(List.of("FixtureQ2", "FixtureQ5"), labels, "UC-011 A6: the same question, placed first in Section C");
        assertEquals("in 2 sections", view.toolbox().questions.items.stream().filter(r -> r.node().label().equals("FixtureQ2")).findFirst().orElseThrow().uses.getText());
        StructureNode placed = view.childrenOf(view.lanes.get(1).cards.get(0).node()).get(0);
        assertNotEquals(q2.node().assignmentId(), placed.assignmentId(), "a second assignment");
        assertTrue(view.isSelected(placed), "UC-011 A6: the new row is selected, not the one the question already had");
    }

    @Test
    @TestTransaction
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void droppingARowIntoAnotherCardSelectsItsNewRow_UC011A4() {
        Survey s = fixture();
        SurveyDesignerView view = open(s);
        StructureNode q2 = node(s, StructureNode.Kind.QUESTION, "FixtureQ2");
        StructureNode sectionC = view.lanes.get(1).cards.get(0).node();
        view.onDrop(q2, new DropSpot(sectionC, 1, StructureNode.Kind.QUESTION));
        List<StructureNode> rows = view.childrenOf(view.lanes.get(1).cards.get(0).node());
        assertEquals(List.of("FixtureQ5", "FixtureQ2"), rows.stream().map(StructureNode::label).toList());
        assertNotEquals(q2.assignmentId(), rows.get(1).assignmentId(), "a second assignment");
        assertTrue(view.isSelected(rows.get(1)), "UC-011 A4: the new row is selected, not the one dragged");
        assertFalse(view.isSelected(q2));
    }

    @Test
    @TestTransaction
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void droppingABankSectionIntoALaneMountsItThereOnce() {
        Survey s = fixture();
        SurveyDesignerView view = open(s);
        StructureNode stepTwo = view.lanes.get(1).node();
        SectionBankPanel.Row a = view.toolbox().sections.items.stream().filter(r -> r.node().label().equals("Fixture Section A")).findFirst().orElseThrow();
        view.onDrop(new BankSection(a.node().durableId(), a.node().label()), new DropSpot(stepTwo, 0, StructureNode.Kind.SECTION));
        List<String> labels = view.childrenOf(view.lanes.get(1).node()).stream().map(StructureNode::label).toList();
        assertEquals(List.of("Fixture Section A", "Fixture Section C"), labels, "UC-015 A6: the same section, mounted first in Step Two");
        assertEquals(3, view.toolbox().sections.items.size(), "still one row per section, not per mount");
        assertEquals("in 2 steps", view.toolbox().sections.items.stream().filter(r -> r.node().label().equals("Fixture Section A")).findFirst().orElseThrow().uses.getText());
        view.onDrop(new BankSection(a.node().durableId(), a.node().label()), new DropSpot(stepTwo, 0, StructureNode.Kind.SECTION));
        assertEquals(List.of("Fixture Section A", "Fixture Section C"),
                view.childrenOf(view.lanes.get(1).node()).stream().map(StructureNode::label).toList(), "UC-015 A2: a second mount in the same step is refused");
    }

    @Test
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void taggedRowsAndCardsShowTheirTagBadge() {
        SurveyDesignerView view = open(fixture());
        StepLane lane = view.lanes.get(0);
        SectionCard sectionA = lane.cards.get(0);
        SectionCard sectionB = lane.cards.get(1);
        assertFalse(sectionA.tagBadge.isVisible(), "UC-021: an untagged section carries no badge");
        assertTrue(sectionB.tagBadge.isVisible());
        assertEquals("Gender = Female", TagBadge.text(sectionB.tagBadge), "UC-021 BR-003: a fixed value reads 'Tag = value'");
        view.toggleAndSelect(sectionB.node());
        SectionCard openB = view.lanes.get(0).cards.get(1);
        assertEquals("Has Children", TagBadge.text(openB.rows.get(0).tagBadge), "tag scoped to this section only");
        assertEquals("Age", TagBadge.text(openB.rows.get(1).tagBadge), "question-wide tag shows on its placement");
    }

    @Test
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void markedRowsAndCardsShowTheirReportBadge() {
        SurveyDesignerView view = open(fixture());
        StepLane lane = view.lanes.get(0);
        SectionCard sectionA = lane.cards.get(0);
        SectionCard sectionB = lane.cards.get(1);
        assertFalse(sectionA.reportBadge.isVisible(), "UC-049: an unmarked section carries no badge");
        assertTrue(sectionB.reportBadge.isVisible(), "Section B in Step One is on the administrator report");
        assertEquals(view.getTranslation("reportsView.tab.administrator"), ReportBadge.text(sectionB.reportBadge));
        view.toggleAndSelect(sectionB.node());
        SectionCard openB = view.lanes.get(0).cards.get(1);
        assertFalse(openB.rows.get(0).reportBadge.isVisible(), "FixtureQ3 is not marked");
        assertEquals(view.getTranslation("reportsView.tab.respondent"), ReportBadge.text(openB.rows.get(1).reportBadge),
                "UC-049 BR-002: a question-wide mark shows on its placement");
        assertNotNull(openB.rows.get(1).menu.find(view.getTranslation("designer.menu.reportMarks")), "UC-049 step 1: reachable from the row menu");
        view.reportMarks(openB.rows.get(1).node);
        com.elicitsoftware.author.flow.reports.ElementMarksDialog dialog = $(com.elicitsoftware.author.flow.reports.ElementMarksDialog.class).single();
        assertTrue(dialog.isOpened());
        assertEquals(1, dialog.grid.getGenericDataView().getItems().count(), "FixtureQ4 wherever it appears, on the respondent report");
        dialog.close();
    }

    @Test
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void reportingTagsMenuOpensTheElementsTagList() {
        SurveyDesignerView view = open(fixture());
        SectionCard sectionB = view.lanes.get(0).cards.get(1);
        assertNotNull(sectionB.menu.find(view.getTranslation("designer.menu.reportingTags")), "UC-021 step 1: reachable from the card menu");
        view.reportingTags(sectionB.node());
        com.elicitsoftware.author.flow.reporting.ElementTagsDialog dialog = find(com.elicitsoftware.author.flow.reporting.ElementTagsDialog.class).single();
        assertTrue(dialog.isOpened());
        assertEquals(1, dialog.grid.getGenericDataView().getItems().count(), "Section B as mounted in Step One carries Gender = Female");
        dialog.close();
        view.toggleAndSelect(sectionB.node());
        QuestionRow q3 = view.lanes.get(0).cards.get(1).rows.get(0);
        view.reportingTags(q3.node());
        dialog = find(com.elicitsoftware.author.flow.reporting.ElementTagsDialog.class).single();
        assertEquals(1, dialog.grid.getGenericDataView().getItems().count(), "FixtureQ3 is tagged in this section only");
        dialog.close();
    }

    @Test
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void leavingTheDesignerRestoresTheApplicationNavigation() {
        open(fixture());
        assertNotNull(find(StructureNavigationTree.class, layout()).single());
        navigate(SurveysView.class);
        assertNull(find(StructureNavigationTree.class, layout()).all().stream().findFirst().orElse(null),
                "UC-006 step 7: the drawer shows the application navigation again");
    }

    // ---- the address (UC-006 BR-003) --------------------------------------------------------

    private SurveyDesignerView openAt(Survey s, String select) {
        return UI.getCurrent().navigate(SurveyDesignerView.class,
                new com.vaadin.flow.router.RouteParameters(SurveyEditorView.SURVEY_ID, String.valueOf(s.id)),
                com.vaadin.flow.router.QueryParameters.of(SurveyDesignerView.SELECT, select)).orElseThrow();
    }

    @Test
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void anAddressSelectsAnElementByItsDurableId() {
        Survey s = fixture();
        StructureNode step = structureOf(s).roots().get(1);
        SurveyDesignerView view = openAt(s, "step:" + step.durableId());
        assertEquals(step, view.selected(), "UC-006 BR-003: the selection comes from the address");
    }

    @Test
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void anAddressNamingAnAssignmentSelectsTheElementInThatContainer() {
        Survey s = fixture();
        StructureNode section = node(s, StructureNode.Kind.SECTION, "Fixture Section C");
        StructureNode question = node(s, StructureNode.Kind.QUESTION, "FixtureQ4");

        assertEquals(section, openAt(s, "ss:" + section.assignmentId()).selected());
        SurveyDesignerView view = openAt(s, "sq:" + question.assignmentId());
        assertEquals(question, view.selected());
        assertEquals(question.assignmentId(), view.selected().assignmentId());
    }

    @Test
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void anAddressNamingARuleOpensItsEditorOverTheTarget() {
        Survey s = fixture();
        Relationship rule = Relationship.find("surveyId", s.id).firstResult();
        SurveyDesignerView view = openAt(s, "rule:" + rule.relationshipId);

        assertEquals(node(s, StructureNode.Kind.QUESTION, "FixtureQ4"), view.selected(),
                "UC-007 BR-009: the rule's target is selected under the editor");
        RelationshipDialog dialog = find(RelationshipDialog.class).single();
        assertTrue(dialog.isOpened(), "UC-007 BR-009: the rule's own editor is open");
        dialog.close();
    }

    @Test
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void anAddressThatNamesNothingSelectsNothing() {
        Survey s = fixture();
        assertNull(openAt(s, "question:999999").selected(), "UC-006 A2: no selection, not an error page");
        assertNull(openAt(s, "nonsense").selected());
        assertNull(openAt(s, "rule:999999").selected());
    }

    // ---- elements the board cannot draw (UC-015 A7, UC-011 A7) ------------------------------

    /** Takes Section C out of every step without the cascade, the way an import can leave one. */
    private void unmount(Survey s, StructureNode section) {
        em.createNativeQuery("UPDATE survey.steps_sections SET effective_to = now() WHERE survey_id = ?1 AND section_id = ?2")
                .setParameter(1, s.id).setParameter(2, section.durableId()).executeUpdate();
        em.flush();
        em.clear();
    }

    @Test
    @TestTransaction
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void theSectionsPanelHoldsASectionNoStepMounts() {
        Survey s = fixture();
        StructureNode sectionC = node(s, StructureNode.Kind.SECTION, "Fixture Section C");
        unmount(s, sectionC);

        SurveyDesignerView view = open(s);
        assertTrue(view.lanes.stream().flatMap(l -> l.cards.stream())
                        .noneMatch(c -> c.node().durableId().equals(sectionC.durableId())),
                "the board draws only what a lane holds");
        SectionBankPanel.Row row = view.toolbox().sections.items.stream()
                .filter(r -> r.node().durableId().equals(sectionC.durableId())).findFirst().orElseThrow();
        assertFalse(row.placed, "UC-015 A7: the panel marks it as being in no step");
        assertNotNull(row.menu.find(row.getTranslation("common.remove")),
                "UC-015 A7: no assignment to remove, so the element itself can be removed");
    }

    @Test
    @TestTransaction
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void anAddressForAnUnplacedSectionRevealsItInThePanel() {
        Survey s = fixture();
        StructureNode sectionC = node(s, StructureNode.Kind.SECTION, "Fixture Section C");
        unmount(s, sectionC);

        SurveyDesignerView view = openAt(s, "section:" + sectionC.durableId());
        assertNull(view.selected(), "nothing on the board to select");
        assertTrue(view.toolbox().sectionsPanel.isOpened(), "UC-007 BR-009: the panel that does hold it is opened");
        assertTrue(view.toolbox().sections.items.stream()
                        .filter(r -> r.node().durableId().equals(sectionC.durableId()))
                        .anyMatch(r -> r.hasClassName("designer-panel-row-revealed")),
                "UC-007 BR-009: and the row is marked");
    }

    @Test
    @TestTransaction
    @TestSecurity(user = "designer.author", roles = {"elicit_author"})
    void anUnplacedElementCanBeRemovedFromThePanel() {
        Survey s = fixture();
        StructureNode sectionC = node(s, StructureNode.Kind.SECTION, "Fixture Section C");
        unmount(s, sectionC);

        SurveyDesignerView view = open(s);
        view.removeUnplaced(view.toolbox().sections.items.stream()
                .filter(r -> r.node().durableId().equals(sectionC.durableId())).findFirst().orElseThrow().node());
        com.vaadin.flow.component.confirmdialog.ConfirmDialog dialog =
                find(com.vaadin.flow.component.confirmdialog.ConfirmDialog.class).single();
        ComponentUtil.fireEvent(dialog, new com.vaadin.flow.component.confirmdialog.ConfirmDialog.ConfirmEvent(dialog, true));

        assertTrue(view.toolbox().sections.items.stream().noneMatch(r -> r.node().durableId().equals(sectionC.durableId())),
                "UC-015 A7: the element itself is retired, so the panel no longer lists it");
    }

    private com.elicitsoftware.author.survey.SurveyStructureQuery.Tree structureOf(Survey s) {
        return structureQuery.tree(s.id, false);
    }

    private StructureNode node(Survey s, StructureNode.Kind kind, String label) {
        return structureOf(s).all().stream().filter(n -> n.kind() == kind && label.equals(n.label()))
                .findFirst().orElseThrow();
    }
}

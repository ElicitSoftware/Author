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

import com.elicitsoftware.author.AuthoringException;
import com.elicitsoftware.author.flow.PreviewInSurveyLink;
import com.elicitsoftware.author.flow.ElementView;
import com.elicitsoftware.author.flow.MainLayout;
import com.elicitsoftware.author.flow.SurveyEditorView;
import com.elicitsoftware.author.flow.SurveyModelGuideView;
import com.elicitsoftware.author.security.AuthorRoles;
import com.elicitsoftware.author.survey.DesignerAddress;
import com.elicitsoftware.author.survey.DesignerService;
import com.elicitsoftware.author.survey.ElementService;
import com.elicitsoftware.author.survey.RelationshipQuery;
import com.elicitsoftware.author.survey.ReportingService;
import com.elicitsoftware.author.survey.ListService;
import com.elicitsoftware.model.SelectGroup;
import com.elicitsoftware.author.flow.reporting.ElementTagsDialog;
import com.elicitsoftware.author.survey.RuleService;
import com.elicitsoftware.author.survey.StructureNode;
import com.elicitsoftware.author.survey.SurveyService;
import com.elicitsoftware.author.survey.TokenSamples;
import com.elicitsoftware.author.survey.StaleTranslationLedger;
import com.elicitsoftware.author.flow.translations.TranslationsView;
import com.elicitsoftware.author.survey.SurveyStructureQuery;
import com.elicitsoftware.model.ActionType;
import com.elicitsoftware.model.Question;
import com.elicitsoftware.model.Relationship;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.elicitsoftware.model.Section;
import com.elicitsoftware.model.SectionsQuestion;
import com.elicitsoftware.model.Step;
import com.elicitsoftware.model.StepsSections;
import com.elicitsoftware.model.Survey;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.dnd.DropEffect;
import com.vaadin.flow.component.dnd.DropTarget;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.NotFoundException;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteParameters;
import com.vaadin.flow.router.RouterLink;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The designer board (UC-011, UC-015, UC-016, UC-018): steps as lanes, sections as collapsible
 * cards, questions as rows; every glyph a drag handle, every drag with a menu equivalent. The
 * board is rebuilt from {@link SurveyStructureQuery} after each change; selection is mirrored in
 * the breadcrumb, the drawer tree and the address (UC-006 BR-003).
 */
@Route(value = "survey/:" + SurveyEditorView.SURVEY_ID + "(\\d+)/design", layout = MainLayout.class)
@RolesAllowed(AuthorRoles.AUTHOR)
public class SurveyDesignerView extends Div implements BeforeEnterObserver, HasDynamicTitle {

    public static final String SELECT = "select";

    @Inject
    SurveyService surveyService;

    @Inject
    SurveyStructureQuery structureQuery;

    @Inject
    StaleTranslationLedger staleTranslations;

    @Inject
    DesignerService designer;

    @Inject
    ElementService elements;

    @Inject
    RuleService rules;

    @Inject
    RelationshipQuery relationshipQuery;

    @Inject
    ReportingService reporting;

    @Inject
    com.elicitsoftware.author.survey.ReportMarkService reportMarks;

    @Inject
    ListService listService;

    private static final ObjectMapper JSON = new ObjectMapper();

    Survey survey;
    SurveyStructureQuery.Tree tree;
    StructureNode selected;
    // Open (expanded) step and section nodes, keyed by kind so a step id and an assignment id
    // of the same number never collide. Steps have a null assignmentId, so they key on the step id.
    final Set<String> openNodes = new HashSet<>();

    /**
     * What the preview shows beside the selection, read with the board and dropped by every
     * {@link #render()}, so a selection reads nothing again (Author#179).
     */
    private record PreviewData(Map<Integer, Question> questions, Map<Integer, List<String>> optionTexts,
                               TokenSamples samples, Set<String> ruleShown) {
    }

    /** The preview's data as of the last render; {@code null} until the preview first needs it. */
    private PreviewData previewData;

    final Div breadcrumb = new Div();
    final Div board = new Div();
    final Checkbox showRemoved = new Checkbox();
    /** UC-020 BR-008: one checkbox per kind of rule, keyed by action name ({@code survey.action_types.name}). */
    final Map<String, Checkbox> ruleKinds = new java.util.LinkedHashMap<>();
    final Checkbox showPreview = new Checkbox(true);
    /** The board and, beside it, the respondent's view of the selection (the right-hand pane). */
    final Div split = new Div();
    final SectionPreview preview = new SectionPreview();
    final RuleArrowsOverlay overlay = new RuleArrowsOverlay();
    final Button overview = new Button(VaadinIcon.ARROW_LEFT.create());
    /** UC-028 BR-006: the preview, at the end of the toolbar as on every page of the survey. */
    final PreviewInSurveyLink previewLink = new PreviewInSurveyLink();
    final Button addStep = new Button(VaadinIcon.PLUS.create());
    final List<StepLane> lanes = new ArrayList<>();
    DesignerPalette palette;
    DesignerToolbox toolbox;
    /** Reporting-tag labels per board node ("ss-"/"sq-" + assignment id), rebuilt with the board (UC-021). */
    final Map<String, List<String>> tagLabels = new java.util.HashMap<>();
    /** Report-mark labels per board node, rebuilt with the board (UC-049). */
    final Map<String, List<String>> markLabels = new java.util.HashMap<>();
    /** Every drop target on the board with what it takes, rebuilt with the board (UC-006 BR-007). */
    private final List<Admission> admissions = new ArrayList<>();
    /** The targets refusing the drag in flight, given back their drop effect when it ends. */
    private final List<DropTarget<?>> refusing = new ArrayList<>();

    private record Admission(DropTarget<?> target, Predicate<DragPayload> takes) {
    }

    /** Builds the board, the preview pane, the view toggles and the rule-arrow overlay's listeners. */
    public SurveyDesignerView() {
        addClassName("designer");
        breadcrumb.addClassName("designer-breadcrumb");
        showRemoved.setLabel(getTranslation("surveyDesignerView.showRemoved"));
        showPreview.setLabel(getTranslation("surveyDesignerView.showPreview"));
        overview.setText(getTranslation("surveyDesignerView.overview"));
        addStep.setText(getTranslation("surveyDesignerView.addStep"));
        breadcrumb.getElement().setAttribute("aria-label", getTranslation("surveyDesignerView.breadcrumb.aria"));
        board.addClassName("designer-board");
        // UC-006 BR-009: the page remembers how far the board is scrolled, for rebuildBoard().
        board.addAttachListener(e -> board.getElement().executeJs(
                "const board = this;"
                        + "const scroller = () => {"
                        + "  for (let n = board; n; n = n.assignedSlot || n.parentNode || n.host) {"
                        + "    if (n.nodeType === 1 && /auto|scroll/.test(getComputedStyle(n).overflowY)) return n;"
                        + "  }"
                        + "  return document.scrollingElement;"
                        + "};"
                        + "const from = scroller();"
                        + "board.__place = {scroller, top: from.scrollTop};"
                        + "(from === document.scrollingElement ? window : from).addEventListener('scroll',"
                        + "  () => { board.__place.top = from.scrollTop; }, {passive: true});"));
        showRemoved.addValueChangeListener(e -> load());
        ruleKind("SHOW", "surveyDesignerView.ruleKinds.show");
        ruleKind("REPEAT", "surveyDesignerView.ruleKinds.repeat");
        ruleKind("TEXT", "surveyDesignerView.ruleKinds.replace");
        showPreview.addValueChangeListener(e -> {
            preview.setVisible(Boolean.TRUE.equals(e.getValue()));
            refreshPreview(null, null);
        });
        split.addClassName("designer-split");
        split.add(board, preview);
        overlay.addConnectRequestedListener(e -> connectRequested(e.sourceAnchor(), e.targetAnchor(), e.mountAnchor(), e.action()));
        overlay.addEdgeSelectedListener(e -> editRule(e.edgeId()));
        overlay.addEdgeRepointedListener(e -> repoint(e.edgeId(), e.end(), e.targetAnchor(), e.mountAnchor()));
        overview.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
        overview.addClickListener(e -> getUI().ifPresent(ui -> ui.navigate(SurveyEditorView.class,
                new RouteParameters(SurveyEditorView.SURVEY_ID, String.valueOf(survey.id)))));
        // Keyboard-reachable way to add a step (NFR-012): the palette glyph is drag-only.
        addStep.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
        addStep.addClickListener(e -> addStepFromSelection());
    }

    /** Adds the checkbox that shows or hides one kind of rule, its glyph beside its name (UC-020 BR-007, BR-008). */
    private void ruleKind(String action, String labelKey) {
        Glyph glyph = Glyph.rule(action);
        // The text beside it names the kind; the glyph would only make the checkbox's name read twice.
        glyph.getElement().setAttribute("aria-hidden", "true");
        Span label = new Span(glyph, new Span(getTranslation(labelKey)));
        label.addClassName("designer-rule-kind");
        Checkbox kind = new Checkbox(true);
        kind.setLabelComponent(label);
        kind.addValueChangeListener(e -> render());
        ruleKinds.put(action, kind);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        int id = event.getRouteParameters().getInteger(SurveyEditorView.SURVEY_ID).orElse(-1);
        Optional<Survey> found = surveyService.find(id);
        if (found.isEmpty()) {
            event.rerouteToError(NotFoundException.class, getTranslation("surveyDesignerView.noSurvey", String.valueOf(id)));
            return;
        }
        survey = found.get();
        previewLink.show(survey.id, surveyService.previewAvailable()); // UC-028 BR-006, A2
        if (palette == null) {
            palette = new DesignerPalette(this::paletteDragStarted, this::dragEnded);
            toolbox = new DesignerToolbox(this, palette);
            // The palette (add-tools + rule glyphs) now lives in the drawer, placed there by
            // MainLayout.syncWith; the in-view bar keeps only the back link and the view toggles.
            Span caption = new Span(getTranslation("surveyDesignerView.ruleKinds.label"));
            caption.addClassName("designer-rule-kinds-caption");
            caption.getElement().setAttribute("aria-hidden", "true"); // the group's name says it
            Div kinds = new Div(caption);
            ruleKinds.values().forEach(kinds::add);
            kinds.addClassName("designer-rule-kinds");
            kinds.getElement().setAttribute("role", "group");
            kinds.getElement().setAttribute("aria-label", getTranslation("surveyDesignerView.ruleKinds.label"));
            HorizontalLayout toolbar = new HorizontalLayout(overview, addStep, kinds, showRemoved, showPreview, previewLink);
            toolbar.addClassName("designer-toolbar");
            toolbar.setAlignItems(HorizontalLayout.Alignment.CENTER);
            toolbar.setWidthFull();
            toolbar.setWrap(true);
            add(breadcrumb, toolbar, split);
        }
        List<String> select = event.getLocation().getQueryParameters().getParameters().getOrDefault(SELECT, List.of());
        DesignerAddress address = select.isEmpty() ? null : DesignerAddress.parse(select.get(0)).orElse(null);
        tree = structureQuery.tree(survey.id, Boolean.TRUE.equals(showRemoved.getValue()));
        selected = address == null ? null : resolve(address);
        openAncestors(selected);
        render();
        scrollToSelected();
        if (address != null && DesignerAddress.RULE.equals(address.kind())) {
            // UC-007 BR-009: an address naming a rule opens the rule's editor over its target.
            editRule(address.id());
        } else if (address != null && selected == null) {
            // The board holds no such element. It may still be one the survey has but has placed
            // nowhere, which lives in the drawer panels (UC-006 BR-003a).
            revealUnplaced(address);
        }
    }

    /** UC-007 BR-009: show an element the board cannot draw in the panel that does hold it. */
    private void revealUnplaced(DesignerAddress address) {
        if (toolbox == null) {
            return;
        }
        boolean found = switch (address.kind()) {
            case DesignerAddress.SECTION -> toolbox.revealSection(address.id());
            case DesignerAddress.QUESTION -> toolbox.revealQuestion(address.id());
            default -> false;
        };
        if (found) {
            info(getTranslation(DesignerAddress.SECTION.equals(address.kind())
                    ? "surveyDesignerView.revealedUnplacedSection" : "surveyDesignerView.revealedUnplacedQuestion"));
        }
    }

    // ---- state -----------------------------------------------------------------------------

    /**
     * The survey on the board.
     *
     * @return the survey, or {@code null} before the view is entered
     */
    public Survey survey() {
        return survey;
    }

    /**
     * The selected node.
     *
     * @return the selected node, or {@code null} when nothing is selected
     */
    public StructureNode selected() {
        return selected;
    }

    /**
     * The tools palette, placed in the drawer by {@link MainLayout} (built in {@code beforeEnter}).
     *
     * @return the palette, or {@code null} before the view is first entered
     */
    public DesignerPalette palette() {
        return palette;
    }

    /**
     * The drawer toolbox: palette, lists and questions panels above the tree.
     *
     * @return the toolbox, or {@code null} before the view is first entered
     */
    public DesignerToolbox toolbox() {
        return toolbox;
    }

    void load() {
        tree = structureQuery.tree(survey.id, Boolean.TRUE.equals(showRemoved.getValue()));
        selected = selected == null ? null : find(selected.kind(), selected.durableId(), selected.assignmentId());
        openAncestors(selected);
        render();
        warnAboutStaleTranslations();
    }

    /**
     * FR-060: after a save that changed a translated wording, say which languages it invalidated.
     * <p>
     * The notification does not dismiss itself and carries a link to the Translations page, because
     * the consequence is invisible otherwise: every affected string quietly falls back to the base
     * language at every site until it is translated again.
     */
    private void warnAboutStaleTranslations() {
        for (String[] entry : staleTranslations.drain(survey.id)) {
            Notification notification = new Notification();
            notification.addThemeVariants(NotificationVariant.LUMO_CONTRAST);
            notification.setPosition(Notification.Position.BOTTOM_START);
            Button open = new Button(getTranslation("designer.staleTranslations.open"), e -> {
                notification.close();
                getUI().ifPresent(ui -> ui.navigate(TranslationsView.class,
                        new RouteParameters(SurveyEditorView.SURVEY_ID, String.valueOf(survey.id))));
            });
            open.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
            Button dismiss = new Button(getTranslation("common.close"), e -> notification.close());
            dismiss.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
            notification.add(new HorizontalLayout(
                    new Span(getTranslation("designer.staleTranslations", entry[0], entry[2], entry[1])),
                    open, dismiss));
            notification.open();
        }
    }

    /**
     * Redraws everything from the survey: the board, the panels, the preview and the drawer tree.
     * Run after anything that changes the survey or the board's makeup; a selection or an
     * expand/collapse runs {@link #showSelection()} instead.
     */
    private void render() {
        rebuildBoard();
        Map<Integer, Question> questions = currentQuestions();
        Map<Integer, List<String>> optionTexts = survey == null ? Map.of() : listService.optionTexts(survey.id);
        refreshToolbox(questions, optionTexts);
        previewData = null;
        refreshPreview(questions, optionTexts);
        updateBreadcrumb();
        syncAddress();
        mainLayout().ifPresent(layout -> {
            layout.refreshStructureTree(); // the drawer tree reads the same tables; keep it in step (UC-006 BR-003)
            layout.syncWith(this);
        });
    }

    /**
     * Shows a new selection or expansion on the board as it is (Author#179): the lanes, cards and
     * rows are built whether open or not, so only their open state and selection mark change.
     * Then what follows the selection -- the rules' anchor, the preview, the breadcrumb, the
     * address and the drawer tree's highlight (UC-006 BR-003). Nothing is read from the survey;
     * the panels and the drawer tree's contents do not depend on the selection.
     */
    private void showSelection() {
        if (lanes.isEmpty() && tree != null && !tree.roots().isEmpty()) {
            render();
            return;
        }
        for (StepLane lane : lanes) {
            lane.show(isOpen(lane.node()), isSelected(lane.node()));
            for (SectionCard card : lane.cards) {
                card.show(isOpen(card.node()), isSelected(card.node()));
                for (QuestionRow row : card.rows) {
                    row.showSelected(isSelected(row.node()));
                }
            }
        }
        overlay.setSelectedAnchor(anchorOf(selected));
        refreshPreview(null, null);
        updateBreadcrumb();
        syncAddress();
        mainLayout().ifPresent(layout -> layout.syncWith(this));
    }

    private void rebuildBoard() {
        // A drop rebuilds the board, so the dragged element (and its dragend) never comes back. The
        // drop targets go with it; the new ones take everything until the next drag starts.
        admissions.clear();
        refusing.clear();
        dragEnded();
        board.removeAll();
        lanes.clear();
        collectTagLabels();
        collectMarkLabels();
        List<StructureNode> roots = tree.roots();
        for (int i = 0; i < roots.size(); i++) {
            board.add(new DropZone(this, new DropSpot(null, i, StructureNode.Kind.STEP)));
            StepLane lane = new StepLane(this, roots.get(i), i + 1, childrenOf(roots.get(i)), i, roots.size());
            lanes.add(lane);
            board.add(lane);
        }
        board.add(new DropZone(this, new DropSpot(null, roots.size(), StructureNode.Kind.STEP)));
        overlay.setEdges(edgesJson());
        overlay.setSelectedAnchor(anchorOf(selected));
        board.add(overlay);
        // UC-006 BR-009: the browser lets go of the scroll position while the lanes are out, and the
        // board would be seen from its top. This runs with the new lanes in, before anything is
        // painted and before a scroll to the selection (scrollToSelected), which then starts here.
        board.getElement().executeJs("if (this.__place) this.__place.scroller().scrollTop = this.__place.top;");
        if (roots.isEmpty()) {
            RouterLink guide = new RouterLink(SurveyModelGuideView.class);
            guide.setText(getTranslation("designer.guideLink"));
            Div empty = new Div(new Span(getTranslation("surveyDesignerView.emptyBoard") + " "), guide);
            empty.addClassName("designer-empty-board");
            board.add(empty);
        }
    }

    private void updateBreadcrumb() {
        breadcrumb.removeAll();
        RouterLink root = new RouterLink(survey.title == null || survey.title.isBlank() ? survey.name : survey.title, SurveyEditorView.class,
                new RouteParameters(SurveyEditorView.SURVEY_ID, String.valueOf(survey.id)));
        root.addClassName("designer-crumb");
        breadcrumb.add(root);
        List<StructureNode> path = new ArrayList<>();
        for (StructureNode n = selected; n != null; n = n.parent()) {
            path.add(0, n);
        }
        for (int i = 0; i < path.size(); i++) {
            StructureNode n = path.get(i);
            Span separator = new Span("›");
            separator.addClassName("designer-crumb-separator");
            separator.getElement().setAttribute("aria-hidden", "true");
            breadcrumb.add(separator);
            if (i == path.size() - 1) {
                Span current = new Span(crumbLabel(n));
                current.addClassNames("designer-crumb", "designer-crumb-current");
                current.getElement().setAttribute("aria-current", "location");
                breadcrumb.add(current);
            } else {
                Button crumb = new Button(crumbLabel(n), e -> select(n));
                crumb.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_SMALL);
                crumb.addClassName("designer-crumb");
                breadcrumb.add(crumb);
            }
        }
    }

    private String crumbLabel(StructureNode n) {
        return switch (n.kind()) {
            case STEP -> getTranslation("surveyDesignerView.crumb.step", n.label());
            case SECTION -> getTranslation("surveyDesignerView.crumb.section", n.label());
            case QUESTION -> getTranslation("surveyDesignerView.crumb.question", n.label());
        };
    }

    @Override
    public String getPageTitle() {
        return getTranslation("surveyDesignerView.pageTitle");
    }

    private void syncAddress() {
        String path = "survey/" + survey.id + "/design" + (selected == null ? "" : "?" + SELECT + "=" + selected.routeKind() + ":" + selected.durableId());
        getUI().ifPresent(ui -> ui.getPage().executeJs("history.replaceState(history.state, '', $0)", path));
    }

    private Optional<MainLayout> mainLayout() {
        UI ui = getUI().orElse(UI.getCurrent());
        return ui == null ? Optional.empty() : ui.getChildren().filter(MainLayout.class::isInstance).map(MainLayout.class::cast).findFirst();
    }

    /** UC-006 BR-003: what the address selects — an element, an element in one container, or a rule's target. */
    private StructureNode resolve(DesignerAddress address) {
        switch (address.kind()) {
            case DesignerAddress.MOUNT:
                return tree.findByAssignment(StructureNode.Kind.SECTION, address.id());
            case DesignerAddress.ASSIGNMENT:
                return tree.findByAssignment(StructureNode.Kind.QUESTION, address.id());
            case DesignerAddress.RULE:
                return tree.target(rules.any(survey.id, address.id()).orElse(null));
            default:
                try {
                    return find(StructureNode.Kind.valueOf(address.kind().toUpperCase()), address.id(), null);
                } catch (IllegalArgumentException e) {
                    return null;
                }
        }
    }

    private StructureNode find(StructureNode.Kind kind, Integer durableId, Integer assignmentId) {
        return tree.find(kind, durableId, assignmentId);
    }

    private void openAncestors(StructureNode node) {
        for (StructureNode n = node; n != null; n = n.parent()) {
            String key = openKey(n);
            if (key != null) {
                openNodes.add(key);
            }
        }
    }

    /** The overlay anchor id for a node: step-/ss-/sq- as the board tags its boxes. */
    private static String anchorOf(StructureNode node) {
        if (node == null) {
            return "";
        }
        return switch (node.kind()) {
            case STEP -> "step-" + node.durableId();
            case SECTION -> "ss-" + node.assignmentId();
            case QUESTION -> "sq-" + node.assignmentId();
        };
    }

    /** Mark a collapsible node (step or section) expanded so a new or moved child is visible. */
    void open(StructureNode node) {
        String key = node == null ? null : openKey(node);
        if (key != null) {
            openNodes.add(key);
        }
    }

    /** Expansion key for a collapsible node (step or section); null for questions and leaves. */
    private static String openKey(StructureNode node) {
        return switch (node.kind()) {
            case STEP -> "step-" + node.durableId();
            case SECTION -> "ss-" + node.assignmentId();
            default -> null;
        };
    }

    // ---- queries used by the components ------------------------------------------------------

    /**
     * The children of a node on the board, in board order.
     *
     * @param node a step or section
     * @return its sections or questions, empty when it has none
     */
    public List<StructureNode> childrenOf(StructureNode node) {
        return tree.childrenOf(node);
    }

    /**
     * How many steps the section is mounted in, not counting removed mounts.
     *
     * @param section a section node
     * @return the number of current mounts of the section on the board
     */
    public int mountCount(StructureNode section) {
        return (int) tree.all().stream().filter(n -> n.kind() == StructureNode.Kind.SECTION && !n.retired()
                && Objects.equals(n.durableId(), section.durableId())).count();
    }

    /**
     * Whether a step or section is expanded on the board.
     *
     * @param node the node
     * @return {@code true} when it is expanded; always {@code false} for a question
     */
    public boolean isOpen(StructureNode node) {
        String key = openKey(node);
        return key != null && openNodes.contains(key);
    }

    /**
     * Whether a node is the selected one: same kind, durable id and assignment.
     *
     * @param node the node
     * @return {@code true} when it is selected
     */
    public boolean isSelected(StructureNode node) {
        return selected != null && selected.kind() == node.kind() && Objects.equals(selected.durableId(), node.durableId())
                && Objects.equals(selected.assignmentId(), node.assignmentId());
    }

    // ---- interaction -------------------------------------------------------------------------

    /**
     * Selects a node, expands what holds it and redraws the board.
     *
     * @param node the node to select, or {@code null} to select nothing
     */
    public void select(StructureNode node) {
        selected = node;
        openAncestors(node);
        showSelection();
    }


    /**
     * From the drawer tree: the tree's nodes are equal by value to the board's. Selects the board's
     * node and scrolls it into view.
     *
     * @param node the node picked in the tree
     */
    public void selectFromTree(StructureNode node) {
        select(find(node.kind(), node.durableId(), node.assignmentId()));
        scrollToSelected();
    }

    /**
     * UC-011 A4, A6: selects the row a question just got in a section and brings it into view. The
     * question has another row already, and a section mounted in several steps shows the new one
     * in each, so the row is found by its assignment, in the card it was placed in when that card
     * is still on the board.
     *
     * @param placed  the assignment just made
     * @param section the section card the question was placed in
     */
    private void selectPlaced(SectionsQuestion placed, StructureNode section) {
        List<StructureNode> rows = tree.all().stream()
                .filter(n -> n.kind() == StructureNode.Kind.QUESTION && Objects.equals(n.assignmentId(), placed.id))
                .toList();
        select(rows.stream()
                .filter(n -> n.parent() != null && Objects.equals(n.parent().assignmentId(), section.assignmentId()))
                .findFirst()
                .orElse(rows.isEmpty() ? null : rows.get(0)));
        scrollToSelected();
    }

    /**
     * Bring the selected card into view. This runs after the board's changes reach the client,
     * whether it was rebuilt or only reopened; it looks only inside the board, since the preview
     * tags its boxes alike.
     */
    private void scrollToSelected() {
        if (selected == null) {
            return;
        }
        board.getElement().executeJs(
                "const el = this.querySelector('[data-node-id=\"' + $0 + '\"]');"
                        + "if (el) el.scrollIntoView({block: 'nearest', inline: 'nearest', behavior: 'smooth'});",
                anchorOf(selected));
    }

    /**
     * Expands or collapses a step or section, selects it and redraws the board.
     *
     * @param node the node; a question is only selected
     */
    public void toggleAndSelect(StructureNode node) {
        String key = openKey(node);
        if (key != null && !openNodes.remove(key)) {
            openNodes.add(key);
        }
        selected = node;
        openAncestors(node.parent());
        showSelection();
    }

    /** A drag of a list from the drawer: only the question rows take it (UC-014 step 6). */
    public void dragStarted() {
        markDrag(DragPayload.LIST);
    }

    /**
     * A drag of an element: only the targets that take this kind light up and lift.
     *
     * @param kind the kind of element dragged, or {@code null} to mark only that a drag is on
     * @see #markDrag(DragPayload)
     */
    public void dragStarted(StructureNode.Kind kind) {
        markDrag(kind == null ? null : DragPayload.of(kind));
    }

    /**
     * A drag from the palette. A rule glyph is dropped on the question it reads from (UC-019), not
     * on an insertion bar, so it marks the board for rules and the question rows light up instead.
     * Every other glyph marks the board for the kind it creates.
     */
    void paletteDragStarted(PaletteItem item) {
        markDrag(DragPayload.ofData(item));
    }

    /**
     * Marks the board for the duration of a drag: {@code dragging}, plus {@code dragging-<what>}
     * naming what is being dragged.
     * <p>
     * That second class is what lets only the valid targets light up, and lift above the rule-arrow
     * overlay — whose arrow hit bands and glyphs are themselves drag handles, and would otherwise be
     * what the pointer finds over a target (UC-016, UC-019, UC-020). Every target that does not take
     * the payload is switched to {@link DropEffect#NONE} until the drag ends: Vaadin gives it no
     * {@code v-drag-over-target} highlight, the pointer shows not-allowed, and the browser fires no
     * drop on it (UC-006 BR-007).
     */
    private void markDrag(DragPayload payload) {
        admitAll();
        board.addClassName("dragging");
        if (payload == null) {
            return;
        }
        board.addClassName(payload.cssClass());
        for (Admission admission : admissions) {
            if (!admission.takes().test(payload)) {
                admission.target().setDropEffect(DropEffect.NONE);
                refusing.add(admission.target());
            }
        }
    }

    /** Clears the drag marks from the board and gives every refusing target its drop effect back. */
    public void dragEnded() {
        board.removeClassName("dragging");
        for (DragPayload payload : DragPayload.values()) {
            board.removeClassName(payload.cssClass());
        }
        admitAll();
    }

    /** Gives every target refusing the last drag its drop effect back. */
    private void admitAll() {
        refusing.forEach(target -> target.setDropEffect(DropEffect.MOVE));
        refusing.clear();
    }

    /**
     * Registers a board drop target with what it takes (UC-006 BR-007). Each lane, card, row and
     * insertion bar calls this as it is built.
     */
    void admit(DropTarget<?> target, Predicate<DragPayload> takes) {
        admissions.add(new Admission(target, takes));
    }

    /**
     * Central drop dispatcher: palette items create, nodes reorder within or copy across containers.
     * A payload the spot does not take is refused with a warning; a removed node is ignored; a
     * failure is shown as an error notification.
     *
     * @param data the drag payload: a palette item, a section or question from the drawer panels, or a board node
     * @param spot where the drop landed
     */
    public void onDrop(Object data, DropSpot spot) {
        // A target that refuses the payload stops taking drops when the drag starts, but a drop can
        // land before the browser hears of it; it is answered, never ignored (UC-006 BR-007).
        if (!spot.takes(DragPayload.ofData(data))) {
            refuse(data, spot.container());
            return;
        }
        try {
            if (data instanceof PaletteItem item) {
                switch (item.kind()) {
                    case STEP -> createStepAt(spot.index());
                    case SECTION -> createSectionAt(spot.container(), spot.index());
                    case QUESTION -> createQuestionAt(spot.container(), spot.index());
                }
            } else if (data instanceof BankSection bank) {
                // UC-015 A6: a section from the drawer's Sections panel, mounted in the target step.
                StepsSections mount = designer.mountSection(survey.id, bank.sectionId(), spot.container().durableId(), spot.index());
                load();
                select(find(StructureNode.Kind.SECTION, bank.sectionId(), mount.stepsSectionsId));
                success(getTranslation("surveyDesignerView.sectionAlsoInStep", bank.label(), spot.container().label()));
            } else if (data instanceof BankQuestion bank) {
                // UC-011 A6: a question from the drawer's Questions panel, reused in the target section.
                SectionsQuestion placed = designer.assignQuestionInto(survey.id, bank.questionId(), spot.container().durableId(), spot.index());
                open(spot.container());
                load();
                selectPlaced(placed, spot.container());
                success(getTranslation("surveyDesignerView.questionAlsoInSection", bank.label(), spot.container().label()));
            } else if (data instanceof StructureNode node) {
                if (node.retired()) {
                    return;
                }
                Set<Integer> backwardBefore = backwardRules();
                switch (node.kind()) {
                    case STEP -> {
                        int from = indexIn(tree.roots(), node);
                        designer.moveStep(survey.id, node.durableId(), targetIndex(from, spot.index()));
                        afterMove(node, getTranslation("surveyDesignerView.movedStep", node.label()), backwardBefore);
                    }
                    case SECTION -> {
                        if (Objects.equals(node.parent().durableId(), spot.container().durableId())) {
                            int from = indexIn(childrenOf(spot.container()), node);
                            designer.moveSectionWithinStep(survey.id, node.assignmentId(), targetIndex(from, spot.index()));
                            afterMove(node, getTranslation("surveyDesignerView.movedSection", node.label()), backwardBefore);
                        } else {
                            // UC-015 main flow: a card dragged across lanes mounts the same section there.
                            StepsSections mount = designer.mountSection(survey.id, node.durableId(), spot.container().durableId(), spot.index());
                            load();
                            select(find(StructureNode.Kind.SECTION, node.durableId(), mount.stepsSectionsId));
                            success(getTranslation("surveyDesignerView.sectionAlsoInStep", node.label(), spot.container().label()));
                        }
                    }
                    case QUESTION -> {
                        if (Objects.equals(node.parent().durableId(), spot.container().durableId())) {
                            int from = indexIn(childrenOf(spot.container()), node);
                            designer.moveQuestionWithinSection(survey.id, node.assignmentId(), targetIndex(from, spot.index()));
                            afterMove(node, getTranslation("surveyDesignerView.movedQuestion", node.label()), backwardBefore);
                        } else {
                            // UC-011 A4: a row dragged across cards places the same question there.
                            SectionsQuestion placed = designer.assignQuestionInto(survey.id, node.durableId(), spot.container().durableId(), spot.index());
                            open(spot.container());
                            load();
                            selectPlaced(placed, spot.container());
                            success(getTranslation("surveyDesignerView.questionAlsoInSection", node.label(), spot.container().label()));
                        }
                    }
                }
            }
        } catch (AuthoringException ae) {
            error(ae.getMessage());
        }
    }

    /**
     * UC-006 BR-007: a refused drop says where that kind of element goes, or, landing on something
     * removed, that it has to be restored first (UC-011 A8, UC-014 A5, UC-015 A8, UC-016 A5, UC-019 A7).
     */
    void refuse(Object data, StructureNode target) {
        DragPayload payload = DragPayload.ofData(data);
        if (payload == null) {
            return;
        }
        if (target != null && target.retired()) {
            warning(getTranslation("surveyDesignerView.refused.removed", target.label()));
            return;
        }
        warning(switch (payload) {
            case STEP -> getTranslation("surveyDesignerView.refused.step");
            case SECTION -> getTranslation("surveyDesignerView.refused.section");
            case QUESTION -> getTranslation("surveyDesignerView.refused.question");
            case RULE -> getTranslation("surveyDesignerView.refused.rule");
            case LIST -> getTranslation("surveyDesignerView.refused.list");
        });
    }

    /**
     * Opens the editor for a node's element: the name dialog for a step or section, the question
     * dialog for a question. A failure is shown as an error notification.
     *
     * @param node the node to edit
     */
    public void edit(StructureNode node) {
        try {
            switch (node.kind()) {
                case STEP -> ElementDialog.step(designer.currentStep(survey.id, node.durableId()),
                        e -> designer.rename(survey.id, e), saved -> load()).open();
                case SECTION -> ElementDialog.section(designer.currentSection(survey.id, node.durableId()),
                        e -> designer.rename(survey.id, e), saved -> load()).open();
                case QUESTION -> new QuestionDialog(survey.id, designer.currentQuestion(survey.id, node.durableId()),
                        q -> designer.update(survey.id, q), saved -> load(), listService).open();
            }
        } catch (AuthoringException ae) {
            error(ae.getMessage());
        }
    }

    /**
     * Opens the dialog for a new section at the end of a step, or a new question at the end of a
     * section; does nothing for a question.
     *
     * @param node the step or section to add to
     */
    public void addChild(StructureNode node) {
        switch (node.kind()) {
            case STEP -> createSectionAt(node, childrenOf(node).size());
            case SECTION -> createQuestionAt(node, childrenOf(node).size());
            default -> { }
        }
    }

    /**
     * Moves a node among its siblings (the keyboard route for reordering). A failure is shown as an
     * error notification.
     *
     * @param node  the node to move
     * @param delta how many places to move it: negative earlier, positive later
     */
    public void move(StructureNode node, int delta) {
        try {
            Set<Integer> backwardBefore = backwardRules();
            switch (node.kind()) {
                case STEP -> designer.moveStep(survey.id, node.durableId(), indexIn(tree.roots(), node) + delta);
                case SECTION -> designer.moveSectionWithinStep(survey.id, node.assignmentId(), indexIn(childrenOf(node.parent()), node) + delta);
                case QUESTION -> designer.moveQuestionWithinSection(survey.id, node.assignmentId(), indexIn(childrenOf(node.parent()), node) + delta);
            }
            afterMove(node, switch (node.kind()) {
                case STEP -> getTranslation("surveyDesignerView.movedStep", node.label());
                case SECTION -> getTranslation("surveyDesignerView.movedSection", node.label());
                case QUESTION -> getTranslation("surveyDesignerView.movedQuestion", node.label());
            }, backwardBefore);
        } catch (AuthoringException ae) {
            error(ae.getMessage());
        }
    }

    /**
     * UC-015 A1: a real copy of a section from the card's menu — a drag across lanes mounts instead.
     * Opens a picker for the step to copy into.
     *
     * @param node the section to copy; any other kind is ignored
     */
    public void copyTo(StructureNode node) {
        if (node.kind() != StructureNode.Kind.SECTION) {
            return;
        }
        new PickerDialog<>(getTranslation("surveyDesignerView.copySection.title", node.label()), getTranslation("surveyDesignerView.copySection.label"), tree.roots(), StructureNode::label, step -> {
            try {
                Section copy = designer.duplicateSectionInto(survey.id, node.durableId(), step.durableId(), childrenOf(step).size());
                copiedSection(copy, step);
            } catch (AuthoringException ae) {
                error(ae.getMessage());
            }
        }).open();
    }

    /**
     * UC-015 A5 keyboard route: the same section in another step, chosen from a picker.
     *
     * @param section the section to mount
     */
    public void mountIn(StructureNode section) {
        new PickerDialog<>(getTranslation("surveyDesignerView.mountSection.title", section.label()), getTranslation("surveyDesignerView.mountSection.label"), tree.roots(), StructureNode::label, step -> {
            try {
                designer.mountSection(survey.id, section.durableId(), step.durableId(), childrenOf(step).size());
                load();
                success(getTranslation("surveyDesignerView.sectionAlsoInStep", section.label(), step.label()));
            } catch (AuthoringException ae) {
                error(ae.getMessage());
            }
        }).open();
    }

    /** The survey's current questions by durable id, read once per render for the panels and the preview. */
    private Map<Integer, Question> currentQuestions() {
        Map<Integer, Question> out = new java.util.LinkedHashMap<>();
        if (survey == null) {
            return out;
        }
        for (Question q : designer.currentQuestions(survey.id)) {
            out.put(q.questionId, q);
        }
        return out;
    }

    /** The Lists, Sections and Questions panels read the same tables as the board; keep them in step. */
    private void refreshToolbox(Map<Integer, Question> questions, Map<Integer, List<String>> optionTexts) {
        if (toolbox == null || survey == null || tree == null) {
            return;
        }
        java.util.Map<Integer, Long> users = new java.util.HashMap<>();
        java.util.Map<Integer, String> texts = new java.util.HashMap<>();
        for (Question q : questions.values()) {
            texts.put(q.questionId, q.text);
            if (q.selectGroupId != null) {
                users.merge(q.selectGroupId, 1L, Long::sum);
            }
        }
        java.util.Map<Integer, String> descriptions = new java.util.HashMap<>();
        for (Section sec : designer.currentSections(survey.id)) {
            descriptions.put(sec.sectionId, sec.description);
        }
        // UC-006 BR-008: a tool that could land nowhere on the board cannot be dragged, and says what
        // to add first. Each reason is null once that kind of element is on the board.
        String needsStep = tree.roots().stream().anyMatch(SurveyDesignerView::current) ? null
                : getTranslation("designer.needsStep");
        String needsSection = tree.all().stream().anyMatch(n -> n.kind() == StructureNode.Kind.SECTION && current(n)) ? null
                : Objects.requireNonNullElseGet(needsStep, () -> getTranslation("designer.needsSection"));
        String needsQuestion = tree.all().stream().anyMatch(n -> n.kind() == StructureNode.Kind.QUESTION && current(n)) ? null
                : Objects.requireNonNullElseGet(needsSection, () -> getTranslation("designer.needsQuestion"));
        palette.offer(needsStep, needsSection, needsQuestion);
        toolbox.lists.refresh(this, listService.lists(survey.id), listService.optionCounts(survey.id), users, optionTexts,
                needsQuestion);
        // UC-006 BR-003a: the panels are the survey's contents, so they hold the elements the board
        // cannot draw -- a section in no step, a question in no section.
        toolbox.sections.refresh(this, tree.all(), structureQuery.unplacedSections(survey.id), descriptions, needsStep);
        toolbox.questions.refresh(this, tree.placements(), structureQuery.unplacedQuestions(survey.id), texts, needsSection);
    }

    /** Neither the node nor anything it is placed in has been removed. */
    private static boolean current(StructureNode node) {
        for (StructureNode n = node; n != null; n = n.parent()) {
            if (n.retired()) {
                return false;
            }
        }
        return true;
    }

    /**
     * The right-hand pane: the selection as a respondent sees it. Its data is read the first time
     * the pane needs it after a render and reused for every selection until the next one.
     *
     * @param questions   the current questions when the caller has just read them, else {@code null}
     * @param optionTexts the lists' option texts when the caller has just read them, else {@code null}
     */
    private void refreshPreview(Map<Integer, Question> questions, Map<Integer, List<String>> optionTexts) {
        if (survey == null || tree == null || !preview.isVisible()) {
            return;
        }
        if (previewData == null) {
            Set<String> ruleShown = new HashSet<>();
            for (RelationshipQuery.RuleEdge edge : relationshipQuery.edges(survey.id, false)) {
                if ("SHOW".equals(edge.action())) {
                    ruleShown.add(edge.target());
                }
            }
            previewData = new PreviewData(questions != null ? questions : currentQuestions(),
                    optionTexts != null ? optionTexts : listService.optionTexts(survey.id),
                    rules.tokenSamples(survey.id), ruleShown);
        }
        preview.show(this, selected, previewData.questions(), previewData.optionTexts(), previewData.samples(),
                previewData.ruleShown());
    }

    // ---- lists (UC-014) ------------------------------------------------------------------------

    /**
     * UC-014 step 6: a list dropped on a question row becomes its options.
     *
     * @param question the question row; a removed question or any other kind is ignored
     * @param list     the list dropped on it
     */
    public void useList(StructureNode question, PaletteList list) {
        if (question.kind() != StructureNode.Kind.QUESTION || question.retired()) {
            return;
        }
        try {
            designer.assignList(survey.id, question.durableId(), list.selectGroupId());
            load();
            select(find(StructureNode.Kind.QUESTION, question.durableId(), question.assignmentId()));
            success(getTranslation("surveyDesignerView.questionUsesList", question.label(), list.name()));
        } catch (AuthoringException ae) {
            error(ae.getMessage());
        }
    }

    /** Opens the dialog for a new list. */
    public void newList() {
        new SelectGroupDialog(listService, survey.id, null, saved -> load()).open();
    }

    /**
     * Opens the dialog for editing a list. A failure is shown as an error notification.
     *
     * @param group the list to edit
     */
    public void editList(SelectGroup group) {
        try {
            new SelectGroupDialog(listService, survey.id, listService.list(survey.id, group.selectGroupId), saved -> load()).open();
        } catch (AuthoringException ae) {
            error(ae.getMessage());
        }
    }

    /**
     * UC-014 A2: removes a list after the author confirms.
     *
     * @param group the list to remove
     */
    public void removeList(SelectGroup group) {
        new ConfirmDialog(getTranslation("surveyDesignerView.removeList.title"), getTranslation("surveyDesignerView.removeList.text", group.name), getTranslation("common.remove"), e -> {
            try {
                listService.remove(survey.id, group.selectGroupId);
                load();
                success(getTranslation("surveyDesignerView.removedList", group.name));
            } catch (AuthoringException ae) {
                error(ae.getMessage());
            }
        }, getTranslation("common.cancel"), e -> { }).open();
    }

    /**
     * UC-011 A4/A6, keyboard route: the same question in a section chosen from a picker (row menu and Questions panel).
     *
     * @param question the question to place
     */
    public void addBankQuestionTo(StructureNode question) {
        new PickerDialog<>(getTranslation("surveyDesignerView.addQuestion.title", question.label()), getTranslation("surveyDesignerView.addQuestion.label"), sectionsDistinct(), this::sectionPath, section -> {
            try {
                SectionsQuestion placed = designer.assignQuestionInto(survey.id, question.durableId(), section.durableId(), childrenOf(section).size());
                open(section);
                load();
                selectPlaced(placed, section);
                success(getTranslation("surveyDesignerView.questionAlsoInSection", question.label(), section.label()));
            } catch (AuthoringException ae) {
                error(ae.getMessage());
            }
        }).open();
    }

    /**
     * The reporting tags shown as a badge on a row or card: "Tag" or "Tag = value".
     *
     * @param node a section or question node
     * @return the labels, empty when it carries none
     */
    public List<String> tagsOf(StructureNode node) {
        return tagLabels.getOrDefault(badgeKey(node), List.of());
    }

    private static String badgeKey(StructureNode node) {
        return (node.kind() == StructureNode.Kind.SECTION ? "ss-" : "sq-") + node.assignmentId();
    }

    /** One query per render: a question-wide tag lands on every placement of the question. */
    private void collectTagLabels() {
        tagLabels.clear();
        if (survey == null || tree == null) {
            return;
        }
        List<StructureNode> all = tree.all();
        for (ReportingService.Assignment a : reporting.assignments(survey.id)) {
            com.elicitsoftware.model.Metadata m = a.metadata();
            if (m.ontology == null || m.elementRef() == null) {
                continue;
            }
            String label = m.ontology.tag + (m.value == null ? "" : " = " + m.value);
            for (StructureNode n : all) {
                boolean hit = switch (m.elementRef()) {
                    case QUESTION -> n.kind() == StructureNode.Kind.QUESTION && Objects.equals(n.durableId(), m.questionId);
                    case SECTIONS_QUESTION -> n.kind() == StructureNode.Kind.QUESTION && Objects.equals(n.assignmentId(), m.sectionsQuestionId);
                    case STEPS_SECTIONS -> n.kind() == StructureNode.Kind.SECTION && Objects.equals(n.assignmentId(), m.stepsSectionsId);
                };
                if (hit) {
                    List<String> labels = tagLabels.computeIfAbsent(badgeKey(n), k -> new ArrayList<>());
                    if (!labels.contains(label)) {
                        labels.add(label);
                    }
                }
            }
        }
    }

    /**
     * The reports a row or card is marked for, as a badge (UC-049).
     *
     * @param node a section or question node
     * @return the report labels, each once, empty when it is marked for none
     */
    public List<String> marksOf(StructureNode node) {
        return markLabels.getOrDefault(badgeKey(node), List.of());
    }

    /** One query per render: a question-wide mark lands on every placement of the question. */
    private void collectMarkLabels() {
        markLabels.clear();
        if (survey == null || tree == null) {
            return;
        }
        List<StructureNode> all = tree.all();
        for (com.elicitsoftware.author.survey.ReportMarkService.Mark mark : reportMarks.marks(survey.id)) {
            com.elicitsoftware.model.ReportItem i = mark.item();
            if (i.elementRef() == null) {
                continue;
            }
            String label = i.reportType == com.elicitsoftware.model.ReportItem.ReportType.RESPONDENT
                    ? getTranslation("reportsView.tab.respondent") : getTranslation("reportsView.tab.administrator");
            for (StructureNode n : all) {
                boolean hit = switch (i.elementRef()) {
                    case QUESTION -> n.kind() == StructureNode.Kind.QUESTION && Objects.equals(n.durableId(), i.questionId);
                    case SECTIONS_QUESTION -> n.kind() == StructureNode.Kind.QUESTION && Objects.equals(n.assignmentId(), i.sectionsQuestionId);
                    case STEPS_SECTIONS -> n.kind() == StructureNode.Kind.SECTION && Objects.equals(n.assignmentId(), i.stepsSectionsId);
                };
                if (hit) {
                    List<String> labels = markLabels.computeIfAbsent(badgeKey(n), k -> new ArrayList<>());
                    if (!labels.contains(label)) {
                        labels.add(label);
                    }
                }
            }
        }
    }

    /**
     * UC-049 step 1: the report marks a question or section carries, editable in place.
     *
     * @param node the question or section; a step is ignored
     */
    public void reportMarks(StructureNode node) {
        if (node.kind() == StructureNode.Kind.STEP) {
            return;
        }
        new com.elicitsoftware.author.flow.reports.ElementMarksDialog(reportMarks, survey, node, this::load).open();
    }

    /**
     * UC-021 step 1: the reporting tags a question or section carries, editable in place.
     *
     * @param node the question or section; a step is ignored
     */
    public void reportingTags(StructureNode node) {
        if (node.kind() == StructureNode.Kind.STEP) {
            return;
        }
        new ElementTagsDialog(reporting, survey, node, this::load).open();
    }

    /**
     * Navigates to the element's detail page.
     *
     * @param node the node whose element to show
     */
    public void openDetails(StructureNode node) {
        getUI().ifPresent(ui -> ui.navigate(ElementView.class, new RouteParameters(Map.of(
                SurveyEditorView.SURVEY_ID, String.valueOf(survey.id),
                ElementView.KIND, node.routeKind(),
                ElementView.DURABLE_ID, String.valueOf(node.durableId())))));
    }

    /**
     * UC-015 A3 / UC-011 A5: remove one assignment; the last one retires the element. Asks the
     * author to confirm, then selects the container.
     *
     * @param node the section or question node whose assignment to remove
     */
    public void removeAssignment(StructureNode node) {
        boolean last = node.kind() == StructureNode.Kind.SECTION ? mountCount(node) <= 1
                : tree.placements().stream().filter(n -> n.kind() == StructureNode.Kind.QUESTION && !n.retired()
                && Objects.equals(n.durableId(), node.durableId())).count() <= 1;
        String what = node.kind() == StructureNode.Kind.SECTION
                ? getTranslation("surveyDesignerView.kind.section") : getTranslation("surveyDesignerView.kind.question");
        String where = node.kind() == StructureNode.Kind.SECTION
                ? getTranslation("surveyDesignerView.kind.step") : getTranslation("surveyDesignerView.kind.section");
        String text = getTranslation("surveyDesignerView.removeAssignment.text", what, node.label(), where, node.parent().label())
                + " " + (last ? getTranslation("surveyDesignerView.removeAssignment.last", what)
                : getTranslation("surveyDesignerView.removeAssignment.shared"));
        new ConfirmDialog(getTranslation("surveyDesignerView.removeAssignment.title", where), text, getTranslation("common.remove"), e -> {
            try {
                if (node.kind() == StructureNode.Kind.SECTION) {
                    designer.retireSectionAssignment(survey.id, node.assignmentId());
                } else {
                    designer.retireQuestionAssignment(survey.id, node.assignmentId());
                }
                selected = node.parent();
                load();
                success(getTranslation("surveyDesignerView.removedAssignment", what, node.label(), where, node.parent().label()));
            } catch (AuthoringException ae) {
                error(ae.getMessage());
            }
        }, getTranslation("common.cancel"), e -> { }).open();
    }

    /**
     * UC-015 A7 / UC-011 A7: remove an element that is placed nowhere. Everywhere else on the board
     * removal takes an assignment away and retires the element with the last one; an element with no
     * assignment has no such path, so this retires the element itself.
     *
     * @param node the section or question to remove
     */
    public void removeUnplaced(StructureNode node) {
        ElementService.RemovalPlan plan = elements.planRemoval(survey.id, node.kind(), node.durableId());
        String text = getTranslation("surveyDesignerView.removeUnplaced.text", node.label())
                + (plan.dependents().isEmpty() ? ""
                : " " + getTranslation("surveyDesignerView.removeStep.dependents", String.join("; ", plan.dependents())));
        new ConfirmDialog(getTranslation("surveyDesignerView.removeUnplaced.title"), text, getTranslation("common.remove"), e -> {
            try {
                elements.remove(survey.id, node.kind(), node.durableId());
                load();
                success(getTranslation("surveyDesignerView.removedUnplaced", node.label()));
            } catch (AuthoringException ae) {
                error(ae.getMessage());
            }
        }, getTranslation("common.cancel"), e -> { }).open();
    }

    /**
     * Removes a step after the author confirms; the confirmation names what else the removal
     * affects. Clears the selection.
     *
     * @param step the step to remove
     */
    public void removeStep(StructureNode step) {
        ElementService.RemovalPlan plan = elements.planRemoval(survey.id, StructureNode.Kind.STEP, step.durableId());
        String text = getTranslation("surveyDesignerView.removeStep.text", step.label(), plan.dependents().isEmpty() ? ""
                : " " + getTranslation("surveyDesignerView.removeStep.dependents", String.join("; ", plan.dependents())));
        new ConfirmDialog(getTranslation("surveyDesignerView.removeStep.title"), text, getTranslation("common.remove"), e -> {
            try {
                designer.removeStep(survey.id, step.durableId());
                selected = null;
                load();
                success(getTranslation("surveyDesignerView.removedStep", step.label()));
            } catch (AuthoringException ae) {
                error(ae.getMessage());
            }
        }, getTranslation("common.cancel"), e -> { }).open();
    }

    // ---- rules (UC-019, UC-020) ------------------------------------------------------------

    String edgesJson() {
        try {
            return JSON.writeValueAsString(relationshipQuery.edges(survey.id, Boolean.TRUE.equals(showRemoved.getValue()))
                    .stream().filter(edge -> showsKind(edge.action())).toList());
        } catch (JsonProcessingException e) {
            return "[]";
        }
    }

    /** UC-020 BR-008: whether this kind of rule is ticked; a rule of no known kind always is. */
    private boolean showsKind(String action) {
        Checkbox kind = ruleKinds.get(action);
        return kind == null || Boolean.TRUE.equals(kind.getValue());
    }

    /** UC-020 BR-008: turns on this kind of rule, so a rule being made is seen. */
    private void revealRules(String action) {
        Checkbox kind = ruleKinds.get(action);
        if (kind != null) {
            kind.setValue(true);
        }
    }

    /** The row a pending rule hangs from, so the rule learns the mount it fires from (UC-019 BR-001). */
    private StructureNode pendingSource;

    /**
     * UC-019 step 1-2: a rule glyph landed on a question row; the overlay now follows the pointer.
     * Turns this kind of rule on and selects the question.
     *
     * @param action   the rule's action type name
     * @param question the question row the rule reads from
     */
    public void startRule(String action, StructureNode question) {
        revealRules(action);
        selected = question;
        pendingSource = question;
        openAncestors(question);
        render();
        overlay.setPending("sq-" + question.assignmentId(), action);
    }

    /**
     * UC-019 A1: the keyboard path — upstream fixed, target chosen in the dialog.
     *
     * @param question the question row the rule reads from
     */
    public void addRule(StructureNode question) {
        Relationship preset = new Relationship();
        preset.upstreamSqId = question.assignmentId();
        new RelationshipDialog(survey.id, tree, rules, null, preset, saved -> ruleSaved(saved), this::load).open();
    }

    void connectRequested(String sourceAnchor, String targetAnchor, String mountAnchor, String action) {
        overlay.setPending("", "");
        Integer sq = anchorId(sourceAnchor, "sq");
        if (sq == null || targetAnchor == null) {
            return;
        }
        Relationship preset = new Relationship();
        preset.upstreamSqId = sq;
        // The row the glyph landed on names the mount the rule fires from (UC-019 BR-001).
        StructureNode source = pendingSource != null && sq.equals(pendingSource.assignmentId()) ? pendingSource : null;
        StructureNode sourceStep = source == null ? null : stepOf(source);
        preset.upstreamStepId = sourceStep == null ? null : sourceStep.durableId();
        pendingSource = null;
        preset.actionType = action == null || action.isBlank() ? null : ActionType.find("name", action).firstResult();
        Integer step = anchorId(targetAnchor, "step");
        Integer ss = anchorId(targetAnchor, "ss");
        Integer tsq = anchorId(targetAnchor, "sq");
        if (step != null) {
            preset.downstreamStepId = step;
        } else if (ss != null) {
            preset.downstreamSsId = ss;
        } else if (tsq != null) {
            preset.downstreamSqId = tsq;
            preset.downstreamSsId = anchorId(mountAnchor, "ss"); // the card the row was dropped in
        } else {
            info(getTranslation("surveyDesignerView.dropArrowHint"));
            return;
        }
        new RelationshipDialog(survey.id, tree, rules, null, preset, saved -> ruleSaved(saved), this::load).open();
    }

    void editRule(int relationshipId) {
        Optional<Relationship> rule = rules.any(survey.id, relationshipId);
        if (rule.isEmpty()) {
            info(getTranslation("surveyDesignerView.ruleGone"));
            return;
        }
        // Clicking a rule glyph shifts focus to the rule's target, then opens the rule editor.
        StructureNode target = targetNode(rule.get());
        if (target != null) {
            select(target);
        }
        overlay.setSelectedEdgeId(relationshipId);
        new RelationshipDialog(survey.id, tree, rules, rule.get(), null, saved -> ruleSaved(saved), () -> {
            overlay.setSelectedEdgeId(null);
            load();
        }).open();
    }

    /** The downstream element a rule points at — the innermost of its path, in the mount the path names — resolved to a board node. */
    private StructureNode targetNode(Relationship r) {
        return tree.target(r);
    }

    void repoint(int relationshipId, String end, String targetAnchor, String mountAnchor) {
        try {
            rules.repoint(survey.id, relationshipId, "SOURCE".equals(end) ? RuleService.End.SOURCE : RuleService.End.TARGET, targetAnchor, mountAnchor);
            load();
            success(getTranslation("surveyDesignerView.ruleRepointed"));
        } catch (AuthoringException ae) {
            error(ae.getMessage());
            load();
        }
    }

    private void ruleSaved(Relationship saved) {
        overlay.setSelectedEdgeId(saved.relationshipId);
        revealRules(saved.actionType == null ? "" : saved.actionType.name);
        load();
    }

    private static Integer anchorId(String anchor, String prefix) {
        if (anchor == null || !anchor.startsWith(prefix + "-")) {
            return null;
        }
        try {
            return Integer.parseInt(anchor.substring(prefix.length() + 1));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ---- creation --------------------------------------------------------------------------

    void createStepAt(int index) {
        ElementDialog.step(null, draft -> designer.createStep(survey.id, draft, index), saved -> {
            load();
            select(find(StructureNode.Kind.STEP, saved.stepId, null));
        }).open();
    }

    /**
     * NFR-012 keyboard path: add a step immediately after the given one.
     *
     * @param step the step to add after; one not on the board adds at the end
     */
    public void addStepAfter(StructureNode step) {
        int i = indexIn(tree.roots(), step);
        createStepAt(i < 0 ? tree.roots().size() : i + 1);
    }

    /** The "Add step" button: after the selected step (or the step holding the selection), else at the end. */
    public void addStepFromSelection() {
        StructureNode step = stepOf(selected);
        if (step != null) {
            addStepAfter(step);
        } else {
            createStepAt(tree.roots().size());
        }
    }

    private static StructureNode stepOf(StructureNode node) {
        for (StructureNode n = node; n != null; n = n.parent()) {
            if (n.kind() == StructureNode.Kind.STEP) {
                return n;
            }
        }
        return null;
    }

    void createSectionAt(StructureNode step, int index) {
        ElementDialog.section(null, draft -> designer.createSectionIn(survey.id, step.durableId(), draft, index), saved -> {
            load();
            StructureNode node = find(StructureNode.Kind.SECTION, saved.sectionId, null);
            if (node != null) {
                open(node);
            }
            select(node);
        }).open();
    }

    void createQuestionAt(StructureNode section, int index) {
        new QuestionDialog(survey.id, null, draft -> designer.createQuestionIn(survey.id, section.durableId(), draft, index), saved -> {
            open(section);
            load();
            select(find(StructureNode.Kind.QUESTION, saved.questionId, null));
        }, listService).open();
    }

    // ---- helpers ---------------------------------------------------------------------------

    private void copiedSection(Section copy, StructureNode targetStep) {
        load();
        StructureNode node = find(StructureNode.Kind.SECTION, copy.sectionId, null);
        select(node);
        Button undo = new Button(getTranslation("surveyDesignerView.undo"), e -> {
            try {
                designer.removeSection(survey.id, copy.sectionId);
                selected = null;
                load();
            } catch (AuthoringException ae) {
                error(ae.getMessage());
            }
        });
        undo.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
        Notification n = new Notification(new Span(getTranslation("surveyDesignerView.copiedSection", copy.name, targetStep.label()) + " "), undo);
        n.setDuration(8000);
        n.setPosition(Notification.Position.BOTTOM_START);
        n.addThemeVariants(NotificationVariant.LUMO_SUCCESS);
        n.open();
    }

    private void afterChange(StructureNode node, String message) {
        selected = node;
        load();
        success(message);
    }

    /**
     * UC-033 step 4 / UC-016 A4: a reorder is never refused for a rule, but when it turns rules
     * backwards the author is told how many, and the rebuilt board draws them red.
     */
    private void afterMove(StructureNode node, String message, Set<Integer> backwardBefore) {
        selected = node;
        load();
        Set<Integer> newlyBackward = new HashSet<>(backwardRules());
        newlyBackward.removeAll(backwardBefore);
        if (newlyBackward.isEmpty()) {
            success(message);
            return;
        }
        int n = newlyBackward.size();
        warning(n == 1 ? getTranslation("surveyDesignerView.backward.one", message)
                : getTranslation("surveyDesignerView.backward.many", message, n));
    }

    /** The ids of the current rules whose target is not after their origin (UC-033 BR-003: derived, never stored). */
    private Set<Integer> backwardRules() {
        Set<Integer> ids = new HashSet<>();
        for (RelationshipQuery.RuleEdge e : relationshipQuery.edges(survey.id, false)) {
            if (e.invalid()) {
                ids.add(e.relationshipId());
            }
        }
        return ids;
    }

    private static int indexIn(List<StructureNode> siblings, StructureNode node) {
        for (int i = 0; i < siblings.size(); i++) {
            StructureNode s = siblings.get(i);
            if (Objects.equals(s.durableId(), node.durableId()) && Objects.equals(s.assignmentId(), node.assignmentId())) {
                return i;
            }
        }
        return -1;
    }

    /** A zone index counts the dragged element itself when it sits before the zone. */
    private static int targetIndex(int from, int zoneIndex) {
        return from >= 0 && zoneIndex > from ? zoneIndex - 1 : zoneIndex;
    }

    private List<StructureNode> sectionsDistinct() {
        List<StructureNode> out = new ArrayList<>();
        Set<Integer> seen = new HashSet<>();
        for (StructureNode n : tree.all()) {
            if (n.kind() == StructureNode.Kind.SECTION && !n.retired() && seen.add(n.durableId())) {
                out.add(n);
            }
        }
        return out;
    }

    private String sectionPath(StructureNode section) {
        return section.parent().label() + " › " + section.label();
    }

    private static void success(String message) {
        Notification.show(message, 3000, Notification.Position.BOTTOM_START).addThemeVariants(NotificationVariant.LUMO_SUCCESS);
    }

    private static void info(String message) {
        Notification.show(message, 3000, Notification.Position.BOTTOM_START);
    }

    private static void warning(String message) {
        Notification.show(message, 8000, Notification.Position.BOTTOM_START).addThemeVariants(NotificationVariant.LUMO_WARNING);
    }

    private static void error(String message) {
        Notification.show(message, 5000, Notification.Position.MIDDLE).addThemeVariants(NotificationVariant.LUMO_ERROR);
    }
}

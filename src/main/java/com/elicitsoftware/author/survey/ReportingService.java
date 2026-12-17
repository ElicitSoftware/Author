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

import com.elicitsoftware.author.access.NotSurveyBound;
import com.elicitsoftware.author.access.SurveyGuarded;
import com.elicitsoftware.author.access.SurveyId;
import com.elicitsoftware.author.AuthoringException;
import com.elicitsoftware.author.ConstraintViolationTranslator;
import com.elicitsoftware.author.definition.ValidationIssue;
import com.elicitsoftware.author.i18n.Translations;
import com.elicitsoftware.model.Dimension;
import com.elicitsoftware.model.Metadata;
import com.elicitsoftware.model.Metadata.ElementRef;
import com.elicitsoftware.model.Ontology;
import com.elicitsoftware.model.Question;
import com.elicitsoftware.model.Relationship;
import com.elicitsoftware.model.SectionsQuestion;
import com.elicitsoftware.model.StructuralElement;
import com.elicitsoftware.model.Survey;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Reporting tags and their assignments (UC-021 assign, UC-022 reassign, UC-023 manage tags and
 * dimensions, UC-024 impact). {@code dimensions}, {@code ontology} and {@code metadata} are Type 1
 * tables: edits are in place, and a change to an assigned tag is one of the two sanctioned
 * retroactive edits, so it is recorded in the {@link ReportingChangeLedger} for the export warning.
 */
@ApplicationScoped
@SurveyGuarded
public class ReportingService {

    /** Table names used in {@link ValidationIssue#kind()} and ledger entries. */
    public static final String KIND_TAG = "ontology";
    public static final String KIND_ASSIGNMENT = "metadata";

    /**
     * One metadata row resolved against the structure: the element it tags and where that element sits.
     *
     * @param metadata     the assignment row
     * @param ref          the scope the row tags, or {@code null} when its element columns are broken
     * @param elementLabel the tagged element's label; empty when it cannot be found
     * @param where        where the element sits; empty when it cannot be found
     * @param dangling     true when the element is gone or retired, or the scope is broken
     * @param node         the tagged element in the structure tree, or {@code null} when it cannot be found
     */
    public record Assignment(Metadata metadata, ElementRef ref, String elementLabel, String where, boolean dangling, StructureNode node) {

        /**
         * The translated name of this assignment's scope.
         *
         * @return the label for {@link #ref()}
         */
        public String scopeLabel() {
            return scopeLabel(ref);
        }

        /**
         * The translated name of a scope.
         *
         * @param ref the scope, or {@code null}
         * @return the scope's label, or the "invalid scope" label for {@code null}
         */
        public static String scopeLabel(ElementRef ref) {
            if (ref == null) {
                return Translations.get("reporting.scope.invalid");
            }
            return switch (ref) {
                case STEPS_SECTIONS -> Translations.get("reporting.scope.sectionInStep");
                case QUESTION -> Translations.get("reporting.scope.questionEverywhere");
                case SECTIONS_QUESTION -> Translations.get("reporting.scope.questionInSection");
            };
        }

        /**
         * The assigned value for display.
         *
         * @return the fixed value, or the translated "the answer" label when the answer is the value
         */
        public String valueLabel() {
            return metadata.value == null ? Translations.get("reporting.value.theAnswer") : metadata.value;
        }
    }

    /**
     * One dimension table the site's ETL will create.
     *
     * @param name            the table name
     * @param source          the dimension's name, or the tag's when the tag has a table of its own
     * @param sharedDimension true when the table belongs to a named dimension rather than one tag
     * @param tags            the tags that feed the table
     * @param assignments     how many assignments those tags have in total
     */
    public record DimTable(String name, String source, boolean sharedDimension, List<String> tags, int assignments) { }

    /**
     * One {@code fact_sections} column the site's ETL will add; {@code tag} is null for a fixed column.
     *
     * @param column   the column name
     * @param dimTable the dimension table the column refers to
     * @param tag      the tag the column comes from, or {@code null} for a fixed column
     */
    public record FactColumn(String column, String dimTable, String tag) { }

    /**
     * UC-024: everything the survey's reporting schema gains from this survey, plus what would
     * break it. {@code perItemColumns} are the fixed {@code question_key}/{@code item_key} the
     * site fills when the survey repeats a section per selected item (Survey UC-008 BR-012).
     *
     * @param tables         the dimension tables, ordered by name
     * @param columns        one column per tag, ordered by column name
     * @param perItemColumns the per-item columns, or empty when no Repeat rule reads a multi-select
     * @param problems       the errors and warnings found in the tags and assignments
     */
    public record Impact(List<DimTable> tables, List<FactColumn> columns, List<FactColumn> perItemColumns, List<ValidationIssue> problems) {

        /**
         * Whether any problem is an error rather than a warning.
         *
         * @return true when at least one problem is an error
         */
        public boolean hasErrors() {
            return problems.stream().anyMatch(ValidationIssue::isError);
        }
    }

    @Inject
    com.elicitsoftware.author.access.SurveyAccess access;

    @Inject
    EntityManager em;

    @Inject
    SurveyStructureQuery structureQuery;

    @Inject
    ReportingChangeLedger ledger;

    // ---- dimensions and tags (UC-023) --------------------------------------------------------

    /**
     * Every dimension, across all surveys.
     *
     * @return the dimensions ordered by name
     */
    @NotSurveyBound("dimensions are a vocabulary every survey shares (UC-023 BR-001)") // i18n:ignore a reason for the reviewer
    public List<Dimension> dimensions() {
        return Dimension.listAll(Sort.by("name"));
    }

    /**
     * The survey's reporting tags.
     *
     * @param surveyId the survey
     * @return the tags ordered by tag
     */
    public List<Ontology> tags(@SurveyId int surveyId) {
        return Ontology.list("surveyId", Sort.by("tag"), surveyId);
    }

    /**
     * One tag of the survey.
     *
     * @param surveyId   the survey
     * @param ontologyId the tag's id
     * @return the tag, or empty when it does not exist or belongs to another survey
     */
    public Optional<Ontology> tag(@SurveyId int surveyId, int ontologyId) {
        Ontology o = Ontology.findById(ontologyId);
        return o != null && Objects.equals(o.surveyId, surveyId) ? Optional.of(o) : Optional.empty();
    }

    /**
     * How many assignments use a tag.
     *
     * @param ontologyId the tag's id
     * @return the number of metadata rows that reference it
     */
    @NotSurveyBound("a count across surveys of a shared tag; names no survey") // i18n:ignore a reason for the reviewer
    public long assignmentCount(int ontologyId) {
        return Metadata.count("ontology.id", ontologyId);
    }

    /**
     * UC-023 step 3: a new tag; {@code dimensionName} null or blank gives the tag its own table.
     * A named dimension that does not exist yet is created.
     *
     * @param surveyId      the survey
     * @param tag           the tag; trimmed before it is stored
     * @param dimensionName the dimension to share, or {@code null} or blank for a table of its own
     * @return the persisted tag
     * @throws AuthoringException when the survey is gone, the tag or dimension name is invalid, or a
     *                            database constraint refuses the row
     */
    @Transactional
    public Ontology createTag(@SurveyId int surveyId, String tag, String dimensionName) {
        Survey survey = survey(surveyId);
        String cleanTag = validateTag(tag, dimensionName);
        Ontology o = new Ontology();
        o.surveyId = surveyId;
        o.name = survey.name;
        o.tag = cleanTag;
        o.dimension = ensureDimension(dimensionName);
        try {
            o.persist();
            em.flush();
        } catch (RuntimeException e) {
            throw ConstraintViolationTranslator.translate(e);
        }
        return o;
    }

    /**
     * UC-023 A4: in-place edit; a changed tag or dimension on an assigned tag is retroactive, so
     * each of its assignments is recorded in the ledger.
     *
     * @param surveyId      the survey
     * @param ontologyId    the tag's id
     * @param tag           the new tag; trimmed before it is stored
     * @param dimensionName the dimension to share, or {@code null} or blank for a table of its own
     * @return the updated tag
     * @throws AuthoringException when the tag is gone, the tag or dimension name is invalid, or a
     *                            database constraint refuses the change
     */
    @Transactional
    public Ontology updateTag(@SurveyId int surveyId, int ontologyId, String tag, String dimensionName) {
        Ontology o = tag(surveyId, ontologyId).orElseThrow(() -> new AuthoringException(Translations.get("error.tag.gone")));
        String cleanTag = validateTag(tag, dimensionName);
        Dimension dimension = ensureDimension(dimensionName);
        String before = describe(o);
        boolean changed = !Objects.equals(o.tag, cleanTag)
                || !Objects.equals(o.dimension == null ? null : o.dimension.id, dimension == null ? null : dimension.id);
        if (changed) {
            // UC-023 BR-005: a tag assigned in a survey this author cannot open is not redefined.
            long hidden = Metadata.<Metadata>list("ontology.id", ontologyId).stream()
                    .map(m -> m.surveyId).filter(Objects::nonNull).distinct()
                    .filter(id -> !access.canAlter(id)).count();
            if (hidden > 0) {
                throw new AuthoringException(Translations.get("error.tag.usedBeyondAccess", String.valueOf(hidden)));
            }
        }
        o.tag = cleanTag;
        o.dimension = dimension;
        try {
            em.flush();
        } catch (RuntimeException e) {
            throw ConstraintViolationTranslator.translate(e);
        }
        if (changed) {
            for (Metadata m : Metadata.<Metadata>list("ontology.id", ontologyId)) {
                ledger.record(surveyId, KIND_ASSIGNMENT, m.id, "validation.tag.redefined", before, describe(o));
            }
        }
        return o;
    }

    /**
     * UC-023 A2: deletes a tag; a tag in use cannot be removed.
     *
     * @param surveyId   the survey
     * @param ontologyId the tag's id
     * @throws AuthoringException when the tag is gone or has assignments
     */
    @Transactional
    public void removeTag(@SurveyId int surveyId, int ontologyId) {
        Ontology o = tag(surveyId, ontologyId).orElseThrow(() -> new AuthoringException(Translations.get("error.tag.gone")));
        long uses = assignmentCount(ontologyId);
        if (uses > 0) {
            throw new AuthoringException(uses == 1 ? Translations.get("error.tag.inUse.one", o.tag)
                    : Translations.get("error.tag.inUse.many", o.tag, String.valueOf(uses)));
        }
        o.delete();
        em.flush();
    }

    /**
     * Finds the dimension by name (case-insensitively, as the ETL lowercases) or creates it.
     *
     * @param name the dimension's name, or {@code null} or blank for none
     * @return the existing or new dimension, or {@code null} when no name was given
     * @throws AuthoringException when the name is invalid or a database constraint refuses the row
     */
    @Transactional
    @NotSurveyBound("dimensions are a vocabulary every survey shares (UC-023 BR-001)") // i18n:ignore a reason for the reviewer
    public Dimension ensureDimension(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        String clean = validateDimension(name);
        for (Dimension d : dimensions()) {
            if (d.name != null && d.name.equalsIgnoreCase(clean)) {
                return d;
            }
        }
        Dimension d = new Dimension();
        d.name = clean;
        try {
            d.persist();
            em.flush();
        } catch (RuntimeException e) {
            throw ConstraintViolationTranslator.translate(e);
        }
        return d;
    }

    // ---- assignments (UC-021, UC-022) --------------------------------------------------------

    /**
     * Every assignment of the survey, resolved against its structure, retired elements included.
     *
     * @param surveyId the survey
     * @return the assignments ordered by id
     */
    public List<Assignment> assignments(@SurveyId int surveyId) {
        Locator labels = labels(surveyId);
        List<Assignment> out = new ArrayList<>();
        for (Metadata m : Metadata.<Metadata>list("surveyId", Sort.by("id"), surveyId)) {
            out.add(labels.resolve(m));
        }
        return out;
    }

    /**
     * The assignments that concern one board node: both scopes for a question, the mount for a section.
     *
     * @param surveyId the survey
     * @param node     the board node, or {@code null}
     * @return the matching assignments; empty for a step or a {@code null} node
     */
    public List<Assignment> assignmentsFor(@SurveyId int surveyId, StructureNode node) {
        return assignments(surveyId).stream().filter(a -> concerns(a.metadata(), node)).toList();
    }

    /**
     * The assignments that concern one element by kind and durable id (the element detail page).
     *
     * @param surveyId  the survey
     * @param kind      the kind of the tagged element
     * @param durableId the durable id of the tagged element's node
     * @return the assignments whose resolved node has that kind and durable id
     */
    public List<Assignment> assignmentsFor(@SurveyId int surveyId, StructureNode.Kind kind, int durableId) {
        return assignments(surveyId).stream()
                .filter(a -> a.node() != null && a.node().kind() == kind && Objects.equals(a.node().durableId(), durableId))
                .toList();
    }

    /**
     * UC-021 steps 2-5: one new assignment; {@code value} null or blank means the answer is the value.
     *
     * @param surveyId   the survey
     * @param ref        the scope being tagged
     * @param durableId  the id of the element in that scope
     * @param ontologyId the tag's id
     * @param value      the fixed value, or {@code null} or blank for the answer; trimmed before it is stored
     * @return the persisted assignment
     * @throws AuthoringException when the scope is missing, the tag or element is gone, the tag is
     *                            already assigned to that element, the value is too long, or a
     *                            database constraint refuses the row
     */
    @Transactional
    public Metadata assign(@SurveyId int surveyId, ElementRef ref, int durableId, int ontologyId, String value) {
        if (ref == null) {
            throw new AuthoringException(Translations.get("error.tag.scopeRequired"), "scope");
        }
        Ontology o = tag(surveyId, ontologyId).orElseThrow(() -> new AuthoringException(Translations.get("error.tag.required"), "tag"));
        Locator labels = labels(surveyId);
        if (!labels.exists(ref, durableId)) {
            throw new AuthoringException(Translations.get("error.tag.elementGone"), "scope");
        }
        for (Metadata existing : Metadata.<Metadata>list("surveyId", surveyId)) {
            if (existing.elementRef() == ref && Objects.equals(existing.elementId(), durableId)
                    && existing.ontology != null && Objects.equals(existing.ontology.id, ontologyId)) {
                throw new AuthoringException(Translations.get("error.tag.alreadyAssigned", o.tag), "tag");
            }
        }
        Metadata m = new Metadata();
        m.surveyId = surveyId;
        m.ontology = o;
        m.value = validateValue(value);
        switch (ref) {
            case STEPS_SECTIONS -> m.stepsSectionsId = durableId;
            case QUESTION -> m.questionId = durableId;
            case SECTIONS_QUESTION -> m.sectionsQuestionId = durableId;
        }
        try {
            m.persist();
            em.flush();
        } catch (RuntimeException e) {
            throw ConstraintViolationTranslator.translate(e);
        }
        return m;
    }

    /**
     * UC-022 steps 3-6: change the tag or value in place; the ledger carries the export warning.
     * Nothing is written or recorded when neither changes.
     *
     * @param surveyId   the survey
     * @param metadataId the assignment's id
     * @param ontologyId the new tag's id
     * @param value      the new fixed value, or {@code null} or blank for the answer
     * @return the assignment
     * @throws AuthoringException when the assignment or tag is gone, the value is too long, or a
     *                            database constraint refuses the change
     */
    @Transactional
    public Metadata reassign(@SurveyId int surveyId, int metadataId, int ontologyId, String value) {
        Metadata m = assignment(surveyId, metadataId);
        Ontology o = tag(surveyId, ontologyId).orElseThrow(() -> new AuthoringException(Translations.get("error.tag.required"), "tag"));
        String cleanValue = validateValue(value);
        boolean changed = !Objects.equals(m.ontology == null ? null : m.ontology.id, ontologyId) || !Objects.equals(m.value, cleanValue);
        if (!changed) {
            return m;
        }
        String before = describe(m);
        m.ontology = o;
        m.value = cleanValue;
        try {
            em.flush();
        } catch (RuntimeException e) {
            throw ConstraintViolationTranslator.translate(e);
        }
        ledger.record(surveyId, KIND_ASSIGNMENT, m.id, "validation.tag.reassigned",
                labels(surveyId).resolve(m).elementLabel(), before, describe(m));
        return m;
    }

    /**
     * UC-022 A2: deletes an assignment; removing one stops classifying answers at deployed sites, so
     * it is recorded in the ledger and warned about too.
     *
     * @param surveyId   the survey
     * @param metadataId the assignment's id
     * @throws AuthoringException when the assignment is gone
     */
    @Transactional
    public void unassign(@SurveyId int surveyId, int metadataId) {
        Metadata m = assignment(surveyId, metadataId);
        String element = labels(surveyId).resolve(m).elementLabel();
        String removed = describe(m);
        m.delete();
        em.flush();
        ledger.record(surveyId, KIND_ASSIGNMENT, metadataId, "validation.tag.unassigned", element, removed);
    }

    // ---- impact (UC-024) -----------------------------------------------------------------------

    /**
     * UC-024: the tables and columns the survey's tags give its reporting schema, and the problems
     * that would break it or that deserve a warning.
     *
     * @param surveyId the survey
     * @return the impact of the survey's current tags and assignments
     */
    public Impact impact(@SurveyId int surveyId) {
        List<Ontology> tags = tags(surveyId);
        List<Assignment> assignments = assignments(surveyId);
        List<ValidationIssue> problems = new ArrayList<>();

        Map<Integer, Integer> usesByTag = new HashMap<>();
        for (Assignment a : assignments) {
            Metadata m = a.metadata();
            if (m.ontology != null) {
                usesByTag.merge(m.ontology.id, 1, Integer::sum);
            }
            if (m.elementRef() == null) {
                problems.add(ValidationIssue.error(KIND_ASSIGNMENT, m.id,
                        Translations.get("validation.tag.assignmentBroken", tagOf(m))));
            } else if (a.dangling()) {
                problems.add(ValidationIssue.warning(KIND_ASSIGNMENT, m.id, Translations.get(
                        a.ref() == ElementRef.STEPS_SECTIONS ? "validation.tag.assignedToRemoved.section" : "validation.tag.assignedToRemoved.question",
                        tagOf(m), a.elementLabel().isBlank() ? "" : " (" + a.elementLabel() + ")")));
            }
        }
        Map<String, List<Assignment>> byElementAndTag = new HashMap<>();
        for (Assignment a : assignments) {
            Metadata m = a.metadata();
            if (m.elementRef() != null && m.ontology != null) {
                byElementAndTag.computeIfAbsent(m.elementRef() + ":" + m.elementId() + ":" + m.ontology.id, k -> new ArrayList<>()).add(a);
            }
        }
        byElementAndTag.values().stream().filter(l -> l.size() > 1).forEach(l -> problems.add(ValidationIssue.warning(
                KIND_ASSIGNMENT, l.get(0).metadata().id, Translations.get("validation.tag.assignedTwice",
                        tagOf(l.get(0).metadata()), l.get(0).elementLabel(), String.valueOf(l.size())))));

        Map<String, DimTableBuilder> tables = new TreeMap<>();
        Map<String, List<Ontology>> byColumn = new TreeMap<>();
        List<FactColumn> columns = new ArrayList<>();
        for (Ontology o : tags) {
            String table = ReportingNames.dimTable(o);
            String column = ReportingNames.factColumn(o.tag);
            // The key's last segment is the defect: validation.tag.table.empty, .characters, .tooLong.
            String limit = String.valueOf(ReportingNames.MAX_IDENTIFIER_LENGTH);
            ReportingNames.identifierDefect(table).ifPresent(d -> problems.add(ValidationIssue.error(KIND_TAG, o.id,
                    Translations.get("validation.tag.table." + d.keySuffix(), o.tag, table, limit))));
            ReportingNames.identifierDefect(column).ifPresent(d -> problems.add(ValidationIssue.error(KIND_TAG, o.id,
                    Translations.get("validation.tag.column." + d.keySuffix(), o.tag, column, limit))));
            if (ReportingNames.reservedColumn(column)) {
                problems.add(ValidationIssue.error(KIND_TAG, o.id, Translations.get("validation.tag.column.reserved", o.tag, column)));
            }
            int uses = usesByTag.getOrDefault(o.id, 0);
            if (uses == 0) {
                problems.add(ValidationIssue.warning(KIND_TAG, o.id, Translations.get("validation.tag.unused", o.tag)));
            }
            tables.computeIfAbsent(table, t -> new DimTableBuilder(t, o.dimension != null ? o.dimension.name : o.tag, o.dimension != null))
                    .add(o.tag, uses);
            byColumn.computeIfAbsent(column, c -> new ArrayList<>()).add(o);
            columns.add(new FactColumn(column, table, o.tag));
        }
        byColumn.forEach((column, owners) -> {
            if (owners.size() > 1) {
                problems.add(ValidationIssue.error(KIND_TAG, owners.get(0).id, Translations.get("validation.tag.sameColumn",
                        owners.stream().map(o -> "'" + o.tag + "'").collect(Collectors.joining(", ")), column)));
            }
        });
        for (Ontology o : tags) {
            if (o.dimension == null) {
                String own = ReportingNames.dimTableForTag(o.tag);
                for (Ontology other : tags) {
                    if (other.dimension != null && own.equals(ReportingNames.dimTable(other))) {
                        problems.add(ValidationIssue.error(KIND_TAG, o.id,
                                Translations.get("validation.tag.tableClash", o.tag, own, other.dimension.name)));
                        break;
                    }
                }
            }
        }
        columns.sort((a, b) -> a.column().compareTo(b.column()));
        return new Impact(tables.values().stream().map(DimTableBuilder::build).toList(), columns,
                perItemColumns(surveyId), problems);
    }

    /**
     * UC-024 step 2: the two fixed columns a site fills for a section repeated once per selected
     * item (Survey UC-008 BR-012), {@code question_key} and {@code item_key}, listed when the
     * survey has a current Repeat rule reading a multi-select into a section; otherwise empty.
     * Every survey's fact table has them; they only carry values in that case.
     */
    List<FactColumn> perItemColumns(@SurveyId int surveyId) {
        for (Relationship r : Relationship.<Relationship>list("surveyId = ?1 and effectiveTo = ?2", surveyId, StructuralElement.SENTINEL)) {
            if (r.actionType == null || !"REPEAT".equals(r.actionType.name) || r.downstreamSsId == null || r.downstreamSqId != null
                    || r.upstreamSqId == null) {
                continue;
            }
            Optional<SectionsQuestion> sq = SectionsQuestion.<SectionsQuestion>find("surveyId = ?1 and sectionsQuestionId = ?2 and effectiveTo = ?3",
                    surveyId, r.upstreamSqId, StructuralElement.SENTINEL).firstResultOptional();
            if (sq.isEmpty()) {
                continue;
            }
            Optional<Question> q = Question.<Question>find("surveyId = ?1 and questionId = ?2 and effectiveTo = ?3",
                    surveyId, sq.get().questionId, StructuralElement.SENTINEL).firstResultOptional();
            if (q.isPresent() && RepeatSource.perItem(q.get().questionType)) {
                return List.of(new FactColumn("question_key", "dim_question", null), new FactColumn("item_key", "dim_item", null));
            }
        }
        return List.of();
    }

    // ---- helpers ---------------------------------------------------------------------------------

    private static final class DimTableBuilder {
        final String name;
        final String source;
        final boolean shared;
        final List<String> tags = new ArrayList<>();
        int assignments;

        DimTableBuilder(String name, String source, boolean shared) {
            this.name = name;
            this.source = source;
            this.shared = shared;
        }

        void add(String tag, int uses) {
            tags.add(tag);
            assignments += uses;
        }

        DimTable build() {
            return new DimTable(name, source, shared, List.copyOf(tags), assignments);
        }
    }

    /**
     * One element resolved by durable id: its label, where it sits, and whether it is gone or retired.
     *
     * @param label    the element's label; empty when it cannot be found
     * @param where    where the element sits; empty when it cannot be found
     * @param dangling true when the element is gone or retired
     * @param node     the element in the structure tree, or {@code null} when it cannot be found
     */
    public record Located(String label, String where, boolean dangling, StructureNode node) {
    }

    /**
     * Element labels resolved from the structure tree, retired rows included so nothing dangles
     * silently. Built once per render and shared by tag assignments (UC-021) and report marks
     * (UC-049), which name elements the same way.
     */
    public final class Locator {
        final Map<Integer, StructureNode> questionsByDurable = new LinkedHashMap<>();
        final Map<Integer, StructureNode> questionsByAssignment = new HashMap<>();
        final Map<Integer, StructureNode> sectionsByAssignment = new HashMap<>();

        Locator(@SurveyId int surveyId) {
            for (StructureNode n : structureQuery.tree(surveyId, true).all()) {
                switch (n.kind()) {
                    case QUESTION -> {
                        questionsByAssignment.put(n.assignmentId(), n);
                        // Prefer a current placement as the representative of the question.
                        questionsByDurable.merge(n.durableId(), n, (a, b) -> a.retired() && !b.retired() ? b : a);
                    }
                    case SECTION -> sectionsByAssignment.put(n.assignmentId(), n);
                    default -> { }
                }
            }
        }

        /**
         * Whether an element exists in a scope, current or retired.
         *
         * @param ref       the scope; must not be {@code null}
         * @param durableId the id of the element in that scope
         * @return true when the structure holds that element
         */
        public boolean exists(ElementRef ref, int durableId) {
            return switch (ref) {
                case QUESTION -> questionsByDurable.containsKey(durableId);
                case SECTIONS_QUESTION -> questionsByAssignment.containsKey(durableId);
                case STEPS_SECTIONS -> sectionsByAssignment.containsKey(durableId);
            };
        }

        /**
         * The element behind one scope and durable id; dangling when gone or retired.
         *
         * @param ref       the scope, or {@code null}
         * @param durableId the id of the element in that scope, or {@code null}
         * @return the located element; an empty, dangling result when either argument is
         *         {@code null} or the element cannot be found
         */
        public Located locate(ElementRef ref, Integer durableId) {
            if (ref == null || durableId == null) {
                return new Located("", "", true, null);
            }
            StructureNode node = switch (ref) {
                case QUESTION -> questionsByDurable.get(durableId);
                case SECTIONS_QUESTION -> questionsByAssignment.get(durableId);
                case STEPS_SECTIONS -> sectionsByAssignment.get(durableId);
            };
            if (node == null) {
                return new Located("", "", true, null);
            }
            String where = ref == ElementRef.QUESTION ? Translations.get("reporting.where.everywhere") : path(node.parent());
            return new Located(node.label(), where, node.retired(), node);
        }

        Assignment resolve(Metadata m) {
            ElementRef ref = m.elementRef();
            if (ref == null) {
                return new Assignment(m, null, "", "", true, null);
            }
            Located l = locate(ref, m.elementId());
            return new Assignment(m, ref, l.label(), l.where(), l.dangling(), l.node());
        }
    }

    /**
     * A locator over the survey's structure, retired elements included.
     *
     * @param surveyId the survey
     * @return a new locator built from the survey's current structure tree
     */
    public Locator locator(@SurveyId int surveyId) {
        return new Locator(surveyId);
    }

    private Locator labels(int surveyId) {
        return new Locator(surveyId);
    }

    /**
     * The labels from the root down to a node, joined by {@code " › "}.
     *
     * @param node the node, or {@code null}
     * @return the node's path; empty for {@code null}
     */
    public static String path(StructureNode node) {
        if (node == null) {
            return "";
        }
        String parent = path(node.parent());
        return parent.isEmpty() ? node.label() : parent + " › " + node.label();
    }

    private static boolean concerns(Metadata m, StructureNode node) {
        ElementRef ref = m.elementRef();
        if (ref == null || node == null) {
            return false;
        }
        return switch (node.kind()) {
            case QUESTION -> (ref == ElementRef.QUESTION && Objects.equals(m.questionId, node.durableId()))
                    || (ref == ElementRef.SECTIONS_QUESTION && Objects.equals(m.sectionsQuestionId, node.assignmentId()));
            case SECTION -> ref == ElementRef.STEPS_SECTIONS && Objects.equals(m.stepsSectionsId, node.assignmentId());
            case STEP -> false;
        };
    }

    private Metadata assignment(int surveyId, int metadataId) {
        Metadata m = Metadata.findById(metadataId);
        if (m == null || !Objects.equals(m.surveyId, surveyId)) {
            throw new AuthoringException(Translations.get("error.tag.assignmentGone"));
        }
        return m;
    }

    private static Survey survey(int surveyId) {
        Survey s = Survey.findById(surveyId);
        if (s == null) {
            throw new AuthoringException(Translations.get("error.survey.gone", String.valueOf(surveyId)));
        }
        return s;
    }

    private static String tagOf(Metadata m) {
        return m.ontology == null ? "?" : m.ontology.tag;
    }

    private static String describe(Ontology o) {
        return "'" + o.tag + "' (" + ReportingNames.dimTable(o) + ")";
    }

    /** An assignment's tag and value as a retroactivity warning prints them; the language file supplies the word "tag". */
    private static String describe(Metadata m) {
        return "'" + tagOf(m) + "'" + (m.value == null ? "" : " = '" + m.value + "'");
    }

    /** UC-023 BR-002/BR-003: a tag must survive the ETL's identifier rules for both the names it produces. */
    static String validateTag(String tag, String dimensionName) {
        if (tag == null || tag.isBlank()) {
            throw new AuthoringException(Translations.get("error.tag.nameRequired"), "tag");
        }
        String clean = tag.trim();
        if (clean.length() > 255) {
            throw new AuthoringException(Translations.get("error.tag.tooLong"), "tag");
        }
        if (!ReportingNames.TAG_CHARS.matcher(clean).matches()) {
            throw new AuthoringException(Translations.get("error.tag.characters"), "tag");
        }
        boolean ownTable = dimensionName == null || dimensionName.isBlank();
        if (ownTable && clean.contains("-")) {
            throw new AuthoringException(Translations.get("error.tag.hyphenNoDimension"), "tag");
        }
        requireIdentifier(ReportingNames.factColumn(clean), "error.tag.column.", "tag");
        if (ownTable) {
            requireIdentifier(ReportingNames.dimTableForTag(clean), "error.tag.table.", "tag");
        }
        return clean;
    }

    /** Refuses a name the site's ETL would reject; the key's last segment is the defect (empty, characters, tooLong). */
    private static void requireIdentifier(String identifier, String keyPrefix, String field) {
        ReportingNames.identifierDefect(identifier).ifPresent(defect -> {
            throw new AuthoringException(Translations.get(keyPrefix + defect.keySuffix(), identifier,
                    String.valueOf(ReportingNames.MAX_IDENTIFIER_LENGTH)), field);
        });
    }

    static String validateDimension(String name) {
        String clean = name.trim();
        if (clean.length() > 50) {
            throw new AuthoringException(Translations.get("error.dimension.tooLong"), "dimension");
        }
        if (!ReportingNames.DIMENSION_CHARS.matcher(clean).matches()) {
            throw new AuthoringException(Translations.get("error.dimension.characters"), "dimension");
        }
        requireIdentifier(ReportingNames.dimTableForDimension(clean), "error.tag.table.", "dimension");
        return clean;
    }

    static String validateValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String clean = value.trim();
        if (clean.length() > 255) {
            throw new AuthoringException(Translations.get("error.tag.valueTooLong"), "value");
        }
        return clean;
    }
}

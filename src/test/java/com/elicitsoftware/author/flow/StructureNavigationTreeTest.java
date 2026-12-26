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

import com.elicitsoftware.author.survey.StructureNode;
import com.elicitsoftware.author.survey.SurveyStructureQuery;
import com.elicitsoftware.test.PostgresTestResource;
import com.vaadin.browserless.quarkus.QuarkusBrowserlessTest;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The structure tree in the drawer (UC-006). */
@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class StructureNavigationTreeTest extends QuarkusBrowserlessTest {

    /**
     * UC-006 step 2, #217: every row is listed however many there are. The tree renders all of its
     * rows at once and Vaadin refuses a fetch of more than ten pages, so past 500 rows the page has
     * to be as large as the tree. A browserless test makes no client fetch; what it can hold is that
     * one page covers every row, and that a short tree keeps Vaadin's own page.
     */
    @Test
    void aSurveyWithMoreThan500RowsIsListedInOnePage() {
        assertEquals(50, treeOf(10).grid.getPageSize(), "a short tree keeps the default page");

        StructureNavigationTree tree = treeOf(600);
        int rows = 1 + 1 + 600;
        assertTrue(tree.grid.getPageSize() >= rows, "one page holds all " + rows + " rows: " + tree.grid.getPageSize());
    }

    /** The tree of a survey of one step holding one section with this many questions. */
    private static StructureNavigationTree treeOf(int questions) {
        StructureNode step = node(StructureNode.Kind.STEP, 1, null);
        StructureNode section = node(StructureNode.Kind.SECTION, 1, step);
        Map<StructureNode, List<StructureNode>> children = new HashMap<>();
        children.put(step, List.of(section));
        children.put(section, IntStream.rangeClosed(1, questions)
                .mapToObj(i -> node(StructureNode.Kind.QUESTION, i, section)).toList());
        SurveyStructureQuery query = new SurveyStructureQuery() {
            @Override
            public Tree tree(int surveyId, boolean includeRetired) {
                return new Tree(List.of(step), children);
            }
        };
        return new StructureNavigationTree(1, query, n -> { });
    }

    private static StructureNode node(StructureNode.Kind kind, int id, StructureNode parent) {
        return new StructureNode(kind, id, id, kind + " " + id, "", BigDecimal.valueOf(id), null, false, parent);
    }
}

package ru.sresh.gameofincidents

import org.junit.Assert.*
import org.junit.Test

class WarmupTest {
    @Test fun singleAndMultipleKeepExpectedSelectionShape() {
        assertEquals(setOf("half"), toggleWarmupOption("single", emptySet(), "half"))
        assertEquals(setOf("half"), toggleWarmupOption("single", setOf("half"), "half"))
        val selected = toggleWarmupOption("multiple", emptySet(), "500")
        assertEquals(setOf("500", "502"), toggleWarmupOption("multiple", selected, "502"))
    }

    @Test fun pairAllowsExactlyOneChoicePerGroupAndUsesRawAnswerIds() {
        var selected = toggleWarmupOption("pair", emptySet(), "n2", 0)
        selected = toggleWarmupOption("pair", selected, "n3", 0)
        selected = toggleWarmupOption("pair", selected, "u2", 1)
        assertEquals(setOf("0:n3", "1:u2"), selected)
        assertEquals(listOf("n3", "u2"), selected.sorted().map { it.substringAfter(':') })
        assertFalse(warmupAnswerReady("pair", setOf("0:n3")))
        assertTrue(warmupAnswerReady("pair", selected))
    }

    @Test fun pairFeedbackSelectionUsesRawIdsAndRowsAreLineIds() {
        val groups = listOf(
            WarmupGroup("Count", listOf(WarmupOption("n3", "number three", emptyList()))),
            WarmupGroup("Unit", listOf(WarmupOption("u2", "seconds", listOf("line-4"))))
        )
        assertEquals(listOf("Count: number three", "Unit: seconds"), warmupAnswerLabels(listOf("n3", "u2"), "pair", groups))
        assertEquals(listOf("line-4"), groups[1].options.single().rows)
        assertEquals(setOf("0:n3", "1:u2"), initialWarmupSelection("pair", groups, listOf("n3", "u2")))
    }
}

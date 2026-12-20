package ru.sresh.gameofincidents

import org.junit.Assert.*
import org.junit.Test

class ChecksTest {
    private val first = CheckSnapshot("attempt", 1, false, listOf(
        CheckRow("api", true, "API"), CheckRow("requests", false, "New"), CheckRow("delivery", true, "Queue")
    ))
    private val next = first.copy(number = 2, criteria = listOf(
        CheckRow("requests", true, "Now OK"), CheckRow("delivery", false, "Delayed"), CheckRow("api", true, "Up")
    ))

    @Test fun equalScoreAndReordering() {
        assertSame(first, compareChecks(null, first))
        val result = compareChecks(first, next)!!
        assertEquals(2, result.criteria.count { it.ok })
        assertEquals(1, result.fixed)
        assertEquals(1, result.regressed)
        assertEquals("delivery", result.criteria.first().id)
        assertEquals("Delayed", result.criteria.first().message)
        assertSame(result, compareChecks(result, next))
        assertSame(result, compareChecks(result, first))
        val reordered = compareChecks(first, first.copy(number = 2, criteria = first.criteria.reversed()))!!
        assertTrue(reordered.compared)
        assertEquals(0, reordered.fixed + reordered.regressed)
    }

    @Test fun snapshotsAreLocalAndAdjacent() {
        val error = CheckSnapshot("attempt", 2, null, error = "Unavailable")
        for (invalid in listOf(next.copy(number = 3), next.copy(number = null),
            next.copy(sessionId = "other"), error, next.copy(criteria = next.criteria.drop(1)),
            next.copy(criteria = next.criteria + next.criteria.last()),
            next.copy(criteria = next.criteria.map { if (it.id == "api") it.copy(id = "") else it }))) {
            assertSame(invalid, compareChecks(first, invalid))
        }
        assertFalse(compareChecks(error, next.copy(number = 3))!!.compared)
        assertFalse(compareChecks(first.copy(number = null), next)!!.compared)
        assertNull(compareChecks(first, null))
    }
}

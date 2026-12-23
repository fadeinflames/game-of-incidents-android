package ru.sresh.gameofincidents

import org.junit.Assert.*
import org.junit.Test
import androidx.compose.ui.text.input.TextFieldValue

class ProtocolTest {
    @Test fun originBoundary() {
        assertEquals(OFFICIAL, origin("https://GAME.fadeinflames.xyz:443/"))
        assertEquals("https://host:8443", origin("https://host:8443"))
        for (bad in listOf("http://server", "https://a@b", "https://host/a", "https://host/?x", "https://host#abc", "https://host/../")) {
            assertTrue(runCatching { origin(bad) }.isFailure)
        }
        assertTrue(runCatching { segment("../private") }.isFailure)
    }

    @Test fun onlyOfficialAddressMigrates() {
        val custom = "https://custom.example"
        assertNull(migrateSavedServer(null))
        assertEquals(OFFICIAL, migrateSavedServer(LEGACY_OFFICIAL))
        assertEquals(OFFICIAL, migrateSavedServer(origin("https://GAME.SRESH.RU:443/")))
        assertEquals(custom, migrateSavedServer(custom))
        assertEquals(setOf(OFFICIAL, custom), migratedServerList(setOf(LEGACY_OFFICIAL, custom, OFFICIAL)))
        assertEquals(setOf(custom), migratedServerList(setOf(custom)))
        assertEquals(setOf(OFFICIAL), migratedServerList(setOf(LEGACY_OFFICIAL)))
    }

    @Test fun contentLinkBoundary() {
        assertTrue(isOfficialContentLink("https://game.fadeinflames.xyz/scenarios/nginx-incident"))
        assertTrue(isOfficialContentLink("$OFFICIAL/sessions/session_1?source=web#brief"))
        for (invalid in listOf("$LEGACY_OFFICIAL/scenarios/example", "$OFFICIAL.evil.test/scenarios/example",
            "$OFFICIAL@evil.test/sessions/1", "$OFFICIAL/scenarios/a%2Fb", "$OFFICIAL//scenarios/1",
            "$OFFICIAL/sessions/..", "$OFFICIAL/settings/1", "$OFFICIAL/sessions/1/2")) {
            assertFalse(invalid, isOfficialContentLink(invalid))
        }
    }

    @Test fun terminalPolicy() {
        listOf(4000, 1000, 1002, 1003, 1007, 1008, 1009).forEach { assertNull(retryDelay(it, 1)) }
        assertEquals(listOf(1000L, 2000L, 4000L, 8000L, 15000L, 15000L, null), (1..7).map { retryDelay(1006, it) })
        assertEquals("\u0003", modifiedKey("c", true, false))
        assertEquals("\u001b\u0012", modifiedKey("r", true, true))
        assertEquals("я", modifiedKey("я", true, false))
    }

    @Test fun logTextDropsTerminalControlBytesButKeepsLinesAndTabs() {
        assertEquals("first\nsecond\tvalue", safeTerminalText("first\u001b[31m\u0007\nsecond\tvalue\u007f"))
        assertEquals("one\ntwo\n", safeTerminalText("one\u001b[201~\ntwo\n"))
    }

    @Test fun draftCursorMovesByCharacterAndWord() {
        val text = TextFieldValue("one two", selection = androidx.compose.ui.text.TextRange(1))
        assertEquals(2, moveDraftCursor(text, 1, false).selection.start)
        assertEquals(4, moveDraftCursor(text, 1, true).selection.start)
        assertEquals(4, moveDraftCursor(TextFieldValue("one two", selection = androidx.compose.ui.text.TextRange(5)), -1, true).selection.start)
    }

    @Test fun draftUndoObservationsAndExtraKeySelectionStayLocalAndBounded() {
        val original = TextFieldValue("original")
        val edited = TextFieldValue("edited")
        assertEquals(original to null, undoDraft(edited, original))
        assertTrue(canAddObservation(2, "failed request", "upstream timeout"))
        assertFalse(canAddObservation(3, "failed request", "upstream timeout"))
        assertFalse(canAddObservation(0, "", "hypothesis"))
        val keys = updateKeySet(setOf("Esc", "/"), "Home", true)
        assertEquals(setOf("Esc", "/", "Home"), keys)
        assertEquals(setOf("Esc", "/"), updateKeySet(keys, "Home", false))
        assertFalse(canAddObservation(1, "x".repeat(321), ""))
    }
}

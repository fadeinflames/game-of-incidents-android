package ru.sresh.gameofincidents

import org.junit.Assert.*
import org.junit.Test

class ProtocolTest {
    @Test fun originBoundary() {
        assertEquals(OFFICIAL, origin("https://GAME.sresh.ru:443/"))
        assertEquals("https://host:8443", origin("https://host:8443"))
        for (bad in listOf("http://server", "https://a@b", "https://host/a", "https://host/?x", "https://host#abc", "https://host/../")) {
            assertTrue(runCatching { origin(bad) }.isFailure)
        }
        assertTrue(runCatching { segment("../private") }.isFailure)
    }

    @Test fun terminalPolicy() {
        listOf(4000, 1000, 1002, 1003, 1007, 1008, 1009).forEach { assertNull(retryDelay(it, 1)) }
        assertEquals(listOf(1000L, 2000L, 4000L, 8000L, 15000L, 15000L, null), (1..7).map { retryDelay(1006, it) })
        assertEquals("\u0003", modifiedKey("c", true, false))
        assertEquals("\u001b\u0012", modifiedKey("r", true, true))
        assertEquals("я", modifiedKey("я", true, false))
    }
}

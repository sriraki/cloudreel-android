package com.cloudreel.mobile.ui.relay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RelayCodeTest {

    @Test
    fun typedOrScannedTextBecomesTheDashedCode() {
        assertEquals("3LVQ-BWU6", formatRelayCode("3lvqbwu6"))
        assertEquals("3LVQ-BWU6", formatRelayCode("3LVQ-BWU6"))
        assertEquals("3LVQ-BWU6", formatRelayCode(" 3lv q-bwu6xyz"))
        assertEquals("3LVQ", formatRelayCode("3LVQ"))
        assertEquals("3LVQ-B", formatRelayCode("3LVQB"))
    }

    @Test
    fun generatedCodesAreCompleteAndSurviveFormatting() {
        repeat(50) {
            val code = generateRelayCode(Random(it))
            assertTrue(code, isCompleteRelayCode(code))
            assertEquals(code, formatRelayCode(code))
        }
    }

    @Test
    fun typingOneCharacterAtATimeKeepsTheOrder() {
        // The field stores characters only, so each keystroke appends; the dash is drawn, not stored.
        var stored = ""
        "85umne4w".forEach { typed -> stored = relayCodeCharacters(stored + typed) }
        assertEquals("85UMNE4W", stored)
        assertEquals("85UM-NE4W", formatRelayCode(stored))
        assertTrue(isCompleteRelayCode(stored))
    }
}

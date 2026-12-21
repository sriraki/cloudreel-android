package com.cloudreel.mobile.ui.teleprompter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TeleprompterModelsTest {

    @Test
    fun `words are counted between spaces and line breaks`() {
        assertEquals(0, countWords(""))
        assertEquals(0, countWords("   \n  "))
        assertEquals(5, countWords("Good evening,  and welcome\nback."))
        // Indic scripts are spaced too.
        assertEquals(3, countWords("नमस्ते आप कैसे"))
    }

    @Test
    fun `reading time rounds up and handles empty input`() {
        assertEquals(60, readingSeconds(130, 130))
        assertEquals(1, readingSeconds(1, 130))
        assertEquals(0, readingSeconds(0, 130))
        assertEquals(0, readingSeconds(10, 0))
        assertEquals(131, readingSeconds(282, 130)) // 282 words at 130 wpm is 130.15 s, shown as 2:11
    }

    @Test
    fun `reading time is formatted like a clock`() {
        assertEquals("0:05", formatReadingTime(5))
        assertEquals("2:10", formatReadingTime(130))
        assertEquals("1:02:10", formatReadingTime(3730))
        assertEquals("about 2:00 at 130 wpm", readingEstimate(260, 130))
    }

    @Test
    fun `scroll speed spreads the words over the text height`() {
        // 120 words over 1200 px is 10 px a word; 120 wpm is 2 words a second, so 20 px a second.
        assertEquals(20f, scrollPixelsPerSecond(120, 120, 1200f), 0.001f)
        assertEquals(0f, scrollPixelsPerSecond(120, 0, 1200f), 0.001f)
        assertEquals(0f, scrollPixelsPerSecond(120, 50, 0f), 0.001f)
    }

    @Test
    fun `paragraph starts skip blank lines and the first paragraph`() {
        val text = "First line.\n\nSecond para.\nThird.\n\n\n"
        assertEquals(listOf(13, 26), paragraphStarts(text))
        assertEquals(emptyList<Int>(), paragraphStarts("One paragraph only."))
    }

    @Test
    fun `silence holds the scroll only after the quiet lasts`() {
        val detector = SilenceDetector(threshold = 0.03f, holdAfterMillis = 1000)
        assertFalse(detector.isSilent(0f, 0))      // first reading starts the clock
        assertFalse(detector.isSilent(0f, 900))
        assertTrue(detector.isSilent(0f, 1000))
        assertFalse(detector.isSilent(0.2f, 1100)) // voice is back: moves at once
        assertFalse(detector.isSilent(0f, 1500))
        assertTrue(detector.isSilent(0f, 2100))
        detector.reset()
        assertFalse(detector.isSilent(0f, 2200))
    }

    @Test
    fun `display title falls back to the first line`() {
        assertEquals("Intro", Script(title = "Intro", body = "x").displayTitle)
        assertEquals("Good evening", Script(body = "\n Good evening\nmore").displayTitle)
        assertEquals("Untitled script", Script().displayTitle)
    }
}

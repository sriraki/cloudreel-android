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
    fun `words are read one after another, long ones for longer`() {
        val pace = ScriptPace("aa aaaaaa aa\n\nbb bb")
        assertEquals(5, pace.wordCount)
        assertEquals(0, pace.wordsRead(0f))
        assertEquals(1, pace.wordsRead(pace.startOf(1)))
        assertTrue(pace.startOf(2) - pace.startOf(1) > pace.startOf(1))
        assertEquals(4, pace.wordsRead(4.99f))
        assertEquals(5, pace.wordsRead(5f))
        // The new paragraph starts at the fourth word.
        assertEquals(listOf(pace.startOf(3)), pace.paragraphs)
        assertEquals(0, ScriptPace("  ").wordCount)
    }

    @Test
    fun `the reader moves down line by line and back to the same word`() {
        // Three lines 10 px high with a blank one before the last, starting at words 0, 4 and 6 of 10.
        val path = ScriptPath(listOf(0f, 4f, 6f), listOf(0f, 10f, 30f), 10)
        assertEquals(0f, path.depthAt(0f), 0.001f)
        assertEquals(5f, path.depthAt(4f), 0.001f)
        assertEquals(20f, path.depthAt(6f), 0.001f)
        assertEquals(30f, path.depthAt(10f), 0.001f)
        assertEquals(5f, path.progressAt(path.depthAt(5f)), 0.001f)
        assertFalse(path.isOnLastLine(5.9f))
        assertTrue(path.isOnLastLine(6f))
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

    @Test
    fun aTabletAllowsBiggerScriptText() {
        assertEquals(MAX_SCRIPT_TEXT_SP, maxScriptTextSp(411))
        assertEquals(MAX_SCRIPT_TEXT_TABLET_SP, maxScriptTextSp(600))
        assertEquals(MAX_SCRIPT_TEXT_TABLET_SP, maxScriptTextSp(800))
    }

    @Test
    fun `a camera hole is found at the top, in a corner or at a side`() {
        assertEquals(LensSpot(ScreenEdge.TOP, 0.5f), lensSpot(540f, 60f, 1080f, 2400f))
        val corner = lensSpot(980f, 70f, 1080f, 2400f)
        assertEquals(ScreenEdge.TOP, corner.edge)
        assertTrue(corner.isAtCorner)
        // The same phone on its side, turned to the left and to the right.
        assertEquals(LensSpot(ScreenEdge.LEFT, 0.5f), lensSpot(60f, 540f, 2400f, 1080f))
        assertEquals(LensSpot(ScreenEdge.RIGHT, 0.5f), lensSpot(2340f, 540f, 2400f, 1080f))
        // Upside down the script stays at the top, away from the shutter.
        assertEquals(ScreenEdge.TOP, lensSpot(540f, 2340f, 1080f, 2400f).edge)
    }

    @Test
    fun `without a camera hole the script goes where the reader chose`() {
        val camera = FrontCamera(cutout = null, isTurnedOver = false)
        val unset = TeleprompterSettings()
        assertEquals(ScriptPlace.TOP, camera.place(unset, isTablet = true, isSideways = false))
        assertEquals(ScriptPlace.TOP, camera.place(unset, isTablet = true, isSideways = true))
        assertEquals(ScriptPlace.LEFT, camera.place(unset, isTablet = false, isSideways = true))
        // Upright and sideways are kept apart, and a side changes when the device is turned over.
        val chosen = camera.withPlace(unset, ScriptPlace.LEFT, isSideways = true)
        assertEquals(ScriptPlace.TOP, camera.place(chosen, isTablet = true, isSideways = false))
        assertEquals(ScriptPlace.LEFT, camera.place(chosen, isTablet = true, isSideways = true))
        assertEquals(ScriptPlace.RIGHT, camera.copy(isTurnedOver = true).place(chosen, isTablet = true, isSideways = true))
        // A camera Android can locate always wins.
        val hole = LensSpot(ScreenEdge.TOP, 0.9f)
        assertEquals(hole, FrontCamera(hole, false).scriptSpot(chosen, isTablet = true, isSideways = true))
    }

    @Test
    fun `a tablet keeps its own text sizes`() {
        val settings = TeleprompterSettings()
        assertEquals(DEFAULT_SCRIPT_TEXT_SP, settings.textSp(isTablet = false, isSideways = true))
        assertEquals(DEFAULT_SCRIPT_TEXT_TABLET_SP, settings.textSp(isTablet = true, isSideways = false))
        val bigger = settings.withTextSp(60, isTablet = true, isSideways = true)
        assertEquals(60, bigger.textSp(isTablet = true, isSideways = true))
        assertEquals(DEFAULT_SCRIPT_TEXT_TABLET_SP, bigger.textSp(isTablet = true, isSideways = false))
    }
}

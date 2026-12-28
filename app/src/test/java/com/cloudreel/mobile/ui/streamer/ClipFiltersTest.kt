package com.cloudreel.mobile.ui.streamer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

class ClipFiltersTest {

    private val zone = ZoneId.of("Asia/Kolkata")
    private val locale = Locale.UK // weeks start on Monday

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0) =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    // Sunday 21 December 2025, 6 PM
    private val now = at(2025, 12, 21, 18)

    private fun clip(name: String, endedAt: Long, size: Long = 1_000, uploaded: Boolean = false) =
        RecordingItem(File("/clips/$name.mp4"), size, uploaded, RecordingFolder.STREAM_LIVE, endedAt)

    private val todayClip = clip("today", at(2025, 12, 21, 9), size = 5_000)
    private val mondayClip = clip("monday", at(2025, 12, 15, 10), size = 9_000, uploaded = true)
    private val earlyMonthClip = clip("early", at(2025, 12, 2, 10), size = 2_000)
    private val lastMonthClip = clip("november", at(2025, 11, 20, 10), size = 7_000, uploaded = true)
    private val all = listOf(earlyMonthClip, todayClip, lastMonthClip, mondayClip)

    private val durations = mapOf(
        todayClip.file.absolutePath to 30_000L,
        mondayClip.file.absolutePath to 600_000L,
        earlyMonthClip.file.absolutePath to 90_000L,
        lastMonthClip.file.absolutePath to 5_000L
    )

    private fun names(filters: ClipFilters, items: List<RecordingItem> = all, lengths: Map<String, Long> = durations) =
        filterClips(items, lengths, filters, now, zone, locale).map { it.file.nameWithoutExtension }

    @Test
    fun `the defaults show every clip, newest first`() {
        assertEquals(listOf("today", "monday", "early", "november"), names(ClipFilters()))
        assertFalse(ClipFilters().isNarrowing)
        assertFalse(ClipFilters(sort = ClipSort.LARGEST).isNarrowing)
        assertTrue(ClipFilters(upload = UploadFilter.UPLOADED).isNarrowing)
    }

    @Test
    fun `date filters count from midnight, the start of the week and the first of the month`() {
        assertEquals(listOf("today"), names(ClipFilters(date = DateFilter.TODAY)))
        assertEquals(listOf("today", "monday"), names(ClipFilters(date = DateFilter.THIS_WEEK)))
        assertEquals(listOf("today", "monday", "early"), names(ClipFilters(date = DateFilter.THIS_MONTH)))
    }

    @Test
    fun `a clip counts by when it started, not when it ended`() {
        // Ended at 00:10 today after a 20-minute recording, so it started yesterday.
        val overMidnight = clip("over-midnight", at(2025, 12, 21, 0, 10))
        val lengths = mapOf(overMidnight.file.absolutePath to 20 * 60_000L)
        assertEquals(emptyList<String>(), names(ClipFilters(date = DateFilter.TODAY), listOf(overMidnight), lengths))
        // Until its length is known it counts by its end.
        assertEquals(listOf("over-midnight"), names(ClipFilters(date = DateFilter.TODAY), listOf(overMidnight), emptyMap()))
    }

    @Test
    fun `upload filters and sorts`() {
        assertEquals(listOf("today", "early"), names(ClipFilters(upload = UploadFilter.NOT_UPLOADED)))
        assertEquals(listOf("monday", "november"), names(ClipFilters(upload = UploadFilter.UPLOADED)))
        assertEquals(listOf("november", "early", "monday", "today"), names(ClipFilters(sort = ClipSort.OLDEST)))
        assertEquals(listOf("monday", "november", "today", "early"), names(ClipFilters(sort = ClipSort.LARGEST)))
        assertEquals(listOf("monday", "early", "today", "november"), names(ClipFilters(sort = ClipSort.LONGEST)))
    }

    @Test
    fun `filters combine`() {
        val filters = ClipFilters(date = DateFilter.THIS_MONTH, upload = UploadFilter.NOT_UPLOADED, sort = ClipSort.OLDEST)
        assertEquals(listOf("early", "today"), names(filters))
    }

    @Test
    fun `clip lengths read as minutes and seconds, with hours when needed`() {
        assertEquals("0:00", formatClipLength(0))
        assertEquals("0:42", formatClipLength(41_600))
        assertEquals("12:05", formatClipLength(725_000))
        assertEquals("1:02:09", formatClipLength(3_729_000))
    }

    @Test
    fun `clip dates say today, yesterday, the weekday, or the year when it differs`() {
        assertEquals("Today, 6:05 pm", formatClipDate(at(2025, 12, 21, 18, 5), now, zone, locale))
        assertEquals("Yesterday, 4:10 pm", formatClipDate(at(2025, 12, 20, 16, 10), now, zone, locale))
        assertEquals("Mon 15 Dec, 9:02 am", formatClipDate(at(2025, 12, 15, 9, 2), now, zone, locale))
        assertEquals("20 Nov 2024, 10:00 am", formatClipDate(at(2024, 11, 20, 10), now, zone, locale))
    }

    @Test
    fun `resolution reads as the short side and the shape`() {
        assertEquals("1080p portrait", formatClipResolution(ClipDetails(1_000, 1080, 1920)))
        assertEquals("720p landscape", formatClipResolution(ClipDetails(1_000, 1280, 720)))
        assertNull(formatClipResolution(ClipDetails(1_000, 0, 0)))
    }

    @Test
    fun oneFileIsNotPlural() {
        assertEquals("0 files", fileCount(0))
        assertEquals("1 file", fileCount(1))
        assertEquals("8 files", fileCount(8))
    }
}

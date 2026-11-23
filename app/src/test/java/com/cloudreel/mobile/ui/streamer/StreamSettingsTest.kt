package com.cloudreel.mobile.ui.streamer

import org.junit.Assert.assertEquals
import org.junit.Test

class StreamSettingsTest {

    @Test
    fun changingTheSizeKeepsTheFrameRateWhenThatSizeHasIt() {
        assertEquals(VideoFormat.P720_30, VideoFormat.P1080_30.withSize("720p"))
        assertEquals(VideoFormat.P720_60, VideoFormat.I1080_60.withSize("720p"))
        assertEquals(VideoFormat.I480_AUTO, VideoFormat.I576_AUTO.withSize("480i"))
    }

    @Test
    fun aSizeWithoutTheFrameRateFallsBackToItsFirstRate() {
        // 1080i has 60 and 50, no 30.
        assertEquals(VideoFormat.I1080_60, VideoFormat.P1080_30.withSize("1080i"))
    }

    @Test
    fun sizesAndRatesCoverEveryFormatOnce() {
        assertEquals(listOf("1080p", "1080i", "720p", "576i", "480i"), VIDEO_SIZES)
        assertEquals(VideoFormat.entries.toSet(), VIDEO_SIZES.flatMap(::formatsOfSize).toSet())
    }

    @Test
    fun theZoomPillLightsTheStopAtOrBelowTheZoom() {
        val stops = listOf(0.5f, 1f, 2f, 3f)
        assertEquals(1f, activeZoomStop(stops, 1.6f))
        assertEquals(0.5f, activeZoomStop(stops, 0.7f))
        assertEquals(3f, activeZoomStop(stops, 6f))
        assertEquals(".5", formatZoomStop(0.5f))
        assertEquals("2", formatZoomStop(2f))
    }
}

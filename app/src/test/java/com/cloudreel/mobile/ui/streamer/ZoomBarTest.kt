package com.cloudreel.mobile.ui.streamer

import org.junit.Assert.assertEquals
import org.junit.Test

class ZoomBarTest {

    @Test
    fun stopsStartAtTheWidestZoomAndStayInRange() {
        assertEquals(listOf(0.6f, 1f, 2f, 3f), zoomStops(0.6f, 10f))
        assertEquals(listOf(1f, 2f), zoomStops(1f, 2.5f))
    }

    @Test
    fun endsMapToTheWidestAndClosestZoom() {
        assertEquals(0.6f, zoomAtFraction(0f, 0.6f, 10f), 0.001f)
        assertEquals(10f, zoomAtFraction(1f, 0.6f, 10f), 0.001f)
        assertEquals(10f, zoomAtFraction(1.5f, 0.6f, 10f), 0.001f)
    }

    @Test
    fun aPointNearAStopSnapsToIt() {
        val nearTwo = zoomFraction(2f, 0.6f, 10f) + 0.02f
        assertEquals(2f, zoomAtFraction(nearTwo, 0.6f, 10f), 0.0001f)
        val middle = zoomFraction(5f, 0.6f, 10f)
        assertEquals(5f, zoomAtFraction(middle, 0.6f, 10f), 0.01f)
    }

    @Test
    fun aCameraWithoutZoomStaysAtItsOnlyValue() {
        assertEquals(0f, zoomFraction(1f, 1f, 1f))
        assertEquals(1f, zoomAtFraction(0.7f, 1f, 1f), 0.0001f)
    }

    @Test
    fun labelsDropTheDecimalOnlyForWholeValues() {
        assertEquals("1×", formatZoom(1f))
        assertEquals("0.6×", formatZoom(0.6f))
        assertEquals("1.4×", formatZoom(1.4f))
    }
}

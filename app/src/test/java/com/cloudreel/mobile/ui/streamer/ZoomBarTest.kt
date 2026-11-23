package com.cloudreel.mobile.ui.streamer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ZoomBarTest {

    @Test
    fun stopsStartAtTheWidestZoomAndStayInRange() {
        assertEquals(listOf(0.6f, 1f, 2f, 3f, 5f, 10f), zoomStops(0.6f, 10f))
        assertEquals(listOf(1f, 2f), zoomStops(1f, 2.5f))
    }

    @Test
    fun aLongZoomRangeLeavesOutStopsThatWouldOverlap() {
        // 0.5× to 100×: 3× sits too close to 2× on the bar.
        assertEquals(listOf(0.5f, 1f, 2f, 5f, 10f), zoomStops(0.5f, 100f))
    }

    @Test
    fun theUltraWideIsTheWidestLensClearlyWiderThanTheMain() {
        // Main 0.56, ultra-wide 0.29, macro 0.64 (narrower): the ultra-wide sees about 0.5×.
        assertEquals(0.518f, widestLensZoom(0.56f, listOf(0.29f, 0.64f))!!, 0.001f)
        // A OnePlus Nord CE 3 Lite: main 5.24 mm on a 9.6 mm sensor, macro 1.75 mm on 3.5 mm. No ultra-wide.
        assertNull(widestLensZoom(5.24f / 9.6f, listOf(1.75f / 3.5f, 1.77f / 3.5f)))
        assertNull(widestLensZoom(0.56f, emptyList()))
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

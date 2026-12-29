package com.cloudreel.mobile.ui

import com.cloudreel.mobile.ui.components.isPhoneSideways
import com.cloudreel.mobile.ui.components.isWideScreen
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenShapeTest {
    @Test
    fun `a phone on its side gets the two sided layout`() {
        assertTrue(isPhoneSideways(915, 411))
        assertTrue(isPhoneSideways(640, 360))
        assertTrue(isWideScreen(640, 360))
    }

    @Test
    fun `a sideways tablet is wide but keeps the normal layout`() {
        assertFalse(isPhoneSideways(1280, 800))
        assertTrue(isWideScreen(1280, 800))
    }

    @Test
    fun `upright screens stay in one column`() {
        listOf(411 to 915, 360 to 640, 800 to 1280).forEach { (width, height) ->
            assertFalse(isPhoneSideways(width, height))
            assertFalse(isWideScreen(width, height))
        }
    }

    @Test
    fun `a small split screen window stays in one column`() {
        assertFalse(isPhoneSideways(411, 400))
        assertFalse(isWideScreen(411, 400))
    }
}

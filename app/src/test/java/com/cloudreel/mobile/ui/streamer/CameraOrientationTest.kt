package com.cloudreel.mobile.ui.streamer

import android.content.pm.ActivityInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class CameraOrientationTest {

    @Test
    fun aChosenShapeHoldsWhetherAutoRotateIsOnOrOff() {
        for (isAutoRotate in listOf(true, false)) {
            assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, cameraOrientation(false, isAutoRotate, PreviewOrientation.LANDSCAPE))
            assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT, cameraOrientation(false, isAutoRotate, PreviewOrientation.PORTRAIT))
        }
    }

    @Test
    fun autoFollowsTheDevice() {
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_FULL_USER, cameraOrientation(false, true, PreviewOrientation.AUTO))
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR, cameraOrientation(false, false, PreviewOrientation.AUTO))
    }

    @Test
    fun aMeetingAlwaysFollowsTheDevice() {
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR, cameraOrientation(true, true, PreviewOrientation.PORTRAIT))
    }
}

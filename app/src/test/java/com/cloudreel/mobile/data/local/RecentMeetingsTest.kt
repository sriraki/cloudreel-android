package com.cloudreel.mobile.data.local

import org.junit.Assert.assertEquals
import org.junit.Test

class RecentMeetingsTest {

    @Test
    fun newestFirstWithoutDuplicatesAndAtMostThree() {
        assertEquals(listOf("A"), withRecentMeeting(emptyList(), "A"))
        assertEquals(listOf("b", "A", "C"), withRecentMeeting(listOf("A", "B", "C"), "b"))
        assertEquals(listOf("D", "A", "B"), withRecentMeeting(listOf("A", "B", "C"), "D"))
    }
}

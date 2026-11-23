package com.cloudreel.mobile.ui.session

import org.junit.Assert.assertEquals
import org.junit.Test

class MeetingCodeTest {

    @Test
    fun `typing letters adds the hyphens 3-4-3`() {
        assertEquals("kub", MeetingCode.format("kub"))
        assertEquals("kub-j", MeetingCode.format("kubj"))
        assertEquals("kub-jgpx-t", MeetingCode.format("kubjgpxt"))
        assertEquals("kub-jgpx-ttr", MeetingCode.format("kubjgpxttr"))
    }

    @Test
    fun `capitals become lowercase, other characters are dropped and it stops at ten letters`() {
        assertEquals("kub-jgpx-ttr", MeetingCode.format("KUB jgpx-TTR"))
        assertEquals("kub-jgpx-ttr", MeetingCode.format("k1u2b3jgpxttrzzz"))
    }

    @Test
    fun `the cursor stays after the letter just typed`() {
        assertEquals("kub-j" to 5, MeetingCode.reformat("kub", "kubj", 4))
        // Backspace over the hyphen removes it with the letter before.
        assertEquals("kub" to 3, MeetingCode.reformat("kub-j", "kub-", 4))
        // Backspace with the cursor just after a hyphen removes the letter before it.
        assertEquals("kuj-gpxt" to 2, MeetingCode.reformat("kub-jgpx-t", "kubjgpx-t", 3))
    }

    @Test
    fun `typing a link drops the hyphens it got while it looked like a code`() {
        assertEquals("https:" to 6, MeetingCode.reformat("htt-ps", "htt-ps:", 7))
    }

    @Test
    fun `a pasted link keeps its hyphens`() {
        val link = "https://meeting.cloudreel.com/host?id=kub-jgpx-ttr"
        assertEquals(link to link.length, MeetingCode.reformat("", link, link.length))
    }

    @Test
    fun `codes and the right links are accepted`() {
        assertEquals(MeetingCode.Result.Valid("kub-jgpx-ttr"), MeetingCode.parse("kub-jgpx-ttr", isHost = true))
        assertEquals(MeetingCode.Result.Valid("kub-jgpx-ttr"), MeetingCode.parse("https://meeting.cloudreel.com/host?id=kub-jgpx-ttr", isHost = true))
        assertEquals(MeetingCode.Result.Valid("xou-ivvi-gry"), MeetingCode.parse(" https://meeting.cloudreel.com/participant?id=xou-ivvi-gry ", isHost = false))
        assertEquals(MeetingCode.Result.Valid("xou-ivvi-gry"), MeetingCode.parse("meeting.cloudreel.com/participant?id=XOU-IVVI-GRY", isHost = false))
        assertEquals(MeetingCode.Result.Valid("xou-ivvi-gry"), MeetingCode.parse("https://meeting.cloudreel.com/participant?id=xouivvigry", isHost = false))
    }

    @Test
    fun `a link for the other screen is refused`() {
        assertEquals(MeetingCode.Result.WrongLink, MeetingCode.parse("https://meeting.cloudreel.com/participant?id=xou-ivvi-gry", isHost = true))
        assertEquals(MeetingCode.Result.WrongLink, MeetingCode.parse("https://meeting.cloudreel.com/host?id=kub-jgpx-ttr", isHost = false))
    }

    @Test
    fun `anything else is refused`() {
        assertEquals(MeetingCode.Result.Empty, MeetingCode.parse("  ", isHost = false))
        listOf("kjhjkhkjhkh", "kub-jgpx", "CR-84920", "kub-jgp1-ttr", "https://example.com/participant?id=xou-ivvi-gry",
            "https://meeting.cloudreel.com/participant?id=xou-ivvi", "https://meeting.cloudreel.com/participant?id=xouivvigryz").forEach {
            assertEquals(it, MeetingCode.Result.Invalid, MeetingCode.parse(it, isHost = false))
        }
    }
}

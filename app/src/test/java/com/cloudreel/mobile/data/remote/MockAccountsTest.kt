package com.cloudreel.mobile.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MockAccountsTest {

    @Test
    fun theRightPasswordSignsInWithTheAccountsWorkspaces() {
        val user = MockAccounts.signIn(" Reporter@CloudReel.test ", "Reporter@2026")
        assertEquals("Demo Reporter", user?.username)
        assertEquals(listOf("Zynora's Workspace", "CloudReel News Desk"), user?.tenants?.map { it.name })
    }

    @Test
    fun aWrongPasswordOrUnknownEmailDoesNot() {
        assertNull(MockAccounts.signIn("reporter@cloudreel.test", "wrong"))
        assertTrue(MockAccounts.isMockEmail("desk@cloudreel.test"))
        assertFalse(MockAccounts.isMockEmail("someone@janya.video"))
    }
}

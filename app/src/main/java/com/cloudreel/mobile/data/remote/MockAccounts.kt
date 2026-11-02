package com.cloudreel.mobile.data.remote

import com.cloudreel.mobile.data.model.Tenant
import com.cloudreel.mobile.data.model.UserData

/**
 * Sign-in accounts that work without the backend, checked on the phone before any network call
 * so their passwords never reach the server.
 *
 * Reporter: reporter@cloudreel.test / Reporter@2026 (two workspaces)
 * Single workspace: desk@cloudreel.test / Desk@2026
 */
// shortcut: remove once the CloudReel database is connected and real accounts exist.
object MockAccounts {

    // Pre-filled on the Sign In screen of test builds.
    const val DEMO_EMAIL = "reporter@cloudreel.test"
    const val DEMO_PASSWORD = "Reporter@2026"

    private class MockAccount(val password: String, val user: UserData)

    private val accounts = mapOf(
        DEMO_EMAIL to MockAccount(
            password = DEMO_PASSWORD,
            user = UserData(
                id = "mock-reporter",
                sessionToken = "mock_session_reporter",
                username = "Demo Reporter",
                email = "reporter@cloudreel.test",
                tenants = listOf(Tenant("ws-zynora", "Zynora's Workspace"), Tenant("ws-newsdesk", "CloudReel News Desk"))
            )
        ),
        "desk@cloudreel.test" to MockAccount(
            password = "Desk@2026",
            user = UserData(
                id = "mock-desk",
                sessionToken = "mock_session_desk",
                username = "News Desk",
                email = "desk@cloudreel.test",
                tenants = listOf(Tenant("ws-zynora", "Zynora's Workspace"))
            )
        )
    )

    fun isMockEmail(email: String) = email.trim().lowercase() in accounts

    /** The account's user when the password matches, null otherwise. */
    fun signIn(email: String, password: String): UserData? =
        accounts[email.trim().lowercase()]?.takeIf { it.password == password }?.user
}

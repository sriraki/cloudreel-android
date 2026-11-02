package com.cloudreel.mobile.navigation

import android.net.Uri
import com.cloudreel.mobile.ui.streamer.StreamerRole

sealed class Screen(val route: String) {
    object Splash : Screen("splash")
    object CategorySelection : Screen("category_selection")
    object Home : Screen("category_selection")
    object SessionEntry : Screen("session_entry/{mode}") {
        fun createRoute(mode: String) = "session_entry/$mode"
    }
    object HostWorkflow : Screen("host_workflow/{code}") {
        fun createRoute(code: String) = "host_workflow/$code"
    }
    object ParticipantWorkflow : Screen("participant_workflow/{code}") {
        fun createRoute(code: String) = "participant_workflow/$code"
    }
    object Login : Screen("login")
    object SignUp : Screen("signup")
    object Streamer : Screen("streamer?role={role}&code={code}&live={live}") {
        /** [isGoingLive]: the reporter tapped Go live on the setup page, so the camera starts the broadcast. */
        fun createRoute(role: StreamerRole = StreamerRole.REPORTER, code: String = "", isGoingLive: Boolean = false) =
            "streamer?role=${role.name}&code=${Uri.encode(code)}&live=$isGoingLive"
    }
    object GoLiveSetup : Screen("go_live_setup")
    object WaitingLobby : Screen("waiting_lobby?code={code}") {
        fun createRoute(code: String) = "waiting_lobby?code=${Uri.encode(code)}"
    }
    object LeftSession : Screen("left_session?role={role}&code={code}") {
        fun createRoute(role: StreamerRole, code: String) = "left_session?role=${role.name}&code=${Uri.encode(code)}"
    }
    object Recordings : Screen("streamer_recordings")
    object StreamerSettings : Screen("streamer_settings")
    object Relay : Screen("relay")
    object DeviceSetup : Screen("device_setup/{mode}/{code}") {
        // Encoded: a pasted link's "/", "?" and "=" would otherwise break the route.
        fun createRoute(mode: String, code: String) = "device_setup/$mode/${Uri.encode(code)}"
    }
    object ActiveSession : Screen("active_session/{mode}/{code}") {
        fun createRoute(mode: String, code: String) = "active_session/$mode/$code"
    }
}

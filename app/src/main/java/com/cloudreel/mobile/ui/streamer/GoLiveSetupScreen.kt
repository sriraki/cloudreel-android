package com.cloudreel.mobile.ui.streamer

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cloudreel.mobile.theme.ErrorRed
import com.cloudreel.mobile.theme.SuccessGreen
import com.cloudreel.mobile.ui.components.BottomActionBar
import com.cloudreel.mobile.ui.components.CloudReelInputField
import com.cloudreel.mobile.ui.components.CloudReelTopBar
import com.cloudreel.mobile.ui.components.GradientButton
import com.cloudreel.mobile.ui.components.SignOutDialog
import kotlinx.coroutines.delay

private val SETUP_QUALITIES = listOf(VideoFormat.P720_30 to "720p30", VideoFormat.P1080_30 to "1080p30", VideoFormat.P1080_60 to "1080p60")
private val SETUP_ASPECTS = listOf(PreviewOrientation.AUTO to "Auto", PreviewOrientation.LANDSCAPE to "16:9", PreviewOrientation.PORTRAIT to "9:16")

/**
 * Before the camera, as in the production StreamLink app: who is signed in, where broadcasts go,
 * and the stream settings. Go live opens the camera already live; the camera's back arrow comes back here.
 */
@Composable
fun GoLiveSetupScreen(
    viewModel: StreamerViewModel,
    onNavigateBack: () -> Unit,
    onGoLive: () -> Unit,
    onSignOut: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val user = viewModel.signedInUser
    // The camera saves its own changes; pick them up whenever this page shows again.
    LaunchedEffect(Unit) { viewModel.restoreSettings() }
    val isOnline = rememberIsOnline()
    var isSignOutOpen by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        CloudReelTopBar(title = "Hi, ${user?.username?.ifBlank { null } ?: "there"}", onBackClick = onNavigateBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SetupCard {
                Text("Workspaces", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    user?.tenants?.joinToString { it.name }?.ifBlank { null } ?: "No workspace yet",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text("Your broadcasts are shown in each of these.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            SetupCard {
                Text("This phone", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(if (isOnline) SuccessGreen else ErrorRed))
                    Text(if (isOnline) "Online" else "Offline", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
            }
            CloudReelInputField(
                value = state.metadata.slugline,
                onValueChange = { name -> viewModel.update { it.copy(metadata = it.metadata.copy(slugline = name)) } },
                label = "Broadcast name (optional)",
                placeholder = "e.g. Hyderabad rally live"
            )

            Text("Stream settings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
            SettingChips("Delay (SRT latency)", LATENCY_OPTIONS_SECONDS.map { it to "${it.toInt()}s" }, state.latencySeconds) { seconds ->
                viewModel.update { it.copy(latencySeconds = seconds) }
            }
            SettingChips("Quality", SETUP_QUALITIES, state.videoFormat) { format -> viewModel.update { it.copy(videoFormat = format) } }
            SettingChips("Codec", VideoCodec.entries.map { it to it.label }, state.settings.codec) { codec ->
                viewModel.update { it.copy(settings = it.settings.copy(codec = codec)) }
            }
            SettingChips("Aspect ratio", SETUP_ASPECTS, state.settings.previewOrientation) { orientation ->
                viewModel.update { it.copy(settings = it.settings.copy(previewOrientation = orientation)) }
            }
            Text(
                "The server address and stream key are set up automatically when you go live.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = { isSignOutOpen = true }) { Text("Sign out", color = ErrorRed) }
            Spacer(Modifier.height(8.dp))
        }
        BottomActionBar {
            GradientButton(text = "Go live", onClick = onGoLive, enabled = isOnline)
        }
    }

    if (isSignOutOpen) {
        SignOutDialog(
            onSignOut = {
                isSignOutOpen = false
                onSignOut()
            },
            onDismiss = { isSignOutOpen = false }
        )
    }
}

@Composable
private fun SetupCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) { content() }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> SettingChips(title: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (value, label) ->
                FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(label) })
            }
        }
    }
}

/** Whether the phone has a working internet connection, checked every few seconds. */
@Composable
private fun rememberIsOnline(): Boolean {
    val context = LocalContext.current
    var isOnline by remember { mutableStateOf(context.hasInternet()) }
    LaunchedEffect(Unit) {
        while (true) {
            isOnline = context.hasInternet()
            delay(3000)
        }
    }
    return isOnline
}

private fun Context.hasInternet(): Boolean {
    val manager = getSystemService(ConnectivityManager::class.java)
    return manager.getNetworkCapabilities(manager.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
}

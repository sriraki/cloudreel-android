package com.cloudreel.mobile.ui.streamer

import androidx.compose.runtime.movableContentOf
import com.cloudreel.mobile.ui.components.contentWidth
import com.cloudreel.mobile.ui.components.sideInsets
import com.cloudreel.mobile.ui.components.isWideScreen
import android.annotation.SuppressLint
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cloudreel.mobile.data.model.User
import com.cloudreel.mobile.theme.CRBrandGradient
import com.cloudreel.mobile.theme.ErrorRed
import com.cloudreel.mobile.theme.InfoBlue
import com.cloudreel.mobile.ui.components.SignOutDialog

/** The two settings typed as text; the rest are chips, switches or steppers in place. */
private enum class SettingsTextField { SERVER_URL, FILE_PREFIX }

private const val MAX_FILE_PREFIX_LENGTH = 12
private val BANDWIDTH_RANGE_KBPS = 500..20000
private const val BANDWIDTH_STEP_KBPS = 500
// In the camera panel's order: Auto, 16:9, 9:16.
private val ORIENTATION_LABELS = mapOf(PreviewOrientation.AUTO to "Auto", PreviewOrientation.LANDSCAPE to "16:9", PreviewOrientation.PORTRAIT to "9:16")
private val MIRRORING_LABELS = mapOf(PreviewMirroring.OFF to "Off", PreviewMirroring.HORIZONTAL to "Horizontal", PreviewMirroring.VERTICAL to "Vertical")

private typealias SettingsUpdate = ((StreamerSettings) -> StreamerSettings) -> Unit

/**
 * Every setting on one page of cards, so each is one tap away: account, stream, camera, metadata, connections,
 * return audio, recordings, device and logs. Settings the backend can't use yet stay visible with a note.
 */
@Composable
fun StreamerSettingsScreen(
    viewModel: StreamerViewModel,
    onNavigateBack: () -> Unit,
    onSignOut: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val settings = state.settings
    val updateSettings: SettingsUpdate = { transform -> viewModel.update { it.copy(settings = transform(it.settings)) } }
    var textFieldName by rememberSaveable { mutableStateOf<String?>(null) }
    var isSignOutOpen by remember { mutableStateOf(false) }

    val isWide = isWideScreen()
    // Movable, so tags being typed stay when turning the device moves the card to the other layout.
    val metadataCard = remember {
        movableContentOf { MetadataCard(state.metadata) { updated -> viewModel.update { it.copy(metadata = updated) } } }
    }
    val streamCards: @Composable () -> Unit = {
        AccountCard(viewModel.signedInUser, state.timeLeftSeconds)
        StreamCard(state, viewModel::update, updateSettings)
        CameraCard(settings, updateSettings)
        metadataCard()
    }
    val deviceCards: @Composable () -> Unit = {
        ConnectionsCard(state, viewModel::update, updateSettings)
        ReturnAudioCard(settings, updateSettings)
        RecordingsCard(state, updateSettings) { textFieldName = SettingsTextField.FILE_PREFIX.name }
        DeviceCard(settings, updateSettings) { textFieldName = SettingsTextField.SERVER_URL.name }
        LogsCard(settings, updateSettings)
        OutlinedButton(
            onClick = { isSignOutOpen = true },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed)
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
            Text("Sign out", modifier = Modifier.padding(start = 8.dp))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .sideInsets()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onNavigateBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Text("Settings", style = MaterialTheme.typography.titleLarge)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .then(if (isWide) Modifier else Modifier.contentWidth())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (isWide) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) { streamCards() }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) { deviceCards() }
                }
            } else {
                streamCards()
                deviceCards()
            }
            AboutFooter()
        }
    }

    textFieldName?.let { name ->
        val close = { textFieldName = null }
        when (SettingsTextField.valueOf(name)) {
            SettingsTextField.SERVER_URL -> TextDialog("Server", settings.serverUrl, { value -> updateSettings { it.copy(serverUrl = value) } }, close)
            SettingsTextField.FILE_PREFIX -> TextDialog("File prefix", state.filePrefix, { typed ->
                val cleaned = typed.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(MAX_FILE_PREFIX_LENGTH)
                if (cleaned.isNotEmpty()) viewModel.update { it.copy(filePrefix = cleaned) }
            }, close)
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

/** Who is signed in, where broadcasts go, and the streaming time left on the plan. */
@Composable
private fun AccountCard(user: User?, timeLeftSeconds: Int) {
    val name = listOfNotNull(user?.firstName, user?.lastName).joinToString(" ").ifBlank { user?.username ?: "Not signed in" }
    SettingsCard("Account", Icons.Filled.AccountCircle) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(48.dp).clip(CircleShape).background(CRBrandGradient), contentAlignment = Alignment.Center) {
                Text(
                    name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() },
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                user?.email?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        user?.tenants?.takeIf { it.isNotEmpty() }?.let { tenants ->
            InfoLine("Workspaces", tenants.joinToString { it.name })
        }
        user?.organization?.let { InfoLine("Organization", it) }
        InfoLine("Streaming time", formatTimeLeft(timeLeftSeconds))
    }
}

/** Quality, delay and codec, the same choices as the camera's Stream settings panel. */
@Composable
private fun StreamCard(state: StreamerUiState, update: ((StreamerUiState) -> StreamerUiState) -> Unit, updateSettings: SettingsUpdate) {
    val format = state.videoFormat
    val settings = state.settings
    SettingsCard("Stream", Icons.Filled.Videocam) {
        SettingsChoiceRow("Size", VIDEO_SIZES, format.label, { it }, { size -> update { it.copy(videoFormat = format.withSize(size)) } })
        SettingsChoiceRow("Frame rate", formatsOfSize(format.label), format, { it.rateText }, { choice -> update { it.copy(videoFormat = choice) } },
            note = format.description())
        SettingsChoiceRow("Stream delay", LATENCY_OPTIONS_SECONDS, state.latencySeconds, { "${it.toInt()}s" },
            { seconds -> update { it.copy(latencySeconds = seconds) } })
        SettingsChoiceRow("Codec", VideoCodec.entries, settings.codec, { it.label }, { codec -> updateSettings { it.copy(codec = codec) } })
        SettingsSwitchRow("Constant bitrate (CBR)", settings.isCbrEncoding, { isOn -> updateSettings { it.copy(isCbrEncoding = isOn) } },
            note = NOT_ACTIVE_NOTE)
        SettingsChoiceRow("Audio channels", AudioChannels.entries, settings.channels, { it.label },
            { channels -> updateSettings { it.copy(channels = channels) } }, note = NOT_ACTIVE_NOTE)
    }
}

@Composable
private fun CameraCard(settings: StreamerSettings, updateSettings: SettingsUpdate) {
    SettingsCard("Camera", Icons.Outlined.CameraAlt) {
        SettingsChoiceRow("Orientation", ORIENTATION_LABELS.keys.toList(), settings.previewOrientation, { ORIENTATION_LABELS.getValue(it) },
            { orientation -> updateSettings { it.copy(previewOrientation = orientation) } })
        SettingsChoiceRow("Mirror preview", PreviewMirroring.entries, settings.previewMirroring, { MIRRORING_LABELS.getValue(it) },
            { mirroring -> updateSettings { it.copy(previewMirroring = mirroring) } })
        SettingsSwitchRow("Double-tap to hide controls", settings.isDoubleTapHidesControls,
            { isOn -> updateSettings { it.copy(isDoubleTapHidesControls = isOn) } })
    }
}

@Composable
private fun MetadataCard(metadata: StreamMetadata, onChange: (StreamMetadata) -> Unit) {
    SettingsCard("Metadata", Icons.Filled.Sell) {
        SettingsSwitchRow("Send with the live stream", metadata.isEnabled, { onChange(metadata.copy(isEnabled = it)) })
        // Same flow as the tag popup: read-only until Edit, changes stay a draft until Save.
        var isEditing by remember { mutableStateOf(!metadata.hasContent()) }
        var draft by remember { mutableStateOf(metadata) }
        if (isEditing) {
            MetadataForm(draft, metadata.isEnabled, { draft = it })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { isEditing = false }) { Text("Cancel", color = InfoBlue) }
                Button(
                    onClick = {
                        onChange(metadata.withFieldsFrom(draft))
                        isEditing = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = InfoBlue)
                ) { Text("Save") }
            }
        } else {
            MetadataSummary(metadata)
            OutlinedButton(onClick = {
                draft = metadata
                isEditing = true
            }) { Text("Edit", color = InfoBlue) }
        }
    }
}

@Composable
private fun ConnectionsCard(
    state: StreamerUiState,
    update: ((StreamerUiState) -> StreamerUiState) -> Unit,
    updateSettings: SettingsUpdate
) {
    val settings = state.settings
    SettingsCard("Connections", Icons.Filled.Wifi) {
        state.links.filter { it.kind != LinkKind.INTERNET }.forEach { link ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    when (link.kind) {
                        LinkKind.WIFI -> Icons.Filled.Wifi
                        LinkKind.CELLULAR -> Icons.Filled.CellTower
                        else -> Icons.Filled.Cable
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 12.dp).size(20.dp)
                )
                Box(Modifier.weight(1f)) {
                    SettingsSwitchRow(link.kind.label, link.isActive, { isOn ->
                        update { current -> current.copy(links = current.links.map { if (it.kind == link.kind) it.copy(isActive = isOn) else it }) }
                    })
                }
            }
        }
        SettingsSwitchRow("Bonding", settings.isBondingEnabled, { isOn -> updateSettings { it.copy(isBondingEnabled = isOn) } },
            value = "Combine connections into one stream", note = NOT_ACTIVE_NOTE)
        SettingsStepperRow("Total bandwidth", settings.totalBandwidthKbps, BANDWIDTH_RANGE_KBPS, BANDWIDTH_STEP_KBPS, "kbps",
            { value -> updateSettings { it.copy(totalBandwidthKbps = value) } }, note = NOT_ACTIVE_NOTE)
        SettingsStepperRow("Cellular bandwidth", settings.cellularBandwidthKbps, BANDWIDTH_RANGE_KBPS, BANDWIDTH_STEP_KBPS, "kbps",
            { value -> updateSettings { it.copy(cellularBandwidthKbps = value) } }, note = NOT_ACTIVE_NOTE)
        SettingsStepperRow("Wi-Fi bandwidth", settings.wifiBandwidthKbps, BANDWIDTH_RANGE_KBPS, BANDWIDTH_STEP_KBPS, "kbps",
            { value -> updateSettings { it.copy(wifiBandwidthKbps = value) } }, note = NOT_ACTIVE_NOTE)
    }
}

/** IFB: the studio talking back into the reporter's earpiece. */
@Composable
private fun ReturnAudioCard(settings: StreamerSettings, updateSettings: SettingsUpdate) {
    SettingsCard("Return audio (IFB)", Icons.Filled.Headphones) {
        SettingsSwitchRow("Return audio", settings.isIfbEnabled, { isOn -> updateSettings { it.copy(isIfbEnabled = isOn) } },
            value = "Hear the studio in your earpiece", note = NOT_ACTIVE_NOTE)
        SettingsSwitchRow("Low delay", settings.isIfbLowDelay, { isOn -> updateSettings { it.copy(isIfbLowDelay = isOn) } }, note = NOT_ACTIVE_NOTE)
        SettingsStepperRow("Volume", settings.ifbVolume, 0..10, 1, "", { value -> updateSettings { it.copy(ifbVolume = value) } }, note = NOT_ACTIVE_NOTE)
    }
}

@Composable
private fun RecordingsCard(state: StreamerUiState, updateSettings: SettingsUpdate, onEditPrefix: () -> Unit) {
    SettingsCard("Recordings", Icons.Filled.VideoLibrary) {
        SettingsRow("File prefix", state.filePrefix, NOT_ACTIVE_NOTE, onEditPrefix)
        SettingsChoiceRow("Time in file names", FilenameTime.entries, state.settings.filenameTime, { it.label },
            { time -> updateSettings { it.copy(filenameTime = time) } }, note = NOT_ACTIVE_NOTE)
    }
}

@Composable
private fun DeviceCard(settings: StreamerSettings, updateSettings: SettingsUpdate, onEditServer: () -> Unit) {
    SettingsCard("Device", Icons.Filled.Tune) {
        SettingsChoiceRow("Share location", LocationSharing.entries, settings.locationSharing, { it.label },
            { sharing -> updateSettings { it.copy(locationSharing = sharing) } }, note = NOT_ACTIVE_NOTE)
        SettingsRow("Server", settings.serverUrl.ifBlank { "Default" }, NOT_ACTIVE_NOTE, onEditServer)
        SettingsSwitchRow("Audio pass-through", settings.isAudioPassThrough,
            { isOn -> updateSettings { it.copy(isAudioPassThrough = isOn) } }, note = NOT_ACTIVE_NOTE)
        SettingsSwitchRow("Tally light", settings.isTallyLight, { isOn -> updateSettings { it.copy(isTallyLight = isOn) } },
            value = "Flash the light while live", note = NOT_ACTIVE_NOTE)
    }
}

@Composable
private fun LogsCard(settings: StreamerSettings, updateSettings: SettingsUpdate) {
    SettingsCard("Logs", Icons.Filled.Terminal) {
        SettingsChoiceRow("Detail", LogSeverity.entries, settings.logSeverity, { it.label },
            { severity -> updateSettings { it.copy(logSeverity = severity) } }, note = NOT_ACTIVE_NOTE)
        // shortcut: no log store yet, wire these when logging to file lands
        SettingsRow("Clear logs", note = NOT_ACTIVE_NOTE) {}
        SettingsRow("Report an issue", note = NOT_ACTIVE_NOTE) {}
    }
}

@SuppressLint("HardwareIds")
@Composable
private fun AboutFooter() {
    val context = LocalContext.current
    val versionName = context.packageManager.getPackageInfo(context.packageName, 0).versionName
    val deviceId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "-"
    Text(
        "CloudReel Streamer ${versionName ?: ""}\n${Build.MANUFACTURER} ${Build.MODEL} · Device ID $deviceId",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        textAlign = TextAlign.Center
    )
}

@Composable
private fun InfoLine(title: String, value: String) {
    Column {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

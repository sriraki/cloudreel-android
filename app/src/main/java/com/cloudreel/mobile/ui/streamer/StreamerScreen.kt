package com.cloudreel.mobile.ui.streamer

import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowCompat
import androidx.compose.ui.platform.LocalView
import android.provider.Settings
import android.os.Looper
import android.os.Handler
import android.database.ContentObserver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.CompositionLocalProvider
import android.media.AudioManager
import android.media.AudioDeviceInfo
import android.media.AudioDeviceCallback
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.projection.MediaProjectionManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.cloudreel.mobile.theme.CRMagenta
import com.cloudreel.mobile.ui.components.GradientButton
import com.cloudreel.mobile.ui.components.rememberCameraPermission
import com.cloudreel.mobile.ui.components.SecondaryButton
import com.cloudreel.mobile.ui.teleprompter.ScriptHiddenNote
import com.cloudreel.mobile.ui.teleprompter.TeleprompterSheet
import com.cloudreel.mobile.ui.teleprompter.TeleprompterCountdown
import com.cloudreel.mobile.ui.teleprompter.TeleprompterText
import com.cloudreel.mobile.ui.teleprompter.TeleprompterSettings
import com.cloudreel.mobile.ui.teleprompter.TeleprompterState
import com.cloudreel.mobile.ui.teleprompter.rememberIsLensOnLeft
import kotlinx.coroutines.delay
import kotlin.math.roundToInt


@Composable
fun StreamerScreen(
    viewModel: StreamerViewModel,
    onNavigateBack: () -> Unit,
    onOpenRecordings: () -> Unit,
    onOpenSettings: () -> Unit,
    role: StreamerRole = StreamerRole.REPORTER,
    sessionCode: String = "",
    onLeaveMeeting: (hasEnded: Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val cameraPermission = rememberCameraPermission()
    val isMeeting = role != StreamerRole.REPORTER

    LaunchedEffect(role) {
        when (role) {
            StreamerRole.HOST -> viewModel.startHostSession(sessionCode)
            StreamerRole.GUEST -> viewModel.startGuestSession(sessionCode)
            StreamerRole.REPORTER -> Unit
        }
    }

    // With the phone's auto-rotate off, Stream live always opens in portrait (even after a landscape session saved
    // Landscape) and the Rotate button turns it; with auto-rotate on, the screen just follows the phone.
    // Saveable, so coming back from Settings or Recordings keeps the visit's rotation.
    rememberSaveable {
        if (!isMeeting) viewModel.update { it.copy(settings = it.settings.copy(previewOrientation = PreviewOrientation.PORTRAIT)) }
        true
    }

    // The camera screen follows Settings > Advanced > Preview orientation; the rest of the app keeps its default.
    // A meeting has no rotate button, so its screen always follows the phone.
    val isSystemAutoRotate = rememberSystemAutoRotate()
    val previewOrientation = viewModel.uiState.collectAsState().value.settings.previewOrientation
    DisposableEffect(previewOrientation, isMeeting, isSystemAutoRotate) {
        val activity = context.findActivity()
        activity?.requestedOrientation = when {
            isMeeting -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            isSystemAutoRotate -> ActivityInfo.SCREEN_ORIENTATION_FULL_USER
            else -> when (previewOrientation) {
            PreviewOrientation.AUTO -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            PreviewOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            PreviewOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
        }
        // The rest of the app is portrait; going back to "unspecified" left home stuck sideways after a 16:9 broadcast.
        onDispose { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
    }

    // The camera fills the screen, as in the phone's camera app: the status bar hides (a swipe down shows it
    // for a moment) and comes back when the camera screen closes.
    val view = LocalView.current
    DisposableEffect(view) {
        val window = context.findActivity()?.window
        val insetsController = window?.let { WindowCompat.getInsetsController(it, view) }
        insetsController?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController?.hide(WindowInsetsCompat.Type.statusBars())
        onDispose { insetsController?.show(WindowInsetsCompat.Type.statusBars()) }
    }

    if (cameraPermission.isGranted) {
        CameraContent(viewModel, onNavigateBack, onOpenRecordings, onOpenSettings, isMeeting, onLeaveMeeting, isSystemAutoRotate)
    } else {
        PermissionGate(
            wasDenied = cameraPermission.wasDenied,
            onRequest = cameraPermission.request,
            onOpenAppSettings = cameraPermission.openAppSettings,
            onBack = onNavigateBack
        )
    }
}

@Composable
private fun CameraContent(
    viewModel: StreamerViewModel,
    onNavigateBack: () -> Unit,
    onOpenRecordings: () -> Unit,
    onOpenSettings: () -> Unit,
    isMeeting: Boolean,
    onLeaveMeeting: (hasEnded: Boolean) -> Unit,
    isSystemAutoRotate: Boolean
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.uiState.collectAsState()
    val isLandscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    val cameraSession = remember { CameraSession(context) }
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            // A gallery tile must clip the preview; the default SurfaceView mode draws past its bounds.
            if (isMeeting) implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val isAutoFocus = rememberUpdatedState(state.isAutoFocus)
    var boundVersion by remember { mutableIntStateOf(0) }
    val tour = remember { GuidedTourState() }
    val audioManager = remember { context.getSystemService(AudioManager::class.java) }
    var micInputs by remember { mutableStateOf(listMicInputs(audioManager)) }
    DisposableEffect(audioManager) {
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) { micInputs = listMicInputs(audioManager) }
            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) { micInputs = listMicInputs(audioManager) }
        }
        audioManager.registerAudioDeviceCallback(callback, null)
        onDispose { audioManager.unregisterAudioDeviceCallback(callback) }
    }
    // A picked microphone that was unplugged falls back to the default.
    LaunchedEffect(micInputs) {
        if (state.micInputId != null && micInputs.none { it.deviceId == state.micInputId }) viewModel.update { it.copy(micInputId = null) }
    }
    var selectedTool by remember { mutableStateOf<StreamerTool?>(null) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var isMetadataOpen by remember { mutableStateOf(false) }
    var isStreamSettingsOpen by remember { mutableStateOf(false) }
    var isStopConfirmOpen by remember { mutableStateOf(false) }
    var isRelaySheetOpen by remember { mutableStateOf(false) }
    // Double tap on the preview hides or shows every overlay for a clean frame.
    var isOverlayVisible by remember { mutableStateOf(true) }
    var participantsTab by remember { mutableStateOf<ParticipantsTab?>(null) }
    var guestActionsFor by remember { mutableStateOf<Guest?>(null) }
    // Meeting: the bars step out of the way after 5 seconds, as in Teams or Zoom; a tap brings them back.
    // They stay up while the tour is pointing at them.
    val isTourRunning = tour.isRunning
    LaunchedEffect(isOverlayVisible, isTourRunning) {
        if (isTourRunning) isOverlayVisible = true
        if (isMeeting && isOverlayVisible && !isTourRunning) {
            delay(MEETING_BARS_HIDE_MS)
            isOverlayVisible = false
        }
    }
    var isLeaveSheetOpen by remember { mutableStateOf(false) }
    val isScreenSharing by ScreenShareService.isSharing.collectAsState()
    val screenCaptureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val permissionData = result.data
        if (result.resultCode == Activity.RESULT_OK && permissionData != null) ScreenShareService.start(context, result.resultCode, permissionData)
    }
    fun onToggleScreenShare() {
        if (isScreenSharing) {
            ScreenShareService.stop(context)
        } else {
            screenCaptureLauncher.launch(context.getSystemService(MediaProjectionManager::class.java).createScreenCaptureIntent())
        }
    }
    // The call clock ticks from when the session started, so it survives opening the people page.
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(isMeeting) {
        while (isMeeting) {
            nowMillis = System.currentTimeMillis()
            delay(1000)
        }
    }
    val isDoubleTapEnabled = state.settings.isDoubleTapHidesControls
    LaunchedEffect(isDoubleTapEnabled) {
        if (!isDoubleTapEnabled) isOverlayVisible = true
    }
    // Mirroring flips the on-screen preview only, not what is streamed.
    LaunchedEffect(state.settings.previewMirroring) {
        previewView.scaleX = if (state.settings.previewMirroring == PreviewMirroring.HORIZONTAL) -1f else 1f
        previewView.scaleY = if (state.settings.previewMirroring == PreviewMirroring.VERTICAL) -1f else 1f
    }

    // ── Camera lifecycle ──────────────────────────────────────────────────────
    // Below 1× on a phone whose ultra-wide is its own camera, the preview moves to that lens.
    val hasSeparateWideLens = remember(boundVersion) { cameraSession.hasSeparateWideLens }
    // The camera dropdown can hold one back lens: wide keeps zoom at 1× and up, ultra wide keeps it below 1×.
    val cameraZoomRange = remember(boundVersion) { cameraSession.zoomRange }
    val lensZoomRange = when {
        state.isFrontCamera -> cameraZoomRange
        state.backLens == BackLens.WIDE -> maxOf(1f, cameraZoomRange.start).let { it..maxOf(it, cameraZoomRange.endInclusive) }
        state.backLens == BackLens.ULTRA_WIDE && cameraZoomRange.start < 1f - ZOOM_LENS_SWITCH_MARGIN ->
            cameraZoomRange.start..(1f - 2 * ZOOM_LENS_SWITCH_MARGIN)
        else -> cameraZoomRange
    }
    val currentLensZoomRange = rememberUpdatedState(lensZoomRange)
    LaunchedEffect(lensZoomRange) {
        if (state.zoomRatio !in lensZoomRange) viewModel.update { it.copy(zoomRatio = it.zoomRatio.coerceIn(lensZoomRange)) }
    }
    val isOnWideLens = hasSeparateWideLens && state.zoomRatio < 1f - ZOOM_LENS_SWITCH_MARGIN
    LaunchedEffect(state.isFrontCamera, state.videoFormat, isOnWideLens) {
        cameraSession.bind(
            owner = lifecycleOwner,
            previewView = previewView,
            isFrontCamera = state.isFrontCamera,
            format = state.videoFormat,
            useWideLens = isOnWideLens,
            onBound = { boundVersion++ },
            onMessage = { viewModel.showMessage(it) }
        )
    }
    DisposableEffect(Unit) {
        previewView.keepScreenOn = true
        onDispose {
            previewView.keepScreenOn = false
            cameraSession.release()
            viewModel.stopSession()
            if (isMeeting) ScreenShareService.stop(context)
        }
    }
    val configuration = LocalConfiguration.current
    LaunchedEffect(configuration.orientation) {
        previewView.display?.rotation?.let { cameraSession.updateRotation(it) }
    }

    // ── Push UI state into the camera ─────────────────────────────────────────
    LaunchedEffect(boundVersion, state.isFlashOn) { cameraSession.setTorch(state.isFlashOn) }
    LaunchedEffect(boundVersion, state.zoomRatio) { cameraSession.setZoomRatio(state.zoomRatio) }
    LaunchedEffect(boundVersion, state.exposureIndex) { cameraSession.setExposureIndex(state.exposureIndex) }
    LaunchedEffect(boundVersion, state.whiteBalance, state.isExposureLocked) {
        cameraSession.setCaptureOptions(state.whiteBalance, state.isExposureLocked)
    }
    LaunchedEffect(state.isMicMuted) { cameraSession.setMuted(state.isMicMuted) }

    // The meter always shows the mic, idle or live. While CameraX records a file it owns the
    // mic and its recording stats feed the meter instead.
    val isCameraRecordingAudio = state.recordingFolder != null
    // shortcut: the chosen microphone drives the meter (and later the live encoder); CameraX can't pick an input,
    // so Store recordings keep Android's routing, which uses a plugged-in headset mic anyway.
    LaunchedEffect(state.isMicMuted, isCameraRecordingAudio, state.micInputId) {
        if (state.isMicMuted) {
            viewModel.update { it.copy(audioLevel = 0f) }
        } else if (!isCameraRecordingAudio) {
            val preferredDevice = audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS).firstOrNull { it.id == state.micInputId }
            monitorMicLevel(preferredDevice) { level -> viewModel.update { it.copy(audioLevel = level) } }
        }
    }

    // First visit: the tour starts by itself once the controls have been laid out. The meeting screen has its own
    // tour, shown once as host and once as guest.
    LaunchedEffect(Unit) {
        val hasSeenTour = when {
            !isMeeting -> state.settings.hasSeenCameraTour
            state.isHostSession -> state.settings.hasSeenHostTour
            else -> state.settings.hasSeenGuestTour
        }
        if (!hasSeenTour) {
            delay(TOUR_START_DELAY_MS)
            isOverlayVisible = true
            tour.start()
        }
    }

    LaunchedEffect(state.message) {
        state.message?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }
    // The zoom ruler folds back into the pill 2 seconds after the last zoom change.
    LaunchedEffect(selectedTool, state.zoomRatio) {
        if (selectedTool == StreamerTool.ZOOM) {
            delay(2000)
            selectedTool = null
        }
    }
    LaunchedEffect(focusPoint) {
        if (focusPoint != null) {
            delay(1200)
            focusPoint = null
        }
    }

    // ── Teleprompter ──────────────────────────────────────────────────────────
    // Reporters and hosts can read a script near the lens; guests and relay phones never see it.
    val teleprompter = remember { TeleprompterState() }
    val isLensOnLeft = rememberIsLensOnLeft()
    var isScriptSheetOpen by remember { mutableStateOf(false) }
    // A different script, or the same one edited, starts from its first line.
    LaunchedEffect(state.script?.id, state.script?.updatedAtMillis) { teleprompter.reset() }
    // The reporter's script follows the recording: it counts down and scrolls when recording or live starts,
    // pauses and resumes with it, and goes back to the top when it stops. The host starts it by tapping the text.
    var lastPhase by remember { mutableStateOf(state.phase) }
    LaunchedEffect(state.phase) {
        val previous = lastPhase
        lastPhase = state.phase
        if (isMeeting || state.script == null) return@LaunchedEffect
        when (state.phase) {
            StreamPhase.RECORDING, StreamPhase.LIVE -> when (previous) {
                // Pausing after the script has ended doesn't start it over; a tap on the script does.
                StreamPhase.PAUSED -> if (!teleprompter.isAtEnd) teleprompter.play()
                // A try-out before going live doesn't count: the real take starts from the first line.
                StreamPhase.IDLE, StreamPhase.CONNECTING -> {
                    teleprompter.reset()
                    teleprompter.play(withCountdown = true)
                }
                else -> Unit
            }
            StreamPhase.PAUSED -> teleprompter.pause()
            StreamPhase.IDLE -> if (previous != StreamPhase.IDLE) teleprompter.reset()
            StreamPhase.CONNECTING -> Unit
        }
    }
    // While the reporter reads on the front camera, only the picture and the script stay on screen. The controls come
    // back by themselves when the script ends, so Stop is ready, and on pause, stop or the back camera. A double tap
    // shows or hides them at any time.
    val isReadingTake = !isMeeting && state.script != null && state.isFrontCamera && !teleprompter.isAtEnd &&
        (state.phase == StreamPhase.RECORDING || state.phase == StreamPhase.LIVE)
    LaunchedEffect(isReadingTake) {
        if (!isReadingTake) {
            isOverlayVisible = true
        } else if (!tour.isRunning) {
            isOverlayVisible = false
            viewModel.showMessage("Double-tap the screen to show the controls")
        }
    }
    // Anyone can use the teleprompter, signed in or not: scripts stay on this phone.
    fun openScripts() {
        isScriptSheetOpen = true
    }
    val teleprompterSettings = state.settings.teleprompter
    // Upright: four lines for the reporter, so the script covers less of the person, and five in a meeting. Three when
    // the phone is sideways.
    val scriptLines = when {
        isLandscape -> 3
        isMeeting -> 5
        else -> 4
    }
    // The script on the front camera; on the back camera a short note in its place, and the script keeps its place.
    val scriptPanel = @Composable { placement: Modifier, idleHint: String, scrimReachUp: Dp ->
        state.script?.let { script ->
            if (state.isFrontCamera) {
                TeleprompterText(
                    script = script,
                    state = teleprompter,
                    settings = teleprompterSettings,
                    lines = scriptLines,
                    audioLevel = state.audioLevel,
                    isMicMuted = state.isMicMuted,
                    idleHint = idleHint,
                    modifier = placement,
                    scrimReachUp = scrimReachUp
                )
            } else {
                ScriptHiddenNote(placement)
            }
        }
    }
    // The controls never move for the script. In portrait the script sits under them, and slides up to the lens while
    // they're hidden.
    val scriptTop by animateDpAsState(
        targetValue = when {
            isLandscape -> SCRIPT_TOP_LANDSCAPE
            isOverlayVisible -> SCRIPT_TOP_UNDER_CONTROLS
            else -> SCRIPT_TOP_AT_LENS
        },
        animationSpec = tween(SCRIPT_SLIDE_MS),
        label = "scriptTop"
    )

    // ── Actions ───────────────────────────────────────────────────────────────
    /** Records this phone's camera and mic into [folder]. A Store clip is the session itself; other kinds run alongside. */
    fun startFileRecording(folder: RecordingFolder) {
        val file = viewModel.newRecordingFile(folder)
        val isStarted = cameraSession.startRecording(file, state.isMicMuted) { event ->
            when (event) {
                is VideoRecordEvent.Start -> if (folder == RecordingFolder.RECORDINGS) viewModel.onRecordingStarted()
                is VideoRecordEvent.Status -> {
                    val amplitude = event.recordingStats.audioStats.audioAmplitude.toFloat()
                    viewModel.update { it.copy(audioLevel = if (amplitude > 1f) amplitude / 32767f else amplitude) }
                }
                is VideoRecordEvent.Finalize -> viewModel.onRecordingFinished(
                    folder,
                    file,
                    if (event.hasError()) "Recording failed (code ${event.error})" else null
                )
                else -> Unit
            }
        }
        if (isStarted) viewModel.update { it.copy(recordingFolder = folder) }
    }

    // Every broadcast is also saved on the phone: it starts once the broadcast is up and the camera is
    // ready, and ends with the broadcast. Pause pauses it too (onPause below).
    val isBroadcasting = !isMeeting && state.mode == StreamMode.LIVE && state.isSessionActive && state.phase != StreamPhase.CONNECTING
    LaunchedEffect(isBroadcasting, boundVersion) {
        when {
            isBroadcasting && state.recordingFolder == null -> startFileRecording(RecordingFolder.STREAM_LIVE)
            !isBroadcasting && state.recordingFolder == RecordingFolder.STREAM_LIVE -> cameraSession.stopRecording()
        }
    }

    fun onRecordClick() {
        when {
            state.phase == StreamPhase.CONNECTING -> Unit
            // With the script read to the end, Stop ends the broadcast at once, so the video has no idle seconds at the end.
            state.isSessionActive && state.mode == StreamMode.LIVE && state.script != null && teleprompter.isAtEnd -> viewModel.stopSession()
            state.isSessionActive && state.mode == StreamMode.LIVE -> isStopConfirmOpen = true
            state.isSessionActive -> cameraSession.stopRecording()
            state.mode == StreamMode.LIVE -> viewModel.startLive()
            else -> startFileRecording(RecordingFolder.RECORDINGS)
        }
    }

    // Out of quota: end whatever is running.
    LaunchedEffect(state.timeLeftSeconds, state.phase) {
        if (state.timeLeftSeconds == 0 && state.isSessionActive) {
            viewModel.showMessage("Time limit reached")
            if (state.mode == StreamMode.LIVE) viewModel.stopSession() else cameraSession.stopRecording()
        }
    }

    // Leaving a meeting is always confirmed, because the others are still in it.
    fun onBackClick() {
        when {
            state.isMeeting -> isLeaveSheetOpen = true
            // Back always asks before ending a broadcast, even after the script has ended.
            state.isSessionActive && state.mode == StreamMode.LIVE && state.phase != StreamPhase.CONNECTING -> isStopConfirmOpen = true
            state.isSessionActive -> onRecordClick()
            else -> onNavigateBack()
        }
    }

    BackHandler(enabled = state.isMeeting || state.isSessionActive) { onBackClick() }

    val actions = StreamerActions(
        onBack = ::onBackClick,
        onFlip = {
            viewModel.update {
                it.copy(isFrontCamera = !it.isFrontCamera, isFlashOn = false, zoomRatio = 1f, exposureIndex = 0)
            }
        },
        // Rotate locks to the other orientation; Settings > Advanced > Preview orientation returns to Auto.
        onToggleOrientation = {
            viewModel.update {
                it.copy(
                    settings = it.settings.copy(
                        previewOrientation = if (isLandscape) PreviewOrientation.PORTRAIT else PreviewOrientation.LANDSCAPE
                    )
                )
            }
        },
        onRecord = ::onRecordClick,
        onPause = {
            if (state.phase == StreamPhase.PAUSED) {
                cameraSession.resumeRecording()
                viewModel.setPaused(false)
            } else {
                cameraSession.pauseRecording()
                viewModel.setPaused(true)
            }
        },
        onToggleFlash = {
            if (cameraSession.hasFlashUnit) {
                viewModel.update { it.copy(isFlashOn = !it.isFlashOn) }
            } else {
                viewModel.showMessage("Flash is not available on this camera")
            }
        },
        onOpenRecordings = onOpenRecordings,
        onOpenSettings = onOpenSettings,
        onOpenMetadata = { isMetadataOpen = true },
        // The chip shows the quality and opens every stream setting; changing them mid-stream would cut the file and the stream.
        onToggleStreamSettings = {
            if (state.isSessionActive) viewModel.showMessage("Stop to change stream settings") else isStreamSettingsOpen = !isStreamSettingsOpen
        },
        // The panel's description line says when an interlaced format isn't active yet.
        onSelectFormat = { format -> viewModel.update { it.copy(videoFormat = format) } },
        onSelectTool = { tool -> selectedTool = if (selectedTool == tool) null else tool },
        onUpdate = viewModel::update,
        onOpenRelay = { isRelaySheetOpen = true },
        onSelectCamera = { lens ->
            viewModel.update {
                val isSideChange = (lens == null) != it.isFrontCamera
                when {
                    // Switching side starts fresh, as the flip button does.
                    isSideChange -> it.copy(isFrontCamera = lens == null, backLens = lens ?: it.backLens, isFlashOn = false, zoomRatio = 1f, exposureIndex = 0)
                    lens == null -> it
                    else -> it.copy(
                        backLens = lens,
                        zoomRatio = when (lens) {
                            BackLens.AUTO -> it.zoomRatio
                            BackLens.WIDE -> 1f
                            BackLens.ULTRA_WIDE -> cameraZoomRange.start
                        }
                    )
                }
            }
        },
        onSelectMic = { deviceId -> viewModel.update { it.copy(micInputId = deviceId) } },
        onToggleMeetingAudio = {
            val isTurningOn = !state.isMeetingAudioOn
            viewModel.update { it.copy(isMeetingAudioOn = isTurningOn) }
            viewModel.showMessage(
                when {
                    isTurningOn && !hasHeadphones(audioManager) -> "Meeting sound on. Wear headphones so it isn't heard on air"
                    isTurningOn -> "Meeting sound on"
                    else -> "Meeting sound off"
                }
            )
        },
        onStartTour = {
            isStreamSettingsOpen = false
            selectedTool = null
            viewModel.update { it.copy(isMoreOpen = false) }
            tour.start()
        },
        onOpenScripts = ::openScripts
    )

    val isPanelOpen = rememberUpdatedState(state.isMoreOpen || isStreamSettingsOpen || selectedTool != null)
    // With a script on, the controls start hidden during a broadcast or recording, so a double tap always brings them
    // back then.
    val toggleOverlays: (() -> Unit)? = if (isDoubleTapEnabled || (!isMeeting && state.isSessionActive && state.script != null)) {
        { isOverlayVisible = !isOverlayVisible }
    } else {
        null
    }
    // The camera preview; the host's program frame places it in a tile, everyone else sees it full screen.
    val cameraPreview: @Composable (Modifier) -> Unit = { placement ->
        AndroidView(
            factory = { previewView },
            modifier = placement
                .pointerInput(toggleOverlays != null) {
                    detectTapGestures(
                        onDoubleTap = toggleOverlays?.let { { _ -> it() } },
                        // As in the phone's camera, a tap first closes an open panel; the next one focuses.
                        onTap = { tap ->
                            if (isPanelOpen.value) {
                                isStreamSettingsOpen = false
                                selectedTool = null
                                viewModel.update { it.copy(isMoreOpen = false) }
                            } else {
                                focusPoint = tap
                                cameraSession.focusAt(previewView, tap.x, tap.y, isAutoFocus.value)
                            }
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoom, _ ->
                        viewModel.update {
                            it.copy(zoomRatio = (it.zoomRatio * zoom).coerceIn(currentLensZoomRange.value))
                        }
                    }
                }
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        // The role never changes on this screen, so the preview view always stays in the same branch.
        if (isMeeting) {
            // Meeting view: tap the video to show or hide the bars; the host taps a guest for their actions.
            MeetingGallery(
                state = state,
                isLandscape = isLandscape,
                isSelfSpeaking = !state.isMicMuted && state.audioLevel > SPEAKING_LEVEL,
                isScreenSharing = isScreenSharing,
                // While the bars are hidden, the first tap anywhere only brings them back. Guests can't manage others,
                // so for them a tap on anyone just shows or hides the bars.
                onGuestTap = if (state.isHostSession) {
                    { guest -> if (isOverlayVisible) guestActionsFor = guest else isOverlayVisible = true }
                } else {
                    { _ -> isOverlayVisible = !isOverlayVisible }
                },
                onBackgroundTap = { isOverlayVisible = !isOverlayVisible },
                selfPreview = { placement ->
                    AndroidView(
                        factory = { previewView },
                        modifier = placement.pointerInput(Unit) { detectTapGestures(onTap = { isOverlayVisible = !isOverlayVisible }) }
                    )
                }
            )
            CompositionLocalProvider(LocalGuidedTour provides tour) {
                MeetingBars(
                    state = state,
                    isVisible = isOverlayVisible,
                    callSeconds = ((nowMillis - state.callStartedAtMillis) / 1000).toInt().coerceAtLeast(0),
                    isScreenSharing = isScreenSharing,
                    onFlip = actions.onFlip,
                    onOpenPeople = { tab -> participantsTab = tab },
                    onToggleVideo = { viewModel.update { it.copy(isCameraOff = !it.isCameraOff) } },
                    onToggleMic = { viewModel.update { it.copy(isMicMuted = !it.isMicMuted) } },
                    onToggleScreenShare = ::onToggleScreenShare,
                    // Only this phone's camera and mic: the whole meeting can only be recorded by the session server.
                    onRecord = {
                        if (state.recordingFolder != null) {
                            cameraSession.stopRecording()
                        } else {
                            startFileRecording(if (state.isHostSession) RecordingFolder.HOST_SESSIONS else RecordingFolder.JOINED_MEETINGS)
                            viewModel.showMessage("Recording your camera and mic")
                        }
                    },
                    onLeave = { isLeaveSheetOpen = true },
                    onAdmit = viewModel::admitGuest,
                    onDeny = viewModel::denyGuest,
                    onHelp = {
                        participantsTab = null
                        tour.start()
                    },
                    // Only the host gets the teleprompter in a meeting.
                    onScript = if (state.isHostSession) ::openScripts else null,
                    scriptPanel = if (state.isHostSession && state.script != null) {
                        {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                contentAlignment = when {
                                    !isLandscape -> Alignment.TopCenter
                                    isLensOnLeft -> Alignment.TopStart
                                    else -> Alignment.TopEnd
                                }
                            ) { scriptPanel(if (isLandscape) Modifier.fillMaxWidth(0.5f) else Modifier, "Tap the script to start", 0.dp) }
                        }
                    } else {
                        null
                    }
                )
                if (state.isHostSession && state.guests.isEmpty() && state.waitingGuests.isEmpty()) {
                    InviteCard(
                        onInvite = { participantsTab = ParticipantsTab.ADD },
                        modifier = Modifier.align(Alignment.Center).tourTarget(TourStep.MEETING_INVITE)
                    )
                }
            }
            participantsTab?.let { tab ->
                ParticipantsPage(state = state, initialTab = tab, viewModel = viewModel, onClose = { participantsTab = null })
            }
            GuidedTourOverlay(tour, onFinish = {
                viewModel.update {
                    it.copy(settings = if (it.isHostSession) it.settings.copy(hasSeenHostTour = true) else it.settings.copy(hasSeenGuestTour = true))
                }
            })
        } else {
            cameraPreview(Modifier.fillMaxSize())

            if (state.isGridOn && isOverlayVisible) GridOverlay()

            focusPoint?.let { point ->
                Box(
                    Modifier
                        .offset { IntOffset(point.x.roundToInt() - 36.dp.roundToPx(), point.y.roundToInt() - 36.dp.roundToPx()) }
                        .size(72.dp)
                        .border(2.dp, CRMagenta, CircleShape)
                )
            }

            // The script: full width in portrait, under the controls or up at the lens while they're hidden; on the lens's
            // side in landscape. The controls' panels open over it.
            if (state.script != null) {
                val placement = when {
                    !isLandscape -> Modifier.align(Alignment.TopCenter)
                    isLensOnLeft -> Modifier.align(Alignment.TopStart).padding(start = SCRIPT_LANDSCAPE_START).fillMaxWidth(0.5f)
                    else -> Modifier.align(Alignment.TopEnd).padding(end = SCRIPT_LANDSCAPE_END).fillMaxWidth(0.5f)
                }
                val hint = when {
                    state.isSessionActive -> "Tap the script to go on"
                    state.mode == StreamMode.LIVE -> "Starts when you go live · tap to try it"
                    else -> "Starts when you record · tap to try it"
                }
                scriptPanel(
                    Modifier
                        .displayCutoutPadding()
                        .statusBarsPadding()
                        .offset { IntOffset(0, scriptTop.roundToPx()) }
                        .then(placement),
                    hint,
                    // The fade reaches up to the top of the screen, behind the controls and the camera cutout.
                    SCRIPT_TOP_UNDER_CONTROLS + 60.dp
                )
                // The 3-2-1 before the script starts with the broadcast, big in the middle of the screen.
                if (state.isFrontCamera) {
                    TeleprompterCountdown(
                        count = teleprompter.countdown,
                        label = "Script starts in",
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }

            AnimatedVisibility(
                visible = isOverlayVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                CompositionLocalProvider(LocalGuidedTour provides tour) {
                    StreamerControls(
                        state = state,
                        isLandscape = isLandscape,
                        isStreamSettingsOpen = isStreamSettingsOpen && !state.isSessionActive,
                        selectedTool = selectedTool,
                        exposureRange = remember(boundVersion) { cameraSession.exposureRange },
                        zoomRange = lensZoomRange,
                        micInputs = micInputs,
                        isSystemAutoRotate = isSystemAutoRotate,
                        actions = actions
                    )
                }
            }
            GuidedTourOverlay(tour, onFinish = {
                viewModel.update { it.copy(settings = it.settings.copy(hasSeenCameraTour = true)) }
            })
        }
    }

    if (isMetadataOpen) {
        MetadataDialog(
            metadata = state.metadata,
            onSave = { updated -> viewModel.update { it.copy(metadata = updated) } },
            onDismiss = { isMetadataOpen = false }
        )
    }
    guestActionsFor?.let { tapped ->
        // Read the latest copy so mute reflects changes made while the sheet is open.
        state.guests.find { it.id == tapped.id }?.let { guest ->
            GuestActionsSheet(guest = guest, viewModel = viewModel, onDismiss = { guestActionsFor = null })
        }
    }
    if (isLeaveSheetOpen) {
        LeaveSessionSheet(
            isHost = state.isHostSession,
            onLeave = {
                isLeaveSheetOpen = false
                onLeaveMeeting(false)
            },
            onEndForEveryone = {
                isLeaveSheetOpen = false
                onLeaveMeeting(true)
            },
            onStay = { isLeaveSheetOpen = false }
        )
    }
    if (isStopConfirmOpen) {
        StopBroadcastDialog(
            onConfirm = {
                isStopConfirmOpen = false
                viewModel.stopSession()
            },
            onDismiss = { isStopConfirmOpen = false }
        )
    }
    if (isRelaySheetOpen) {
        RelaySheet(state = state, viewModel = viewModel, onDismiss = { isRelaySheetOpen = false })
    }
    // A drawer over the camera rather than a new screen, so the camera and any stream or meeting keep running.
    if (isScriptSheetOpen) {
        TeleprompterSheet(
            current = state.script,
            settings = teleprompterSettings,
            onSettingsChange = { changed: TeleprompterSettings ->
                viewModel.update { it.copy(settings = it.settings.copy(teleprompter = changed)) }
            },
            onPick = { script ->
                viewModel.attachScript(script)
                isScriptSheetOpen = false
            },
            onRemove = {
                teleprompter.reset()
                viewModel.detachScript()
                isScriptSheetOpen = false
            },
            // An edit to the script on screen shows at once; a deleted one leaves the screen.
            onSaved = { saved -> if (saved.id == state.script?.id) viewModel.attachScript(saved) },
            onDeleted = { id -> if (id == state.script?.id) viewModel.detachScript() },
            onDismiss = { isScriptSheetOpen = false }
        )
    }
}

@Composable
private fun GridOverlay() {
    Canvas(Modifier.fillMaxSize()) {
        val lineColor = Color.White.copy(alpha = 0.35f)
        for (index in 1..2) {
            val x = size.width * index / 3f
            val y = size.height * index / 3f
            drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.5f)
            drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5f)
        }
    }
}

@Composable
private fun PermissionGate(
    wasDenied: Boolean,
    onRequest: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Camera and microphone access",
            color = Color.White,
            fontSize = 22.sp,
            textAlign = TextAlign.Center
        )
        Text(
            text = "CloudReel needs your camera and microphone to go live or record. Video stays on this phone until you choose to stream or upload it.",
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 16.dp)
        )
        GradientButton(text = "Allow access", onClick = onRequest)
        if (wasDenied) {
            SecondaryButton(text = "Open app settings", onClick = onOpenAppSettings, modifier = Modifier.padding(top = 12.dp))
        }
        SecondaryButton(text = "Back", onClick = onBack, modifier = Modifier.padding(top = 12.dp))
    }
}

/** Mic level (0..1) above which the host's tile shows the speaking ring; about -26 dBFS, normal speech. */
private const val SPEAKING_LEVEL = 0.05f
private const val MEETING_BARS_HIDE_MS = 5000L
// Just under 1× still counts as the main lens, so a pinch that settles at 0.99× doesn't swap lenses.
private const val ZOOM_LENS_SWITCH_MARGIN = 0.02f
private const val TOUR_START_DELAY_MS = 800L
// The script's place. Portrait: under the controls (12dp edge, 56dp top bar, 48dp row of dropdowns, 4dp gap), or right
// under the lens while they're hidden. Landscape: under the top bar, clear of the tools column on the left
// (12 + 48 + 8) or the zoom and shutter columns on the right (12 + 64 + 100 + 8).
private val SCRIPT_TOP_UNDER_CONTROLS = 120.dp
private val SCRIPT_TOP_AT_LENS = 4.dp
private val SCRIPT_TOP_LANDSCAPE = 68.dp
private const val SCRIPT_SLIDE_MS = 350
private val SCRIPT_LANDSCAPE_START = 68.dp
private val SCRIPT_LANDSCAPE_END = 184.dp

private tailrec fun Context.findActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** The phone's own auto-rotate switch (quick settings), kept up to date while the screen is open. */
@Composable
private fun rememberSystemAutoRotate(): Boolean {
    val resolver = LocalContext.current.contentResolver
    fun read() = Settings.System.getInt(resolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
    var isOn by remember { mutableStateOf(read()) }
    DisposableEffect(resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { isOn = read() }
        }
        resolver.registerContentObserver(Settings.System.getUriFor(Settings.System.ACCELEROMETER_ROTATION), false, observer)
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return isOn
}

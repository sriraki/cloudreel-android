package com.cloudreel.mobile.ui.streamer

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalConfiguration
import com.cloudreel.mobile.ui.components.sideInsets
import com.cloudreel.mobile.ui.components.isWideScreen
import android.net.Uri
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.cloudreel.mobile.ui.components.DarkSystemBars
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.cloudreel.mobile.theme.ErrorRed
import com.cloudreel.mobile.theme.SuccessGreen
import kotlinx.coroutines.delay

private val PreviewBackground = Color(0xFF0B0B0F)
private val PreviewMuted = Color.White.copy(alpha = 0.65f)

/**
 * A saved clip, full screen: the video with play/pause, ±10 seconds and a seek bar, what it is underneath, and Share,
 * Upload and Delete. Swipe sideways for the next or previous clip in [clips].
 */
@Composable
fun ClipPreview(
    clips: List<RecordingItem>,
    startIndex: Int,
    clipDetails: Map<String, ClipDetails>,
    uploadProgress: Map<String, Float>,
    now: Long,
    onPageChange: (Int) -> Unit,
    onClose: () -> Unit,
    onUpload: (RecordingItem) -> Unit,
    onShare: (RecordingItem) -> Unit,
    onDelete: (RecordingItem) -> Unit
) {
    val context = LocalContext.current
    val pagerState = rememberPagerState(initialPage = startIndex) { clips.size }
    val player = remember {
        ExoPlayer.Builder(context)
            .setSeekBackIncrementMs(SKIP_MS)
            .setSeekForwardIncrementMs(SKIP_MS)
            .build()
    }
    var isPlaying by remember { mutableStateOf(false) }
    var hasEnded by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    // While the seek bar is dragged it shows the finger's place, not the player's.
    var scrubFraction by remember { mutableStateOf<Float?>(null) }
    var areControlsShown by remember { mutableStateOf(true) }

    BackHandler(onBack = onClose)

    DarkSystemBars()

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                hasEnded = playbackState == Player.STATE_ENDED
                if (hasEnded) areControlsShown = true
                if (player.duration > 0) durationMs = player.duration
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    // A clip pauses when the app goes to the background.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) player.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // The clip on screen plays from the start; swiping to another loads that one.
    val page = pagerState.settledPage.coerceIn(0, clips.lastIndex)
    val current = clips[page]
    LaunchedEffect(current.file.absolutePath) {
        onPageChange(page)
        positionMs = 0L
        durationMs = clipDetails[current.file.absolutePath]?.durationMs ?: 0L
        player.setMediaItem(MediaItem.fromUri(Uri.fromFile(current.file)))
        player.prepare()
        player.play()
        areControlsShown = true
    }

    // The time and seek bar follow the player.
    LaunchedEffect(player) {
        while (true) {
            if (scrubFraction == null) positionMs = player.currentPosition.coerceAtLeast(0L)
            if (player.duration > 0) durationMs = player.duration
            delay(POSITION_TICK_MS)
        }
    }

    // Controls fade a few seconds after the last tap while the clip plays.
    LaunchedEffect(areControlsShown, isPlaying, scrubFraction) {
        if (areControlsShown && isPlaying && scrubFraction == null) {
            delay(CONTROLS_HIDE_MS)
            areControlsShown = false
        }
    }

    fun togglePlay() {
        when {
            hasEnded -> {
                player.seekTo(0)
                player.play()
            }
            player.isPlaying -> player.pause()
            else -> player.play()
        }
    }

    val topBar: @Composable () -> Unit = {
        // Top bar: back, and which clip of how many.
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to recordings", tint = Color.White)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = current.file.nameWithoutExtension,
                    color = Color.White,
                    style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${page + 1} of ${clips.size} · ${current.folder.label}",
                    color = PreviewMuted,
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall
                )
            }
        }
    }
    val video: @Composable (Modifier) -> Unit = { modifier ->
        // The video, one page per clip.
        HorizontalPager(
            state = pagerState,
            modifier = modifier,
            key = { clips[it].file.absolutePath }
        ) { pageIndex ->
            val clip = clips[pageIndex]
            val details = clipDetails[clip.file.absolutePath]
            val ratio = details?.let { if (it.width > 0 && it.height > 0) it.width.toFloat() / it.height else null } ?: (16f / 9f)
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(pageIndex) { detectTapGestures { areControlsShown = !areControlsShown } },
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.aspectRatio(ratio, matchHeightConstraintsFirst = ratio < 1f)) {
                    ClipThumbnail(clip.file, Modifier.fillMaxSize(), ContentScale.Fit)
                    if (pageIndex == page) {
                        AndroidView(
                            factory = { TextureView(it) },
                            update = { player.setVideoTextureView(it) },
                            onRelease = { player.clearVideoTextureView(it) },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                if (pageIndex == page) {
                    androidx.compose.animation.AnimatedVisibility(areControlsShown, enter = fadeIn(), exit = fadeOut()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(28.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RoundControl(Icons.Filled.Replay10, "Back 10 seconds", 48.dp) { player.seekBack() }
                            RoundControl(
                                icon = when {
                                    hasEnded -> Icons.Filled.Replay
                                    isPlaying -> Icons.Filled.Pause
                                    else -> Icons.Filled.PlayArrow
                                },
                                description = when {
                                    hasEnded -> "Play again"
                                    isPlaying -> "Pause"
                                    else -> "Play"
                                },
                                size = 68.dp,
                                onClick = ::togglePlay
                            )
                            RoundControl(Icons.Filled.Forward10, "Forward 10 seconds", 48.dp) { player.seekForward() }
                        }
                    }
                }
            }
        }
    }
    val seekBar: @Composable () -> Unit = {
        // Seek bar and time.
        val total = durationMs.coerceAtLeast(1L)
        val shownPosition = scrubFraction?.let { (it * total).toLong() } ?: positionMs
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Slider(
                value = (shownPosition.toFloat() / total).coerceIn(0f, 1f),
                onValueChange = { scrubFraction = it; areControlsShown = true },
                onValueChangeFinished = {
                    scrubFraction?.let { player.seekTo((it * total).toLong()) }
                    scrubFraction = null
                },
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                )
            )
            Row(Modifier.fillMaxWidth()) {
                Text(formatClipLength(shownPosition), color = Color.White, fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                Text(formatClipLength(durationMs), color = PreviewMuted, fontSize = 12.sp)
            }
        }
    }
    val clipInfo: @Composable () -> Unit = {
        // What the clip is, and what to do with it.
        val details = clipDetails[current.file.absolutePath]
        val progress = uploadProgress[current.file.name]
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                text = formatClipDate(clipStartedAt(current, details?.durationMs), now),
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = listOfNotNull(
                    details?.let { formatClipLength(it.durationMs) },
                    formatFileSize(current.sizeBytes),
                    details?.let(::formatClipResolution)
                ).joinToString(" · "),
                color = PreviewMuted,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = uploadStatusText(current, progress),
                color = if (current.isUploaded) SuccessGreen else PreviewMuted,
                fontSize = 13.sp
            )
            if (progress != null) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(), color = Color.White)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                PreviewAction(Icons.Filled.Share, "Share", Color.White) { onShare(current) }
                PreviewAction(
                    icon = if (current.isUploaded) Icons.Filled.CheckCircle else Icons.Filled.Upload,
                    label = if (current.isUploaded) "Uploaded" else "Upload",
                    tint = if (current.isUploaded) SuccessGreen else Color.White,
                    enabled = !current.isUploaded && progress == null
                ) { onUpload(current) }
                PreviewAction(Icons.Filled.Delete, "Delete", ErrorRed) {
                    player.pause()
                    onDelete(current)
                }
            }
        }
    }

    if (isWideScreen()) {
        // Sideways: the video at full height with the seek bar over it, and everything else beside it.
        val sideWidth = (LocalConfiguration.current.screenWidthDp * SIDE_WIDTH_FRACTION).coerceAtMost(MAX_SIDE_WIDTH_DP).dp
        Row(
            Modifier
                .fillMaxSize()
                .background(PreviewBackground)
                .pointerInput(Unit) { detectTapGestures { } } // keeps taps from reaching the list underneath
                .sideInsets()
        ) {
            Box(Modifier.weight(1f).fillMaxHeight()) {
                video(Modifier.fillMaxSize())
                androidx.compose.animation.AnimatedVisibility(
                    visible = areControlsShown,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    Box(
                        Modifier
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f))))
                            .navigationBarsPadding()
                            .padding(top = 16.dp, bottom = 8.dp)
                    ) { seekBar() }
                }
            }
            Column(
                Modifier
                    .width(sideWidth)
                    .fillMaxHeight()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
            ) {
                topBar()
                clipInfo()
            }
        }
    } else {
        Column(
            Modifier
                .fillMaxSize()
                .background(PreviewBackground)
                .pointerInput(Unit) { detectTapGestures { } } // keeps taps from reaching the list underneath
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            topBar()
            video(Modifier.weight(1f).fillMaxWidth())
            seekBar()
            clipInfo()
        }
    }
}

@Composable
private fun RoundControl(icon: ImageVector, description: String, size: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(size)
            .background(Color.Black.copy(alpha = 0.45f), CircleShape)
    ) {
        Icon(icon, contentDescription = description, tint = Color.White, modifier = Modifier.size(size * 0.55f))
    }
}

@Composable
private fun PreviewAction(icon: ImageVector, label: String, tint: Color, enabled: Boolean = true, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, tint = tint)
            Spacer(Modifier.width(4.dp))
            Text(label, color = tint, fontSize = 12.sp)
        }
    }
}

private const val SIDE_WIDTH_FRACTION = 0.38f
private const val MAX_SIDE_WIDTH_DP = 360f
private const val SKIP_MS = 10_000L
private const val POSITION_TICK_MS = 250L
private const val CONTROLS_HIDE_MS = 3_000L

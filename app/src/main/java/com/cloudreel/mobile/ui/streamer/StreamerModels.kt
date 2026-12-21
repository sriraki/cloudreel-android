package com.cloudreel.mobile.ui.streamer

import android.hardware.camera2.CameraMetadata
import androidx.annotation.DrawableRes
import com.cloudreel.mobile.R
import com.cloudreel.mobile.ui.teleprompter.Script
import com.cloudreel.mobile.ui.teleprompter.TeleprompterSettings
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

enum class StreamMode(val label: String) {
    LIVE("Live"),
    STORE("Store")
}

enum class StreamPhase {
    IDLE,
    CONNECTING,
    LIVE,
    RECORDING,
    PAUSED
}

enum class WhiteBalance(val label: String, val awbMode: Int) {
    AUTO("Auto", CameraMetadata.CONTROL_AWB_MODE_AUTO),
    DAYLIGHT("Daylight", CameraMetadata.CONTROL_AWB_MODE_DAYLIGHT),
    CLOUDY("Cloudy", CameraMetadata.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT),
    TUNGSTEN("Tungsten", CameraMetadata.CONTROL_AWB_MODE_INCANDESCENT),
    FLUORESCENT("Fluorescent", CameraMetadata.CONTROL_AWB_MODE_FLUORESCENT)
}

/**
 * Formats in the camera's format picker. The phone records progressive video only, so interlaced
 * and SD formats ([isNative] false) capture the nearest progressive size and are saved as a label
 * for the server until ingest converts them. [captureFps] null means auto frame rate.
 */
enum class VideoFormat(
    val label: String,
    val rateText: String,
    val captureHeight: Int,
    val captureFps: Int?,
    val isNative: Boolean
) {
    P1080_60("1080p", "60", 1080, 60, true),
    P1080_50("1080p", "50", 1080, 50, true),
    P1080_30("1080p", "30", 1080, 30, true),
    I1080_60("1080i", "60", 1080, 30, false),
    I1080_50("1080i", "50", 1080, 25, false),
    P720_60("720p", "60", 720, 60, true),
    P720_50("720p", "50", 720, 50, true),
    P720_30("720p", "30", 720, 30, true),
    I576_25("576i", "25", 480, 25, false),
    I576_AUTO("576i", "Auto", 480, null, false),
    I480_30("480i", "30", 480, 30, false),
    I480_AUTO("480i", "Auto", 480, null, false);

    /** Text inside the camera icon: the rate, blank for 25/30, "A" for auto. */
    val badge: String
        get() = when (rateText) {
            "Auto" -> "A"
            "25", "30" -> ""
            else -> rateText
        }

    val displayName: String
        get() = "$label $rateText"
}

enum class LinkKind(val label: String) {
    WIFI("Wi-Fi"),
    CELLULAR("Cellular"),
    INTERNET("Internet"),
    WIRED("Wired")
}

enum class AudioChannels(val label: String) {
    MONO("Mono"),
    STEREO("Stereo")
}

enum class LocationSharing(val label: String) {
    NEVER("Never"),
    ALWAYS("Always"),
    WHILE_RUNNING("While app is running")
}

enum class PreviewOrientation(val label: String) {
    AUTO("Auto"),
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape")
}

enum class PreviewMirroring(val label: String) {
    OFF("Off"),
    HORIZONTAL("Horizontally"),
    VERTICAL("Vertically")
}

enum class FilenameTime(val label: String) {
    LOCAL("Local time"),
    UTC("UTC+0")
}

/** Codec the live stream is encoded with. H.265 needs about half the data of H.264 for the same picture. */
enum class VideoCodec(val label: String) {
    H265("H.265"),
    H264("H.264")
}

enum class LogSeverity(val label: String) {
    ERROR("Error"),
    WARNING("Warning"),
    INFO("Info"),
    VERBOSE("Verbose")
}

/**
 * Settings pages beyond video quality and metadata. Every field has a default so settings
 * saved by an older build still load (Gson uses the no-argument constructor).
 */
data class StreamerSettings(
    val channels: AudioChannels = AudioChannels.STEREO,
    val isIfbEnabled: Boolean = true,
    val isIfbLowDelay: Boolean = true,
    val ifbVolume: Int = 10,
    val isCbrEncoding: Boolean = false,
    val isBondingEnabled: Boolean = true,
    val totalBandwidthKbps: Int = 8000,
    val cellularBandwidthKbps: Int = 12000,
    val wifiBandwidthKbps: Int = 12000,
    val locationSharing: LocationSharing = LocationSharing.WHILE_RUNNING,
    val serverUrl: String = "",
    val previewOrientation: PreviewOrientation = PreviewOrientation.AUTO,
    val previewMirroring: PreviewMirroring = PreviewMirroring.OFF,
    val filenameTime: FilenameTime = FilenameTime.LOCAL,
    val isDoubleTapHidesControls: Boolean = true,
    val isAudioPassThrough: Boolean = false,
    val isTallyLight: Boolean = false,
    val logSeverity: LogSeverity = LogSeverity.INFO,
    val codec: VideoCodec = VideoCodec.H265,
    // The guided tour runs by itself the first time the camera opens; "?" replays it.
    val hasSeenCameraTour: Boolean = false,
    // The meeting screen's tour, the same way, once as host and once as guest.
    val hasSeenHostTour: Boolean = false,
    val hasSeenGuestTour: Boolean = false,
    // Speed, text size and the voice check of the script panel.
    val teleprompter: TeleprompterSettings = TeleprompterSettings()
)

/** The four formats the quality dropdown offers; the rest stay in All stream settings. */
val QUALITY_PRESETS = listOf(
    VideoFormat.P720_30 to "720P",
    VideoFormat.P720_60 to "720P60",
    VideoFormat.P1080_30 to "1080P",
    VideoFormat.P1080_60 to "1080P60"
)

/** Which back lens the camera dropdown keeps: auto lets zoom pick the lens, the others hold one lens. */
enum class BackLens(val label: String) {
    AUTO("Back (auto)"),
    WIDE("Back wide (1×)"),
    ULTRA_WIDE("Back ultra wide (0.5×)")
}

/** A microphone the phone has connected right now; [deviceId] is Android's AudioDeviceInfo id. */
data class MicInput(val deviceId: Int, val label: String)

// The SRT delays the ingest server accepts, as in the production StreamLink app.
val LATENCY_OPTIONS_SECONDS = listOf(2f, 3f, 4f)

// shortcut: fixed demo quota, replace with the plan's remaining time from the backend
const val DEMO_QUOTA_SECONDS = 2 * 60 * 60

data class StreamMetadata(
    val isEnabled: Boolean = true,
    val isPromptOnStart: Boolean = false,
    val slugline: String = "",
    val crewName: String = "",
    val storyId: String = "",
    val usageTerms: String = "",
    val provider: String = "",
    val reporter: String = "",
    val keywords: String = "",
    val comments: String = ""
) {
    fun hasContent(): Boolean =
        listOf(slugline, crewName, storyId, usageTerms, provider, reporter, keywords, comments).any { it.isNotBlank() }
}

data class LinkStatus(
    val kind: LinkKind,
    val isActive: Boolean,
    val megabitsPerSecond: Float
)

/** The folders under Download/CloudReel, one per kind of recording; the Recordings screen has a tab for each. */
enum class RecordingFolder(val label: String) {
    STREAM_LIVE("Stream live"),
    HOST_SESSIONS("Host sessions"),
    JOINED_MEETINGS("Joined meetings"),
    RECORDINGS("Recordings")
}

data class RecordingItem(
    val file: File,
    val sizeBytes: Long,
    val isUploaded: Boolean,
    val folder: RecordingFolder,
    /** When the file was last written, which is when the recording ended. */
    val modifiedAt: Long = 0L
)

/** A tile's place in the meeting frame, as fractions of the frame's width and height. */
data class FrameCell(val x: Float, val y: Float, val width: Float, val height: Float)

/**
 * Gallery tiles for [count] people, as in Teams or Zoom: an even grid that grows with the count and centres
 * the last row. Portrait (a tall screen) uses fewer columns, landscape (16:9) more.
 */
fun galleryCells(count: Int, isLandscape: Boolean): List<FrameCell> {
    val columns = if (isLandscape) {
        when {
            count <= 1 -> 1
            count <= 4 -> 2
            count <= 9 -> 3
            else -> 4
        }
    } else {
        when {
            count <= 2 -> 1
            count <= 6 -> 2
            else -> 3
        }
    }
    val rows = (count + columns - 1) / columns
    val lastRowCount = count - columns * (rows - 1)
    return List(count) { index ->
        val row = index / columns
        val rowOffset = if (row == rows - 1) (columns - lastRowCount) / (2f * columns) else 0f
        FrameCell(rowOffset + (index % columns) / columns.toFloat(), row / rows.toFloat(), 1f / columns, 1f / rows)
    }
}

/** Who opened the camera screen: a reporter going live, or a host or guest in a meeting. */
enum class StreamerRole { REPORTER, HOST, GUEST }

data class Guest(
    val id: Int,
    val name: String,
    @DrawableRes val photo: Int? = null,
    val isMuted: Boolean = false
) {
    val initials: String
        get() = name.split(' ').mapNotNull { it.firstOrNull()?.uppercase() }.take(2).joinToString("")
}

data class InviteLink(
    val guestName: String,
    val quality: String,
    val isJoiningDirectly: Boolean,
    val url: String
)

// shortcut: sample people stand in for the session server's participant list; replace when the backend exists.
val SAMPLE_GUESTS = listOf(
    Guest(1, "Priya Sharma", R.drawable.category_guest_1),
    Guest(2, "Arjun Rao", R.drawable.category_guest_2, isMuted = true)
)

/** What a guest sees once admitted: the host and the other guests. */
val SAMPLE_GUEST_VIEW = listOf(Guest(11, "Ravi Kumar (Host)", R.drawable.category_host)) + SAMPLE_GUESTS

const val INVITE_ARRIVAL_MILLIS = 4000L

val INVITE_QUALITIES = listOf("1080p", "720p", "480p", "360p", "240p", "180p", "120p")

data class StreamerUiState(
    val mode: StreamMode = StreamMode.LIVE,
    val phase: StreamPhase = StreamPhase.IDLE,
    val elapsedSeconds: Int = 0,
    val timeLeftSeconds: Int = DEMO_QUOTA_SECONDS,
    val videoFormat: VideoFormat = VideoFormat.P1080_30,
    val latencySeconds: Float = 2f,
    val isMicMuted: Boolean = false,
    val isFlashOn: Boolean = false,
    val isGridOn: Boolean = false,
    val isAutoFocus: Boolean = true,
    val isExposureLocked: Boolean = false,
    val exposureIndex: Int = 0,
    val whiteBalance: WhiteBalance = WhiteBalance.AUTO,
    val zoomRatio: Float = 1f,
    val isFrontCamera: Boolean = false,
    val backLens: BackLens = BackLens.AUTO,
    // The microphone picked in the dropdown; null follows Android's default.
    val micInputId: Int? = null,
    // Meeting sound (host and anchors) in the reporter's headphones; the button shows while Return audio is on.
    val isMeetingAudioOn: Boolean = true,
    // The More grid of camera tools (flash, focus, exposure...) under the ⋮⋮ button.
    val isMoreOpen: Boolean = false,
    val metadata: StreamMetadata = StreamMetadata(),
    val settings: StreamerSettings = StreamerSettings(),
    val links: List<LinkStatus> = DEMO_LINKS,
    val audioLevel: Float = 0f,
    val filePrefix: String = "CR",
    val recordings: List<RecordingItem> = emptyList(),
    /** Length and size of each saved clip, by file path; filled in the background after the list is read. */
    val clipDetails: Map<String, ClipDetails> = emptyMap(),
    // The folder of the file being recorded right now, null when nothing is.
    val recordingFolder: RecordingFolder? = null,
    val uploadProgress: Map<String, Float> = emptyMap(),
    val message: String? = null,
    // Code a relay phone enters to add its mobile data to this broadcast; a new one each time we go live.
    val relayCode: String = "",
    // ── Meeting (the camera opened from Start as Host, or by a guest the host admitted) ──
    val isHostSession: Boolean = false,
    val isGuestSession: Boolean = false,
    val sessionCode: String = "",
    val callStartedAtMillis: Long = 0L,
    val isCameraOff: Boolean = false,
    // Everyone else in the call, in the order they joined; the gallery shows them all after "You".
    val guests: List<Guest> = emptyList(),
    val waitingGuests: List<Guest> = emptyList(),
    // Newest first.
    val invites: List<InviteLink> = emptyList(),
    // The script on screen (reporter or host), null when none is open.
    val script: Script? = null
) {
    val isSessionActive: Boolean
        get() = phase != StreamPhase.IDLE

    val isMeeting: Boolean
        get() = isHostSession || isGuestSession
}

val DEMO_LINKS = listOf(
    LinkStatus(LinkKind.WIFI, isActive = true, megabitsPerSecond = 18.4f),
    LinkStatus(LinkKind.CELLULAR, isActive = true, megabitsPerSecond = 24.1f),
    LinkStatus(LinkKind.INTERNET, isActive = true, megabitsPerSecond = 0f),
    LinkStatus(LinkKind.WIRED, isActive = false, megabitsPerSecond = 0f)
)

fun formatTimer(totalSeconds: Int): String {
    val hours = totalSeconds / 3600
    val minutes = totalSeconds % 3600 / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
}

/** Call length as a meeting app shows it: 05:12, or 1:05:12 after an hour. */
fun formatCallTime(totalSeconds: Int): String {
    val hours = totalSeconds / 3600
    val minutes = totalSeconds % 3600 / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds) else String.format(Locale.US, "%02d:%02d", minutes, seconds)
}

private val ZOOM_PRESETS = listOf(1f, 2f, 3f, 5f, 10f)
private const val ZOOM_SNAP_FRACTION = 0.04f
// Stops closer than this along the bar would print their labels over each other.
private const val ZOOM_MIN_STOP_GAP = 0.12f
// A lens is the ultra-wide when it sees clearly wider than the main one: ultra-wides are 0.5× to 0.65×, while
// the small macro and depth lenses of budget phones come out near 0.92× and must not count.
internal const val WIDE_LENS_MAX_ZOOM = 0.8f

/**
 * Stops marked on the zoom bar: the widest zoom (below 1× with an ultra-wide lens), then 1×, 2×, 3×, 5×, 10×
 * as far as the camera reaches. A stop too close to the one before it is left out.
 */
fun zoomStops(minZoom: Float, maxZoom: Float): List<Float> =
    ZOOM_PRESETS.filter { it > minZoom + 0.05f && it <= maxZoom }.fold(listOf(minZoom)) { stops, preset ->
        if (zoomFraction(preset, minZoom, maxZoom) - zoomFraction(stops.last(), minZoom, maxZoom) < ZOOM_MIN_STOP_GAP) stops else stops + preset
    }

/**
 * How wide the widest other lens sees next to the main one, as a zoom (about 0.5 for an ultra-wide), or null
 * when no lens is wider. Each value is a lens's focal length divided by its sensor's diagonal.
 */
fun widestLensZoom(mainFocalPerSensor: Float, otherFocalsPerSensor: List<Float>): Float? =
    otherFocalsPerSensor.map { it / mainFocalPerSensor }.filter { it < WIDE_LENS_MAX_ZOOM }.minOrNull()

/** Where a zoom sits along the bar, 0 to 1, on a log scale so 1× to 2× gets as much room as 2× to 4×. */
fun zoomFraction(zoom: Float, minZoom: Float, maxZoom: Float): Float =
    if (maxZoom <= minZoom) 0f else (ln(zoom / minZoom) / ln(maxZoom / minZoom)).coerceIn(0f, 1f)

/** The zoom at a point along the bar, snapped to a stop when the point is close to one. */
fun zoomAtFraction(fraction: Float, minZoom: Float, maxZoom: Float): Float {
    val clamped = fraction.coerceIn(0f, 1f)
    return zoomStops(minZoom, maxZoom).firstOrNull { abs(zoomFraction(it, minZoom, maxZoom) - clamped) < ZOOM_SNAP_FRACTION }
        ?: (minZoom * (maxZoom / minZoom).pow(clamped))
}

/** The stop the zoom pill highlights: the last one at or below [zoom], so 1× stays lit until 2×. */
fun activeZoomStop(stops: List<Float>, zoom: Float): Float = stops.lastOrNull { it <= zoom + 0.05f } ?: stops.first()

/** A stop on the zoom pill without the ×, as the phone's camera shows it: .5, 2, 3. */
fun formatZoomStop(zoom: Float): String = formatZoom(zoom).removeSuffix("×").removePrefix("0")

/** Sizes in the stream settings panel, in the order of [VideoFormat]: 1080p, 1080i, 720p, 576i, 480i. */
val VIDEO_SIZES: List<String> = VideoFormat.entries.map { it.label }.distinct()

/** The frame rates the stream settings panel offers for [size]. */
fun formatsOfSize(size: String): List<VideoFormat> = VideoFormat.entries.filter { it.label == size }

/** The same frame rate in [size], or that size's first rate when it has no such rate (1080i has no 30). */
fun VideoFormat.withSize(size: String): VideoFormat =
    formatsOfSize(size).let { formats -> formats.firstOrNull { it.rateText == rateText } ?: formats.first() }

/** The line under the stream settings: "Full HD, 30 fps", or why an interlaced format isn't used yet. */
fun VideoFormat.description(): String {
    val resolution = when (captureHeight) {
        1080 -> "Full HD"
        720 -> "HD"
        else -> "SD"
    }
    val rate = if (captureFps == null) "auto frame rate" else "$rateText fps"
    return if (isNative) "$resolution, $rate" else "$resolution interlaced, $rate. Not active yet: the camera records progressive video."
}

/** 1×, 2× for whole values, 0.6× or 1.4× otherwise. */
fun formatZoom(zoom: Float): String {
    val rounded = zoom.roundToInt()
    return if (abs(zoom - rounded) < 0.05f) "$rounded×" else String.format(Locale.US, "%.1f×", zoom)
}

fun formatTimeLeft(totalSeconds: Int): String {
    val hours = totalSeconds / 3600
    val minutes = totalSeconds % 3600 / 60
    return if (hours > 0) "${hours}h ${minutes}m left" else "${minutes}m left"
}

fun formatFileSize(bytes: Long): String = when {
    bytes >= 1_000_000_000 -> String.format(Locale.US, "%.1f GB", bytes / 1_000_000_000.0)
    bytes >= 1_000_000 -> String.format(Locale.US, "%.1f MB", bytes / 1_000_000.0)
    else -> String.format(Locale.US, "%.0f KB", bytes / 1_000.0)
}

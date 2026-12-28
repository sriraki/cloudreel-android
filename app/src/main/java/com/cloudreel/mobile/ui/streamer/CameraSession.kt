package com.cloudreel.mobile.ui.streamer

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import android.util.Range
import android.view.Surface
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.ExperimentalPersistentRecording
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.hypot

/** Thin wrapper over CameraX: one preview, one video recorder, and the manual controls. */
@OptIn(ExperimentalCamera2Interop::class, ExperimentalPersistentRecording::class)
class CameraSession(private val context: Context) {

    private var cameraProvider: ProcessCameraProvider? = null
    private var previewUseCase: Preview? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    // What videoCapture was built for, so a lens switch can rebind the same one and keep recording.
    private var captureFormat: VideoFormat? = null
    private var captureFrameRate: Int? = null
    private var recording: Recording? = null
    private var camera: Camera? = null
    // Zoom of the main lens; flagship phones that join their lenses into one camera already reach below 1× here.
    private var mainZoomRange = 1f..1f
    // Phones that list the ultra-wide as its own camera: how wide it sees next to the main lens (about 0.5), else null.
    private var wideLensZoom: Float? = null
    private var isOnWideLens = false

    val hasFlashUnit: Boolean
        get() = camera?.cameraInfo?.hasFlashUnit() == true

    /** Zoom the screen offers across the lenses: from the ultra-wide (when there is one) to the main lens's longest zoom. */
    val zoomRange: ClosedFloatingPointRange<Float>
        get() = (wideLensZoom ?: mainZoomRange.start)..mainZoomRange.endInclusive

    /** Zooms below 1× need the separate ultra-wide camera, so the screen rebinds to it. */
    val hasSeparateWideLens: Boolean
        get() = wideLensZoom != null

    /** The recorded picture's long side over its short side, so a tablet can show exactly what is recorded. */
    var recordedAspect: Float = 16f / 9f
        private set

    val exposureRange: IntRange
        get() = camera?.cameraInfo?.exposureState?.exposureCompensationRange
            ?.let { it.lower..it.upper } ?: 0..0

    fun bind(
        owner: LifecycleOwner,
        previewView: PreviewView,
        isFrontCamera: Boolean,
        format: VideoFormat,
        useWideLens: Boolean,
        onBound: () -> Unit,
        onMessage: (String) -> Unit
    ) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                cameraProvider = provider

                val mainSelector = if (isFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                val mainInfo = provider.getCameraInfo(mainSelector)
                // Read before binding: CameraX fills the zoom state from the camera's characteristics.
                mainZoomRange = mainInfo.zoomState.value?.let { it.minZoomRatio..it.maxZoomRatio } ?: (1f..1f)
                val wideLens = if (mainZoomRange.start < WIDE_LENS_MAX_ZOOM) null else findWideLens(provider, mainInfo)
                wideLensZoom = wideLens?.second
                val selector = wideLens?.takeIf { useWideLens }?.first?.cameraSelector ?: mainSelector
                isOnWideLens = selector != mainSelector
                val quality = when (format.captureHeight) {
                    1080 -> Quality.FHD
                    720 -> Quality.HD
                    else -> Quality.SD
                }
                recordedAspect = QualitySelector.getResolution(provider.getCameraInfo(selector), quality)
                    ?.let { maxOf(it.width, it.height).toFloat() / minOf(it.width, it.height) }
                    ?: (16f / 9f)
                // 50 and 60 fps depend on the phone; without a matching range the camera picks its own rate.
                val supportedRanges = provider.getCameraInfo(selector).supportedFrameRateRanges
                val frameRate = format.captureFps?.takeIf { fps -> supportedRanges.any { it.upper == fps } }
                if (format.captureFps != null && frameRate == null) {
                    onMessage("${format.captureFps} fps is not supported on this device, using auto frame rate")
                }
                // Flipping keeps the same capture, so a running (persistent) recording carries on with the other lens.
                val reusableCapture = videoCapture.takeIf { format == captureFormat && frameRate == captureFrameRate }
                val capture = reusableCapture ?: VideoCapture.Builder(
                    Recorder.Builder()
                        .setQualitySelector(QualitySelector.from(quality, FallbackStrategy.lowerQualityOrHigherThan(quality)))
                        .build()
                )
                    .apply { if (frameRate != null) setTargetFrameRate(Range(frameRate, frameRate)) }
                    .build()
                captureFormat = format
                captureFrameRate = frameRate
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }

                provider.unbindAll()
                camera = provider.bindToLifecycle(owner, selector, preview, capture)
                previewUseCase = preview
                videoCapture = capture
                updateRotation(previewView.display?.rotation ?: Surface.ROTATION_0)
                onBound()
            } catch (error: Exception) {
                onMessage(error.localizedMessage ?: "Camera is not available")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun updateRotation(rotation: Int) {
        previewUseCase?.targetRotation = rotation
        videoCapture?.targetRotation = rotation
    }

    fun release() {
        recording?.stop()
        recording = null
        // Only this session's use cases: the screen being returned to may already have bound its own preview.
        cameraProvider?.unbind(*listOfNotNull(previewUseCase, videoCapture).toTypedArray())
    }

    // ── Manual controls ───────────────────────────────────────────────────────

    fun setTorch(isOn: Boolean) {
        camera?.cameraControl?.enableTorch(isOn)
    }

    /** [ratio] is measured against the main lens; on the ultra-wide, 0.5× is that lens's own 1×. */
    fun setZoomRatio(ratio: Float) {
        val zoomState = camera?.cameraInfo?.zoomState?.value ?: return
        val lensRatio = wideLensZoom?.takeIf { isOnWideLens }?.let { ratio / it } ?: ratio
        camera?.cameraControl?.setZoomRatio(lensRatio.coerceIn(zoomState.minZoomRatio, zoomState.maxZoomRatio))
    }

    fun setExposureIndex(index: Int) {
        camera?.cameraControl?.setExposureCompensationIndex(index.coerceIn(exposureRange.first, exposureRange.last))
    }

    /** White balance and AE lock share one request-options call, a second call would overwrite the first. */
    fun setCaptureOptions(whiteBalance: WhiteBalance, isExposureLocked: Boolean) {
        val control = camera?.cameraControl ?: return
        val options = CaptureRequestOptions.Builder()
            .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, whiteBalance.awbMode)
            .setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, isExposureLocked)
            .build()
        Camera2CameraControl.from(control).setCaptureRequestOptions(options)
    }

    /** With autofocus on the lens refocuses by itself after 5s; off keeps the tapped focus locked. */
    fun focusAt(previewView: PreviewView, x: Float, y: Float, isAutoFocus: Boolean) {
        val point = previewView.meteringPointFactory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(point).apply {
            if (isAutoFocus) setAutoCancelDuration(5, TimeUnit.SECONDS) else disableAutoCancel()
        }.build()
        camera?.cameraControl?.startFocusAndMetering(action)
    }

    // ── Recording ─────────────────────────────────────────────────────────────

    /** Starts recording to [file]; false when the camera isn't ready yet. Survives a lens switch. */
    @SuppressLint("MissingPermission") // the screen only shows the camera after the permission is granted
    fun startRecording(file: File, isMuted: Boolean, onEvent: (VideoRecordEvent) -> Unit): Boolean {
        val capture = videoCapture ?: return false
        recording = capture.output
            .prepareRecording(context, FileOutputOptions.Builder(file).build())
            .withAudioEnabled()
            .asPersistentRecording()
            .start(ContextCompat.getMainExecutor(context)) { event ->
                if (event is VideoRecordEvent.Finalize) recording = null
                onEvent(event)
            }
        recording?.mute(isMuted)
        return true
    }

    fun pauseRecording() = recording?.pause()

    fun resumeRecording() = recording?.resume()

    fun stopRecording() {
        recording?.stop()
    }

    fun setMuted(isMuted: Boolean) {
        recording?.mute(isMuted)
    }

    /** The other camera facing the same way that sees the widest, with its zoom next to [main]; null when none is wider. */
    private fun findWideLens(provider: ProcessCameraProvider, main: CameraInfo): Pair<CameraInfo, Float>? {
        val mainFocal = main.focalPerSensor() ?: return null
        val widest = provider.availableCameraInfos
            .filter { it.lensFacing == main.lensFacing }
            .mapNotNull { info -> info.focalPerSensor()?.let { info to it } }
            .minByOrNull { it.second } ?: return null
        val zoom = widestLensZoom(mainFocal, listOf(widest.second)) ?: return null
        return widest.first to zoom
    }

    /** Shortest focal length over the sensor diagonal: the smaller, the wider the lens sees. */
    private fun CameraInfo.focalPerSensor(): Float? {
        val characteristics = Camera2CameraInfo.from(this)
        val focalLength = characteristics.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.minOrNull()
        val sensorSize = characteristics.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
        if (focalLength == null || sensorSize == null) return null
        return focalLength / hypot(sensorSize.width, sensorSize.height)
    }
}

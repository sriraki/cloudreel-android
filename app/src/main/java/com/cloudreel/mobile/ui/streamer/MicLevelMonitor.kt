package com.cloudreel.mobile.ui.streamer

import android.annotation.SuppressLint
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.abs

private const val SAMPLE_RATE = 44100
private const val REPORT_INTERVAL_MS = 100L

/**
 * Reads the microphone for the level meter until cancelled, reporting the peak of each
 * 100 ms window as linear amplitude (0..1). Not used while CameraX itself records audio.
 * [preferredDevice] picks the microphone (the camera screen's mic dropdown); null uses Android's default.
 */
@SuppressLint("MissingPermission") // callers (camera screen, device setup) only start this once RECORD_AUDIO is granted
suspend fun monitorMicLevel(preferredDevice: AudioDeviceInfo? = null, onLevel: (Float) -> Unit) = withContext(Dispatchers.IO) {
    val bufferSize = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
    val recorder = AudioRecord(
        MediaRecorder.AudioSource.MIC, SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufferSize
    )
    if (recorder.state != AudioRecord.STATE_INITIALIZED) {
        recorder.release()
        return@withContext
    }
    if (preferredDevice != null) recorder.setPreferredDevice(preferredDevice)
    val buffer = ShortArray(bufferSize / 2)
    var windowPeak = 0
    var windowStart = System.currentTimeMillis()
    try {
        recorder.startRecording()
        while (isActive) {
            val samplesRead = recorder.read(buffer, 0, buffer.size)
            for (index in 0 until samplesRead) windowPeak = maxOf(windowPeak, abs(buffer[index].toInt()))
            if (System.currentTimeMillis() - windowStart >= REPORT_INTERVAL_MS) {
                onLevel(windowPeak / Short.MAX_VALUE.toFloat())
                windowPeak = 0
                windowStart = System.currentTimeMillis()
            }
        }
    } finally {
        if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) recorder.stop()
        recorder.release()
    }
}

/** The microphones connected right now, one entry per kind (phones list several built-in mics). */
fun listMicInputs(audioManager: AudioManager): List<MicInput> =
    audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS)
        .mapNotNull { device -> micLabel(device.type)?.let { MicInput(device.id, it) } }
        .distinctBy { it.label }

private fun micLabel(type: Int): String? = when (type) {
    AudioDeviceInfo.TYPE_BUILTIN_MIC -> "Built-in microphone"
    AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired headset"
    AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> "USB microphone"
    AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth headset"
    else -> null
}

/** True when sound goes to headphones rather than the speaker, so the meeting isn't picked up on air. */
fun hasHeadphones(audioManager: AudioManager): Boolean =
    audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any {
        it.type in setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_USB_HEADSET
        )
    }

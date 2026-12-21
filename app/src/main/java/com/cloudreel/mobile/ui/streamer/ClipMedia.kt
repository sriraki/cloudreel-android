package com.cloudreel.mobile.ui.streamer

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.ThumbnailUtils
import android.os.Build
import android.util.LruCache
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** What the list and the preview show about a saved clip, read from the file itself. */
data class ClipDetails(
    val durationMs: Long,
    /** As the video is shown, so a portrait clip is narrower than it is tall. */
    val width: Int,
    val height: Int
)

/** Reads a clip's length and size on a background thread; null when the file can't be read (still being written, say). */
suspend fun readClipDetails(file: File): ClipDetails? = withContext(Dispatchers.IO) {
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(file.absolutePath)
        val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            ?: return@withContext null
        val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
        val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
        val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        if (rotation % 180 == 0) ClipDetails(durationMs, width, height) else ClipDetails(durationMs, height, width)
    } catch (error: RuntimeException) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

/** Small first-frame pictures for the list, kept in memory while the app runs. */
object ClipThumbnails {
    private val cache = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    private fun keyOf(file: File) = "${file.absolutePath}@${file.lastModified()}"

    fun cached(file: File): Bitmap? = cache.get(keyOf(file))

    suspend fun load(file: File): Bitmap? {
        cached(file)?.let { return it }
        val bitmap = withContext(Dispatchers.IO) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ThumbnailUtils.createVideoThumbnail(file, Size(THUMB_LONG_SIDE, THUMB_LONG_SIDE), null)
                } else {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(file.absolutePath)
                        retriever.getFrameAtTime(0)?.let(::scaledDown)
                    } finally {
                        runCatching { retriever.release() }
                    }
                }
            }.getOrNull()
        }
        bitmap?.let { cache.put(keyOf(file), it) }
        return bitmap
    }

    private fun scaledDown(frame: Bitmap): Bitmap {
        val scale = THUMB_LONG_SIDE.toFloat() / maxOf(frame.width, frame.height)
        if (scale >= 1f) return frame
        return Bitmap.createScaledBitmap(frame, (frame.width * scale).toInt(), (frame.height * scale).toInt(), true)
    }

    private const val THUMB_LONG_SIDE = 320
}

package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.VideoSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object VideoFrameExtractor {

    suspend fun loadVideoMetadata(context: Context, uri: Uri): VideoSource = withContext(Dispatchers.IO) {
        val displayName = queryDisplayName(context, uri) ?: "Imported Video"
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 1920
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 1080
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            VideoSource(
                uri = uri,
                displayName = displayName,
                durationMs = durationMs,
                width = width,
                height = height,
                rotationDegrees = rotation
            )
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun extractFilmstripThumbnails(
        context: Context,
        uri: Uri,
        durationMs: Long,
        count: Int = 10
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        if (durationMs <= 0L || count <= 0) return@withContext emptyList()
        val retriever = MediaMetadataRetriever()
        val results = mutableListOf<Bitmap>()
        try {
            retriever.setDataSource(context, uri)
            for (i in 0 until count) {
                val timeUs = ((durationMs * (i + 0.5f)) / count).toLong() * 1000L
                val frame = extractScaledFrame(retriever, timeUs, 160, 160)
                if (frame != null) {
                    results.add(frame)
                }
            }
        } catch (_: Exception) {
            // Gracefully return any extracted thumbnails
        } finally {
            runCatching { retriever.release() }
        }
        results
    }

    suspend fun extractSingleThumbnail(
        context: Context,
        uri: Uri,
        timeMs: Long
    ): Bitmap? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            extractScaledFrame(retriever, timeMs.coerceAtLeast(0L) * 1000L, 180, 180)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun extractScaledFrame(
        retriever: MediaMetadataRetriever,
        timeUs: Long,
        targetWidth: Int,
        targetHeight: Int
    ): Bitmap? {
        val raw = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
            ?: return null
        val scale = minOf(
            targetWidth.toFloat() / raw.width.toFloat(),
            targetHeight.toFloat() / raw.height.toFloat()
        ).coerceAtMost(1f)
        val w = (raw.width * scale).toInt().coerceAtLeast(1)
        val h = (raw.height * scale).toInt().coerceAtLeast(1)
        return if (w == raw.width && h == raw.height) {
            raw
        } else {
            val scaled = Bitmap.createScaledBitmap(raw, w, h, true)
            if (scaled !== raw) raw.recycle()
            scaled
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        if (uri.scheme == "file") return uri.lastPathSegment
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }
}

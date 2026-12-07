package com.example.model

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.graphics.Color
import java.util.Locale
import java.util.UUID

enum class FramingMode {
    CROP_PAN_ZOOM,
    FIT_SOLID,
    FIT_BLUR
}

enum class PadColorPreset(val label: String, val color: Color, val argbInt: Int) {
    BLACK("Black", Color(0xFF000000), 0xFF000000.toInt()),
    OBSIDIAN("Obsidian", Color(0xFF121318), 0xFF121318.toInt()),
    SLATE("Slate", Color(0xFF1E2430), 0xFF1E2430.toInt()),
    IVORY("Ivory", Color(0xFFF4F1EA), 0xFFF4F1EA.toInt())
}

data class FramingConfig(
    val mode: FramingMode = FramingMode.CROP_PAN_ZOOM,
    val zoom: Float = 1.0f,
    val panX: Float = 0.0f,
    val panY: Float = 0.0f,
    val padColor: PadColorPreset = PadColorPreset.BLACK
) {
    fun summaryLabel(): String = when (mode) {
        FramingMode.CROP_PAN_ZOOM -> if (zoom > 1.02f) {
            "Crop ${String.format(Locale.US, "%.1fx", zoom)}"
        } else {
            "Crop 1:1"
        }
        FramingMode.FIT_SOLID -> "Fit • ${padColor.label}"
        FramingMode.FIT_BLUR -> "Fit • Blur"
    }
}

data class VideoSource(
    val uri: Uri,
    val displayName: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val rotationDegrees: Int
) {
    val displayWidth: Int
        get() = if (rotationDegrees == 90 || rotationDegrees == 270) height else width

    val displayHeight: Int
        get() = if (rotationDegrees == 90 || rotationDegrees == 270) width else height

    val aspectRatio: Float
        get() = if (displayHeight > 0) displayWidth.toFloat() / displayHeight.toFloat() else 16f / 9f
}

data class ClipItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val startMs: Long,
    val endMs: Long,
    val framing: FramingConfig = FramingConfig(),
    val thumbnail: Bitmap? = null
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

sealed interface ClipExportStatus {
    data object Pending : ClipExportStatus
    data class Processing(val progressPercent: Int) : ClipExportStatus
    data class Completed(
        val outputUri: Uri,
        val fileName: String,
        val sizeBytes: Long
    ) : ClipExportStatus
    data class Failed(val message: String) : ClipExportStatus
}

data class ClipExportJob(
    val clipId: String,
    val clipName: String,
    val status: ClipExportStatus = ClipExportStatus.Pending
)

object TimecodeUtils {
    const val MIN_CLIP_DURATION_MS = 100L

    /**
     * Formats milliseconds into MM:SS.ms (centiseconds, 2 digits) for crisp video editor display.
     */
    fun formatMmSsMs(timeMs: Long): String {
        val clamped = timeMs.coerceAtLeast(0L)
        val totalSeconds = clamped / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        val centiseconds = (clamped % 1000L) / 10L
        return String.format(Locale.US, "%02d:%02d.%02d", minutes, seconds, centiseconds)
    }

    /**
     * Parses user-entered timestamps like "MM:SS.ms", "MM:SS", "SS.ms", or "SS".
     * Returns null if invalid format.
     */
    fun parseTimecodeToMs(input: String): Long? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        return try {
            if (trimmed.contains(":")) {
                val parts = trimmed.split(":")
                if (parts.size != 2) return null
                val mins = parts[0].toLongOrNull() ?: return null
                if (mins < 0) return null
                val secParts = parts[1].split(".")
                if (secParts.size > 2) return null
                val secs = secParts[0].toLongOrNull() ?: return null
                if (secs < 0 || secs >= 60) return null
                val ms = if (secParts.size == 2) {
                    val frac = secParts[1].take(3).padEnd(3, '0')
                    frac.toLongOrNull() ?: return null
                } else 0L
                (mins * 60L + secs) * 1000L + ms
            } else {
                val secParts = trimmed.split(".")
                if (secParts.size > 2) return null
                val secs = secParts[0].toLongOrNull() ?: return null
                if (secs < 0) return null
                val ms = if (secParts.size == 2) {
                    val frac = secParts[1].take(3).padEnd(3, '0')
                    frac.toLongOrNull() ?: return null
                } else 0L
                secs * 1000L + ms
            }
        } catch (_: Exception) {
            null
        }
    }

    fun validateRange(startMs: Long, endMs: Long, videoDurationMs: Long): String? {
        if (videoDurationMs <= 0L) return "Video duration unavailable."
        if (startMs < 0L) return "Start time cannot be negative."
        if (endMs > videoDurationMs) return "End time exceeds video duration (${formatMmSsMs(videoDurationMs)})."
        if (startMs >= endMs) return "Start time must be earlier than end time."
        if (endMs - startMs < MIN_CLIP_DURATION_MS) return "Clip must be at least 0.10s long."
        return null
    }
}

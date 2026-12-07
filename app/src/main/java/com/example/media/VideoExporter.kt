package com.example.media

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.model.ClipItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class ExportedClipResult(
    val uri: Uri,
    val fileName: String,
    val sizeBytes: Long
)

@OptIn(UnstableApi::class)
class VideoExporter(private val context: Context) {

    private var activeTransformer: Transformer? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    fun cancelActiveExport() {
        mainHandler.post {
            activeTransformer?.cancel()
            activeTransformer = null
        }
    }

    suspend fun exportClip(
        sourceUri: Uri,
        clip: ClipItem,
        onProgress: (Int) -> Unit
    ): ExportedClipResult {
        val tempFile = File(context.cacheDir, "squarecut_tmp_${clip.id}.mp4")
        if (tempFile.exists()) tempFile.delete()

        try {
            runTransformerOnMainThread(sourceUri, clip, tempFile.absolutePath, onProgress)
            val saved = saveToGalleryOrAppMovies(tempFile, clip.name)
            return saved
        } finally {
            runCatching { if (tempFile.exists()) tempFile.delete() }
        }
    }

    private suspend fun runTransformerOnMainThread(
        sourceUri: Uri,
        clip: ClipItem,
        outputPath: String,
        onProgress: (Int) -> Unit
    ) = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { continuation ->
            val mediaItem = MediaItem.Builder()
                .setUri(sourceUri)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(clip.startMs)
                        .setEndPositionMs(clip.endMs)
                        .build()
                )
                .build()

            val squareEffect = SquareFrameEffect(clip.framing)
            val editedMediaItem = EditedMediaItem.Builder(mediaItem)
                .setEffects(Effects(emptyList(), listOf(squareEffect)))
                .build()

            var pollingActive = true
            val progressHolder = ProgressHolder()
            var transformerRef: Transformer? = null

            val progressRunnable = object : Runnable {
                override fun run() {
                    if (!pollingActive) return
                    val t = transformerRef ?: return
                    val state = t.getProgress(progressHolder)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        onProgress(progressHolder.progress.coerceIn(0, 99))
                    }
                    if (state != Transformer.PROGRESS_STATE_NOT_STARTED && pollingActive) {
                        mainHandler.postDelayed(this, 200L)
                    }
                }
            }

            val listener = object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    pollingActive = false
                    mainHandler.removeCallbacks(progressRunnable)
                    activeTransformer = null
                    onProgress(100)
                    if (continuation.isActive) {
                        continuation.resume(Unit)
                    }
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    pollingActive = false
                    mainHandler.removeCallbacks(progressRunnable)
                    activeTransformer = null
                    if (continuation.isActive) {
                        continuation.resumeWithException(exportException)
                    }
                }
            }

            val transformer = Transformer.Builder(context)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .addListener(listener)
                .build()

            transformerRef = transformer
            activeTransformer = transformer

            continuation.invokeOnCancellation {
                pollingActive = false
                mainHandler.removeCallbacks(progressRunnable)
                mainHandler.post {
                    transformer.cancel()
                    if (activeTransformer === transformer) {
                        activeTransformer = null
                    }
                }
            }

            transformer.start(editedMediaItem, outputPath)
            mainHandler.postDelayed(progressRunnable, 150L)
        }
    }

    private suspend fun saveToGalleryOrAppMovies(
        tempFile: File,
        clipName: String
    ): ExportedClipResult = withContext(Dispatchers.IO) {
        val safeName = clipName.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .ifBlank { "SquareCut" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "${safeName}_1x1_${stamp}.mp4"
        val sizeBytes = tempFile.length()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/SquareCut")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val uri = resolver.insert(collection, values)
                ?: throw IllegalStateException("Could not create MediaStore entry for $fileName")

            try {
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(tempFile).use { input ->
                        input.copyTo(out)
                    }
                } ?: throw IllegalStateException("Could not open output stream for $uri")

                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                ExportedClipResult(uri = uri, fileName = fileName, sizeBytes = sizeBytes)
            } catch (e: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                throw e
            }
        } else {
            val moviesDir = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), "SquareCut")
            if (!moviesDir.exists()) moviesDir.mkdirs()
            val destFile = File(moviesDir, fileName)
            tempFile.copyTo(destFile, overwrite = true)
            val authority = "${context.packageName}.fileprovider"
            val uri = FileProvider.getUriForFile(context, authority, destFile)
            ExportedClipResult(uri = uri, fileName = fileName, sizeBytes = sizeBytes)
        }
    }
}

package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.media.VideoExporter
import com.example.media.VideoFrameExtractor
import com.example.model.ClipExportJob
import com.example.model.ClipExportStatus
import com.example.model.ClipItem
import com.example.model.FramingConfig
import com.example.model.FramingMode
import com.example.model.PadColorPreset
import com.example.model.TimecodeUtils
import com.example.model.VideoSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.min

data class SquareCutUiState(
    val source: VideoSource? = null,
    val isLoadingVideo: Boolean = false,
    val loadError: String? = null,
    val filmstrip: List<Bitmap> = emptyList(),
    val isPlaying: Boolean = false,
    val currentPositionMs: Long = 0L,
    val loopActiveRange: Boolean = true,
    val draftName: String = "Clip 1",
    val draftStartMs: Long = 0L,
    val draftEndMs: Long = 0L,
    val draftFraming: FramingConfig = FramingConfig(),
    val editingClipId: String? = null,
    val clipQueue: List<ClipItem> = emptyList(),
    val showExportSheet: Boolean = false,
    val isExporting: Boolean = false,
    val exportJobs: List<ClipExportJob> = emptyList(),
    val overallExportProgress: Float = 0f,
    val statusMessage: String? = null
) {
    val validationError: String?
        get() = source?.let {
            TimecodeUtils.validateRange(draftStartMs, draftEndMs, it.durationMs)
        }

    val isDraftValid: Boolean
        get() = source != null && validationError == null
}

class SquareCutViewModel(application: Application) : AndroidViewModel(application) {

    val player: ExoPlayer = ExoPlayer.Builder(application).build()
    private val exporter = VideoExporter(application)

    private val _uiState = MutableStateFlow(SquareCutUiState())
    val uiState: StateFlow<SquareCutUiState> = _uiState.asStateFlow()

    private var playbackPollJob: Job? = null
    private var exportJob: Job? = null
    private var clipCounter = 1

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) {
                startPlaybackPolling()
            } else {
                playbackPollJob?.cancel()
                _uiState.update { it.copy(currentPositionMs = player.currentPosition.coerceAtLeast(0L)) }
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                val state = _uiState.value
                if (state.loopActiveRange && state.isDraftValid) {
                    player.seekTo(state.draftStartMs)
                    player.play()
                } else {
                    player.pause()
                }
            }
        }
    }

    init {
        player.addListener(playerListener)
    }

    fun importVideo(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingVideo = true,
                    loadError = null,
                    statusMessage = null
                )
            }
            try {
                val appContext = getApplication<Application>()
                val source = VideoFrameExtractor.loadVideoMetadata(appContext, uri)
                if (source.durationMs <= 0L) {
                    _uiState.update {
                        it.copy(
                            isLoadingVideo = false,
                            loadError = "Unable to read duration for the selected video."
                        )
                    }
                    return@launch
                }

                player.stop()
                player.clearMediaItems()
                player.setMediaItem(MediaItem.fromUri(uri))
                player.prepare()
                player.playWhenReady = false
                player.seekTo(0L)

                clipCounter = 1
                val initialEnd = min(source.durationMs, 10_000L)
                    .coerceAtLeast(min(source.durationMs, TimecodeUtils.MIN_CLIP_DURATION_MS))

                _uiState.update {
                    SquareCutUiState(
                        source = source,
                        isLoadingVideo = false,
                        currentPositionMs = 0L,
                        draftName = "Clip 1",
                        draftStartMs = 0L,
                        draftEndMs = initialEnd,
                        draftFraming = FramingConfig()
                    )
                }

                // Extract filmstrip thumbnails asynchronously
                val strip = VideoFrameExtractor.extractFilmstripThumbnails(
                    context = appContext,
                    uri = uri,
                    durationMs = source.durationMs,
                    count = 12
                )
                _uiState.update { state ->
                    if (state.source?.uri == uri) state.copy(filmstrip = strip) else state
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingVideo = false,
                        loadError = e.localizedMessage ?: "Failed to load video."
                    )
                }
            }
        }
    }

    private fun startPlaybackPolling() {
        playbackPollJob?.cancel()
        playbackPollJob = viewModelScope.launch {
            while (isActive && player.isPlaying) {
                val pos = player.currentPosition.coerceAtLeast(0L)
                val state = _uiState.value
                if (state.loopActiveRange && state.isDraftValid && pos >= state.draftEndMs) {
                    player.seekTo(state.draftStartMs)
                    _uiState.update { it.copy(currentPositionMs = state.draftStartMs) }
                } else {
                    _uiState.update { it.copy(currentPositionMs = pos) }
                }
                delay(33L)
            }
        }
    }

    fun togglePlayPause() {
        val state = _uiState.value
        if (state.source == null) return
        if (player.isPlaying) {
            player.pause()
        } else {
            if (state.loopActiveRange && state.isDraftValid) {
                val pos = player.currentPosition
                if (pos < state.draftStartMs || pos >= state.draftEndMs - 50L) {
                    player.seekTo(state.draftStartMs)
                }
            }
            player.play()
        }
    }

    fun pausePlayback() {
        if (player.isPlaying) player.pause()
    }

    fun seekTo(positionMs: Long) {
        val maxDuration = _uiState.value.source?.durationMs ?: return
        val clamped = positionMs.coerceIn(0L, maxDuration)
        player.seekTo(clamped)
        _uiState.update { it.copy(currentPositionMs = clamped) }
    }

    fun toggleLoopActiveRange() {
        _uiState.update { it.copy(loopActiveRange = !it.loopActiveRange) }
    }

    fun setStartToPlayhead() {
        val state = _uiState.value
        val duration = state.source?.durationMs ?: return
        val clamped = state.currentPositionMs.coerceIn(0L, duration)
        _uiState.update { it.copy(draftStartMs = clamped) }
    }

    fun setEndToPlayhead() {
        val state = _uiState.value
        val duration = state.source?.durationMs ?: return
        val clamped = state.currentPositionMs.coerceIn(0L, duration)
        _uiState.update { it.copy(draftEndMs = clamped) }
    }

    fun nudgeStart(deltaMs: Long) {
        val state = _uiState.value
        val duration = state.source?.durationMs ?: return
        val updated = (state.draftStartMs + deltaMs).coerceIn(0L, duration)
        _uiState.update { it.copy(draftStartMs = updated) }
        seekTo(updated)
    }

    fun nudgeEnd(deltaMs: Long) {
        val state = _uiState.value
        val duration = state.source?.durationMs ?: return
        val updated = (state.draftEndMs + deltaMs).coerceIn(0L, duration)
        _uiState.update { it.copy(draftEndMs = updated) }
        seekTo(updated)
    }

    fun setStartDirect(ms: Long) {
        val duration = _uiState.value.source?.durationMs ?: return
        val clamped = ms.coerceIn(0L, duration)
        _uiState.update { it.copy(draftStartMs = clamped) }
        seekTo(clamped)
    }

    fun setEndDirect(ms: Long) {
        val duration = _uiState.value.source?.durationMs ?: return
        val clamped = ms.coerceIn(0L, duration)
        _uiState.update { it.copy(draftEndMs = clamped) }
        seekTo(clamped)
    }

    fun updateDraftName(name: String) {
        _uiState.update { it.copy(draftName = name) }
    }

    fun setFramingMode(mode: FramingMode) {
        _uiState.update { state ->
            state.copy(draftFraming = state.draftFraming.copy(mode = mode))
        }
    }

    fun setPadColor(preset: PadColorPreset) {
        _uiState.update { state ->
            state.copy(
                draftFraming = state.draftFraming.copy(
                    mode = FramingMode.FIT_SOLID,
                    padColor = preset
                )
            )
        }
    }

    fun updateCropTransform(zoomDelta: Float, panDeltaX: Float, panDeltaY: Float) {
        _uiState.update { state ->
            val current = state.draftFraming
            if (current.mode != FramingMode.CROP_PAN_ZOOM) return@update state
            val newZoom = (current.zoom * zoomDelta).coerceIn(1.0f, 4.0f)
            val newPanX = (current.panX + panDeltaX).coerceIn(-1f, 1f)
            val newPanY = (current.panY + panDeltaY).coerceIn(-1f, 1f)
            state.copy(
                draftFraming = current.copy(
                    zoom = newZoom,
                    panX = newPanX,
                    panY = newPanY
                )
            )
        }
    }

    fun setZoomDirect(zoom: Float) {
        _uiState.update { state ->
            state.copy(
                draftFraming = state.draftFraming.copy(
                    mode = FramingMode.CROP_PAN_ZOOM,
                    zoom = zoom.coerceIn(1.0f, 4.0f)
                )
            )
        }
    }

    fun resetCropFraming() {
        _uiState.update { state ->
            state.copy(
                draftFraming = state.draftFraming.copy(
                    zoom = 1.0f,
                    panX = 0f,
                    panY = 0f
                )
            )
        }
    }

    fun addOrUpdateClipInQueue(saveAsNew: Boolean = false) {
        val state = _uiState.value
        val source = state.source ?: return
        if (!state.isDraftValid) return

        val editingId = if (saveAsNew) null else state.editingClipId
        val cleanName = state.draftName.trim().ifBlank { "Clip ${clipCounter}" }
        val startMs = state.draftStartMs
        val endMs = state.draftEndMs
        val framing = state.draftFraming

        if (editingId != null) {
            _uiState.update { current ->
                val updatedList = current.clipQueue.map { item ->
                    if (item.id == editingId) {
                        item.copy(
                            name = cleanName,
                            startMs = startMs,
                            endMs = endMs,
                            framing = framing
                        )
                    } else item
                }
                clipCounter = updatedList.size + 1
                current.copy(
                    clipQueue = updatedList,
                    editingClipId = null,
                    draftName = "Clip $clipCounter",
                    statusMessage = "Updated \"$cleanName\""
                )
            }
            refreshClipThumbnail(editingId, source.uri, startMs)
        } else {
            val newClip = ClipItem(
                name = cleanName,
                startMs = startMs,
                endMs = endMs,
                framing = framing
            )
            _uiState.update { current ->
                val updatedList = current.clipQueue + newClip
                clipCounter = updatedList.size + 1
                // Advance draft range smoothly to next segment if room remains
                val nextStart = endMs.coerceAtMost(source.durationMs)
                val nextEnd = (nextStart + (endMs - startMs)).coerceAtMost(source.durationMs)
                val canAdvance = nextEnd - nextStart >= TimecodeUtils.MIN_CLIP_DURATION_MS
                current.copy(
                    clipQueue = updatedList,
                    editingClipId = null,
                    draftName = "Clip $clipCounter",
                    draftStartMs = if (canAdvance) nextStart else current.draftStartMs,
                    draftEndMs = if (canAdvance) nextEnd else current.draftEndMs,
                    statusMessage = "Added \"$cleanName\" to queue"
                )
            }
            refreshClipThumbnail(newClip.id, source.uri, startMs)
        }
    }

    fun cancelEditingClip() {
        _uiState.update { current ->
            current.copy(
                editingClipId = null,
                draftName = "Clip ${current.clipQueue.size + 1}"
            )
        }
    }

    fun loadClipForEditing(clip: ClipItem, autoPlay: Boolean = true) {
        _uiState.update { state ->
            state.copy(
                editingClipId = clip.id,
                draftName = clip.name,
                draftStartMs = clip.startMs,
                draftEndMs = clip.endMs,
                draftFraming = clip.framing,
                loopActiveRange = true
            )
        }
        seekTo(clip.startMs)
        if (autoPlay) {
            player.play()
        }
    }

    fun renameClip(clipId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        _uiState.update { state ->
            state.copy(
                clipQueue = state.clipQueue.map {
                    if (it.id == clipId) it.copy(name = trimmed) else it
                },
                draftName = if (state.editingClipId == clipId) trimmed else state.draftName
            )
        }
    }

    fun deleteClip(clipId: String) {
        _uiState.update { state ->
            val updated = state.clipQueue.filterNot { it.id == clipId }
            val wasEditing = state.editingClipId == clipId
            state.copy(
                clipQueue = updated,
                editingClipId = if (wasEditing) null else state.editingClipId,
                draftName = if (wasEditing) "Clip ${updated.size + 1}" else state.draftName
            )
        }
    }

    private fun refreshClipThumbnail(clipId: String, uri: Uri, timeMs: Long) {
        viewModelScope.launch {
            val bmp = VideoFrameExtractor.extractSingleThumbnail(getApplication(), uri, timeMs)
            if (bmp != null) {
                _uiState.update { state ->
                    state.copy(
                        clipQueue = state.clipQueue.map {
                            if (it.id == clipId) it.copy(thumbnail = bmp) else it
                        }
                    )
                }
            }
        }
    }

    fun exportAllClips() {
        val state = _uiState.value
        val source = state.source ?: return
        val clipsToExport = if (state.clipQueue.isNotEmpty()) {
            state.clipQueue
        } else if (state.isDraftValid) {
            listOf(
                ClipItem(
                    name = state.draftName.trim().ifBlank { "Clip 1" },
                    startMs = state.draftStartMs,
                    endMs = state.draftEndMs,
                    framing = state.draftFraming
                )
            )
        } else {
            return
        }
        startBatchExport(source.uri, clipsToExport)
    }

    fun exportSingleClip(clip: ClipItem) {
        val source = _uiState.value.source ?: return
        startBatchExport(source.uri, listOf(clip))
    }

    private fun startBatchExport(sourceUri: Uri, clips: List<ClipItem>) {
        if (_uiState.value.isExporting || clips.isEmpty()) return
        pausePlayback()

        val initialJobs = clips.map { ClipExportJob(clipId = it.id, clipName = it.name) }
        _uiState.update {
            it.copy(
                showExportSheet = true,
                isExporting = true,
                exportJobs = initialJobs,
                overallExportProgress = 0f
            )
        }

        exportJob = viewModelScope.launch {
            val total = clips.size
            for ((index, clip) in clips.withIndex()) {
                if (!isActive) break
                updateJobStatus(clip.id, ClipExportStatus.Processing(0), index, total, 0)
                try {
                    val result = exporter.exportClip(sourceUri, clip) { pct ->
                        updateJobStatus(clip.id, ClipExportStatus.Processing(pct), index, total, pct)
                    }
                    updateJobStatus(
                        clip.id,
                        ClipExportStatus.Completed(result.uri, result.fileName, result.sizeBytes),
                        index,
                        total,
                        100
                    )
                } catch (ce: CancellationException) {
                    updateJobStatus(
                        clip.id,
                        ClipExportStatus.Failed("Cancelled"),
                        index,
                        total,
                        0
                    )
                    throw ce
                } catch (e: Exception) {
                    updateJobStatus(
                        clip.id,
                        ClipExportStatus.Failed(e.localizedMessage ?: "Export failed"),
                        index,
                        total,
                        0
                    )
                }
            }
            _uiState.update { it.copy(isExporting = false) }
        }
    }

    private fun updateJobStatus(
        clipId: String,
        status: ClipExportStatus,
        index: Int,
        total: Int,
        currentPct: Int
    ) {
        _uiState.update { state ->
            val updated = state.exportJobs.map { job ->
                if (job.clipId == clipId) job.copy(status = status) else job
            }
            val overall = ((index + currentPct / 100f) / total.toFloat()).coerceIn(0f, 1f)
            state.copy(exportJobs = updated, overallExportProgress = overall)
        }
    }

    fun cancelExport() {
        exporter.cancelActiveExport()
        exportJob?.cancel()
        _uiState.update { state ->
            val updated = state.exportJobs.map { job ->
                if (job.status is ClipExportStatus.Pending || job.status is ClipExportStatus.Processing) {
                    job.copy(status = ClipExportStatus.Failed("Cancelled by user"))
                } else job
            }
            state.copy(isExporting = false, exportJobs = updated)
        }
    }

    fun dismissExportSheet() {
        if (!_uiState.value.isExporting) {
            _uiState.update { it.copy(showExportSheet = false) }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        playbackPollJob?.cancel()
        exportJob?.cancel()
        exporter.cancelActiveExport()
        player.removeListener(playerListener)
        player.release()
    }
}

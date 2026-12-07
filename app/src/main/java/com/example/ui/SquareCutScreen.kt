package com.example.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.model.VideoSource
import com.example.ui.components.ClipQueueSection
import com.example.ui.components.ExportProgressSheet
import com.example.ui.components.SquarePreviewCanvas
import com.example.ui.components.TimelineScrubber
import com.example.ui.components.TrimAndFramingPanel
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GraphiteCard
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SquareCutScreen(
    viewModel: SquareCutViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }

    // Pause video when app goes to background
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                viewModel.pausePlayback()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    // Zero-permission Photo Picker for video selection
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importVideo(uri)
        }
    }

    // SAF Document picker fallback for files outside Photo Picker
    val fileBrowserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.importVideo(uri)
        }
    }

    val launchGalleryPicker = {
        videoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
        )
    }
    val launchFileBrowser = {
        fileBrowserLauncher.launch(arrayOf("video/*"))
    }

    Scaffold(
        containerColor = ObsidianBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ObsidianBg,
                    titleContentColor = TextPrimary
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(SignalAmber)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CropSquare,
                                contentDescription = null,
                                tint = ObsidianBg,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                            state.source?.let { src ->
                                Text(
                                    text = "${src.displayName} • ${src.displayWidth}x${src.displayHeight}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = launchFileBrowser,
                        modifier = Modifier.testTag("browse_files_top_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = "Browse video files",
                            tint = TextSecondary
                        )
                    }
                    Surface(
                        onClick = launchGalleryPicker,
                        color = GraphiteElevated,
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .testTag("import_video_top_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VideoLibrary,
                                contentDescription = null,
                                tint = SignalAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (state.source == null) "Import" else "Change",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (state.source != null) {
                ExportBottomBar(
                    queueCount = state.clipQueue.size,
                    canExportCurrent = state.isDraftValid,
                    isExporting = state.isExporting,
                    onExportAll = { viewModel.exportAllClips() }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                state.isLoadingVideo -> {
                    Column(
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        CircularProgressIndicator(color = SignalAmber)
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Loading video & extracting frames...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }

                state.source == null -> {
                    EmptyStudioLanding(
                        loadError = state.loadError,
                        onPickFromGallery = launchGalleryPicker,
                        onBrowseFiles = launchFileBrowser
                    )
                }

                else -> {
                    val source = state.source!!
                    EditorWorkspace(
                        state = state,
                        source = source,
                        viewModel = viewModel
                    )
                }
            }
        }
    }

    if (state.showExportSheet) {
        ExportProgressSheet(
            jobs = state.exportJobs,
            isExporting = state.isExporting,
            overallProgress = state.overallExportProgress,
            onCancelExport = { viewModel.cancelExport() },
            onDismiss = { viewModel.dismissExportSheet() }
        )
    }
}

@Composable
private fun EditorWorkspace(
    state: SquareCutUiState,
    source: VideoSource,
    viewModel: SquareCutViewModel
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 720.dp

        if (isExpanded) {
            // Adaptive Tablet / Landscape Two-Pane Studio Layout
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                ) {
                    SquarePreviewCanvas(
                        player = viewModel.player,
                        source = source,
                        framing = state.draftFraming,
                        filmstrip = state.filmstrip,
                        currentPositionMs = state.currentPositionMs,
                        isPlaying = state.isPlaying,
                        onTogglePlayPause = { viewModel.togglePlayPause() },
                        onTransformCrop = { z, dx, dy -> viewModel.updateCropTransform(z, dx, dy) },
                        onResetCrop = { viewModel.resetCropFraming() },
                        modifier = Modifier.widthIn(max = 440.dp)
                    )
                    TimelineScrubber(
                        durationMs = source.durationMs,
                        currentPositionMs = state.currentPositionMs,
                        draftStartMs = state.draftStartMs,
                        draftEndMs = state.draftEndMs,
                        isDraftValid = state.isDraftValid,
                        queuedClips = state.clipQueue,
                        filmstrip = state.filmstrip,
                        isPlaying = state.isPlaying,
                        loopActiveRange = state.loopActiveRange,
                        onSeekTo = { viewModel.seekTo(it) },
                        onTogglePlayPause = { viewModel.togglePlayPause() },
                        onToggleLoop = { viewModel.toggleLoopActiveRange() }
                    )
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                ) {
                    TrimAndFramingPanel(
                        draftName = state.draftName,
                        draftStartMs = state.draftStartMs,
                        draftEndMs = state.draftEndMs,
                        videoDurationMs = source.durationMs,
                        validationError = state.validationError,
                        isDraftValid = state.isDraftValid,
                        isEditingExisting = state.editingClipId != null,
                        framing = state.draftFraming,
                        onNameChange = { viewModel.updateDraftName(it) },
                        onSetStartHere = { viewModel.setStartToPlayhead() },
                        onSetEndHere = { viewModel.setEndToPlayhead() },
                        onNudgeStart = { viewModel.nudgeStart(it) },
                        onNudgeEnd = { viewModel.nudgeEnd(it) },
                        onSetStartDirect = { viewModel.setStartDirect(it) },
                        onSetEndDirect = { viewModel.setEndDirect(it) },
                        onSelectFramingMode = { viewModel.setFramingMode(it) },
                        onSelectPadColor = { viewModel.setPadColor(it) },
                        onZoomChange = { viewModel.setZoomDirect(it) },
                        onResetCrop = { viewModel.resetCropFraming() },
                        onAddOrUpdateClip = { saveAsNew -> viewModel.addOrUpdateClipInQueue(saveAsNew) },
                        onCancelEditing = { viewModel.cancelEditingClip() }
                    )
                    ClipQueueSection(
                        clips = state.clipQueue,
                        editingClipId = state.editingClipId,
                        onPreviewEditClip = { viewModel.loadClipForEditing(it, autoPlay = true) },
                        onRenameClip = { id, name -> viewModel.renameClip(id, name) },
                        onExportSingleClip = { viewModel.exportSingleClip(it) },
                        onDeleteClip = { viewModel.deleteClip(it) }
                    )
                    Spacer(Modifier.height(16.dp))
                }
            }
        } else {
            // Compact Portrait Handheld Studio Layout
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                SquarePreviewCanvas(
                    player = viewModel.player,
                    source = source,
                    framing = state.draftFraming,
                    filmstrip = state.filmstrip,
                    currentPositionMs = state.currentPositionMs,
                    isPlaying = state.isPlaying,
                    onTogglePlayPause = { viewModel.togglePlayPause() },
                    onTransformCrop = { z, dx, dy -> viewModel.updateCropTransform(z, dx, dy) },
                    onResetCrop = { viewModel.resetCropFraming() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp)
                )

                TimelineScrubber(
                    durationMs = source.durationMs,
                    currentPositionMs = state.currentPositionMs,
                    draftStartMs = state.draftStartMs,
                    draftEndMs = state.draftEndMs,
                    isDraftValid = state.isDraftValid,
                    queuedClips = state.clipQueue,
                    filmstrip = state.filmstrip,
                    isPlaying = state.isPlaying,
                    loopActiveRange = state.loopActiveRange,
                    onSeekTo = { viewModel.seekTo(it) },
                    onTogglePlayPause = { viewModel.togglePlayPause() },
                    onToggleLoop = { viewModel.toggleLoopActiveRange() }
                )

                TrimAndFramingPanel(
                    draftName = state.draftName,
                    draftStartMs = state.draftStartMs,
                    draftEndMs = state.draftEndMs,
                    videoDurationMs = source.durationMs,
                    validationError = state.validationError,
                    isDraftValid = state.isDraftValid,
                    isEditingExisting = state.editingClipId != null,
                    framing = state.draftFraming,
                    onNameChange = { viewModel.updateDraftName(it) },
                    onSetStartHere = { viewModel.setStartToPlayhead() },
                    onSetEndHere = { viewModel.setEndToPlayhead() },
                    onNudgeStart = { viewModel.nudgeStart(it) },
                    onNudgeEnd = { viewModel.nudgeEnd(it) },
                    onSetStartDirect = { viewModel.setStartDirect(it) },
                    onSetEndDirect = { viewModel.setEndDirect(it) },
                    onSelectFramingMode = { viewModel.setFramingMode(it) },
                    onSelectPadColor = { viewModel.setPadColor(it) },
                    onZoomChange = { viewModel.setZoomDirect(it) },
                    onResetCrop = { viewModel.resetCropFraming() },
                    onAddOrUpdateClip = { saveAsNew -> viewModel.addOrUpdateClipInQueue(saveAsNew) },
                    onCancelEditing = { viewModel.cancelEditingClip() }
                )

                ClipQueueSection(
                    clips = state.clipQueue,
                    editingClipId = state.editingClipId,
                    onPreviewEditClip = { viewModel.loadClipForEditing(it, autoPlay = true) },
                    onRenameClip = { id, name -> viewModel.renameClip(id, name) },
                    onExportSingleClip = { viewModel.exportSingleClip(it) },
                    onDeleteClip = { viewModel.deleteClip(it) }
                )

                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun ExportBottomBar(
    queueCount: Int,
    canExportCurrent: Boolean,
    isExporting: Boolean,
    onExportAll: () -> Unit
) {
    val enabled = !isExporting && (queueCount > 0 || canExportCurrent)
    val label = when {
        queueCount > 1 -> "Cut & Export All ($queueCount Clips)"
        queueCount == 1 -> "Cut & Export 1 Queued Clip"
        else -> "Cut & Export Active Selection"
    }

    Surface(
        color = GraphiteSurface,
        tonalElevation = 6.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, HairlineBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Button(
                onClick = onExportAll,
                enabled = enabled,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SignalAmber,
                    contentColor = ObsidianBg,
                    disabledContainerColor = GraphiteCard,
                    disabledContentColor = TextMuted
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .align(Alignment.Center)
                    .height(50.dp)
                    .testTag("export_all_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.FileDownload,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }
    }
}

@Composable
private fun EmptyStudioLanding(
    loadError: String?,
    onPickFromGallery: () -> Unit,
    onBrowseFiles: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Surface(
            color = GraphiteSurface,
            shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, HairlineBorder),
            modifier = Modifier.widthIn(max = 520.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.padding(18.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_empty_studio),
                    contentDescription = "SquareCut video studio illustration",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.empty_studio_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = stringResource(R.string.empty_studio_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }

                // Feature quick-highlights
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FeaturePill("Multi-Range", modifier = Modifier.weight(1f))
                    FeaturePill("1:1 Crop / Pad", modifier = Modifier.weight(1f))
                    FeaturePill("Batch MP4", modifier = Modifier.weight(1f))
                }

                if (loadError != null) {
                    Surface(
                        color = CrimsonContainer,
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CrimsonError.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = loadError,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Button(
                    onClick = onPickFromGallery,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SignalAmber,
                        contentColor = ObsidianBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("empty_import_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VideoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_pick_video),
                        style = MaterialTheme.typography.titleSmall
                    )
                }

                OutlinedButton(
                    onClick = onBrowseFiles,
                    border = androidx.compose.foundation.BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("empty_browse_files_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_browse_files),
                        color = TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun FeaturePill(text: String, modifier: Modifier = Modifier) {
    Surface(
        color = GraphiteElevated,
        shape = RoundedCornerShape(8.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, HairlineBorder),
        modifier = modifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = ElectricCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

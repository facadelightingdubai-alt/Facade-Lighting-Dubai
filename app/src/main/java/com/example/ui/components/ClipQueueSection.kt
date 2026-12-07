package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ClipItem
import com.example.model.TimecodeUtils
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricCyanContainer
import com.example.ui.theme.GraphiteCard
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalAmberContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TimecodeTextStyle

@Composable
fun ClipQueueSection(
    clips: List<ClipItem>,
    editingClipId: String?,
    onPreviewEditClip: (ClipItem) -> Unit,
    onRenameClip: (String, String) -> Unit,
    onExportSingleClip: (ClipItem) -> Unit,
    onDeleteClip: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var renamingClip by remember { mutableStateOf<ClipItem?>(null) }

    Surface(
        color = GraphiteSurface,
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, HairlineBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Clip Queue (${clips.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                if (clips.isNotEmpty()) {
                    Text(
                        text = "Tap to preview & edit",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            if (clips.isEmpty()) {
                Surface(
                    color = GraphiteElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, HairlineBorder.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(28.dp)
                        )
                        Column {
                            Text(
                                text = "No clips queued yet",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = "Set Start/End points above and tap Add Clip, or export the active selection directly.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    clips.forEach { clip ->
                        val isEditing = clip.id == editingClipId
                        ClipQueueCard(
                            clip = clip,
                            isEditing = isEditing,
                            onPreview = { onPreviewEditClip(clip) },
                            onRename = { renamingClip = clip },
                            onExportSingle = { onExportSingleClip(clip) },
                            onDelete = { onDeleteClip(clip.id) }
                        )
                    }
                }
            }
        }
    }

    renamingClip?.let { clip ->
        RenameClipDialog(
            initialName = clip.name,
            onDismiss = { renamingClip = null },
            onConfirm = { newName ->
                onRenameClip(clip.id, newName)
                renamingClip = null
            }
        )
    }
}

@Composable
private fun ClipQueueCard(
    clip: ClipItem,
    isEditing: Boolean,
    onPreview: () -> Unit,
    onRename: () -> Unit,
    onExportSingle: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        onClick = onPreview,
        color = if (isEditing) SignalAmberContainer.copy(alpha = 0.45f) else GraphiteElevated,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(
            width = if (isEditing) 1.5.dp else 1.dp,
            color = if (isEditing) SignalAmber else HairlineBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("clip_item_card_${clip.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(10.dp)
        ) {
            // 1:1 thumbnail badge
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(GraphiteCard)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(8.dp))
            ) {
                if (clip.thumbnail != null) {
                    Image(
                        bitmap = clip.thumbnail.asImageBitmap(),
                        contentDescription = clip.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianBg.copy(alpha = 0.72f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Preview clip",
                        tint = TextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = clip.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        color = ElectricCyanContainer,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = clip.framing.summaryLabel(),
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = "${TimecodeUtils.formatMmSsMs(clip.startMs)} → ${TimecodeUtils.formatMmSsMs(clip.endMs)}",
                    style = TimecodeTextStyle.copy(fontSize = 11.sp),
                    color = TextSecondary
                )
                Text(
                    text = "Duration ${TimecodeUtils.formatMmSsMs(clip.durationMs)}",
                    style = TimecodeTextStyle.copy(fontSize = 10.sp),
                    color = SignalAmber
                )
            }

            // Action icon buttons (48dp touch targets)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onRename,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DriveFileRenameOutline,
                        contentDescription = "Rename ${clip.name}",
                        tint = TextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = onExportSingle,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("export_single_${clip.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileDownload,
                        contentDescription = "Export ${clip.name}",
                        tint = SignalAmber,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("delete_clip_${clip.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete ${clip.name}",
                        tint = CrimsonError,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RenameClipDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GraphiteSurface,
        title = { Text("Rename Clip", style = MaterialTheme.typography.titleLarge, color = TextPrimary) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("Clip Name") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SignalAmber,
                    unfocusedBorderColor = HairlineBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name) },
                enabled = name.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = SignalAmber, contentColor = ObsidianBg)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

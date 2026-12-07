package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ClipExportJob
import com.example.model.ClipExportStatus
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GraphiteCard
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportProgressSheet(
    jobs: List<ClipExportJob>,
    isExporting: Boolean,
    overallProgress: Float,
    onCancelExport: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = { if (!isExporting) onDismiss() },
        sheetState = sheetState,
        containerColor = GraphiteSurface,
        contentColor = TextPrimary
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp)
        ) {
            val completedCount = jobs.count { it.status is ClipExportStatus.Completed }
            val overallPct = (overallProgress * 100).toInt().coerceIn(0, 100)

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text(
                        text = if (isExporting) "Rendering 1:1 Clips..." else "Export Summary",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "$completedCount of ${jobs.size} saved to Movies/SquareCut",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Text(
                    text = "$overallPct%",
                    style = MaterialTheme.typography.titleLarge,
                    color = if (isExporting) SignalAmber else EmeraldSuccess
                )
            }

            LinearProgressIndicator(
                progress = { overallProgress.coerceIn(0f, 1f) },
                color = if (isExporting) SignalAmber else EmeraldSuccess,
                trackColor = GraphiteCard,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
            )

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
            ) {
                items(jobs, key = { it.clipId }) { job ->
                    ExportJobRow(
                        job = job,
                        onOpen = { uri -> openVideoUri(context, uri) },
                        onShare = { uri -> shareVideoUri(context, uri, job.clipName) }
                    )
                }
            }

            if (isExporting) {
                OutlinedButton(
                    onClick = onCancelExport,
                    border = androidx.compose.foundation.BorderStroke(1.dp, CrimsonError),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("cancel_export_button")
                ) {
                    Text("Cancel Export", color = CrimsonError)
                }
            } else {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SignalAmber,
                        contentColor = ObsidianBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("close_export_sheet_button")
                ) {
                    Text("Done")
                }
            }
        }
    }
}

@Composable
private fun ExportJobRow(
    job: ClipExportJob,
    onOpen: (Uri) -> Unit,
    onShare: (Uri) -> Unit
) {
    Surface(
        color = GraphiteElevated,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, HairlineBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                when (val status = job.status) {
                    is ClipExportStatus.Pending -> {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = "Queued",
                            tint = TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    is ClipExportStatus.Processing -> {
                        Text(
                            text = "${status.progressPercent}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = SignalAmber
                        )
                    }
                    is ClipExportStatus.Completed -> {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Saved",
                            tint = EmeraldSuccess,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    is ClipExportStatus.Failed -> {
                        Icon(
                            imageVector = Icons.Rounded.Error,
                            contentDescription = "Failed",
                            tint = CrimsonError,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = job.clipName,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    when (val status = job.status) {
                        is ClipExportStatus.Pending -> Text(
                            text = "Queued",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                        is ClipExportStatus.Processing -> Text(
                            text = "Encoding 1:1 MP4 (${status.progressPercent}%)",
                            style = MaterialTheme.typography.bodySmall,
                            color = SignalAmber
                        )
                        is ClipExportStatus.Completed -> {
                            val mb = status.sizeBytes / (1024f * 1024f)
                            Text(
                                text = "${status.fileName} • ${String.format(Locale.US, "%.1f MB", mb)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldSuccess,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        is ClipExportStatus.Failed -> Text(
                            text = status.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonError,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (job.status is ClipExportStatus.Processing) {
                LinearProgressIndicator(
                    progress = { (job.status.progressPercent / 100f).coerceIn(0f, 1f) },
                    color = SignalAmber,
                    trackColor = GraphiteCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                )
            }

            if (job.status is ClipExportStatus.Completed) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilledTonalButton(
                        onClick = { onOpen(job.status.outputUri) },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = EmeraldContainer,
                            contentColor = EmeraldSuccess
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Open")
                    }
                    FilledTonalButton(
                        onClick = { onShare(job.status.outputUri) },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = GraphiteCard,
                            contentColor = ElectricCyan
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Share")
                    }
                }
            }
        }
    }
}

private fun openVideoUri(context: Context, uri: Uri) {
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "video/mp4")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "Open 1:1 Clip"))
    }
}

private fun shareVideoUri(context: Context, uri: Uri, title: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, title)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "Share $title"))
    }
}

package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ClipItem
import com.example.model.TimecodeUtils
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GraphiteCard
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalAmberContainer
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TimecodeTextStyle

@Composable
fun TimelineScrubber(
    durationMs: Long,
    currentPositionMs: Long,
    draftStartMs: Long,
    draftEndMs: Long,
    isDraftValid: Boolean,
    queuedClips: List<ClipItem>,
    filmstrip: List<Bitmap>,
    isPlaying: Boolean,
    loopActiveRange: Boolean,
    onSeekTo: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onToggleLoop: () -> Unit,
    modifier: Modifier = Modifier
) {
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
            // Transport & Timecode Readout Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = onTogglePlayPause,
                        color = SignalAmber,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("timeline_play_pause_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = ObsidianBg,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Column {
                        Text(
                            text = TimecodeUtils.formatMmSsMs(currentPositionMs),
                            style = TimecodeTextStyle.copy(fontSize = 18.sp),
                            color = TextPrimary,
                            modifier = Modifier.testTag("playhead_timecode_text")
                        )
                        Text(
                            text = "/ ${TimecodeUtils.formatMmSsMs(durationMs)}",
                            style = TimecodeTextStyle.copy(fontSize = 11.sp),
                            color = TextSecondary
                        )
                    }
                }

                FilterChip(
                    selected = loopActiveRange,
                    onClick = onToggleLoop,
                    label = {
                        Text(
                            text = "Loop Clip",
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Repeat,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SignalAmberContainer,
                        selectedLabelColor = SignalAmber,
                        selectedLeadingIconColor = SignalAmber,
                        containerColor = GraphiteElevated,
                        labelColor = TextSecondary,
                        iconColor = TextSecondary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = loopActiveRange,
                        borderColor = HairlineBorder,
                        selectedBorderColor = SignalAmber
                    ),
                    modifier = Modifier.testTag("loop_clip_chip")
                )
            }

            // Filmstrip + Active Range Bracket + Scrubbable Playhead
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(GraphiteCard)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
                    .pointerInput(durationMs) {
                        detectTapGestures { offset ->
                            if (durationMs > 0L && size.width > 0) {
                                val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                onSeekTo((frac * durationMs).toLong())
                            }
                        }
                    }
                    .pointerInput(durationMs) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            if (durationMs > 0L && size.width > 0) {
                                val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                onSeekTo((frac * durationMs).toLong())
                            }
                        }
                    }
                    .testTag("timeline_scrubber_track")
            ) {
                // Filmstrip frames
                if (filmstrip.isNotEmpty()) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        filmstrip.forEach { bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }
                }

                // Queued clip ranges, active trim highlight, and playhead needle
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (durationMs <= 0L) return@Canvas
                    val total = durationMs.toFloat()

                    // Subtle bottom bars for queued clips
                    queuedClips.forEach { clip ->
                        val qStart = (clip.startMs / total).coerceIn(0f, 1f) * size.width
                        val qEnd = (clip.endMs / total).coerceIn(0f, 1f) * size.width
                        if (qEnd > qStart) {
                            drawRect(
                                color = ElectricCyan.copy(alpha = 0.55f),
                                topLeft = Offset(qStart, size.height - 5.dp.toPx()),
                                size = Size((qEnd - qStart).coerceAtLeast(2.dp.toPx()), 5.dp.toPx())
                            )
                        }
                    }

                    // Active draft clip highlight region
                    if (isDraftValid) {
                        val startX = (draftStartMs / total).coerceIn(0f, 1f) * size.width
                        val endX = (draftEndMs / total).coerceIn(0f, 1f) * size.width

                        // Dim regions outside active clip
                        if (startX > 0f) {
                            drawRect(
                                color = Color.Black.copy(alpha = 0.62f),
                                topLeft = Offset.Zero,
                                size = Size(startX, size.height)
                            )
                        }
                        if (endX < size.width) {
                            drawRect(
                                color = Color.Black.copy(alpha = 0.62f),
                                topLeft = Offset(endX, 0f),
                                size = Size(size.width - endX, size.height)
                            )
                        }

                        // Amber bracket border
                        val boxWidth = (endX - startX).coerceAtLeast(3.dp.toPx())
                        drawRoundRect(
                            color = SignalAmber,
                            topLeft = Offset(startX, 1.dp.toPx()),
                            size = Size(boxWidth, size.height - 2.dp.toPx()),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                            style = Stroke(width = 2.5.dp.toPx())
                        )

                        // Thick In/Out handle bars
                        val handleW = 5.dp.toPx()
                        drawRect(
                            color = SignalAmber,
                            topLeft = Offset(startX, 0f),
                            size = Size(handleW, size.height)
                        )
                        drawRect(
                            color = SignalAmber,
                            topLeft = Offset((endX - handleW).coerceAtLeast(startX), 0f),
                            size = Size(handleW, size.height)
                        )
                    }

                    // Playhead needle
                    val playX = (currentPositionMs / total).coerceIn(0f, 1f) * size.width
                    drawLine(
                        color = Color.White,
                        start = Offset(playX, 0f),
                        end = Offset(playX, size.height),
                        strokeWidth = 2.5.dp.toPx()
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 5.dp.toPx(),
                        center = Offset(playX, 6.dp.toPx())
                    )
                    drawCircle(
                        color = SignalAmber,
                        radius = 3.dp.toPx(),
                        center = Offset(playX, 6.dp.toPx())
                    )
                }
            }
        }
    }
}

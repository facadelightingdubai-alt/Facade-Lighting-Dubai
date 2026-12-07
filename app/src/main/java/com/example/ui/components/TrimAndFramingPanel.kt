package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.FramingConfig
import com.example.model.FramingMode
import com.example.model.PadColorPreset
import com.example.model.TimecodeUtils
import com.example.ui.theme.CrimsonContainer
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
import java.util.Locale

@Composable
fun TrimAndFramingPanel(
    draftName: String,
    draftStartMs: Long,
    draftEndMs: Long,
    videoDurationMs: Long,
    validationError: String?,
    isDraftValid: Boolean,
    isEditingExisting: Boolean,
    framing: FramingConfig,
    onNameChange: (String) -> Unit,
    onSetStartHere: () -> Unit,
    onSetEndHere: () -> Unit,
    onNudgeStart: (Long) -> Unit,
    onNudgeEnd: (Long) -> Unit,
    onSetStartDirect: (Long) -> Unit,
    onSetEndDirect: (Long) -> Unit,
    onSelectFramingMode: (FramingMode) -> Unit,
    onSelectPadColor: (PadColorPreset) -> Unit,
    onZoomChange: (Float) -> Unit,
    onResetCrop: () -> Unit,
    onAddOrUpdateClip: (saveAsNew: Boolean) -> Unit,
    onCancelEditing: () -> Unit,
    modifier: Modifier = Modifier
) {
    var editingTarget by remember { mutableStateOf<TimecodeEditTarget?>(null) }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        // 1. Start & End Trim Controls
        Surface(
            color = GraphiteSurface,
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, HairlineBorder)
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
                        text = "Clip Range",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    val clipDuration = (draftEndMs - draftStartMs).coerceAtLeast(0L)
                    Surface(
                        color = if (isDraftValid) SignalAmberContainer else CrimsonContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (isDraftValid) {
                                "Len ${TimecodeUtils.formatMmSsMs(clipDuration)}"
                            } else "Invalid Range",
                            style = TimecodeTextStyle.copy(fontSize = 11.sp),
                            color = if (isDraftValid) SignalAmber else CrimsonError,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    BoundaryTrimCard(
                        label = "START (IN)",
                        timeMs = draftStartMs,
                        setButtonText = "Set Start",
                        setButtonTag = "set_start_button",
                        timeButtonTag = "edit_start_time_button",
                        onSetHere = onSetStartHere,
                        onNudge = onNudgeStart,
                        onOpenDirectEdit = { editingTarget = TimecodeEditTarget.START },
                        modifier = Modifier.weight(1f)
                    )
                    BoundaryTrimCard(
                        label = "END (OUT)",
                        timeMs = draftEndMs,
                        setButtonText = "Set End",
                        setButtonTag = "set_end_button",
                        timeButtonTag = "edit_end_time_button",
                        onSetHere = onSetEndHere,
                        onNudge = onNudgeEnd,
                        onOpenDirectEdit = { editingTarget = TimecodeEditTarget.END },
                        modifier = Modifier.weight(1f)
                    )
                }

                AnimatedVisibility(visible = validationError != null) {
                    Surface(
                        color = CrimsonContainer,
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CrimsonError.copy(alpha = 0.6f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = CrimsonError,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = validationError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }
        }

        // 2. 1:1 Square Framing Mode Selector
        Surface(
            color = GraphiteSurface,
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, HairlineBorder)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                Text(
                    text = "1:1 Square Framing",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FramingModeButton(
                        label = "Crop",
                        icon = Icons.Rounded.Crop,
                        selected = framing.mode == FramingMode.CROP_PAN_ZOOM,
                        onClick = { onSelectFramingMode(FramingMode.CROP_PAN_ZOOM) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mode_crop_button")
                    )
                    FramingModeButton(
                        label = "Fit • Blur",
                        icon = Icons.Rounded.BlurOn,
                        selected = framing.mode == FramingMode.FIT_BLUR,
                        onClick = { onSelectFramingMode(FramingMode.FIT_BLUR) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mode_fit_blur_button")
                    )
                    FramingModeButton(
                        label = "Fit • Solid",
                        icon = Icons.Rounded.FitScreen,
                        selected = framing.mode == FramingMode.FIT_SOLID,
                        onClick = { onSelectFramingMode(FramingMode.FIT_SOLID) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mode_fit_solid_button")
                    )
                }

                when (framing.mode) {
                    FramingMode.CROP_PAN_ZOOM -> {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Zoom ${String.format(Locale.US, "%.2fx", framing.zoom)} • Drag canvas to pan",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                                TextButton(
                                    onClick = onResetCrop,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "Reset",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ElectricCyan
                                    )
                                }
                            }
                            Slider(
                                value = framing.zoom,
                                onValueChange = onZoomChange,
                                valueRange = 1.0f..4.0f,
                                colors = SliderDefaults.colors(
                                    thumbColor = SignalAmber,
                                    activeTrackColor = SignalAmber,
                                    inactiveTrackColor = GraphiteCard
                                ),
                                modifier = Modifier.testTag("crop_zoom_slider")
                            )
                        }
                    }

                    FramingMode.FIT_SOLID -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Pad Color:",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            PadColorPreset.entries.forEach { preset ->
                                val isSelected = framing.padColor == preset
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(preset.color)
                                        .border(
                                            width = if (isSelected) 2.5.dp else 1.dp,
                                            color = if (isSelected) SignalAmber else HairlineBorder,
                                            shape = CircleShape
                                        )
                                        .clickable { onSelectPadColor(preset) }
                                        .testTag("pad_color_${preset.name.lowercase()}")
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = preset.label,
                                            tint = if (preset == PadColorPreset.IVORY) ObsidianBg else TextPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    FramingMode.FIT_BLUR -> {
                        Text(
                            text = "Full frame stays centered inside 1:1 with a blurred video backdrop.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // 3. Clip Label + Add/Update Queue CTA
        Surface(
            color = GraphiteSurface,
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, HairlineBorder)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = onNameChange,
                    label = { Text("Clip Label") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SignalAmber,
                        unfocusedBorderColor = HairlineBorder,
                        focusedLabelColor = SignalAmber,
                        unfocusedLabelColor = TextSecondary,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clip_name_input")
                )

                if (isEditingExisting) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = onCancelEditing,
                            border = androidx.compose.foundation.BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Cancel")
                        }
                        FilledTonalButton(
                            onClick = { onAddOrUpdateClip(true) },
                            enabled = isDraftValid,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = GraphiteElevated,
                                contentColor = ElectricCyan
                            ),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Save New")
                        }
                        Button(
                            onClick = { onAddOrUpdateClip(false) },
                            enabled = isDraftValid,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SignalAmber,
                                contentColor = ObsidianBg
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("update_clip_button")
                        ) {
                            Text("Update Clip")
                        }
                    }
                } else {
                    Button(
                        onClick = { onAddOrUpdateClip(false) },
                        enabled = isDraftValid,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SignalAmber,
                            contentColor = ObsidianBg,
                            disabledContainerColor = GraphiteCard,
                            disabledContentColor = TextMuted
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("add_clip_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Add Clip to Queue")
                    }
                }
            }
        }
    }

    editingTarget?.let { target ->
        val initialMs = if (target == TimecodeEditTarget.START) draftStartMs else draftEndMs
        TimecodeInputDialog(
            title = if (target == TimecodeEditTarget.START) "Edit Start Time" else "Edit End Time",
            initialMs = initialMs,
            maxDurationMs = videoDurationMs,
            onDismiss = { editingTarget = null },
            onConfirm = { newMs ->
                if (target == TimecodeEditTarget.START) onSetStartDirect(newMs) else onSetEndDirect(newMs)
                editingTarget = null
            }
        )
    }
}

private enum class TimecodeEditTarget { START, END }

@Composable
private fun BoundaryTrimCard(
    label: String,
    timeMs: Long,
    setButtonText: String,
    setButtonTag: String,
    timeButtonTag: String,
    onSetHere: () -> Unit,
    onNudge: (Long) -> Unit,
    onOpenDirectEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = GraphiteElevated,
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, HairlineBorder),
        modifier = modifier
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )

            // Tappable MM:SS.ms readout
            Surface(
                onClick = onOpenDirectEdit,
                color = ObsidianBg,
                shape = RoundedCornerShape(8.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(timeButtonTag)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = TimecodeUtils.formatMmSsMs(timeMs),
                        style = TimecodeTextStyle.copy(fontSize = 15.sp),
                        color = TextPrimary
                    )
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit timestamp",
                        tint = TextMuted,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            // Set to Playhead
            FilledTonalButton(
                onClick = onSetHere,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = SignalAmberContainer,
                    contentColor = SignalAmber
                ),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .testTag(setButtonTag)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MyLocation,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = setButtonText,
                    style = MaterialTheme.typography.labelLarge
                )
            }

            // Fine nudge buttons: -1s, -0.1s, +0.1s, +1s
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                NudgeChip(text = "-1s", onClick = { onNudge(-1000L) }, modifier = Modifier.weight(1f))
                NudgeChip(text = "-.1", onClick = { onNudge(-100L) }, modifier = Modifier.weight(1f))
                NudgeChip(text = "+.1", onClick = { onNudge(100L) }, modifier = Modifier.weight(1f))
                NudgeChip(text = "+1s", onClick = { onNudge(1000L) }, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun NudgeChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = GraphiteCard,
        shape = RoundedCornerShape(6.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, HairlineBorder),
        modifier = modifier.height(34.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Clip
            )
        }
    }
}

@Composable
private fun FramingModeButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = if (selected) ElectricCyanContainer else GraphiteElevated,
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = if (selected) ElectricCyan else HairlineBorder
        ),
        modifier = modifier.height(48.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) ElectricCyan else TextSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) ElectricCyan else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TimecodeInputDialog(
    title: String,
    initialMs: Long,
    maxDurationMs: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    var text by remember { mutableStateOf(TimecodeUtils.formatMmSsMs(initialMs)) }
    val parsed = TimecodeUtils.parseTimecodeToMs(text)
    val errorText = when {
        parsed == null -> "Use MM:SS.ms (e.g. 00:12.50) or seconds (12.5)"
        parsed > maxDurationMs -> "Must be <= ${TimecodeUtils.formatMmSsMs(maxDurationMs)}"
        else -> null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GraphiteSurface,
        title = {
            Text(text = title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Enter timestamp (MM:SS.ms or seconds). Max: ${TimecodeUtils.formatMmSsMs(maxDurationMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    isError = errorText != null,
                    textStyle = TimecodeTextStyle.copy(fontSize = 18.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SignalAmber,
                        unfocusedBorderColor = HairlineBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorText != null) {
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonError
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (parsed != null && errorText == null) onConfirm(parsed) },
                enabled = parsed != null && errorText == null,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SignalAmber,
                    contentColor = ObsidianBg
                )
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

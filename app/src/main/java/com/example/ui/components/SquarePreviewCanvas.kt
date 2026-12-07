package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import com.example.model.FramingConfig
import com.example.model.FramingMode
import com.example.model.TimecodeUtils
import com.example.model.VideoSource
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TimecodeTextStyle
import kotlin.math.roundToInt

@Composable
fun SquarePreviewCanvas(
    player: Player,
    source: VideoSource,
    framing: FramingConfig,
    filmstrip: List<Bitmap>,
    currentPositionMs: Long,
    isPlaying: Boolean,
    onTogglePlayPause: () -> Unit,
    onTransformCrop: (zoomDelta: Float, panDeltaX: Float, panDeltaY: Float) -> Unit,
    onResetCrop: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isAdjustingCrop by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(16.dp))
            .background(
                when (framing.mode) {
                    FramingMode.FIT_SOLID -> framing.padColor.color
                    else -> Color.Black
                }
            )
            .border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
            .clipToBounds()
            .testTag("square_preview_canvas")
    ) {
        val density = LocalDensity.current
        val boxWidthPx = with(density) { maxWidth.toPx() }
        val srcAspect = source.aspectRatio.coerceAtLeast(0.1f)

        // Compute base video surface dimensions depending on framing mode
        val baseWidthPx: Float
        val baseHeightPx: Float
        if (framing.mode == FramingMode.CROP_PAN_ZOOM) {
            if (srcAspect >= 1f) {
                baseHeightPx = boxWidthPx
                baseWidthPx = boxWidthPx * srcAspect
            } else {
                baseWidthPx = boxWidthPx
                baseHeightPx = boxWidthPx / srcAspect
            }
        } else {
            if (srcAspect >= 1f) {
                baseWidthPx = boxWidthPx
                baseHeightPx = boxWidthPx / srcAspect
            } else {
                baseHeightPx = boxWidthPx
                baseWidthPx = boxWidthPx * srcAspect
            }
        }

        val zoom = if (framing.mode == FramingMode.CROP_PAN_ZOOM) framing.zoom.coerceIn(1f, 4f) else 1f
        val maxPanPxX = ((baseWidthPx * zoom - boxWidthPx) * 0.5f).coerceAtLeast(0f)
        val maxPanPxY = ((baseHeightPx * zoom - boxWidthPx) * 0.5f).coerceAtLeast(0f)

        val baseWidthDp = with(density) { baseWidthPx.toDp() }
        val baseHeightDp = with(density) { baseHeightPx.toDp() }

        // Blurred backdrop layer for FIT_BLUR mode
        if (framing.mode == FramingMode.FIT_BLUR && filmstrip.isNotEmpty()) {
            val fraction = if (source.durationMs > 0L) {
                (currentPositionMs.toFloat() / source.durationMs.toFloat()).coerceIn(0f, 1f)
            } else 0f
            val idx = (fraction * (filmstrip.size - 1)).roundToInt().coerceIn(0, filmstrip.lastIndex)
            val backdropBitmap = filmstrip[idx]
            Image(
                bitmap = backdropBitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(26.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.38f))
            )
        }

        // Main live Media3 PlayerSurface with TextureView for crisp Compose transforms
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(framing.mode) {
                    detectTapGestures(
                        onTap = { onTogglePlayPause() }
                    )
                }
                .then(
                    if (framing.mode == FramingMode.CROP_PAN_ZOOM) {
                        Modifier.pointerInput(boxWidthPx, srcAspect, zoom) {
                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                isAdjustingCrop = true
                                val currentMaxX = ((baseWidthPx * zoom - boxWidthPx) * 0.5f)
                                val currentMaxY = ((baseHeightPx * zoom - boxWidthPx) * 0.5f)
                                val dx = if (currentMaxX > 0.5f) pan.x / currentMaxX else 0f
                                val dy = if (currentMaxY > 0.5f) pan.y / currentMaxY else 0f
                                onTransformCrop(gestureZoom, dx, dy)
                            }
                        }
                    } else Modifier
                )
        ) {
            PlayerSurface(
                player = player,
                surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
                modifier = Modifier
                    .requiredSize(baseWidthDp, baseHeightDp)
                    .graphicsLayer {
                        if (framing.mode == FramingMode.CROP_PAN_ZOOM) {
                            scaleX = zoom
                            scaleY = zoom
                            translationX = framing.panX.coerceIn(-1f, 1f) * maxPanPxX
                            translationY = framing.panY.coerceIn(-1f, 1f) * maxPanPxY
                        }
                    }
            )
        }

        // Rule of thirds + 1:1 framing guides in Crop mode
        if (framing.mode == FramingMode.CROP_PAN_ZOOM) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val guideAlpha = if (isAdjustingCrop) 0.45f else 0.18f
                val thirdW = size.width / 3f
                val thirdH = size.height / 3f
                for (i in 1..2) {
                    drawLine(
                        color = Color.White.copy(alpha = guideAlpha),
                        start = Offset(thirdW * i, 0f),
                        end = Offset(thirdW * i, size.height),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawLine(
                        color = Color.White.copy(alpha = guideAlpha),
                        start = Offset(0f, thirdH * i),
                        end = Offset(size.width, thirdH * i),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }
        }

        // Top badges: 1:1 badge + active framing summary
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
        ) {
            Surface(
                color = ObsidianBg.copy(alpha = 0.78f),
                shape = RoundedCornerShape(8.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, HairlineBorder)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CropSquare,
                        contentDescription = null,
                        tint = SignalAmber,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "1:1 • ${framing.summaryLabel()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
                    )
                }
            }
        }

        // Reset pan/zoom pill if panned or zoomed
        AnimatedVisibility(
            visible = framing.mode == FramingMode.CROP_PAN_ZOOM &&
                (framing.zoom > 1.02f || kotlin.math.abs(framing.panX) > 0.02f || kotlin.math.abs(framing.panY) > 0.02f),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
        ) {
            Surface(
                onClick = {
                    isAdjustingCrop = false
                    onResetCrop()
                },
                color = ObsidianBg.copy(alpha = 0.82f),
                shape = RoundedCornerShape(8.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                modifier = Modifier.testTag("reset_crop_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CenterFocusStrong,
                        contentDescription = "Center framing",
                        tint = ElectricCyan,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Center",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                }
            }
        }

        // Bottom overlay: play/pause button & live timecode pill
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
        ) {
            Surface(
                color = ObsidianBg.copy(alpha = 0.82f),
                shape = CircleShape,
                border = androidx.compose.foundation.BorderStroke(1.dp, HairlineBorder)
            ) {
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("canvas_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause preview" else "Play preview",
                        tint = TextPrimary
                    )
                }
            }
            Surface(
                color = ObsidianBg.copy(alpha = 0.82f),
                shape = RoundedCornerShape(8.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, HairlineBorder)
            ) {
                Text(
                    text = TimecodeUtils.formatMmSsMs(currentPositionMs),
                    style = TimecodeTextStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
                    color = SignalAmber,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }
        }
    }
}

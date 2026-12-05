package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DrawPoint
import com.example.model.DrawStroke
import com.example.ui.theme.DrawingPaletteColors
import com.example.ui.theme.LocalScribblesColors
import com.example.ui.theme.PopCoral
import com.example.ui.theme.PopTeal
import com.example.ui.theme.SplashOrange

@Composable
fun DrawingCanvasCard(
    strokes: List<DrawStroke>,
    canDraw: Boolean,
    drawerName: String,
    onDrawStart: (DrawPoint) -> Unit,
    onDrawMove: (DrawPoint) -> Unit,
    onDrawEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extra = LocalScribblesColors.current
    val shape = RoundedCornerShape(22.dp)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("drawing_canvas_card"),
        shape = shape,
        color = Color.White,
        border = BorderStroke(3.dp, extra.inkBorder),
        shadowElevation = 6.dp,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (canDraw) {
                            Modifier
                                .pointerInput(Unit) {
                                    detectTapGestures { offset ->
                                        val norm = DrawPoint(
                                            x = (offset.x / size.width).coerceIn(0f, 1f),
                                            y = (offset.y / size.height).coerceIn(0f, 1f),
                                        )
                                        onDrawStart(norm)
                                        onDrawEnd()
                                    }
                                }
                                .pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = { offset ->
                                            onDrawStart(
                                                DrawPoint(
                                                    x = (offset.x / size.width).coerceIn(0f, 1f),
                                                    y = (offset.y / size.height).coerceIn(0f, 1f),
                                                )
                                            )
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            onDrawMove(
                                                DrawPoint(
                                                    x = (change.position.x / size.width).coerceIn(0f, 1f),
                                                    y = (change.position.y / size.height).coerceIn(0f, 1f),
                                                )
                                            )
                                        },
                                        onDragEnd = { onDrawEnd() },
                                        onDragCancel = { onDrawEnd() },
                                    )
                                }
                        } else {
                            Modifier
                        }
                    )
            ) {
                // Subtle sketchbook dot grid
                val gridStep = 24.dp.toPx()
                var gx = gridStep
                while (gx < size.width) {
                    var gy = gridStep
                    while (gy < size.height) {
                        drawCircle(
                            color = Color(0xFFE2E8F0),
                            radius = 1.dp.toPx(),
                            center = Offset(gx, gy),
                        )
                        gy += gridStep
                    }
                    gx += gridStep
                }

                // Render synchronized strokes with smooth quadratic Bezier smoothing
                strokes.forEach { stroke ->
                    val pts = stroke.points
                    if (pts.isEmpty()) return@forEach
                    val color = if (stroke.isEraser) Color.White else Color(stroke.colorArgb.toInt())
                    val widthPx = (stroke.strokeWidthNorm * size.minDimension).coerceAtLeast(2f)

                    if (pts.size == 1) {
                        drawCircle(
                            color = color,
                            radius = widthPx / 2f,
                            center = Offset(pts[0].x * size.width, pts[0].y * size.height),
                        )
                    } else {
                        val path = Path().apply {
                            val firstX = pts[0].x * size.width
                            val firstY = pts[0].y * size.height
                            moveTo(firstX, firstY)
                            for (i in 1 until pts.size) {
                                val prevX = pts[i - 1].x * size.width
                                val prevY = pts[i - 1].y * size.height
                                val curX = pts[i].x * size.width
                                val curY = pts[i].y * size.height
                                val midX = (prevX + curX) / 2f
                                val midY = (prevY + curY) / 2f
                                quadraticTo(prevX, prevY, midX, midY)
                            }
                            val last = pts.last()
                            lineTo(last.x * size.width, last.y * size.height)
                        }
                        drawPath(
                            path = path,
                            color = color,
                            style = Stroke(
                                width = widthPx,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                    }
                }
            }

            // Corner status pill
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                shape = RoundedCornerShape(50),
                color = if (canDraw) SplashOrange.copy(alpha = 0.92f) else Color(0xFF05203D).copy(alpha = 0.80f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        Icons.Filled.Brush,
                        contentDescription = null,
                        tint = if (canDraw) Color(0xFF131722) else Color.White,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = if (canDraw) "Your turn to draw!" else "$drawerName is sketching...",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (canDraw) Color(0xFF131722) else Color.White,
                    )
                }
            }
        }
    }
}

@Composable
fun DrawingToolbar(
    selectedColorArgb: Long,
    brushSizeNorm: Float,
    isEraser: Boolean,
    onSelectColor: (Long) -> Unit,
    onSelectBrushSize: (Float) -> Unit,
    onToggleEraser: () -> Unit,
    onUndo: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extra = LocalScribblesColors.current
    val brushSizes = listOf(0.008f to 6.dp, 0.016f to 10.dp, 0.026f to 14.dp, 0.038f to 18.dp)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(2.dp, extra.inkBorder),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Row 1: Color Swatches
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DrawingPaletteColors.forEach { swatch ->
                    val argbLong = (swatch.value shr 32).toLong()
                    val selected = !isEraser && selectedColorArgb == argbLong
                    Box(
                        modifier = Modifier
                            .size(if (selected) 34.dp else 30.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(
                                width = if (selected) 3.dp else 1.5.dp,
                                color = if (selected) SplashOrange else extra.inkBorder,
                                shape = CircleShape,
                            )
                            .clickable { onSelectColor(argbLong) },
                    )
                }
            }

            // Row 2: Brush sizes + Eraser + Undo + Clear
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    brushSizes.forEach { (norm, dotDp) ->
                        val active = kotlin.math.abs(brushSizeNorm - norm) < 0.003f
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .border(
                                    width = if (active) 2.dp else 1.dp,
                                    color = if (active) extra.inkBorder else Color.Transparent,
                                    shape = CircleShape,
                                )
                                .clickable { onSelectBrushSize(norm) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(dotDp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isEraser) MaterialTheme.colorScheme.onSurfaceVariant
                                        else Color(selectedColorArgb.toInt())
                                    )
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                                        CircleShape,
                                    )
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        onClick = onToggleEraser,
                        shape = RoundedCornerShape(12.dp),
                        color = if (isEraser) PopTeal else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.5.dp, if (isEraser) extra.inkBorder else Color.Transparent),
                        modifier = Modifier.testTag("eraser_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Filled.AutoFixHigh,
                                contentDescription = stringResource(R.string.cd_eraser),
                                tint = if (isEraser) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Erase",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isEraser) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    IconButton(
                        onClick = onUndo,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .testTag("undo_button"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Undo,
                            contentDescription = stringResource(R.string.cd_undo),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    IconButton(
                        onClick = onClear,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(PopCoral.copy(alpha = 0.16f))
                            .testTag("clear_canvas_button"),
                    ) {
                        Icon(
                            Icons.Filled.DeleteSweep,
                            contentDescription = stringResource(R.string.cd_clear_canvas),
                            tint = PopCoral,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

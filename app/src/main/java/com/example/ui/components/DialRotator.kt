package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalScribblesColors
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun DialRotator(
    label: String,
    value: Int,
    minValue: Int,
    maxValue: Int,
    step: Int = 1,
    valueSuffix: String = "",
    accentColor: Color,
    enabled: Boolean,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "dial",
) {
    val extra = LocalScribblesColors.current
    val haptic = LocalHapticFeedback.current
    val currentValue by rememberUpdatedState(value)
    val currentOnChange by rememberUpdatedState(onValueChange)

    val clampedValue = value.coerceIn(minValue, maxValue)
    val totalSteps = ((maxValue - minValue) / step).coerceAtLeast(1)
    val fraction = ((clampedValue - minValue).toFloat() / (maxValue - minValue).coerceAtLeast(1)).coerceIn(0f, 1f)

    fun mapOffsetToValue(pos: Offset, width: Float, height: Float): Int {
        val cx = width / 2f
        val cy = height / 2f
        val dx = pos.x - cx
        val dy = pos.y - cy
        var deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
        if (deg < 0f) deg += 360f
        var rel = (deg - 135f + 360f) % 360f
        if (rel > 270f) {
            rel = if (rel < 315f) 270f else 0f
        }
        val f = (rel / 270f).coerceIn(0f, 1f)
        val stepIdx = (f * totalSteps).roundToInt()
        return (minValue + stepIdx * step).coerceIn(minValue, maxValue)
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.5.dp, extra.inkBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "$minValue–$maxValue$valueSuffix",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(6.dp))

            val trackBgColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            val knobSurfaceColor = MaterialTheme.colorScheme.surface
            val inkBorderColor = extra.inkBorder
            val activeSweepColor = if (enabled) accentColor else accentColor.copy(alpha = 0.55f)

            Box(
                modifier = Modifier
                    .size(86.dp)
                    .testTag("${testTagPrefix}_rotator")
                    .pointerInput(enabled, minValue, maxValue, step) {
                        if (!enabled) return@pointerInput
                        detectTapGestures { offset ->
                            val next = mapOffsetToValue(offset, size.width.toFloat(), size.height.toFloat())
                            if (next != currentValue) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                currentOnChange(next)
                            }
                        }
                    }
                    .pointerInput(enabled, minValue, maxValue, step) {
                        if (!enabled) return@pointerInput
                        detectDragGestures { change, _ ->
                            change.consume()
                            val next = mapOffsetToValue(
                                change.position,
                                size.width.toFloat(),
                                size.height.toFloat(),
                            )
                            if (next != currentValue) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                currentOnChange(next)
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 9.dp.toPx()
                    val pad = strokePx / 2f + 4.dp.toPx()
                    val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
                    val topLeft = Offset(pad, pad)

                    // Tick notches around the 270 deg dial arc
                    val tickCount = totalSteps.coerceAtMost(12)
                    val tickOuter = size.minDimension / 2f
                    val tickInner = tickOuter - 4.dp.toPx()
                    for (i in 0..tickCount) {
                        val tFrac = i.toFloat() / tickCount
                        val angleRad = (135f + tFrac * 270f) * (PI.toFloat() / 180f)
                        val start = Offset(
                            size.width / 2f + cos(angleRad) * tickInner,
                            size.height / 2f + sin(angleRad) * tickInner,
                        )
                        val end = Offset(
                            size.width / 2f + cos(angleRad) * tickOuter,
                            size.height / 2f + sin(angleRad) * tickOuter,
                        )
                        drawLine(
                            color = if (tFrac <= fraction + 0.001f) activeSweepColor else trackBgColor,
                            start = start,
                            end = end,
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }

                    // Background track arc
                    drawArc(
                        color = trackBgColor,
                        startAngle = 135f,
                        sweepAngle = 270f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )

                    // Active value sweep arc
                    drawArc(
                        color = activeSweepColor,
                        startAngle = 135f,
                        sweepAngle = (270f * fraction).coerceAtLeast(2f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )

                    // Inner dial cap
                    val capRadius = (size.minDimension / 2f) - strokePx - 6.dp.toPx()
                    drawCircle(
                        color = knobSurfaceColor,
                        radius = capRadius,
                        center = center,
                    )
                    drawCircle(
                        color = inkBorderColor,
                        radius = capRadius,
                        center = center,
                        style = Stroke(width = 1.8.dp.toPx()),
                    )

                    // Indicator dot on the rim of the inner dial cap
                    val indicatorAngleRad = (135f + fraction * 270f) * (PI.toFloat() / 180f)
                    val dotOrbit = capRadius - 5.dp.toPx()
                    val dotPos = Offset(
                        center.x + cos(indicatorAngleRad) * dotOrbit,
                        center.y + sin(indicatorAngleRad) * dotOrbit,
                    )
                    drawCircle(
                        color = activeSweepColor,
                        radius = 3.5.dp.toPx(),
                        center = dotPos,
                    )
                }

                Text(
                    text = "$clampedValue$valueSuffix",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Spacer(Modifier.height(6.dp))

            if (enabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        onClick = {
                            val next = (clampedValue - step).coerceAtLeast(minValue)
                            if (next != clampedValue) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onValueChange(next)
                            }
                        },
                        enabled = clampedValue > minValue,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(1.2.dp, extra.inkBorder),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("${testTagPrefix}_dec_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.Remove,
                                contentDescription = "Decrease $label",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            val next = (clampedValue + step).coerceAtMost(maxValue)
                            if (next != clampedValue) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onValueChange(next)
                            }
                        },
                        enabled = clampedValue < maxValue,
                        shape = CircleShape,
                        color = activeSweepColor,
                        contentColor = Color.White,
                        border = BorderStroke(1.2.dp, extra.inkBorder),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("${testTagPrefix}_inc_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = "Increase $label",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = "Host adjusts",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }
        }
    }
}

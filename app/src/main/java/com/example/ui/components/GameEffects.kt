package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalScribblesColors
import com.example.ui.theme.PopCoral
import com.example.ui.theme.PopTeal
import com.example.ui.theme.SplashOrange
import com.example.ui.theme.SunnyYellow
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun GameBackground(
    @DrawableRes drawableRes: Int,
    modifier: Modifier = Modifier,
    scrimAlphaLight: Float = 0.78f,
    scrimAlphaDark: Float = 0.88f,
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = LocalScribblesColors.current.isDark
    val bgColor = MaterialTheme.colorScheme.background

    Box(modifier = modifier.fillMaxSize()) {
        Image(
            painter = painterResource(drawableRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = if (isDark) {
                            listOf(
                                bgColor.copy(alpha = scrimAlphaDark),
                                bgColor.copy(alpha = (scrimAlphaDark + 0.06f).coerceAtMost(0.96f)),
                            )
                        } else {
                            listOf(
                                bgColor.copy(alpha = scrimAlphaLight),
                                Color.White.copy(alpha = (scrimAlphaLight + 0.08f).coerceAtMost(0.92f)),
                            )
                        }
                    )
                )
        )
        content()
    }
}

@Composable
fun ArcadeButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    bevelColor: Color? = null,
    cornerRadius: Dp = 16.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val extra = LocalScribblesColors.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val lipHeight = 4.dp
    val pressOffset by animateDpAsState(
        targetValue = if (isPressed && enabled) lipHeight else 0.dp,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 700f),
        label = "arcade_btn_press",
    )

    val actualBg = if (enabled) containerColor else containerColor.copy(alpha = 0.45f)
    val actualBevel = bevelColor ?: Color(
        red = (actualBg.red * 0.68f).coerceIn(0f, 1f),
        green = (actualBg.green * 0.68f).coerceIn(0f, 1f),
        blue = (actualBg.blue * 0.68f).coerceIn(0f, 1f),
        alpha = actualBg.alpha,
    )
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .padding(bottom = lipHeight)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = lipHeight)
                .clip(shape)
                .background(actualBevel)
                .border(2.dp, extra.inkBorder, shape)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .offset(y = pressOffset)
                .clip(shape)
                .background(actualBg)
                .border(2.dp, extra.inkBorder, shape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.material3.ripple(),
                    enabled = enabled,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    },
                )
                .padding(contentPadding),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            content = {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.material3.LocalContentColor provides contentColor
                ) {
                    content()
                }
            },
        )
    }
}

@Composable
fun GameCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    cornerRadius: Dp = 22.dp,
    borderWidth: Dp = 2.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val extra = LocalScribblesColors.current
    val shape = RoundedCornerShape(cornerRadius)

    Box(modifier = modifier.padding(bottom = 4.dp)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = 4.dp)
                .clip(shape)
                .background(extra.cardBevel)
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            contentColor = contentColor,
            border = BorderStroke(borderWidth, extra.inkBorder),
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content,
            )
        }
    }
}

@Composable
fun RoleBadgePill(
    label: String,
    bgColor: Color,
    fgColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = bgColor,
        border = BorderStroke(1.dp, fgColor.copy(alpha = 0.25f)),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = fgColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

private data class ConfettiParticle(
    val angleRad: Float,
    val speed: Float,
    val sizeDp: Float,
    val color: Color,
    val spinSpeed: Float,
)

@Composable
fun ConfettiBurstOverlay(
    triggerNonce: Int,
    modifier: Modifier = Modifier,
) {
    if (triggerNonce <= 0) return
    val progress = remember(triggerNonce) { Animatable(0f) }
    val particles = remember(triggerNonce) {
        val colors = listOf(SplashOrange, PopTeal, PopCoral, SunnyYellow, Color(0xFF8B5CF6), Color(0xFF22C55E))
        val rng = Random(triggerNonce * 997)
        List(42) {
            ConfettiParticle(
                angleRad = rng.nextFloat() * (2f * Math.PI.toFloat()),
                speed = 0.35f + rng.nextFloat() * 0.75f,
                sizeDp = 6f + rng.nextFloat() * 7f,
                color = colors[rng.nextInt(colors.size)],
                spinSpeed = 180f + rng.nextFloat() * 360f,
            )
        }
    }

    LaunchedEffect(triggerNonce) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
        )
    }

    val p = progress.value
    if (p < 1f) {
        Canvas(modifier = modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.34f
            val maxDist = size.minDimension * 0.58f
            val alpha = (1f - p).coerceIn(0f, 1f)

            particles.forEach { pt ->
                val dist = maxDist * pt.speed * p
                val gravity = 160f * p * p
                val px = cx + cos(pt.angleRad) * dist
                val py = cy + sin(pt.angleRad) * dist + gravity
                val s = pt.sizeDp.dp.toPx()
                rotate(degrees = pt.spinSpeed * p, pivot = Offset(px, py)) {
                    drawRect(
                        color = pt.color.copy(alpha = alpha),
                        topLeft = Offset(px - s / 2f, py - s / 2f),
                        size = Size(s, s * 0.65f),
                    )
                }
            }
        }
    }
}

@Composable
fun FloatingSparkleBadge(
    modifier: Modifier = Modifier,
    color: Color = SunnyYellow,
) {
    val infinite = rememberInfiniteTransition(label = "sparkle")
    val scale by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "sparkle_scale",
    )
    Canvas(modifier = modifier.size((18 * scale).dp)) {
        val w = size.width
        val h = size.height
        drawCircle(color = color, radius = w * 0.35f)
        drawLine(
            color = color,
            start = Offset(w * 0.5f, 0f),
            end = Offset(w * 0.5f, h),
            strokeWidth = 2.dp.toPx(),
        )
        drawLine(
            color = color,
            start = Offset(0f, h * 0.5f),
            end = Offset(w, h * 0.5f),
            strokeWidth = 2.dp.toPx(),
        )
    }
}

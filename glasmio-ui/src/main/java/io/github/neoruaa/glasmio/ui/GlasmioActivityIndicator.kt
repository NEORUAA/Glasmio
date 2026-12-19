package io.github.neoruaa.glasmio.ui

import androidx.compose.animation.core.EaseInOut
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.icons.SfIcon
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.sqrt

private const val SpokeCount = 8
private const val SpokeAngle = 45f
private const val SpokeAlphaStep = 0.08f
private const val TickSeconds = 0.125
private const val PopSeconds = 4.0
private const val PopAngle = 179.42705f // π − 0.01 radians

@Composable
fun GlasmioActivityIndicator(
    modifier: Modifier = Modifier,
    color: Color = LocalGlassColors.current.content,
    size: Dp = 26.dp,
) {
    val spin = remember { ProgressRingSpin() }
    LaunchedEffect(spin) {
        spinRefreshRing(spin, 0f, coroutineContext[MotionDurationScale])
    }
    BoxWithConstraints(
        modifier = modifier.size(size).progressSemantics(),
        contentAlignment = Alignment.Center,
    ) {
        ProgressRingGlyph(spin, minOf(maxWidth, maxHeight), color)
    }
}

@androidx.annotation.RestrictTo(androidx.annotation.RestrictTo.Scope.LIBRARY_GROUP)
class ProgressRingSpin {
    val popFraction = mutableFloatStateOf(1f)
    val tick = mutableIntStateOf(0)
}

@Composable
@androidx.annotation.RestrictTo(androidx.annotation.RestrictTo.Scope.LIBRARY_GROUP)
fun ProgressRingGlyph(
    spin: ProgressRingSpin,
    size: Dp,
    color: Color,
    pullFraction: () -> Float? = { null },
    exitFraction: () -> Float = { 0f },
) {
    SfIcon(
        systemName = "progress.indicator",
        contentDescription = null,
        tint = color,
        size = size,
        weight = FontWeight.Black,
        modifier = Modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithCache {
                val diameter = this.size.maxDimension * 2f
                val maskSize = Size(diameter, diameter)
                val maskOrigin = Offset(
                    (this.size.width - maskSize.width) / 2f,
                    (this.size.height - maskSize.height) / 2f,
                )
                onDrawWithContent draw@{
                    val reveal = pullFraction()?.coerceIn(0f, 1f)
                    if (reveal == 0f) return@draw
                    val pop = spin.popFraction.floatValue
                    val tick = spin.tick.intValue
                    val rotation = if (reveal == null) {
                        PopAngle * (pop + exitFraction()) + tick * SpokeAngle
                    } else 0f
                    val pullShade = if (reveal == null) 1f else EaseInOut.transform(reveal)
                    rotate(rotation) {
                        this@draw.drawContent()
                        // Mask the font's existing spokes. The opacity steps rotate with
                        // the discrete tick; the glyph also turns independently on entry.
                        for (index in 0 until SpokeCount) {
                            val opacity = if (reveal == null) {
                                1f - pop * (1f - index * SpokeAlphaStep)
                            } else {
                                (1f - index * (1f - pullShade)).coerceAtLeast(0f)
                            }
                            if (opacity < 1f) {
                                drawArc(
                                    color = Color.White.copy(alpha = opacity),
                                    startAngle = -112.5f + index * SpokeAngle,
                                    sweepAngle = SpokeAngle,
                                    useCenter = true,
                                    topLeft = maskOrigin,
                                    size = maskSize,
                                    blendMode = BlendMode.DstIn,
                                )
                            }
                        }
                    }
                }
            },
    )
}

@androidx.annotation.RestrictTo(androidx.annotation.RestrictTo.Scope.LIBRARY_GROUP)
suspend fun spinRefreshRing(
    spin: ProgressRingSpin,
    releaseStiffness: Float,
    durationScale: MotionDurationScale?,
) {
    spin.popFraction.floatValue = if (releaseStiffness > 0f) 0f else 1f
    spin.tick.intValue = 0
    val frequency = sqrt(releaseStiffness.toDouble())
    var elapsedSeconds = 0.0
    snapshotFlow { durationScale?.scaleFactor ?: 1f }.collectLatest { scale ->
        if (scale <= 0f) {
            spin.popFraction.floatValue = 1f
            return@collectLatest
        }
        val startNanos = System.nanoTime()
        fun secondsNow() = elapsedSeconds + (System.nanoTime() - startNanos) / (1_000_000_000.0 * scale)
        try {
            while (true) {
                val seconds = secondsNow()
                val step = (seconds / TickSeconds).toLong()
                spin.tick.intValue = (step % SpokeCount).toInt()
                if (spin.popFraction.floatValue < 1f) {
                    // The native spring clamps excess damping to critical damping.
                    val time = frequency * seconds
                    spin.popFraction.floatValue = if (seconds >= PopSeconds) 1f
                    else (1 - (1 + time) * exp(-time)).toFloat()
                }
                if (spin.popFraction.floatValue >= 1f) {
                    // Book the next discrete tick against elapsed time to avoid accumulating drift.
                    val remaining = ((step + 1) * TickSeconds - secondsNow()) * scale * 1000.0
                    delay(ceil(remaining).toLong().coerceAtLeast(1))
                }
                // A stopped window suspends its frame clock even while the composition is retained.
                withFrameNanos { }
            }
        } finally {
            elapsedSeconds = secondsNow()
        }
    }
}

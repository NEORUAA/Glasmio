package io.github.neoruaa.glasmio.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.progressSemantics
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.systemGray5

enum class GlasmioProgressViewStyle { Default, Bar }

/** A determinate progress bar. [progress] is a fraction of the completed work. */
@Composable
fun GlasmioProgressView(
    progress: Float,
    modifier: Modifier = Modifier,
    progressViewStyle: GlasmioProgressViewStyle = GlasmioProgressViewStyle.Default,
    animated: Boolean = true,
    progressTintColor: Color = LocalGlassColors.current.accent,
    trackTintColor: Color = if (progressViewStyle == GlasmioProgressViewStyle.Bar) Color.Transparent
        else LocalGlassColors.current.systemGray5,
) {
    require(progress.isFinite()) { "Progress must be finite." }
    val target = progress.coerceIn(0f, 1f)
    val animation = remember { Animatable(target) }
    LaunchedEffect(target, animated) {
        if (animated) {
            val duration = (abs(target - animation.value) * 1000f).roundToInt()
            animation.animateTo(target, tween(duration))
        } else animation.snapTo(target)
    }
    val isBar = progressViewStyle == GlasmioProgressViewStyle.Bar
    val trackHeight = if (isBar) 2.dp else 4.dp
    Canvas(modifier.fillMaxWidth().height(trackHeight).progressSemantics(target)) {
        val radius = if (isBar) CornerRadius.Zero else CornerRadius(size.height / 2f)
        drawRoundRect(trackTintColor, cornerRadius = radius)
        val width = size.width * (if (animated) animation.value else target)
        if (width > 0f) {
            val left = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
            drawRoundRect(
                color = progressTintColor,
                topLeft = Offset(left, 0f),
                size = Size(width, size.height),
                cornerRadius = if (isBar) CornerRadius.Zero else CornerRadius(minOf(width, size.height) / 2f),
            )
        }
    }
}

package io.github.neoruaa.glasmio.ui

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.shapes.Capsule
import io.github.neoruaa.glasmio.core.LocalGlassAppearance
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.swipeBackExcluded
import io.github.neoruaa.glasmio.glass.DampedDragAnimation
import io.github.neoruaa.glasmio.glass.NativeControlLensStyle
import io.github.neoruaa.glasmio.glass.awaitHorizontalControlGesture
import io.github.neoruaa.glasmio.glass.nativeControlLens
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.emptyBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCombinedBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.glass.render.drawPlainBackdrop
import java.text.NumberFormat
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A liquid slider with a locally previewed drag and caller-owned [value]. A [trackConfiguration]
 * can add detents, a neutral point and a selectable portion of the track. With [isContinuous]
 * disabled, the slider reports the previewed value when the drag completes.
 * Irregular detents and two-stop tracks expose their ordered indices to accessibility, with
 * each stop announced by its title or formatted value.
 */
@Composable
fun GlasmioSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    enabled: Boolean = true,
    backdrop: Backdrop = emptyBackdrop(),
    trackConfiguration: GlasmioSliderTrackConfiguration? = null,
    sliderStyle: GlasmioSliderStyle = GlasmioSliderStyle.Default,
    isContinuous: Boolean = true,
    minimumValueImage: Painter? = null,
    maximumValueImage: Painter? = null,
    minimumTrackTintColor: Color = Color.Unspecified,
    maximumTrackTintColor: Color = Color.Unspecified,
    thumbTintColor: Color = Color.Unspecified,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    require(value.isFinite()) { "Slider value must be finite." }
    val span = valueRange.endInclusive - valueRange.start
    require(valueRange.start.isFinite() && valueRange.endInclusive.isFinite() && span > 0f && span.isFinite()) {
        "Slider range must have finite, increasing bounds and a finite span."
    }

    val colors = LocalGlassColors.current
    val appearance = LocalGlassAppearance.current
    val tint = if (minimumTrackTintColor.isSpecified) minimumTrackTintColor else colors.accent
    val track = when {
        maximumTrackTintColor.isSpecified -> maximumTrackTintColor
        colors.isDark -> Color(0xFF787880).copy(alpha = 0.36f)
        else -> Color(0xFF787878).copy(alpha = 0.20f)
    }.let { if (appearance.reduceTransparency) it.compositeOver(colors.elevatedBackground) else it }
    val thumbTint = if (thumbTintColor.isSpecified) thumbTintColor else Color.White
    val scale = remember(valueRange, trackConfiguration) { SliderScale(valueRange, trackConfiguration) }
    val ltr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val isThumbless = sliderStyle == GlasmioSliderStyle.Thumbless
    val currentEnabled by rememberUpdatedState(enabled)
    val currentValue by rememberUpdatedState(scale.resolve(value))
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)
    val continuouslyUpdates by rememberUpdatedState(isContinuous)
    val haptics = LocalHapticFeedback.current
    var dragging by remember(scale, enabled, sliderStyle) { mutableStateOf(false) }
    var dragValue by remember(scale, enabled, sliderStyle) { mutableFloatStateOf(currentValue) }
    var lensStretch by remember(scale, enabled, sliderStyle) { mutableFloatStateOf(0f) }
    var lensStretchSample by remember(scale, enabled, sliderStyle) { mutableLongStateOf(0) }
    var trackStretch by remember(scale, enabled, sliderStyle) { mutableFloatStateOf(0f) }
    val displayedValue = if (dragging) dragValue else currentValue
    val displayedProgress = scale.progress(displayedValue)
    val animatedProgress = if (scale.snapsToTicks) {
        animateFloatAsState(displayedProgress, spring(dampingRatio = .8f, stiffness = 800f), label = "Slider detent")
    } else null
    val drawnProgress = { animatedProgress?.value?.coerceIn(0f, 1f) ?: displayedProgress }

    fun submit(next: Float): Boolean {
        if (!enabled || next == displayedValue) return false
        currentOnValueChange(next)
        currentOnValueChangeFinished?.invoke()
        return true
    }

    LaunchedEffect(lensStretchSample, scale, enabled, sliderStyle) {
        if (lensStretch != 0f) {
            animate(lensStretch, 0f, animationSpec = spring(dampingRatio = .7f, stiffness = 541.54208f)) {
                position, _ -> lensStretch = position
            }
        }
    }
    LaunchedEffect(dragging, scale, enabled, sliderStyle) {
        if (!dragging && trackStretch != 0f) {
            animate(trackStretch, 0f, animationSpec = spring(dampingRatio = .7f, stiffness = 157.91367f)) {
                position, _ -> trackStretch = position
            }
        }
    }

    val title = scale.tickAt(displayedProgress)?.title ?: if (scale.usesIndexedAccessibility) {
        val locale = LocalConfiguration.current.locales[0]
        val numberFormat = remember(locale) {
            NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 6 }
        }
        numberFormat.format(displayedValue.toDouble())
    } else null
    Row(
        modifier.swipeBackExcluded(enabled).fillMaxWidth()
            .progressSemantics(scale.accessibilityProgress(displayedValue), scale.accessibilityRange, scale.accessibilitySteps)
            .semantics {
                if (!enabled) disabled()
                if (title != null) stateDescription = title
                setProgress { requested -> requested.isFinite() && submit(scale.valueForAccessibility(requested, displayedValue)) }
            }
            .onKeyEvent { event ->
                if (!enabled || event.type != KeyEventType.KeyDown) return@onKeyEvent false
                val next = when (event.key) {
                    Key.DirectionLeft -> scale.adjust(displayedProgress, increase = !ltr)
                    Key.DirectionRight -> scale.adjust(displayedProgress, increase = ltr)
                    Key.DirectionUp -> scale.adjust(displayedProgress, increase = true)
                    Key.DirectionDown -> scale.adjust(displayedProgress, increase = false)
                    Key.MoveHome -> scale.enabledRange.start
                    Key.MoveEnd -> scale.enabledRange.endInclusive
                    else -> return@onKeyEvent false
                }
                submit(scale.value(next))
                true
            }
            .focusable(enabled),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (minimumValueImage != null) {
            Image(minimumValueImage, null, Modifier.size(20.dp))
        }
        val trackBackdrop = rememberLayerBackdrop()
        val lensOverlay = rememberSheetControlLensOverlay()
        val lensSource = rememberControlLensSource(backdrop, active = appearance.usesRefraction && !isThumbless)
        BoxWithConstraints(
            Modifier.weight(1f).height(40.dp)
                .then(lensSource.modifier)
                .then(if (isThumbless) Modifier else lensOverlay?.anchorModifier ?: Modifier),
            contentAlignment = Alignment.CenterStart,
        ) {
            val width = constraints.maxWidth
            val density = LocalDensity.current
            val inset = with(density) { if (isThumbless) 0f else 37.dp.roundToPx() / 2f }
                .coerceAtMost(width / 2f)
            val travel = (width - 2 * inset).coerceAtLeast(1f)
            val currentInset by rememberUpdatedState(inset)
            val currentTravel by rememberUpdatedState(travel)
            val scope = rememberCoroutineScope()
            val animation = remember(scope, sliderStyle, enabled) {
                DampedDragAnimation(
                    animationScope = scope,
                    initialValue = 0f,
                    valueRange = 0f..1f,
                    visibilityThreshold = .001f,
                    initialScale = 1f,
                    pressedScale = 1.5f,
                    onDragStarted = {},
                    onDragStopped = {},
                    onDrag = { _, _ -> },
                    lensStyle = NativeControlLensStyle.SliderThumb,
                )
            }
            Box(
                Modifier.fillMaxWidth().height(if (isThumbless || scale.ticks.isNotEmpty()) 24.dp else 6.dp)
                    .then(if (appearance.usesRefraction && !isThumbless) {
                        Modifier.layerBackdrop(trackBackdrop, reuseContent = true)
                    } else Modifier)
                    .drawBehind {
                        // The thumbless track follows spare finger travel at an endpoint.
                        val stretch = trackStretch
                        val barWidth = size.width + abs(stretch) * .50f
                        val barStart = stretch * .525f - (barWidth - size.width) / 2f
                        val trackHeight = if (isThumbless) {
                            val lift = animation.pressProgress.coerceIn(0f, 1f)
                            (7.dp + 9.8.dp * lift).toPx() - abs(stretch) * .227f * lift
                        } else 6.dp.toPx()
                        val top = (size.height - trackHeight) / 2f
                        val rounding = CornerRadius(trackHeight / 2f)
                        fun position(fraction: Float): Float {
                            val x = if (isThumbless) barStart + barWidth * fraction else when (fraction) {
                                0f -> 0f
                                1f -> size.width
                                else -> inset + travel * fraction
                            }
                            return if (ltr) x else size.width - x
                        }

                        val pillTopLeft = Offset(if (ltr) barStart else size.width - barWidth - barStart, top)
                        val pillSize = Size(barWidth, trackHeight)
                        drawRoundRect(track, pillTopLeft, pillSize, rounding)
                        val neutralX = position(scale.neutral)
                        val valueX = position(drawnProgress())
                        clipRect(left = minOf(neutralX, valueX), right = maxOf(neutralX, valueX)) {
                            drawRoundRect(tint, pillTopLeft, pillSize, rounding)
                        }
                        if (!isThumbless) {
                            val tickColor = if (colors.isDark) Color(0xFF48484A) else Color(0xFFC6C6C8)
                            val tickY = size.height / 2f + 8.5.dp.toPx()
                            for (tick in scale.ticks) {
                                val x = inset + travel * tick.position
                                drawCircle(tickColor, 1.5.dp.toPx(), Offset(if (ltr) x else size.width - x, tickY))
                            }
                        }
                    },
            )
            if (!isThumbless) {
                val thumbBackdrop = rememberCombinedBackdrop(lensSource.backdrop, trackBackdrop)
                val thumbGlassModifier = remember(thumbBackdrop, animation, appearance, colors.isDark, tint, thumbTintColor) {
                    Modifier.drawPlainBackdrop(
                        backdrop = if (appearance.usesRefraction) thumbBackdrop else emptyBackdrop(),
                        shape = { Capsule() },
                        effects = {
                            if (appearance.usesRefraction) {
                                nativeControlLens(
                                    style = NativeControlLensStyle.SliderThumb,
                                    liftProgress = animation.pressProgress,
                                    isDark = colors.isDark,
                                    tint = tint,
                                )
                            }
                        },
                        onDrawSurface = {
                            if (!appearance.usesRefraction || thumbTintColor.isSpecified) {
                                val fillAlpha = if (appearance.usesRefraction) 1f - animation.pressProgress.coerceIn(0f, 1f) else 1f
                                drawRect(thumbTint, alpha = fillAlpha)
                                if (!appearance.usesRefraction) {
                                    drawRoundRect(
                                        color = Color.Black.copy(alpha = .12f),
                                        cornerRadius = CornerRadius(size.height / 2f),
                                        style = Stroke(width = 1.dp.toPx()),
                                    )
                                }
                            }
                        },
                    )
                }
                val isLifted by remember(animation) { derivedStateOf { animation.pressProgress > 0f } }
                PlaceControlLens(lensOverlay.takeIf { appearance.usesRefraction }, active = { isLifted }) {
                    Box(
                        Modifier.align(Alignment.CenterStart)
                            .offset { IntOffset((travel * drawnProgress()).roundToInt(), 0) }
                            .graphicsLayer {
                                alpha = if (enabled) 1f else .45f
                                // Group opacity allocates a layer; keep the lens shadow outside the thumb bounds.
                                outsets = if (enabled) LayerOutsets.Zero else LayerOutsets(16.dp, 16.dp, 16.dp, 16.dp)
                            }
                            .size(width = 37.dp, height = 24.dp)
                            .nativeControlLensGeometry(
                                NativeControlLensStyle.SliderThumb,
                                horizontalProgress = {
                                    if (appearance.usesRefraction) animation.pressProgress * (1f + .17f * lensStretch) else 0f
                                },
                                verticalProgress = {
                                    if (appearance.usesRefraction) animation.pressProgress * (1f - .17f * lensStretch) else 0f
                                },
                            )
                            .then(thumbGlassModifier),
                    )
                }
            }

            // Keep drag positions in stationary coordinates while the lens moves and expands.
            Box(
                Modifier.fillMaxSize().pointerInput(enabled, scale, sliderStyle, ltr, animation) {
                    if (!enabled) return@pointerInput
                    fun logical(x: Float) = if (ltr) x else size.width - x
                    fun progress(x: Float) = (x - currentInset) / currentTravel
                    fun preview(x: Float) {
                        val raw = progress(x)
                        if (isThumbless) {
                            val overflow = (raw - raw.coerceIn(scale.enabledRange)) * currentTravel
                            trackStretch = IosSheetMotion.rubberBand(overflow, 20.dp.toPx())
                        }
                        val selection = scale.drag(raw, 8.dp.toPx() / currentTravel)
                        val next = scale.value(selection)
                        if (next == dragValue) return
                        dragValue = next
                        if (scale.tickAt(selection) != null) {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                        }
                        if (continuouslyUpdates) currentOnValueChange(next)
                    }

                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val thumbCenter = currentInset + currentTravel * scale.progress(currentValue)
                        val distanceFromThumb = logical(down.position.x) - thumbCenter
                        val grabbedThumb = !isThumbless && abs(distanceFromThumb) <= currentInset
                        val grabOffset = if (grabbedThumb || isThumbless) distanceFromThumb else 0f
                        var finished = false
                        animation.press()
                        try {
                            awaitHorizontalControlGesture(
                                down,
                                onTap = if (isThumbless) null else { up ->
                                    val target = if (grabbedThumb) currentValue
                                    else scale.value(scale.select(progress(logical(up.position.x))))
                                    if (target != currentValue) {
                                        if (scale.snapsToTicks) haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                                        currentOnValueChange(target)
                                    }
                                    currentOnValueChangeFinished?.invoke()
                                },
                                onDrag = { change, position, delta ->
                                    if (!dragging) {
                                        dragValue = currentValue
                                        dragging = true
                                    }
                                    if (!isThumbless && appearance.usesRefraction) {
                                        val elapsed = (change.uptimeMillis - change.previousUptimeMillis).coerceAtLeast(1L)
                                        lensStretch = (abs(delta.x) / (1.dp.toPx() * elapsed)).coerceAtMost(1f)
                                        lensStretchSample++
                                    }
                                    preview(logical(position.x) - grabOffset)
                                },
                                onDragEnd = { _, _ ->
                                    finished = true
                                    if (!continuouslyUpdates && dragValue != currentValue) currentOnValueChange(dragValue)
                                    currentOnValueChangeFinished?.invoke()
                                },
                            )
                        } finally {
                            val finishCancelledDrag = dragging && !finished && continuouslyUpdates && currentEnabled
                            dragging = false
                            animation.release()
                            if (finishCancelledDrag) currentOnValueChangeFinished?.invoke()
                        }
                    }
                },
            )
        }
        if (maximumValueImage != null) {
            Image(maximumValueImage, null, Modifier.size(20.dp))
        }
    }
}

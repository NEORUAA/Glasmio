package io.github.neoruaa.glasmio.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import kotlinx.coroutines.launch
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
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.compose.ui.input.pointer.util.VelocityTracker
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
import androidx.compose.ui.zIndex
import com.kyant.shapes.Capsule
import io.github.neoruaa.glasmio.core.LocalGlassAppearance
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.swipeBackExcluded
import io.github.neoruaa.glasmio.glass.DampedDragAnimation
import io.github.neoruaa.glasmio.glass.NativeControlLensStyle
import io.github.neoruaa.glasmio.glass.awaitHorizontalControlGesture
import io.github.neoruaa.glasmio.glass.nativeControlLens
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.emptyBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCombinedBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.glass.render.drawPlainBackdrop
import java.text.NumberFormat
import kotlin.math.abs
import kotlin.math.roundToInt

internal enum class SliderEndpoint { Minimum, Maximum }

private const val SliderStretchExtent = 50f

internal fun sliderBarPosition(length: Float, progress: Float, ltr: Boolean): Float =
    length * if (ltr) progress else 1f - progress

internal fun sliderThumbHit(dx: Float, dy: Float, halfWidth: Float, halfHeight: Float): Boolean {
    val radius = minOf(halfWidth, halfHeight)
    val x = (abs(dx) - (halfWidth - radius)).coerceAtLeast(0f)
    val y = (abs(dy) - (halfHeight - radius)).coerceAtLeast(0f)
    return x * x + y * y <= radius * radius
}

internal fun sliderReleasePosition(position: Float, velocity: Float, projectionThreshold: Float): Float {
    val projection = velocity * .099f
    return if (abs(projection) >= projectionThreshold) position + projection else position
}

internal fun sliderEndpoint(previous: Float, value: Float, range: ClosedFloatingPointRange<Float>): SliderEndpoint? =
    when {
        previous == value -> null
        value <= range.start -> SliderEndpoint.Minimum
        value >= range.endInclusive -> SliderEndpoint.Maximum
        else -> null
    }

private val symbolRise = CubicBezierEasing(.55f, 0f, .67f, 1f)
private val symbolReturn = CubicBezierEasing(.45f, 0f, .67f, 1f)
private val symbolSettle = CubicBezierEasing(.25f, 0f, .55f, 1f)

internal fun sliderSymbolScale(seconds: Float): Float {
    val frame = seconds * 60f
    return when {
        frame <= 0f || frame >= 42f -> 1f
        frame < 13f -> 1f + .25f * symbolRise.transform(frame / 13f)
        frame < 26f -> 1.25f - .341f * symbolReturn.transform((frame - 13f) / 13f)
        else -> .909f + .091f * symbolSettle.transform((frame - 26f) / 16f)
    }
}

@Composable
private fun SliderSymbol(
    clock: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    backdrop: LayerBackdrop?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier.then(if (backdrop != null) Modifier.layerBackdrop(backdrop, reuseContent = true) else Modifier).drawWithContent {
        scale(sliderSymbolScale(clock.value)) { this@drawWithContent.drawContent() }
    }) { content() }
}

@Stable
internal class EndpointStretch {
    private var amount by mutableFloatStateOf(0f)
    var held by mutableStateOf(false)
        private set

    val horizontal get() = 1f + .17f * abs(amount)
    val vertical get() = 1f - .17f * abs(amount)

    fun trackWidth(width: Float, extent: Float) = width + abs(amount) * extent * .73f
    fun trackOffset(center: Float, width: Float, extent: Float): Float {
        if (width <= 0f || amount == 0f) return 0f
        return trackShift(extent) + (center / width - .5f) * (trackWidth(width, extent) - width)
    }
    fun trackShift(extent: Float) = amount * extent * .77f
    fun trackEdgeOffset(trailing: Boolean, extent: Float): Float =
        trackShift(extent) + (if (trailing) .365f else -.365f) * abs(amount) * extent

    fun thumbCenter(progress: Float, inset: Float, travel: Float, extent: Float): Float {
        return inset + trackEdgeOffset(trailing = false, extent) + (travel + trackWidth(0f, extent)) * progress
    }
    fun trackHeight(height: Float, density: Float): Float {
        val minimum = minOf(.92f * height, height - 4f * density).coerceAtLeast(0f)
        return height + (minimum - height) * abs(amount).coerceAtMost(1f)
    }

    fun drag(excess: Float, extent: Float) {
        held = true
        amount = if (extent > 0f) IosSheetMotion.rubberBand(excess, extent) / extent else 0f
    }

    fun dragSlider(presentation: Float, enabledRange: ClosedFloatingPointRange<Float>, length: Float, extent: Float) {
        val bounded = presentation.coerceIn(enabledRange)
        drag((presentation - bounded) * length, extent)
    }

    fun release() { held = false }

    suspend fun settle() {
        if (!held && amount != 0f) {
            animate(amount, 0f, animationSpec = spring(.7f, 157.91367f)) { next, _ ->
                if (!held) amount = next
            }
        }
    }
}

internal fun Modifier.elasticTrack(stretch: EndpointStretch, ltr: Boolean, thickness: Float? = null, extentDp: Float = 20f) =
    graphicsLayer {
        val extent = extentDp.dp.toPx()
        val height = thickness?.times(density) ?: size.height
        translationX = stretch.trackShift(extent) * if (ltr) 1f else -1f
        scaleX = stretch.trackWidth(size.width, extent) / size.width.coerceAtLeast(1f)
        scaleY = stretch.trackHeight(height, density) / height.coerceAtLeast(1f)
    }

@Composable
internal fun rememberEndpointStretch(): EndpointStretch {
    val stretch = remember { EndpointStretch() }
    LaunchedEffect(stretch.held) { stretch.settle() }
    return stretch
}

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
    minimumValueContent: (@Composable () -> Unit)? = null,
    maximumValueContent: (@Composable () -> Unit)? = null,
    onDragStateChange: ((Boolean) -> Unit)? = null,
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
    val hasMinimum = minimumValueContent != null || minimumValueImage != null
    val hasMaximum = maximumValueContent != null || maximumValueImage != null
    val minimumClock = if (hasMinimum) remember(enabled, valueRange) { Animatable(.7f) } else null
    val maximumClock = if (hasMaximum) remember(enabled, valueRange) { Animatable(.7f) } else null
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
    val isLifted by remember(animation) { derivedStateOf { animation.pressProgress > 0f } }
    val captureSymbols = appearance.usesRefraction && !isThumbless
    val minimumBackdrop = if (captureSymbols && hasMinimum) rememberLayerBackdrop() else null
    val maximumBackdrop = if (captureSymbols && hasMaximum) rememberLayerBackdrop() else null
    val symbolScope = scope
    fun bounce(previous: Float, next: Float) {
        val clock = when (sliderEndpoint(previous, next, valueRange)) {
            SliderEndpoint.Minimum -> minimumClock
            SliderEndpoint.Maximum -> maximumClock
            null -> null
        } ?: return
        symbolScope.launch {
            clock.snapTo(0f)
            clock.animateTo(.7f, tween(700, easing = LinearEasing))
        }
    }
    val currentValue by rememberUpdatedState(scale.resolve(value))
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)
    val currentOnDragStateChange by rememberUpdatedState(onDragStateChange)
    val continuouslyUpdates by rememberUpdatedState(isContinuous)
    val haptics by rememberUpdatedState(LocalHapticFeedback.current)
    var dragging by remember(scale, enabled, sliderStyle) { mutableStateOf(false) }
    var dragValue by remember(scale, enabled, sliderStyle) { mutableFloatStateOf(currentValue) }
    val stretch = remember(scale, enabled, sliderStyle) { EndpointStretch() }
    var presented by remember(scale, enabled, sliderStyle) { mutableFloatStateOf(0f) }
    var rawPosition by remember(scale, enabled, sliderStyle) { mutableFloatStateOf(0f) }
    var settling by remember(scale, enabled, sliderStyle) { mutableStateOf(false) }
    var holdingSettle by remember(scale, enabled, sliderStyle) { mutableStateOf(false) }
    var trackStretch by remember(scale, enabled, sliderStyle) { mutableFloatStateOf(0f) }
    val displayedValue = if (dragging) dragValue else currentValue
    val displayedProgress = scale.progress(displayedValue)
    fun submit(next: Float): Boolean {
        if (!enabled || next == displayedValue) return false
        currentOnValueChange(next)
        currentOnValueChangeFinished?.invoke()
        return true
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
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        if (minimumClock != null) {
            val offset = if (!isThumbless) Modifier.offset {
                IntOffset(stretch.trackEdgeOffset(trailing = false, extent = SliderStretchExtent.dp.toPx()).roundToInt(), 0)
            } else Modifier
            SliderSymbol(minimumClock, minimumBackdrop.takeIf { isLifted }, offset) {
                if (minimumValueContent != null) minimumValueContent()
                else Image(requireNotNull(minimumValueImage), null, Modifier.size(20.dp))
            }
        }
        val trackBackdrop = rememberLayerBackdrop()
        val lensOverlay = rememberSheetControlLensOverlay()
        val lensSource = rememberControlLensSource(backdrop, active = appearance.usesRefraction && !isThumbless)
        BoxWithConstraints(
            Modifier.weight(1f).height(40.dp)
                .then(if (maximumBackdrop != null) Modifier.zIndex(1f) else Modifier)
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
            fun restingInput(progress: Float): Float =
                scale.dragInputForPresentation(scale.restingFillProgress(progress, width.toFloat(), inset))

            val stretchExtentPx by rememberUpdatedState(with(density) {
                (if (isThumbless) 20f else SliderStretchExtent).dp.toPx()
            })
            // Read the same snapshot-backed placement in drawing and pointer input.
            val thumbOffset by remember(scale, stretch, width, inset, travel) {
                derivedStateOf {
                    val progress = when {
                        !dragging && !settling -> scale.progress(currentValue)
                        scale.snapsToTicks -> presented
                        else -> scale.continuousProgress(presented, width.toFloat(), inset)
                    }
                    (stretch.thumbCenter(progress, inset, travel, stretchExtentPx) - inset).roundToInt()
                }
            }
            fun present(raw: Float, target: Float = scale.drag(raw)) {
                val position = scale.dragPresentation(raw, target)
                presented = position.coerceIn(scale.enabledRange)
                rawPosition = raw
                if (isThumbless) {
                    val overflow = (raw - raw.coerceIn(scale.enabledRange)) * currentTravel
                    trackStretch = IosSheetMotion.rubberBand(overflow, stretchExtentPx)
                } else {
                    stretch.dragSlider(position, scale.enabledRange, width.toFloat(), stretchExtentPx)
                }
            }
            // One driver feeds the detent curve, the fill and the displaced track edges.
            LaunchedEffect(settling, holdingSettle, displayedProgress, scale, width) {
                if (!settling || holdingSettle) return@LaunchedEffect
                val destination = restingInput(displayedProgress)
                animate(rawPosition, destination, animationSpec = spring(1f, 246.7401f, .00001f)) { position, _ ->
                    if (settling && !holdingSettle) present(position)
                }
                if (settling && !holdingSettle) {
                    present(destination)
                    stretch.release()
                    settling = false
                }
            }
            val usesRefraction by rememberUpdatedState(appearance.usesRefraction)
            val shortFillClip = remember { Path() }
            Box(
                Modifier.fillMaxWidth().height(if (isThumbless || scale.ticks.isNotEmpty()) 24.dp else 6.dp)
                    .then(if (appearance.usesRefraction && !isThumbless && isLifted) {
                        Modifier.layerBackdrop(trackBackdrop, reuseContent = true)
                    } else Modifier)
                    .then(if (isThumbless) Modifier else Modifier.elasticTrack(stretch, ltr, 6f, SliderStretchExtent))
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
                        val left = if (ltr) barStart else size.width - barWidth - barStart
                        val pillTopLeft = Offset(left, top)
                        val pillSize = Size(barWidth, trackHeight)
                        drawRoundRect(track, pillTopLeft, pillSize, rounding)
                        val neutralX = left + scale.fillPosition(barWidth, inset, scale.neutral, ltr)
                        val fillProgress = if (dragging || settling) presented
                        else scale.restingFillProgress(displayedProgress, barWidth, inset)
                        val valueX = left + scale.fillPosition(barWidth, inset, fillProgress, ltr)
                        val fillWidth = abs(valueX - neutralX)
                        val fillLeft = minOf(neutralX, valueX)
                        if (isThumbless && scale.neutral > 0f && scale.neutral < 1f && fillWidth > 0f) {
                            // Extend the inner cap behind the neutral line, then clip it flush.
                            val start = if (valueX < neutralX) valueX else neutralX - trackHeight
                            clipRect(left = fillLeft, right = maxOf(neutralX, valueX)) {
                                drawRoundRect(tint, Offset(start, top), Size(fillWidth + trackHeight, trackHeight), rounding)
                            }
                        } else if (fillWidth >= trackHeight) {
                            drawRoundRect(
                                color = tint,
                                topLeft = Offset(fillLeft, top),
                                size = Size(fillWidth, trackHeight),
                                cornerRadius = rounding,
                            )
                        } else if (fillWidth > 0f) {
                            // Overlapping end caps retain the track radius down to zero progress.
                            val radius = trackHeight / 2f
                            val centerY = size.height / 2f
                            shortFillClip.rewind()
                            shortFillClip.addOval(Rect(Offset(fillLeft + radius, centerY), radius))
                            clipPath(shortFillClip) {
                                drawCircle(tint, radius, Offset(fillLeft + fillWidth - radius, centerY))
                            }
                        }
                    },
            ) {
                if (!isThumbless && scale.ticks.isNotEmpty()) {
                    val tickColor = if (colors.isDark) Color(0xFF48484A) else Color(0xFFC6C6C8)
                    val ticks = remember(scale, tickColor, inset, travel, ltr) {
                        Modifier.fillMaxSize().graphicsLayer().drawBehind {
                            val tickY = size.height / 2f + 8.5.dp.toPx()
                            val radius = 1.5.dp.toPx()
                            for (tick in scale.ticks) {
                                val center = inset + travel * tick.position
                                drawCircle(tickColor, radius, Offset(if (ltr) center else size.width - center, tickY))
                            }
                        }
                    }
                    Box(ticks)
                }
            }
            if (!isThumbless) {
                val localBackdrop = rememberCombinedBackdrop(lensSource.backdrop, trackBackdrop)
                val thumbBackdrop = if (minimumBackdrop != null || maximumBackdrop != null) {
                    rememberCombinedBackdrop(localBackdrop, minimumBackdrop ?: emptyBackdrop(), maximumBackdrop ?: emptyBackdrop())
                } else localBackdrop
                val thumbModifier = if (appearance.usesRefraction) {
                    val activeBackdrop = if (isLifted) thumbBackdrop else emptyBackdrop()
                    remember(activeBackdrop, animation, colors.isDark, tint, thumbTintColor) {
                        Modifier.drawPlainBackdrop(
                            backdrop = activeBackdrop,
                            shape = { Capsule() },
                            effects = {
                                nativeControlLens(
                                    style = NativeControlLensStyle.SliderThumb,
                                    liftProgress = animation.pressProgress,
                                    isDark = colors.isDark,
                                    tint = tint,
                                )
                            },
                            onDrawSurface = if (thumbTintColor.isSpecified) {
                                {
                                    val fillAlpha = 1f - animation.pressProgress.coerceIn(0f, 1f)
                                    drawRect(thumbTint, alpha = fillAlpha)
                                }
                            } else null,
                        )
                    }
                } else {
                    remember(thumbTint) {
                        Modifier.drawBehind {
                            val corner = CornerRadius(size.height / 2f)
                            drawRoundRect(color = thumbTint, cornerRadius = corner)
                            drawRoundRect(
                                color = Color.Black.copy(alpha = .12f),
                                cornerRadius = corner,
                                style = Stroke(width = 1.dp.toPx()),
                            )
                        }
                    }
                }
                PlaceControlLens(lensOverlay.takeIf { appearance.usesRefraction }, active = { isLifted }) {
                    Box(
                        Modifier.align(Alignment.CenterStart)
                            .offset { IntOffset(thumbOffset, 0) }
                            .graphicsLayer {
                                alpha = if (enabled) 1f else .45f
                                // Group opacity allocates a layer; keep the lens shadow outside the thumb bounds.
                                outsets = if (enabled) LayerOutsets.Zero else LayerOutsets(16.dp, 16.dp, 16.dp, 16.dp)
                            }
                            .size(width = 37.dp, height = 24.dp)
                            .nativeControlLensGeometry(
                                NativeControlLensStyle.SliderThumb,
                                horizontalProgress = {
                                    if (usesRefraction) animation.pressProgress else 0f
                                },
                            )
                            .then(thumbModifier),
                    )
                }
            }

            // Keep drag positions in stationary coordinates while the lens moves and expands.
            Box(
                Modifier.fillMaxSize().pointerInput(enabled, scale, sliderStyle, ltr, animation, minimumClock, maximumClock, width, inset) {
                    if (!enabled) return@pointerInput
                    fun logical(x: Float) = if (ltr) x else size.width - x
                    fun progress(x: Float) = (x - currentInset) / currentTravel
                    var feedbackTarget: Float? = null
                    fun updateValue(selection: Float, target: Float) {
                        val tick = scale.tickAt(target)?.position
                        if (tick != null && tick != feedbackTarget) {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                        }
                        feedbackTarget = tick
                        val next = scale.value(selection)
                        if (next == dragValue) return
                        bounce(dragValue, next)
                        dragValue = next
                        if (continuouslyUpdates) currentOnValueChange(next)
                    }

                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val velocity = if (scale.hasDragDetents) VelocityTracker().apply {
                            addPosition(down.uptimeMillis, Offset(logical(down.position.x), 0f))
                        } else null
                        if (!isThumbless) {
                            val restWidth = (2f * currentInset).roundToInt()
                            val restHeight = 24.dp.roundToPx().coerceAtMost(size.height)
                            val lift = if (usesRefraction) animation.pressProgress else 0f
                            val lensWidth = sliderLensDimension(restWidth, lift).roundToInt().coerceAtLeast(1)
                            val lensHeight = sliderLensDimension(restHeight, lift).roundToInt().coerceAtLeast(1)
                            val left = if (ltr) thumbOffset else size.width - restWidth - thumbOffset
                            val centerX = left + (restWidth - lensWidth) / 2 + lensWidth / 2f
                            val centerY = ((size.height - restHeight) / 2f).roundToInt() +
                                (restHeight - lensHeight) / 2 + lensHeight / 2f
                            if (!sliderThumbHit(
                                    down.position.x - centerX, down.position.y - centerY,
                                    lensWidth / 2f, lensHeight / 2f,
                                )
                            ) return@awaitEachGesture
                        }
                        val original = currentValue
                        feedbackTarget = scale.tickAt(scale.progress(original))?.position
                        val start = if (settling) rawPosition else restingInput(scale.progress(original))
                        val grabOffset = logical(down.position.x) - currentInset - currentTravel * start
                        holdingSettle = settling
                        var finished = false
                        animation.press()
                        try {
                            awaitHorizontalControlGesture(
                                down,
                                startOnHorizontalMovement = !isThumbless,
                                retainDragOnConsumedMove = true,
                                onDrag = { change, position, _ ->
                                    if (!dragging) {
                                        settling = false
                                        holdingSettle = false
                                        dragValue = currentValue
                                        dragging = true
                                        currentOnDragStateChange?.invoke(true)
                                    }
                                    val x = logical(position.x)
                                    velocity?.addPosition(change.uptimeMillis, Offset(x, 0f))
                                    val raw = progress(x - grabOffset)
                                    val selection = scale.drag(raw)
                                    present(raw, selection)
                                    val value = scale.trackedProgress(selection, presented, width.toFloat(), currentInset)
                                    updateValue(value, selection)
                                },
                                onDragEnd = { up, position ->
                                    finished = true
                                    if (velocity != null) {
                                        val x = logical(position.x)
                                        velocity.addPosition(up.uptimeMillis, Offset(x, 0f))
                                        val projected = sliderReleasePosition(
                                            rawPosition * currentTravel, velocity.calculateVelocity().x, 10.dp.toPx(),
                                        )
                                        val target = scale.drag(projected / currentTravel)
                                        updateValue(target, target)
                                    }
                                    if (!continuouslyUpdates && dragValue != currentValue) currentOnValueChange(dragValue)
                                    currentOnValueChangeFinished?.invoke()
                                },
                            )
                        } finally {
                            val wasDragging = dragging
                            if (wasDragging && !finished && continuouslyUpdates && dragValue != original) {
                                currentOnValueChange(original)
                            }
                            settling = wasDragging || settling
                            holdingSettle = false
                            dragging = false
                            animation.release()
                            if (wasDragging) currentOnDragStateChange?.invoke(false)
                        }
                    }
                },
            )
        }
        if (maximumClock != null) {
            val offset = if (!isThumbless) Modifier.offset {
                IntOffset(stretch.trackEdgeOffset(trailing = true, extent = SliderStretchExtent.dp.toPx()).roundToInt(), 0)
            } else Modifier
            SliderSymbol(maximumClock, maximumBackdrop.takeIf { isLifted }, offset) {
                if (maximumValueContent != null) maximumValueContent()
                else Image(requireNotNull(maximumValueImage), null, Modifier.size(20.dp))
            }
        }
    }
}

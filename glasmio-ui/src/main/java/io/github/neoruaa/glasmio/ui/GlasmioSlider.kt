package io.github.neoruaa.glasmio.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import kotlinx.coroutines.launch
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.scale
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
    val captureSymbols = appearance.usesRefraction && !isThumbless
    val minimumBackdrop = if (captureSymbols && hasMinimum) rememberLayerBackdrop() else null
    val maximumBackdrop = if (captureSymbols && hasMaximum) rememberLayerBackdrop() else null
    val symbolScope = rememberCoroutineScope()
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
    val currentEnabled by rememberUpdatedState(enabled)
    val currentValue by rememberUpdatedState(scale.resolve(value))
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)
    val currentOnDragStateChange by rememberUpdatedState(onDragStateChange)
    val continuouslyUpdates by rememberUpdatedState(isContinuous)
    val haptics by rememberUpdatedState(LocalHapticFeedback.current)
    var dragging by remember(scale, enabled, sliderStyle) { mutableStateOf(false) }
    var dragValue by remember(scale, enabled, sliderStyle) { mutableFloatStateOf(currentValue) }
    var dragPresentation by remember(scale, enabled, sliderStyle) { mutableFloatStateOf(scale.progress(currentValue)) }
    val stretch = rememberEndpointStretch()
    var trackStretch by remember(scale, enabled, sliderStyle) { mutableFloatStateOf(0f) }
    val displayedValue = if (dragging) dragValue else currentValue
    val displayedProgress = scale.progress(displayedValue)
    val animatedProgress = if (scale.hasDragDetents) {
        animateFloatAsState(
            if (dragging) dragPresentation.coerceIn(scale.enabledRange) else displayedProgress,
            if (dragging) snap() else spring(dampingRatio = 1f, stiffness = 246.7401f),
            label = "Slider detent",
        )
    } else null
    val drawnProgress = {
        when {
            dragging -> dragPresentation.coerceIn(scale.enabledRange)
            animatedProgress != null -> animatedProgress.value.coerceIn(0f, 1f)
            else -> displayedProgress
        }
    }
    val currentDrawnProgress by rememberUpdatedState(drawnProgress)

    fun submit(next: Float): Boolean {
        if (!enabled || next == displayedValue) return false
        currentOnValueChange(next)
        currentOnValueChangeFinished?.invoke()
        return true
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
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        if (minimumClock != null) {
            val offset = if (!isThumbless) Modifier.offset {
                IntOffset(stretch.trackEdgeOffset(trailing = false, extent = SliderStretchExtent.dp.toPx()).roundToInt(), 0)
            } else Modifier
            SliderSymbol(minimumClock, minimumBackdrop, offset) {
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
            val stretchExtentPx by rememberUpdatedState(with(density) {
                (if (isThumbless) 20f else SliderStretchExtent).dp.toPx()
            })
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
                        val neutralX = left + sliderBarPosition(barWidth, scale.neutral, ltr)
                        val valueX = left + sliderBarPosition(barWidth, drawnProgress(), ltr)
                        clipRect(left = minOf(neutralX, valueX), right = maxOf(neutralX, valueX)) {
                            drawRoundRect(tint, pillTopLeft, pillSize, rounding)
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
                            .offset {
                                val center = stretch.thumbCenter(drawnProgress(), inset, travel, stretchExtentPx)
                                IntOffset((center - inset).roundToInt(), 0)
                            }
                            .graphicsLayer {
                                alpha = if (enabled) 1f else .45f
                                // Group opacity allocates a layer; keep the lens shadow outside the thumb bounds.
                                outsets = if (enabled) LayerOutsets.Zero else LayerOutsets(16.dp, 16.dp, 16.dp, 16.dp)
                            }
                            .size(width = 37.dp, height = 24.dp)
                            .nativeControlLensGeometry(
                                NativeControlLensStyle.SliderThumb,
                                horizontalProgress = {
                                    if (appearance.usesRefraction) animation.pressProgress else 0f
                                },
                            )
                            .then(thumbGlassModifier),
                    )
                }
            }

            // Keep drag positions in stationary coordinates while the lens moves and expands.
            Box(
                Modifier.fillMaxSize().pointerInput(enabled, scale, sliderStyle, ltr, animation, minimumClock, maximumClock) {
                    if (!enabled) return@pointerInput
                    fun logical(x: Float) = if (ltr) x else size.width - x
                    fun progress(x: Float) = (x - currentInset) / currentTravel
                    fun updateValue(selection: Float) {
                        val next = scale.value(selection)
                        if (next == dragValue) return
                        bounce(dragValue, next)
                        dragValue = next
                        if (scale.tickAt(selection) != null) {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                        }
                        if (continuouslyUpdates) currentOnValueChange(next)
                    }

                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val velocity = if (scale.hasDragDetents) VelocityTracker().apply {
                            addPosition(down.uptimeMillis, Offset(logical(down.position.x), 0f))
                        } else null
                        val thumbCenter = currentInset + currentTravel * scale.progress(currentValue)
                        val distanceFromThumb = logical(down.position.x) - thumbCenter
                        val drawnCenter = stretch.thumbCenter(
                            currentDrawnProgress(), currentInset, currentTravel, stretchExtentPx,
                        )
                        val grabbedThumb = !isThumbless && abs(logical(down.position.x) - drawnCenter) <= currentInset
                        val grabOffset = if (grabbedThumb || isThumbless) distanceFromThumb else 0f
                        var finished = false
                        animation.press()
                        try {
                            awaitHorizontalControlGesture(
                                down,
                                startOnHorizontalMovement = grabbedThumb,
                                onTap = if (isThumbless) null else { up ->
                                    val target = if (grabbedThumb) currentValue
                                    else scale.value(scale.select(progress(logical(up.position.x))))
                                    if (target != currentValue) {
                                        bounce(currentValue, target)
                                        if (scale.snapsToTicks) haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                                        currentOnValueChange(target)
                                    }
                                    currentOnValueChangeFinished?.invoke()
                                },
                                onDrag = { change, position, _ ->
                                    if (!dragging) {
                                        dragValue = currentValue
                                        dragging = true
                                        currentOnDragStateChange?.invoke(true)
                                    }
                                    val x = logical(position.x)
                                    velocity?.addPosition(change.uptimeMillis, Offset(x, 0f))
                                    val raw = progress(x - grabOffset)
                                    val selection = scale.drag(raw)
                                    dragPresentation = scale.dragPresentation(raw, selection)
                                    if (isThumbless) {
                                        val overflow = (raw - raw.coerceIn(scale.enabledRange)) * currentTravel
                                        trackStretch = IosSheetMotion.rubberBand(overflow, stretchExtentPx)
                                    } else {
                                        stretch.dragSlider(dragPresentation, scale.enabledRange, size.width.toFloat(), stretchExtentPx)
                                    }
                                    updateValue(if (scale.snapsToTicks) selection else dragPresentation.coerceIn(scale.enabledRange))
                                },
                                onDragEnd = { up, position ->
                                    finished = true
                                    if (velocity != null) {
                                        val x = logical(position.x)
                                        velocity.addPosition(up.uptimeMillis, Offset(x, 0f))
                                        val projected = sliderReleasePosition(x - grabOffset, velocity.calculateVelocity().x, 10.dp.toPx())
                                        updateValue(scale.drag(progress(projected)))
                                    }
                                    if (!continuouslyUpdates && dragValue != currentValue) currentOnValueChange(dragValue)
                                    currentOnValueChangeFinished?.invoke()
                                },
                            )
                        } finally {
                            val wasDragging = dragging
                            val finishCancelledDrag = wasDragging && !finished && continuouslyUpdates && currentEnabled
                            dragging = false
                            stretch.release()
                            animation.release()
                            if (finishCancelledDrag) currentOnValueChangeFinished?.invoke()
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
            SliderSymbol(maximumClock, maximumBackdrop, offset) {
                if (maximumValueContent != null) maximumValueContent()
                else Image(requireNotNull(maximumValueImage), null, Modifier.size(20.dp))
            }
        }
    }
}

package io.github.neoruaa.glasmio.ui

import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.draw.drawWithCache
import io.github.neoruaa.glasmio.core.*
import io.github.neoruaa.glasmio.glass.*
import io.github.neoruaa.glasmio.icons.*

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as colorLerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.emptyBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCombinedBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.glass.render.drawPlainBackdrop
import com.kyant.capsule.ContinuousRoundedRectangle
import com.kyant.shapes.Capsule
import io.github.neoruaa.glasmio.glass.DampedDragAnimation

internal val LocalMergedGlassCards = staticCompositionLocalOf { false }

/** Resize the rendered lens while retaining its resting layout and input bounds. */
internal fun Modifier.nativeControlLensGeometry(
    style: NativeControlLensStyle,
    horizontalProgress: () -> Float,
    verticalProgress: () -> Float = horizontalProgress,
): Modifier = layout { measurable, constraints ->
    val restingWidth = constraints.maxWidth
    val restingHeight = constraints.maxHeight
    val horizontal = horizontalProgress()
    val vertical = verticalProgress()
    val width = when (style) {
        NativeControlLensStyle.SwitchThumb -> restingWidth * (1f + (58f / 37f - 1f) * horizontal)
        NativeControlLensStyle.SliderThumb -> restingWidth * (1f + .55f * horizontal)
        NativeControlLensStyle.SegmentedIndicator -> restingWidth + 24.dp.toPx() * horizontal
        NativeControlLensStyle.TabBarIndicator -> restingWidth + 16.dp.toPx() * horizontal
    }.fastRoundToInt().coerceAtLeast(1)
    val height = when (style) {
        NativeControlLensStyle.SwitchThumb -> restingHeight * (1f + (38.333333f / 24f - 1f) * vertical)
        NativeControlLensStyle.SliderThumb -> restingHeight * (1f + .55f * vertical)
        NativeControlLensStyle.SegmentedIndicator,
        NativeControlLensStyle.TabBarIndicator -> restingHeight + 16.dp.toPx() * vertical
    }.fastRoundToInt().coerceAtLeast(1)
    val placeable = measurable.measure(Constraints.fixed(width, height))
    layout(restingWidth, restingHeight) {
        placeable.place((restingWidth - width) / 2, (restingHeight - height) / 2)
    }
}

/**
 * iOS 27 switch: 63 x 28 dp track and 37 x 24 dp elastic liquid thumb.
 * The checked track defaults to system green; [onTintColor] provides an explicit override.
 */
@Composable
fun GlasmioSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    backdrop: Backdrop = emptyBackdrop(),
    onTintColor: Color = Color.Unspecified,
) {
    val colors = LocalGlassColors.current
    val appearance = LocalGlassAppearance.current
    val rowContentAlpha = LocalOptionRowContentAlpha.current
    val onColor = if (onTintColor == Color.Unspecified) {
        if (colors.isDark) Color(0xFF30D158) else Color(0xFF34C759)
    } else onTintColor
    val track = if (colors.isDark) Color(0xFF59595E) else Color(0xFFC5C5C7)
    val density = LocalDensity.current
    val ltr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val travelPx = with(density) { 22.dp.toPx() }
    val scope = rememberCoroutineScope()
    val currentEnabled by rememberUpdatedState(enabled)
    val currentChecked by rememberUpdatedState(checked)
    val currentOnCheckedChange by rememberUpdatedState(onCheckedChange)
    var didDrag by remember { mutableStateOf(false) }
    var fraction by remember { mutableFloatStateOf(if (checked) 1f else 0f) }
    val animation = remember(scope, travelPx, ltr) {
        DampedDragAnimation(
            animationScope = scope,
            initialValue = fraction,
            valueRange = 0f..1f,
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 1.5f,
            onDragStarted = {},
            onDragStopped = {
                if (!currentEnabled) return@DampedDragAnimation
                fraction = if (didDrag) {
                    if (fraction >= 0.5f) 1f else 0f
                } else if (currentChecked) 0f else 1f
                didDrag = false
                updateValue(fraction)
                currentOnCheckedChange(fraction == 1f)
            },
            onDrag = { _, dragAmount ->
                if (!currentEnabled) return@DampedDragAnimation
                didDrag = didDrag || dragAmount.x != 0f
                val delta = dragAmount.x / travelPx
                fraction = if (ltr) (fraction + delta).fastCoerceIn(0f, 1f)
                else (fraction - delta).fastCoerceIn(0f, 1f)
                updateValue(fraction)
            },
            consumeGestures = true,
            horizontalDragOnly = true,
            onDragCancelled = {
                didDrag = false
                fraction = if (currentChecked) 1f else 0f
                updateValue(fraction)
            },
            lensStyle = NativeControlLensStyle.SwitchThumb,
        )
    }
    LaunchedEffect(checked, enabled, animation) {
        didDrag = false
        val target = if (checked) 1f else 0f
        if (target != fraction || target != animation.targetValue) {
            fraction = target
            // Restored preferences and parent-row changes are not thumb presses.
            animation.animateToValue(target, animatePress = false)
        }
    }

    val isLifted by remember(animation) { derivedStateOf { animation.pressProgress > 0.0001f } }
    val lensOverlay = rememberSheetControlLensOverlay()
    val lensSource = rememberControlLensSource(backdrop, active = appearance.usesRefraction)
    val trackBackdrop = rememberLayerBackdrop()
    val thumbBackdrop = rememberCombinedBackdrop(lensSource.backdrop, trackBackdrop)
    val restingThumbModifier = remember(animation) {
        Modifier.graphicsLayer {
            // Velocity deformation is independent of the native lens's measured lift.
            val velocity = animation.velocity / 50f
            scaleX = 1f / (1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f))
            scaleY = 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
        }.background(Color.White, Capsule())
    }
    val thumbGlassModifier = remember(thumbBackdrop, animation, appearance, colors.isDark, onColor) {
        Modifier.drawPlainBackdrop(
            backdrop = if (appearance.usesRefraction) thumbBackdrop else emptyBackdrop(),
            shape = { Capsule() },
            effects = {
                if (appearance.usesRefraction) {
                    nativeControlLens(
                        style = NativeControlLensStyle.SwitchThumb,
                        liftProgress = animation.pressProgress,
                        isDark = colors.isDark,
                        tint = onColor,
                    )
                }
            },
            layerBlock = {
                // Velocity deformation is independent of the native lens's measured lift.
                val velocity = animation.velocity / 50f
                scaleX = 1f / (1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f))
                scaleY = 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
            },
            onDrawSurface = {
                if (!appearance.usesRefraction) drawRect(Color.White)
            },
        )
    }
    Box(
        modifier = Modifier.offset(x = if (LocalOptionTrailing.current) 2.dp else 0.dp).then(modifier)
            .swipeBackExcluded(enabled)
            .alpha(if (enabled || rowContentAlpha < 1f) 1f else 0.5f)
            .size(width = 63.dp, height = 28.dp)
            .then(lensSource.modifier)
            .then(lensOverlay?.anchorModifier ?: Modifier)
            .semantics(mergeDescendants = true) {
                role = Role.Switch
                toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
                if (!enabled) disabled()
                onClick {
                    if (currentEnabled) currentOnCheckedChange(!currentChecked)
                    currentEnabled
                }
            }
            .then(if (enabled) animation.modifier else Modifier),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .then(if (appearance.usesRefraction && isLifted) Modifier.layerBackdrop(trackBackdrop, reuseContent = true) else Modifier)
                .drawWithCache {
                    val outline = ConvexCapsule.createOutline(size, layoutDirection, this)
                    onDrawBehind { drawOutline(outline, colorLerp(track, onColor, animation.value)) }
                }
                .size(width = 63.dp, height = 28.dp),
        )
        val thumb: @Composable BoxScope.() -> Unit = {
            Box(
                Modifier.align(Alignment.CenterStart)
                    .graphicsLayer {
                        val padding = 2.dp.toPx()
                        translationX = if (ltr) lerp(padding, padding + travelPx, animation.value)
                        else lerp(-padding, -(padding + travelPx), animation.value)
                    }
                    .size(width = 37.dp, height = 24.dp)
                    .nativeControlLensGeometry(
                        NativeControlLensStyle.SwitchThumb,
                        horizontalProgress = { if (appearance.usesRefraction) animation.pressProgress else 0f },
                    )
                    .then(if (appearance.usesRefraction && isLifted) thumbGlassModifier else restingThumbModifier),
            )
        }
        PlaceControlLens(lensOverlay.takeIf { appearance.usesRefraction }, active = { isLifted }, content = thumb)
    }
}

/**
 * iOS 27 liquid slider with immediate local drag feedback.
 * The caller owns [value]; use local preview state when persisting changes asynchronously.
 */
@Composable
fun GlasmioSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    enabled: Boolean = true,
    backdrop: Backdrop = emptyBackdrop(),
    onValueChangeFinished: (() -> Unit)? = null,
) {
    require(value.isFinite()) { "Slider value must be finite." }
    require(valueRange.start.isFinite() && valueRange.endInclusive.isFinite() &&
        valueRange.start < valueRange.endInclusive &&
        (valueRange.endInclusive - valueRange.start).isFinite()) {
        "Slider range must have finite, increasing bounds and a finite span."
    }
    val colors = LocalGlassColors.current
    val appearance = LocalGlassAppearance.current
    val light = !colors.isDark
    val accent = colors.accent
    val track = (if (light) {
        Color(0xFF787878).copy(alpha = 0.20f)
    } else {
        Color(0xFF787880).copy(alpha = 0.36f)
    }).let {
        if (appearance.reduceTransparency) it.compositeOver(colors.elevatedBackground) else it
    }
    val trackBackdrop = rememberLayerBackdrop()
    val lensOverlay = rememberSheetControlLensOverlay()
    val lensSource = rememberControlLensSource(backdrop, active = appearance.usesRefraction)
    val currentEnabled by rememberUpdatedState(enabled)
    val currentValue by rememberUpdatedState(value.coerceIn(valueRange))
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)
    var dragValue by remember(valueRange, enabled) {
        mutableFloatStateOf(value.coerceIn(valueRange))
    }
    var dragging by remember(valueRange, enabled) { mutableStateOf(false) }
    val displayedValue = if (dragging) dragValue else currentValue
    val updateValue by rememberUpdatedState<(Float) -> Unit> { next ->
        val target = next.coerceIn(valueRange)
        val previous = if (dragging) dragValue else currentValue
        if (dragging) dragValue = target
        if (target != previous) currentOnValueChange(target)
    }
    val progress = {
        (displayedValue - valueRange.start) / (valueRange.endInclusive - valueRange.start)
    }

    BoxWithConstraints(
        modifier
            .swipeBackExcluded(enabled)
            .fillMaxWidth()
            .height(40.dp)
            .then(lensSource.modifier)
            .then(lensOverlay?.anchorModifier ?: Modifier)
            .progressSemantics(displayedValue, valueRange)
            .semantics {
                if (!enabled) disabled()
                setProgress { requested ->
                    if (!enabled || !requested.isFinite()) {
                        false
                    } else {
                        val target = requested.coerceIn(valueRange)
                        if (target == displayedValue) {
                            false
                        } else {
                            updateValue(target)
                            currentOnValueChangeFinished?.invoke()
                            true
                        }
                    }
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val trackWidth = constraints.maxWidth
        val thumbWidthPx = with(LocalDensity.current) { 37.dp.roundToPx() }.coerceAtMost(trackWidth)
        val ltr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val currentTrackWidth by rememberUpdatedState(trackWidth)
        val currentThumbWidth by rememberUpdatedState(thumbWidthPx)
        val currentLtr by rememberUpdatedState(ltr)
        val scope = rememberCoroutineScope()
        val animation = remember(scope, valueRange, enabled) {
            DampedDragAnimation(
                animationScope = scope,
                initialValue = value.fastCoerceIn(valueRange.start, valueRange.endInclusive),
                valueRange = valueRange,
                visibilityThreshold = (valueRange.endInclusive - valueRange.start) / 1000f,
                initialScale = 1f,
                pressedScale = 1.5f,
                onDragStarted = {},
                onDragStopped = {},
                onDrag = { _, _ -> },
                lensStyle = NativeControlLensStyle.SliderThumb,
            )
        }
        val updateFromPosition by rememberUpdatedState<(Float) -> Unit> { x ->
            val fraction = ((x - currentThumbWidth / 2f) /
                (currentTrackWidth - currentThumbWidth).coerceAtLeast(1)).coerceIn(0f, 1f)
            updateValue(
                if (currentLtr) lerp(valueRange.start, valueRange.endInclusive, fraction)
                else lerp(valueRange.endInclusive, valueRange.start, fraction),
            )
        }
        val finishGesture by rememberUpdatedState {
            if (currentEnabled) currentOnValueChangeFinished?.invoke()
            dragging = false
            animation.release()
        }
        val thumbBackdrop = rememberCombinedBackdrop(lensSource.backdrop, trackBackdrop)
        val thumbGlassModifier = remember(thumbBackdrop, animation, appearance, colors.isDark, accent) {
            Modifier.drawPlainBackdrop(
                backdrop = if (appearance.usesRefraction) thumbBackdrop else emptyBackdrop(),
                shape = { Capsule() },
                effects = {
                    if (appearance.usesRefraction) {
                        nativeControlLens(
                            style = NativeControlLensStyle.SliderThumb,
                            liftProgress = animation.pressProgress,
                            isDark = colors.isDark,
                            tint = accent,
                        )
                    }
                },
                onDrawSurface = {
                    if (!appearance.usesRefraction) {
                        drawRect(Color.White)
                        drawRoundRect(
                            color = Color.Black.copy(alpha = 0.12f),
                            cornerRadius = CornerRadius(size.height / 2f),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()),
                        )
                    }
                },
            )
        }
        Box(
            Modifier.then(if (appearance.usesRefraction) Modifier.layerBackdrop(trackBackdrop, reuseContent = true) else Modifier)
                .fillMaxWidth(),
        ) {
            Box(
                Modifier
                    .background(track, ConvexCapsule)
                    .height(6.dp)
                    .fillMaxWidth(),
            )
            Box(
                Modifier
                    .background(accent, ConvexCapsule)
                    .height(6.dp)
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        val width = (constraints.maxWidth * progress()).fastRoundToInt()
                        layout(width, placeable.height) { placeable.place(0, 0) }
                    },
            )
        }
        val thumb: @Composable BoxScope.() -> Unit = {
            Box(
                Modifier.align(Alignment.CenterStart)
                    .offset {
                        // Place the lens before it records the backdrop for this position.
                        IntOffset(((trackWidth - thumbWidthPx) * progress()).fastRoundToInt(), 0)
                    }
                    .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
                    .size(width = 37.dp, height = 24.dp)
                    .nativeControlLensGeometry(
                        NativeControlLensStyle.SliderThumb,
                        horizontalProgress = { if (appearance.usesRefraction) animation.pressProgress else 0f },
                    )
                    .then(thumbGlassModifier),
            )
        }
        val isLifted by remember(animation) { derivedStateOf { animation.pressProgress > 0f } }
        PlaceControlLens(lensOverlay.takeIf { appearance.usesRefraction }, active = { isLifted }, content = thumb)
        // Use a stationary input surface. Measuring deltas in the translated thumb's
        // coordinates subtracts its own movement and makes dragging feel damped.
        Box(
            Modifier.fillMaxSize()
                .pointerInput(enabled, valueRange, animation) {
                    if (!enabled) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        animation.press()
                        try {
                            awaitHorizontalControlGesture(
                                down,
                                onTap = { up ->
                                    updateFromPosition(up.position.x)
                                    currentOnValueChangeFinished?.invoke()
                                },
                                onDrag = { _, position, _ ->
                                    if (!dragging) {
                                        dragValue = currentValue
                                        dragging = true
                                    }
                                    updateFromPosition(position.x)
                                },
                            )
                        } finally {
                            if (dragging) finishGesture() else animation.release()
                        }
                    }
                },
        )
    }
}

@Composable
fun GlasmioCard(
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") backdrop: Backdrop = LocalGlassBackdrop.current,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalGlassColors.current
    val merged = LocalMergedGlassCards.current
    val sheetMaterial = if (merged) null else LocalIosSheetMaterialContext.current
    Box(
        modifier = (if (sheetMaterial != null) modifier.sheetCardGroup() else modifier)
            .then(
                if (merged) {
                    Modifier.drawBehind {
                        val inset = 20.dp.toPx()
                        drawLine(
                            colors.separator,
                            Offset(inset, 0f),
                            Offset(size.width - inset, 0f),
                            1.dp.toPx(),
                        )
                    }
                } else {
                    val shape = ContinuousRoundedRectangle(LocalGlassDimensions.current.regularCornerRadius)
                    // A sheet cell samples the moving sheet, so a retained layer would re-render every frame.
                    (if (sheetMaterial != null) Modifier.clip(shape) else Modifier.clipShapeInLayer(shape)).then(
                        if (sheetMaterial != null) {
                            Modifier.sheetCellBackground(sheetMaterial, LocalIosSheetBackdrop.current, shape)
                        } else {
                            Modifier.background(colors.elevatedBackground)
                                .controlLensBackground(shape) { drawRect(colors.elevatedBackground) }
                        },
                    )
                },
            )
            .then(
                if (onClick != null) Modifier.clickable(
                    interactionSource = null,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                ) else Modifier,
            ),
        content = {
            CompositionLocalProvider(
                LocalContentColor provides colors.content,
                LocalGlassContentColor provides colors.content,
            ) {
                content()
            }
        },
    )
}

/**
 * A compact glass selector. Labels remain the accessibility names when [itemContent] supplies icons.
 *
 * A null or unmatched [selected] leaves every item unselected. With [deferSelection], a drag submits
 * [onSelected] and returns to the confirmed [selected] until the caller updates it. Custom content
 * is composed in the visible track and in the indicator's optical source.
 */
@Composable
fun <T> GlasmioSegmentedControl(
    items: List<Pair<T, String>>,
    selected: T?,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = emptyBackdrop(),
    positionAnimation: Animatable<Float, AnimationVector1D>? = null,
    height: Dp = 32.dp,
    enabled: Boolean = true,
    deferSelection: Boolean = false,
    itemContent: (@Composable BoxScope.(value: T, selected: Boolean) -> Unit)? = null,
) {
    require(items.isNotEmpty())
    require(height.value.isFinite() && height > 4.dp) { "Segment height must be finite and greater than 4 dp." }
    val colors = LocalGlassColors.current
    val appearance = LocalGlassAppearance.current
    val isLight = !colors.isDark
    val selectedIndex = if (selected == null) -1 else items.indexOfFirst { it.first == selected }
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    val currentEnabled by rememberUpdatedState(enabled)
    val currentDeferSelection by rememberUpdatedState(deferSelection)
    val currentItems by rememberUpdatedState(items)
    val currentOnSelected by rememberUpdatedState(onSelected)
    val scope = rememberCoroutineScope()
    val tabsBackdrop = rememberLayerBackdrop()
    val trackBackdrop = rememberLayerBackdrop()
    val lensSource = rememberControlLensSource(backdrop, active = appearance.usesRefraction)
    val indicatorBackdrop = rememberCombinedBackdrop(lensSource.backdrop, trackBackdrop)
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val trackColor = colors.segmentedControlBackground.let {
        if (appearance.reduceTransparency) it.compositeOver(colors.elevatedBackground) else it
    }
    val indicatorHeight = height - 4.dp
    val indicatorColor = if (isLight) Color.White else Color(0xFF636366)
    val lensOverlay = rememberSheetControlLensOverlay()

    val dragCoordinateSpace = remember { mutableStateOf<LayoutCoordinates?>(null) }
    BoxWithConstraints(
        modifier.swipeBackExcluded(enabled).height(height).selectableGroup().alpha(if (enabled) 1f else 0.45f)
            .then(lensSource.modifier)
            .onGloballyPositioned { dragCoordinateSpace.value = it }
            .then(lensOverlay?.anchorModifier ?: Modifier),
    ) {
        val density = LocalDensity.current
        val contentWidthPx = constraints.maxWidth.coerceAtLeast(items.size).toFloat()
        val tabWidthPx = contentWidthPx / items.size
        val insetPx = with(density) { 2.dp.toPx() }
        val indicatorWidthPx = (tabWidthPx - 2f * insetPx).coerceAtLeast(1f)
        val indicatorHeightPx = with(density) { indicatorHeight.toPx() }
        fun positionOf(index: Int): Float = index.coerceAtLeast(0) * tabWidthPx
        fun logicalX(position: Offset): Float = if (isLtr) position.x else contentWidthPx - position.x
        fun indexAt(x: Float): Int = (x / tabWidthPx).toInt().coerceIn(0, items.lastIndex)

        val motion = remember(scope, tabWidthPx, indicatorWidthPx, indicatorHeightPx, density, items.size, isLtr, positionAnimation) {
            var touchAnchor = 0f
            NavigationTabMotion(
                animationScope = scope,
                isTopBar = false,
                density = density.density,
                initialCenterPx = positionAnimation?.value?.times(tabWidthPx) ?: positionOf(selectedIndex),
                initialWidthPx = indicatorWidthPx,
                heightPx = indicatorHeightPx,
                dragCoordinateSpace = { dragCoordinateSpace.value },
                onDragStarted = { position ->
                    val x = logicalX(position)
                    touchAnchor = (x - centerPx - tabWidthPx / 2f).coerceIn(-indicatorWidthPx / 2f, indicatorWidthPx / 2f)
                },
                onDragStopped = { position, isTap ->
                    val target = indexAt(logicalX(position))
                    val restingIndex = if (currentDeferSelection || isTap) currentSelectedIndex else target
                    moveTo(positionOf(if (restingIndex >= 0) restingIndex else target), indicatorWidthPx)
                    if (currentEnabled) currentOnSelected(currentItems[target].first)
                },
                onDragCancelled = {
                    moveTo(positionOf(currentSelectedIndex), indicatorWidthPx)
                },
                onDrag = { position, _ ->
                    val center = (logicalX(position) - tabWidthPx / 2f - touchAnchor)
                        .coerceIn(0f, positionOf(items.lastIndex))
                    moveTo(center, indicatorWidthPx, tracking = true)
                },
                sharedPositionAnimation = positionAnimation,
                positionStepPx = tabWidthPx,
            )
        }
        var pressedIndex by remember(motion) { mutableIntStateOf(-1) }
        LaunchedEffect(selectedIndex, enabled, motion) {
            if (!enabled) motion.cancelPress()
            if (selectedIndex >= 0 && !motion.isDragging) motion.moveTo(positionOf(selectedIndex), indicatorWidthPx)
        }
        val onUserSelected: (T) -> Unit = remember(motion) {
            { value ->
                if (currentEnabled) {
                    motion.press()
                    currentOnSelected(value)
                    motion.release()
                }
            }
        }
        val useGlass by remember(motion, appearance.usesRefraction) {
            derivedStateOf { appearance.usesRefraction && motion.pressProgress > 0f }
        }
        // Hand off the original resting fill early in the lens's lift spring.
        val glassOpacity = { (motion.pressProgress / 0.15f).coerceIn(0f, 1f) }

        Box(
            Modifier.fillMaxSize()
                .then(if (useGlass) Modifier.layerBackdrop(trackBackdrop, reuseContent = true) else Modifier)
                .background(trackColor, ConvexCapsule),
        )
        val indicatorPosition = Modifier
            .graphicsLayer {
                val center = tabWidthPx / 2f + motion.centerPx
                val physicalCenter = if (isLtr) center else contentWidthPx - center
                translationX = physicalCenter - size.width / 2f
                translationY = insetPx
            }
            .height(indicatorHeight)
            .layout { measurable, constraints ->
                val width = indicatorWidthPx.fastRoundToInt()
                val child = measurable.measure(Constraints.fixed(width, constraints.maxHeight))
                layout(width, child.height) { child.place(0, 0) }
            }
        if (selectedIndex >= 0) {
            Box(Modifier.align(AbsoluteAlignment.TopLeft).then(indicatorPosition).graphicsLayer {
                if (appearance.usesRefraction) alpha = 1f - glassOpacity()
                scaleX = motion.scaleX
                scaleY = motion.scaleY
                translationX = if (isLtr) motion.flexOffsetPx else -motion.flexOffsetPx
            }.background(indicatorColor, Capsule()))
        }
        Row(
            Modifier.fillMaxSize().clip(ConvexCapsule).padding(vertical = 2.dp),
        ) {
            SegmentedTabContent(items, selectedIndex, pressedIndex, onUserSelected, enabled, itemContent)
        }
        if (useGlass) {
            Row(
                Modifier.fillMaxSize()
                    .clearAndSetSemantics { }
                    .alpha(0f)
                    .layerBackdrop(tabsBackdrop)
                    .drawWithContent {
                        if (drawContext.graphicsLayer === tabsBackdrop.graphicsLayer) drawContent()
                    }
                    .padding(vertical = 2.dp),
            ) {
                SegmentedTabContent(
                    items, selectedIndex, pressedIndex, onUserSelected, enabled = false, itemContent,
                    interactive = false,
                )
            }
        }
        val lens: @Composable BoxScope.() -> Unit = {
            if (useGlass) {
                Box(Modifier.align(AbsoluteAlignment.TopLeft).then(indicatorPosition).clearAndSetSemantics { }) {
                    Box(
                        Modifier.fillMaxSize()
                            .nativeControlLensGeometry(NativeControlLensStyle.TabBarIndicator, { motion.pressProgress })
                            .drawPlainBackdrop(
                                backdrop = indicatorBackdrop,
                                shape = { Capsule() },
                                effects = {
                                    nativeControlLens(
                                        style = NativeControlLensStyle.TabBarIndicator,
                                        liftProgress = motion.pressProgress,
                                        isDark = !isLight,
                                        liftedContent = tabsBackdrop,
                                    )
                                },
                                layerBlock = {
                                    alpha = glassOpacity()
                                    scaleX = motion.scaleX
                                    scaleY = motion.scaleY
                                    translationX = if (isLtr) motion.flexOffsetPx else -motion.flexOffsetPx
                                },
                            ),
                    )
                }
            }
        }
        PlaceControlLens(lensOverlay.takeIf { appearance.usesRefraction }, active = { useGlass }, content = lens)
        if (appearance.usesRefraction && enabled) NavigationIndicatorLensWarmup(isDark = !isLight)
        if (enabled) {
            // Input stays stationary while the selection previews, stretches and settles.
            val canTrackFrom: (Offset) -> Boolean = remember(motion) {
                { indexAt(logicalX(it)) == currentSelectedIndex }
            }
            val onPressChange: (Offset?) -> Unit = remember(motion) {
                { position ->
                    pressedIndex = position?.let { indexAt(logicalX(it)) }
                        ?.takeUnless { it == currentSelectedIndex } ?: -1
                }
            }
            Box(Modifier.fillMaxSize().then(motion.gestureModifier(
                canTrackFrom = canTrackFrom,
                onPressChange = onPressChange,
            )))
        }
    }
}

@Composable
private fun <T> androidx.compose.foundation.layout.RowScope.SegmentedTabContent(
    items: List<Pair<T, String>>,
    selectedIndex: Int,
    pressedIndex: Int,
    onSelected: (T) -> Unit,
    enabled: Boolean,
    itemContent: (@Composable BoxScope.(value: T, selected: Boolean) -> Unit)?,
    interactive: Boolean = true,
) {
    val colors = LocalGlassColors.current
    items.forEachIndexed { index, (key, label) ->
        val isSelected = index == selectedIndex
        val pressed = index == pressedIndex
        val contentColor by animateColorAsState(
            targetValue = if (pressed) colors.secondaryContent else colors.content,
            animationSpec = tween(if (pressed) 60 else 140),
            label = "Segment press color",
        )
        Box(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(ConvexCapsule)
                .then(if (interactive) Modifier.selectable(
                    selected = isSelected,
                    enabled = enabled,
                    interactionSource = null,
                    indication = null,
                    role = Role.Tab,
                    onClick = { if (enabled) onSelected(key) },
                ) else Modifier)
                .then(if (itemContent != null) Modifier.semantics { contentDescription = label } else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            if (itemContent == null) Text(
                label,
                style = IosTypography.caption.copy(fontSize = 13.sp, lineHeight = 15.513672.sp),
                color = contentColor,
                fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                maxLines = 1,
            ) else CompositionLocalProvider(
                LocalContentColor provides contentColor,
                LocalGlassContentColor provides contentColor,
            ) {
                Box(Modifier.clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
                    itemContent(key, isSelected)
                }
            }
        }
    }
}

// A plain fill in this shape needs no clip mask; Capsule() alone is non-convex to Skia.
internal val ConvexCapsule = SkiaConvexShape(Capsule())

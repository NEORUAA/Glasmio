package io.github.neoruaa.glasmio.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.capsule.ContinuousRoundedRectangle
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.swipeBackExcluded
import io.github.neoruaa.glasmio.core.systemGray5
import io.github.neoruaa.glasmio.icons.SfIcon
import kotlin.math.abs
import kotlin.math.roundToInt

/** The semantic style determines the default action color. */
enum class GlasmioContextualActionStyle { Normal, Destructive }

/**
 * A contextual action with optional text and an [image] or [systemName]. [title] also labels
 * the accessibility action by default. Use [contentDescription] to label a symbol without text.
 */
@Immutable
data class GlasmioContextualAction(
    val title: String? = null,
    val style: GlasmioContextualActionStyle = GlasmioContextualActionStyle.Normal,
    val systemName: String? = null,
    val image: Painter? = null,
    val backgroundColor: Color = Color.Unspecified,
    val contentDescription: String? = null,
    val presentation: GlasmioSwipeActionStyle? = null,
    val handler: () -> Unit,
) {
    internal val accessibilityLabel get() = contentDescription ?: title
    internal val hasImage get() = image != null || systemName != null
}

/** [actions] are ordered from the outer edge inward. */
data class GlasmioSwipeActionsConfiguration(
    val actions: List<GlasmioContextualAction>,
    val performsFirstActionWithFullSwipe: Boolean = true,
)

internal enum class SwipeActionEdge(val direction: Float) {
    Leading(1f), Trailing(-1f);

    companion object {
        fun fromOffset(offset: Float): SwipeActionEdge = if (offset > 0f) Leading else Trailing
    }
}

/** Coordinates the open row. Share a state when rows live in different groups or lazy items. */
@Stable
class GlasmioSwipeActionsState {
    private var active by mutableStateOf<ActiveRow?>(null)

    /** Dismisses the open actions. */
    fun close() { active = null }

    internal fun owns(row: Any): Boolean = active?.key === row
    internal fun edge(row: Any): SwipeActionEdge? = active?.takeIf { it.key === row }?.edge

    internal fun begin(row: Any) { active = ActiveRow(row, edge(row)) }
    internal fun close(row: Any) { if (owns(row)) close() }

    internal fun settle(row: Any, edge: SwipeActionEdge?) {
        if (owns(row)) active = edge?.let { ActiveRow(row, it) }
    }

    private data class ActiveRow(val key: Any, val edge: SwipeActionEdge?)
}

internal val LocalGroupedListSwipeActions = staticCompositionLocalOf<GlasmioSwipeActionsState?> { null }

@Composable
fun rememberGlasmioSwipeActionsState(): GlasmioSwipeActionsState = remember { GlasmioSwipeActionsState() }

/** Reveals UIKit-style contextual actions on the logical leading and trailing edges of a row. */
@Composable
fun GlasmioListSwipeActions(
    modifier: Modifier = Modifier,
    leadingSwipeActions: GlasmioSwipeActionsConfiguration? = null,
    trailingSwipeActions: GlasmioSwipeActionsConfiguration? = null,
    state: GlasmioSwipeActionsState = LocalGroupedListSwipeActions.current ?: rememberGlasmioSwipeActionsState(),
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val row = remember(state) { Any() }
    val motion = remember(row) { SwipeActionMotion() }
    DisposableEffect(row) { onDispose { state.close(row) } }

    val grouped = LocalGroupedListCoordinates.current != null
    val colors = LocalGlassColors.current
    val haptics = LocalHapticFeedback.current
    val layoutDirection = LocalLayoutDirection.current
    val sign = if (layoutDirection == LayoutDirection.Ltr) 1f else -1f
    var size by remember { mutableStateOf(IntSize.Zero) }
    val titleStyle = IosTypography.body.copy(
        fontSize = 13.sp,
        lineHeight = 15.sp,
        letterSpacing = GlasmioTheme.letterSpacing(0.sp),
        fontWeight = FontWeight.Normal,
    )
    val leading = rememberSwipeActionLayout(leadingSwipeActions, size, titleStyle)
    val trailing = rememberSwipeActionLayout(trailingSwipeActions, size, titleStyle)
    val latestLeading by rememberUpdatedState(leading)
    val latestTrailing by rememberUpdatedState(trailing)
    val leadingEnabled = enabled && leading != null
    val trailingEnabled = enabled && trailing != null
    val ownsRow = state.owns(row)
    val edge = state.edge(row)?.takeIf { if (it == SwipeActionEdge.Leading) leadingEnabled else trailingEnabled }
    val target = when (edge) {
        SwipeActionEdge.Leading -> leading?.extent?.toFloat() ?: 0f
        SwipeActionEdge.Trailing -> -(trailing?.extent?.toFloat() ?: 0f)
        null -> 0f
    }
    LaunchedEffect(row, target, ownsRow, motion.dragging, motion.release) {
        val start = motion.offset
        if ((!motion.dragging || !ownsRow) && start != target) {
            animate(
                initialValue = start,
                targetValue = target,
                initialVelocity = motion.velocity,
                animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow),
            ) { value, _ ->
                if (!motion.dragging || !state.owns(row)) motion.offset = value.coerceIn(minOf(start, target), maxOf(start, target))
            }
            motion.velocity = 0f
        }
    }
    LaunchedEffect(row, leadingEnabled, trailingEnabled) {
        val active = state.edge(row)
        if (active == SwipeActionEdge.Leading && !leadingEnabled ||
            active == SwipeActionEdge.Trailing && !trailingEnabled
        ) {
            state.close(row)
        }
    }

    val shownEdge by remember(motion) {
        derivedStateOf { motion.offset.takeIf { abs(it) > 0.5f }?.let { SwipeActionEdge.fromOffset(it) } }
    }
    val dismissOnTap = edge != null && !motion.dragging
    val selectedLayout = when (shownEdge) {
        SwipeActionEdge.Leading -> leading
        SwipeActionEdge.Trailing -> trailing
        null -> null
    }
    val gesture = if (!leadingEnabled && !trailingEnabled) Modifier else Modifier.pointerInput(
        row, layoutDirection, leadingEnabled, trailingEnabled, haptics,
    ) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val startingEdge = state.edge(row)
            if (!state.owns(row)) state.close()
            val tracker = VelocityTracker().apply { addPointerInputChange(down) }
            var travel = motion.offset
            val initialLeading = latestLeading?.actions?.first()?.value
            val initialTrailing = latestTrailing?.actions?.first()?.value
            var fullSwipe = false

            fun sideLayout(offset: Float) = if (offset > 0f) latestLeading else latestTrailing

            fun update(delta: Float) {
                travel += sign * delta
                val layout = sideLayout(travel)
                val limit = when {
                    layout == null -> 0f
                    layout.performsFirstActionWithFullSwipe -> size.width.toFloat()
                    else -> layout.extent.toFloat()
                }
                val direction = SwipeActionEdge.fromOffset(travel).direction
                travel = direction * abs(travel).coerceAtMost(limit)
                motion.offset = travel
                val canPerform = layout?.performsFirstActionWithFullSwipe == true &&
                    abs(travel) >= fullSwipeThreshold(size.width, layout.extent)
                if (canPerform && !fullSwipe) haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                fullSwipe = canPerform
            }

            val start = awaitTouchSlopOrCancellation(down.id) { change, overSlop ->
                val horizontal = abs(overSlop.x) > abs(overSlop.y)
                if (horizontal && (abs(motion.offset) > 0.5f || sideLayout(sign * overSlop.x) != null)) {
                    change.consume()
                    state.begin(row)
                    motion.dragging = true
                    motion.velocity = 0f
                    travel = motion.offset
                    update(overSlop.x)
                }
            } ?: return@awaitEachGesture

            var destination = startingEdge
            var action: GlasmioContextualAction? = null
            try {
                tracker.addPointerInputChange(start)
                if (drag(start.id) { change ->
                        tracker.addPointerInputChange(change)
                        if (state.owns(row)) update(change.positionChange().x)
                        change.consume()
                    } && state.owns(row)
                ) {
                    currentEvent.changes.firstOrNull { it.id == start.id }?.let { tracker.addPointerInputChange(it) }
                    val velocity = sign * tracker.calculateVelocity().x
                    motion.velocity = velocity.coerceIn(-size.width * 4f, size.width * 4f)
                    val layout = sideLayout(travel)
                    val direction = SwipeActionEdge.fromOffset(travel).direction
                    val projected = abs(travel) + direction * motion.velocity * 0.1f
                    destination = if (layout != null && projected >= layout.extent * 0.5f) {
                        SwipeActionEdge.fromOffset(travel)
                    } else null
                    val initial = if (travel > 0f) initialLeading else initialTrailing
                    if (fullSwipe && layout?.performsFirstActionWithFullSwipe == true &&
                        initial == layout.actions.first().value &&
                        minOf(abs(travel), projected) >= fullSwipeThreshold(size.width, layout.extent)
                    ) {
                        action = initial
                        destination = null
                    }
                }
            } finally {
                val ownsGesture = state.owns(row)
                state.settle(row, destination)
                motion.dragging = false
                motion.release++
                if (ownsGesture) action?.handler?.invoke()
            }
        }
    }

    val accessibilityActions = if (enabled) {
        listOfNotNull(leadingSwipeActions, trailingSwipeActions).flatMap { config ->
            config.actions.mapNotNull { action ->
                action.accessibilityLabel?.let { label ->
                    CustomAccessibilityAction(label) {
                        state.close()
                        action.handler()
                        true
                    }
                }
            }
        }
    } else emptyList()

    // Clip the stationary viewport before applying the moving row's own end cap.
    val cardClip = if (grouped) Modifier.clipToBounds() else Modifier.glasmioGroupedListClip()
    Box(
        modifier.fillMaxWidth().then(cardClip)
            .swipeBackExcluded(leadingEnabled)
            .onSizeChanged { size = it }
            .then(gesture)
            .then(if (dismissOnTap) Modifier.dismissSwipeActionsOnScroll(state, row) else Modifier)
            .then(if (accessibilityActions.isEmpty()) Modifier else Modifier.semantics(mergeDescendants = true) {
                customActions = accessibilityActions
            })
            .drawWithContent {
                if (grouped && abs(motion.offset) > 0.5f) drawRect(colors.groupedBackground)
                drawContent()
            },
        propagateMinConstraints = true,
    ) {
        if (selectedLayout != null) {
            SwipeActionStrip(
                layout = selectedLayout,
                leading = shownEdge == SwipeActionEdge.Leading,
                active = dismissOnTap,
                offset = { abs(motion.offset) },
                titleStyle = titleStyle,
                onAction = { action ->
                    state.close(row)
                    action.handler()
                },
                modifier = Modifier.matchParentSize(),
            )
        }
        val surface = when {
            shownEdge != null -> Modifier.swipedRowSurface(colors.elevatedBackground, colors.systemGray5) { motion.offset }
            grouped -> Modifier
            else -> Modifier.glasmioGroupedListBackground()
        }
        Box(
            Modifier.fillMaxWidth().offset { IntOffset(motion.offset.roundToInt(), 0) }.then(surface),
            propagateMinConstraints = true,
        ) {
            content()
            if (dismissOnTap) {
                Box(Modifier.matchParentSize().pointerInput(state, row) {
                    detectTapGestures { state.close(row) }
                })
            }
        }
    }
}

private fun Modifier.dismissSwipeActionsOnScroll(state: GlasmioSwipeActionsState, row: Any): Modifier = pointerInput(state, row) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var travel = Offset.Zero
        do {
            val event = awaitPointerEvent(PointerEventPass.Final)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            travel += change.positionChangeIgnoreConsumed()
            if (abs(travel.y) > viewConfiguration.touchSlop && abs(travel.y) > abs(travel.x)) {
                state.close(row)
                break
            }
        } while (change.pressed && abs(travel.x) <= viewConfiguration.touchSlop)
    }
}

private class SwipeActionMotion {
    var offset by mutableFloatStateOf(0f)
    var dragging by mutableStateOf(false)
    var release by mutableIntStateOf(0)
    var velocity = 0f
}

private data class SwipeActionButton(
    val value: GlasmioContextualAction,
    val presentation: GlasmioSwipeActionStyle?,
    val width: Int,
)

private data class SwipeActionLayout(
    val actions: List<SwipeActionButton>,
    val performsFirstActionWithFullSwipe: Boolean,
    val gap: Int,
    val inset: Int,
) {
    val extent = inset * 2 + gap * (actions.size - 1) + actions.sumOf { it.width }
}

@Composable
private fun rememberSwipeActionLayout(
    config: GlasmioSwipeActionsConfiguration?,
    size: IntSize,
    titleStyle: TextStyle,
): SwipeActionLayout? {
    if (config == null || config.actions.isEmpty() || size.width == 0) return null
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    return remember(config, size, titleStyle, density, measurer) {
        with(density) {
            val inset = 10.dp.roundToPx().coerceAtMost(size.width / 8)
            val gap = 10.dp.roundToPx().coerceAtMost(size.width / (config.actions.size * 4))
            val maxWidth = (size.width - 2 * inset - (config.actions.size - 1) * gap) / config.actions.size
            if (maxWidth < 1) return@with null
            val actions = config.actions.map { action ->
                val presentation = action.presentation ?: when {
                    !action.hasImage -> null
                    action.title.isNullOrBlank() -> GlasmioSwipeActionStyle.SymbolOnly
                    else -> GlasmioSwipeActionStyle.SymbolAndLabel
                }
                val width = when (presentation) {
                    GlasmioSwipeActionStyle.SymbolOnly, GlasmioSwipeActionStyle.SymbolAndLabelTall -> 60.dp.roundToPx()
                    else -> {
                        val titleWidth = measurer.measure(action.title.orEmpty(), style = titleStyle, maxLines = 1).size.width
                        val padding = if (presentation == GlasmioSwipeActionStyle.SymbolAndLabel) 48.dp else 24.dp
                        (titleWidth + padding.roundToPx()).coerceAtLeast(60.dp.roundToPx())
                    }
                }
                SwipeActionButton(action, presentation, width.coerceAtMost(maxWidth))
            }
            SwipeActionLayout(actions, config.performsFirstActionWithFullSwipe, gap, inset)
        }
    }
}

@Composable
private fun SwipeActionStrip(
    layout: SwipeActionLayout,
    leading: Boolean,
    active: Boolean,
    offset: () -> Float,
    titleStyle: TextStyle,
    onAction: (GlasmioContextualAction) -> Unit,
    modifier: Modifier,
) {
    Layout(modifier = modifier, content = {
        layout.actions.forEach { action -> SwipeActionPill(action, active, titleStyle, onAction) }
    }) { measurables, constraints ->
        val extra = if (layout.performsFirstActionWithFullSwipe) (offset() - layout.extent).coerceAtLeast(0f) else 0f
        val expansion = (extra / (constraints.maxWidth - layout.extent).coerceAtLeast(1)).coerceAtMost(1f)
        val placeables = measurables.mapIndexed { index, measurable ->
            val action = layout.actions[index]
            val width = if (index == 0) {
                (action.width + expansion * (constraints.maxWidth - action.width - layout.inset * 2)).roundToInt()
            } else action.width
            measurable.measure(Constraints.fixedWidth(width.coerceIn(0, constraints.maxWidth)).copy(maxHeight = constraints.maxHeight))
        }
        layout(constraints.maxWidth, constraints.maxHeight) {
            var edgeDistance = layout.inset
            placeables.forEach { action ->
                val x = if (leading) edgeDistance else constraints.maxWidth - edgeDistance - action.width
                action.placeRelative(x, (constraints.maxHeight - action.height) / 2)
                edgeDistance += action.width + layout.gap
            }
        }
    }
}

@Composable
private fun SwipeActionPill(
    action: SwipeActionButton,
    active: Boolean,
    titleStyle: TextStyle,
    onAction: (GlasmioContextualAction) -> Unit,
) {
    val colors = LocalGlassColors.current
    val value = action.value
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val background = value.backgroundColor.takeOrElse {
        when (value.style) {
            GlasmioContextualActionStyle.Normal -> if (colors.isDark) Color(0xFF48484A) else Color(0xFFC7C7CC)
            GlasmioContextualActionStyle.Destructive -> colors.destructive
        }
    }
    val fill = if (pressed) Color.Black.copy(alpha = 0.12f).compositeOver(background) else background
    val actionModifier = if (active) {
        val button = Modifier.clickable(
            role = Role.Button, interactionSource = interactionSource, indication = null, onClick = { onAction(value) },
        )
        val description = value.accessibilityLabel
        if (description == null) button else button.semantics { contentDescription = description }
    } else Modifier.clearAndSetSemantics { }
    if (action.presentation == GlasmioSwipeActionStyle.SymbolAndLabelTall) {
        Column(actionModifier.padding(vertical = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.fillMaxWidth().height(38.dp).clip(ConvexCapsule).background(fill),
                contentAlignment = Alignment.Center,
            ) {
                SwipeActionImage(value, inline = false)
            }
            Text(
                value.title.orEmpty(), Modifier.clearAndSetSemantics { }, color = colors.secondaryContent,
                style = titleStyle, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    } else {
        val inline = action.presentation == GlasmioSwipeActionStyle.SymbolAndLabel
        val shape = if (value.hasImage) ConvexCapsule else TextSwipeActionShape
        Row(
            Modifier.height(45.dp).clip(shape).background(fill).then(actionModifier).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        ) {
            SwipeActionImage(value, inline)
            if (action.presentation != GlasmioSwipeActionStyle.SymbolOnly) {
                Text(
                    value.title.orEmpty(), Modifier.clearAndSetSemantics { }, color = Color.White,
                    style = titleStyle, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SwipeActionImage(action: GlasmioContextualAction, inline: Boolean) {
    val size = if (inline) 18.dp else 22.dp
    if (action.image != null) {
        Image(action.image, null, Modifier.size(size), colorFilter = ColorFilter.tint(Color.White))
    } else {
        action.systemName?.let { name ->
            SfIcon(name, null, size = size, fontSize = if (inline) 16.sp else 17.sp, tint = Color.White)
        }
    }
}

private val TextSwipeActionShape = ContinuousRoundedRectangle(16.dp)

private fun fullSwipeThreshold(width: Int, extent: Int): Float =
    maxOf(width * 0.5f, extent + width * 0.08f).coerceAtMost(width.toFloat())

private fun Modifier.swipedRowSurface(closedColor: Color, openColor: Color, offset: () -> Float): Modifier = drawWithCache {
    val displacement = offset()
    val reveal = (abs(displacement) / 24.dp.toPx()).coerceIn(0f, 1f)
    val radius = minOf(size.height * 0.5f, size.width) * reveal
    val roundedLeft = (displacement > 0f) == (layoutDirection == LayoutDirection.Ltr)
    val leftRadius = if (roundedLeft) CornerRadius(radius) else CornerRadius.Zero
    val rightRadius = if (roundedLeft) CornerRadius.Zero else CornerRadius(radius)
    val outline = Path().apply {
        addRoundRect(
            RoundRect(Rect(Offset.Zero, size), leftRadius, rightRadius, rightRadius, leftRadius),
        )
    }
    val color = lerp(closedColor, openColor, reveal)
    val separatorStart = if (roundedLeft) 0f else size.width - radius
    val separatorEnd = if (roundedLeft) radius else size.width
    val separatorBandHeight = 1.dp.toPx()
    onDrawWithContent {
        drawPath(outline, color)
        clipPath(outline) {
            // The moving top separator ends at the tangent of the circular cap.
            clipRect(left = separatorStart, top = 0f, right = separatorEnd, bottom = separatorBandHeight, clipOp = ClipOp.Difference) {
                this@onDrawWithContent.drawContent()
            }
        }
    }
}

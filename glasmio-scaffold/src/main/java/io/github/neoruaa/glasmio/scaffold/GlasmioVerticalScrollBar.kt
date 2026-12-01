package io.github.neoruaa.glasmio.scaffold

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireLayoutDirection
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.LocalGlassColors
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * A trailing-edge scroll indicator for a bounded vertical viewport. Place it above its scrollable
 * sibling in a Box with `Modifier.align(Alignment.CenterEnd)`. [trackPadding] excludes fixed
 * headers, footers and safe areas. Touch can grab the visible thumb; a mouse can also seek on
 * the track. [reverseScrolling] matches a reversed ScrollState. Lazy layouts provide their own
 * direction.
 */
@Composable
fun GlasmioVerticalScrollBar(
    state: ScrollableState,
    modifier: Modifier = Modifier,
    trackPadding: PaddingValues = PaddingValues(0.dp),
    reverseScrolling: Boolean = false,
) {
    val adapter = remember(state, reverseScrolling) { GlasmioScrollBarAdapter(state, reverseScrolling) }
    val interaction = remember(adapter) { ThumbInteraction() }
    val opacity = remember(adapter) { Animatable(0f) }
    val highlight by animateFloatAsState(
        if (interaction.highlighted) 1f else 0f,
        animationSpec = tween(120),
        label = "scrollThumbWidth",
    )
    LaunchedEffect(adapter) {
        var hadMetrics = false
        snapshotFlow {
            val offset = adapter.metrics?.scrollOffset
            val active = interaction.highlighted || adapter.isScrollInProgress
            // A running scroll stays visible without restarting its fade timer on every frame.
            (if (active && offset != null) 0 else offset) to active
        }.collectLatest { (offset, active) ->
            val wasScrollable = hadMetrics
            hadMetrics = offset != null
            if (offset == null) opacity.snapTo(0f)
            else if (active) opacity.snapTo(1f)
            else if (wasScrollable) {
                opacity.snapTo(1f)
                delay(650)
                opacity.animateTo(0f, tween(240))
            }
        }
    }

    val scope = rememberCoroutineScope()
    val seek = remember(adapter, scope) {
        { fraction: Float ->
            val metrics = adapter.metrics
            val target = fraction.coerceIn(0f, 1f)
            val changed = metrics != null && target.isFinite() &&
                (target.toDouble() * metrics.maxScrollOffset).roundToInt() != metrics.scrollOffset
            if (changed) scope.launch { adapter.drag(MutatePriority.UserInput) { scrollToFraction(target) } }
            changed
        }
    }
    val proportion by remember(adapter) {
        derivedStateOf { adapter.metrics?.let { it.viewportSize.toFloat() / it.contentSize } ?: 1f }
    }
    val color = LocalGlassColors.current.content
    val description = stringResource(R.string.glasmio_scroll_position)
    Layout(
        modifier = modifier.padding(trackPadding).width(TouchWidth).fillMaxHeight()
            .then(ThumbInputElement(adapter, interaction, opacity.asState())),
        content = {
            Spacer(
                Modifier
                    .onFocusChanged { interaction.focused = it.isFocused }
                    .onKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                        val metrics = adapter.metrics ?: return@onKeyEvent false
                        val current = metrics.scrollOffset.toFloat() / metrics.maxScrollOffset
                        val page = metrics.viewportSize.toFloat() / metrics.maxScrollOffset
                        when (event.key) {
                            Key.DirectionUp -> seek(current - .05f)
                            Key.DirectionDown -> seek(current + .05f)
                            Key.PageUp -> seek(current - page)
                            Key.PageDown -> seek(current + page)
                            Key.MoveHome -> seek(0f)
                            Key.MoveEnd -> seek(1f)
                            else -> false
                        }
                    }
                    .focusable(enabled = proportion < 1f)
                    .semantics {
                        val metrics = adapter.metrics ?: return@semantics
                        contentDescription = description
                        val fraction = metrics.scrollOffset.toFloat() / metrics.maxScrollOffset
                        progressBarRangeInfo = ProgressBarRangeInfo(fraction.coerceIn(0f, 1f), 0f..1f)
                        setProgress(action = seek)
                    }
                    .drawBehind {
                        val alpha = opacity.value
                        if (alpha <= 0f) return@drawBehind
                        val width = (3f + 3f * highlight).dp.toPx()
                        val inset = 3.dp.toPx()
                        val left = if (layoutDirection == LayoutDirection.Rtl) inset else size.width - inset - width
                        drawRoundRect(
                            color = color,
                            alpha = alpha * (.36f + .26f * highlight),
                            topLeft = Offset(left, 0f),
                            size = Size(width, size.height),
                            cornerRadius = CornerRadius(width / 2f),
                        )
                    },
            )
        },
    ) { measurables, constraints ->
        val height = if (constraints.hasBoundedHeight) constraints.maxHeight else 0
        val width = constraints.maxWidth
        val length = thumbLength(height, proportion, MinLength.roundToPx())
        val thumbWidth = width.coerceAtMost(TouchWidth.roundToPx())
        val thumb = measurables.single().measure(Constraints.fixed(thumbWidth, length))
        layout(width, height) {
            if (length > 0) {
                val metrics = adapter.metrics ?: return@layout
                val offset = (height - length) * (metrics.scrollOffset.toDouble() / metrics.maxScrollOffset)
                thumb.placeRelative(width - thumbWidth, offset.roundToInt().coerceIn(0, height - length))
            }
        }
    }
}

private val TouchWidth = 24.dp
private val MinLength = 32.dp

private fun thumbLength(track: Int, proportion: Float, minimum: Int): Int =
    if (track <= minimum || proportion >= 1f) 0
    else (track * proportion).roundToInt().coerceIn(minimum, track - 1)

private class ThumbInteraction {
    var hovered by mutableStateOf(false)
    var dragging by mutableStateOf(false)
    var focused by mutableStateOf(false)
    val highlighted get() = hovered || dragging || focused
}

private data class ThumbInputElement(
    val adapter: GlasmioScrollBarAdapter,
    val interaction: ThumbInteraction,
    val opacity: State<Float>,
) : ModifierNodeElement<ThumbInputNode>() {
    override fun create() = ThumbInputNode(this)
    override fun update(node: ThumbInputNode) = node.update(this)
    override fun InspectorInfo.inspectableProperties() { name = "glasmioScrollThumb" }
}

/** Share the hit path so content links, swipes and the mouse wheel keep working under the track. */
private class ThumbInputNode(private var element: ThumbInputElement) : Modifier.Node(), PointerInputModifierNode {
    private var pointer: PointerId? = null
    private var grabFraction = 0f
    private var positions: Channel<Float>? = null
    private var dragJob: Job? = null

    override fun sharePointerInputWithSiblings() = true

    fun update(newElement: ThumbInputElement) {
        if (element.adapter !== newElement.adapter) onCancelPointerInput()
        element = newElement
    }

    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        if (pass == PointerEventPass.Final && pointerEvent.type == PointerEventType.Press) {
            // Scrollable checks isScrollInProgress on the initial down to catch an ongoing fling.
            // Start our mutation after that pass or the sibling can mistake it for its own fling.
            if (pointer != null && dragJob == null) positions?.let(::startDrag)
        }
        if (pass != PointerEventPass.Initial) return
        val metrics = element.adapter.metrics
        if (metrics == null) {
            onCancelPointerInput()
            return
        }
        val proportion = metrics.viewportSize.toFloat() / metrics.contentSize
        val length = thumbLength(bounds.height, proportion, with(requireDensity()) { MinLength.roundToPx() })
        if (length == 0) {
            onCancelPointerInput()
            return
        }
        val travel = (bounds.height - length).toFloat()
        val active = pointer
        val change = if (active == null) pointerEvent.changes.firstOrNull()
            else pointerEvent.changes.firstOrNull { it.id == active }
        if (change == null) return
        val mouse = change.type == PointerType.Mouse
        val edgeDistance = if (requireLayoutDirection() == LayoutDirection.Rtl) change.position.x
            else bounds.width - change.position.x
        val hitWidth = with(requireDensity()) { (if (mouse) 12.dp else TouchWidth).toPx() }
        val inStrip = edgeDistance in 0f..hitWidth && change.position.y in 0f..bounds.height.toFloat()
        if (mouse) element.interaction.hovered = pointerEvent.type != PointerEventType.Exit && inStrip
        if (active != null) {
            if (change.isConsumed) {
                onCancelPointerInput()
                return
            }
            if (change.position.y != change.previousPosition.y) {
                positions?.trySend(((change.position.y - grabFraction * length) / travel).coerceIn(0f, 1f))
            }
            change.consume()
            if (!change.pressed) {
                positions?.close()
                pointer = null
                element.interaction.dragging = false
            }
            return
        }

        if (!change.changedToDown() || !inStrip || (mouse && !pointerEvent.buttons.isPrimaryPressed)) return
        if (!mouse && element.opacity.value <= 0f) return

        val start = travel * (metrics.scrollOffset.toDouble() / metrics.maxScrollOffset).toFloat()
        val onThumb = change.position.y in start..(start + length)
        if (!mouse && !onThumb) return
        change.consume()
        val targets = Channel<Float>(Channel.CONFLATED)
        dragJob?.cancel()
        dragJob = null
        positions = targets
        pointer = change.id
        grabFraction = if (onThumb) ((change.position.y - start) / length).coerceIn(0f, 1f) else .5f
        element.interaction.dragging = true
        if (!onThumb) targets.trySend(((change.position.y - length / 2f) / travel).coerceIn(0f, 1f))
    }

    private fun startDrag(targets: Channel<Float>) {
        dragJob = coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                // A shared scrollable can start its own drag asynchronously when catching a fling.
                // Keep this pointer's accepted thumb grab until its targets close on release.
                element.adapter.drag(MutatePriority.PreventUserInput) {
                    for (target in targets) scrollToFraction(target)
                }
            } finally {
                targets.cancel()
                if (positions === targets) {
                    dragJob = null
                    positions = null
                    pointer = null
                    element.interaction.dragging = false
                }
            }
        }
    }

    override fun onCancelPointerInput() {
        positions?.cancel()
        positions = null
        dragJob?.cancel()
        dragJob = null
        pointer = null
        element.interaction.dragging = false
        element.interaction.hovered = false
    }

    override fun onDetach() = onCancelPointerInput()
}

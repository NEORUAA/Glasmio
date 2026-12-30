package io.github.neoruaa.glasmio.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.tween
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.DragScope
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.shapes.Capsule
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** A wheel's row labels, caller-owned selection and relative width. */
data class GlasmioPickerComponent(
    val labels: List<String>,
    val selectedRow: Int,
    val contentDescription: String? = null,
    val weight: Float = 1f,
    /** A single stationary unit next to the centered value. Row labels contain only the values. */
    val unitLabel: String? = null,
) {
    init {
        require(weight.isFinite() && weight > 0f) { "Picker component weight must be finite and positive." }
    }
}

/**
 * Independently scrolling wheels with a shared selection bar, corresponding to UIKit's
 * UIPickerView. [onSelectedRowChange] reports the zero-based component and row when scrolling
 * settles, or immediately for a tap, key press or accessibility adjustment.
 */
@Composable
fun GlasmioPickerView(
    components: List<GlasmioPickerComponent>,
    onSelectedRowChange: (component: Int, row: Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    rowHeight: Dp = 24.dp,
    visibleRowCount: Int = 9,
    rowContent: (@Composable (component: Int, row: Int, label: String) -> Unit)? = null,
) {
    require(rowHeight.value.isFinite() && rowHeight > 0.dp) { "Picker row height must be finite and positive." }
    require(visibleRowCount > 0 && visibleRowCount % 2 == 1) { "Picker visible row count must be positive and odd." }
    val colors = GlasmioTheme.colors
    BoxWithConstraints(modifier.width(320.dp).height(rowHeight * visibleRowCount)) {
        val measuredRowHeight = minOf(rowHeight, maxHeight)
        val verticalPadding = (maxHeight - measuredRowHeight) / 2
        val halfTurn = if (measuredRowHeight > 0.dp) ceil(2f * (maxHeight / measuredRowHeight)) / 4f else 1f
        if (components.any { it.labels.isNotEmpty() }) {
            val selectionColor = if (colors.isDark) Color(0xFF767680).copy(alpha = 0.18f)
            else Color(0xFF747480).copy(alpha = 0.08f)
            Box(
                Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 9.dp)
                    .height(minOf(maxHeight, measuredRowHeight + 2.dp))
                    .background(selectionColor, Capsule()),
            )
        }
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            components.forEachIndexed { index, component ->
                PickerWheel(
                    component = component,
                    onSelected = { onSelectedRowChange(index, it) },
                    modifier = Modifier.weight(component.weight).fillMaxHeight(),
                    enabled = enabled,
                    rowHeight = measuredRowHeight,
                    verticalPadding = verticalPadding,
                    halfTurn = halfTurn,
                    rowContent = rowContent?.let { content -> { row, label -> content(index, row, label) } },
                )
            }
        }
    }
}

// Keep the excess in touch coordinates so reversing a drag unwinds the same curve.
internal class WheelBounce {
    private var excess by mutableFloatStateOf(0f)
    val active get() = excess != 0f

    fun displacement(extent: Float) = IosSheetMotion.rubberBand(excess, extent)

    fun drag(delta: Float, scroll: (Float) -> Float) {
        var remaining = delta
        if (active) {
            val next = excess + delta
            if (next * excess >= 0f) {
                excess = next
                return
            }
            excess = 0f
            remaining = next
        }
        val unconsumed = remaining - scroll(remaining)
        if (abs(unconsumed) > .5f) excess = unconsumed
    }

    fun reset() { excess = 0f }

    suspend fun settle(velocity: Float, extent: Float) {
        if (extent <= 0f) return reset()
        val direction = if (active) excess else velocity
        val speed = velocity.coerceIn(-extent * 8f, extent * 8f)
        AnimationState(excess, speed).animateTo(0f, IosSheetMotion.materialSpringSpec()) {
            excess = if (value * direction < 0f) 0f else value
        }
        reset()
    }
}

// Drive the list locally so no wheel drag, rebound or unused velocity reaches the page.
private class WheelDragState(private val list: LazyListState) : DraggableState {
    val bounce = WheelBounce()

    override suspend fun drag(dragPriority: MutatePriority, block: suspend DragScope.() -> Unit) {
        list.scroll(dragPriority) {
            val wheel = this
            block(object : DragScope {
                override fun dragBy(pixels: Float) = bounce.drag(pixels, wheel::scrollBy)
            })
        }
    }

    override fun dispatchRawDelta(delta: Float) = bounce.drag(delta, list::dispatchRawDelta)

    suspend fun release(velocity: Float, snap: FlingBehavior) {
        list.scroll {
            val extent = list.layoutInfo.viewportSize.height.toFloat()
            if (bounce.active) {
                bounce.settle(velocity, extent)
                return@scroll
            }
            val wheel = this
            var impact = 0f
            val local = object : ScrollScope {
                override fun scrollBy(pixels: Float): Float {
                    val consumed = wheel.scrollBy(pixels)
                    val remainder = pixels - consumed
                    if (abs(remainder) > .5f) impact = remainder
                    return consumed
                }
            }
            val remaining = with(snap) { local.performFling(velocity) }
            if (impact != 0f) {
                bounce.drag(impact) { 0f }
                bounce.settle(if (remaining != 0f) remaining else impact * 60f, extent)
            }
        }
    }
}

@Composable
private fun PickerWheel(
    component: GlasmioPickerComponent,
    onSelected: (Int) -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    rowHeight: Dp,
    verticalPadding: Dp,
    halfTurn: Float,
    rowContent: (@Composable (Int, String) -> Unit)?,
) {
    if (component.labels.isEmpty()) {
        Box(modifier)
        return
    }
    val selected = component.selectedRow.coerceIn(component.labels.indices)
    val selection = rememberUpdatedState(selected)
    val count = component.labels.size
    val currentOnSelected = rememberUpdatedState(onSelected)
    val haptics = LocalHapticFeedback.current
    val state = rememberLazyListState(initialFirstVisibleItemIndex = selected)
    val dragState = remember(state, count, enabled) { WheelDragState(state) }
    val colors = GlasmioTheme.colors
    fun select(row: Int): Boolean {
        val next = row.coerceIn(component.labels.indices)
        if (!enabled || next == selected) return false
        haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        currentOnSelected.value(next)
        return true
    }
    LaunchedEffect(state, selected, count, rowHeight, verticalPadding) {
        val info = state.layoutInfo
        val center = (info.viewportStartOffset + info.viewportEndOffset) / 2
        val centered = info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - center) }
        // Programmatic selection is authoritative even when the labels change during a drag.
        if (centered?.index != selected || abs(centered.offset + centered.size / 2 - center) > 1) {
            dragState.bounce.reset()
            state.requestScrollToItem(selected)
        }
    }
    LaunchedEffect(state, count, enabled) {
        if (!enabled) return@LaunchedEffect
        var scrolling = false
        snapshotFlow { state.isScrollInProgress }.collect { inProgress ->
            if (scrolling && !inProgress) {
                val info = state.layoutInfo
                val center = (info.viewportStartOffset + info.viewportEndOffset) / 2
                val row = info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - center) }?.index
                if (row != null && row != selection.value) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                    currentOnSelected.value(row)
                    // Keep the wheel in sync if the host declines the selection.
                    withFrameNanos { }
                    if (selection.value != row) state.requestScrollToItem(selection.value)
                }
            }
            scrolling = inProgress
        }
    }
    val scrollable = enabled && count > 1
    val snap = rememberSnapFlingBehavior(state, SnapPosition.Center)
    val step = rememberUpdatedState { direction: Int -> select(selection.value + direction) }
    val unit = component.unitLabel
    Box(
        modifier = modifier
            .draggable(
                state = dragState,
                orientation = Orientation.Vertical,
                enabled = scrollable,
                reverseDirection = true,
                startDragImmediately = state.isScrollInProgress,
                onDragStopped = { velocity -> dragState.release(velocity, snap) },
            )
            .pointerInput(scrollable) {
                if (!scrollable) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type != PointerEventType.Scroll) continue
                        val change = event.changes.firstOrNull { !it.isConsumed && it.scrollDelta.y != 0f } ?: continue
                        change.consume()
                        step.value(if (change.scrollDelta.y > 0f) 1 else -1)
                    }
                }
            }
            .clearAndSetSemantics {
                component.contentDescription?.let { contentDescription = it }
                stateDescription = listOfNotNull(component.labels[selected], unit).joinToString(" ")
                progressBarRangeInfo = ProgressBarRangeInfo(selected.toFloat(), 0f..(count - 1).toFloat(), (count - 2).coerceAtLeast(0))
                if (enabled) setProgress { it.isFinite() && select(it.roundToInt()) } else disabled()
            }
            .onKeyEvent { event ->
                if (!enabled || event.type != KeyEventType.KeyDown) return@onKeyEvent false
                val row = when (event.key) {
                    Key.DirectionUp -> selected - 1
                    Key.DirectionDown -> selected + 1
                    Key.MoveHome -> 0
                    Key.MoveEnd -> count - 1
                    else -> return@onKeyEvent false
                }
                select(row)
                true
            }
            .focusable(enabled),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = state,
            contentPadding = PaddingValues(vertical = verticalPadding),
            userScrollEnabled = false,
            overscrollEffect = null,
        ) {
            items(count) { row ->
                val label = component.labels[row]
                Box(
                    Modifier.fillMaxWidth().height(rowHeight)
                        .graphicsLayer {
                            val info = state.layoutInfo
                            val center = (info.viewportStartOffset + info.viewportEndOffset) * 0.5f
                            val item = info.visibleItemsInfo.firstOrNull { it.index == row }
                            if (item == null) {
                                alpha = 0f
                                return@graphicsLayer
                            }
                            val stride = item.size.coerceAtLeast(1)
                            val position = (item.offset + item.size * .5f - center) / stride
                            val distance = position - dragState.bounce.displacement(info.viewportSize.height.toFloat()) / stride
                            val angle = (distance / halfTurn).coerceIn(-1f, 1f) * (Math.PI.toFloat() / 2)
                            val radius = info.viewportSize.height * 1.05f / Math.PI.toFloat()
                            // Project flat lazy-list rows onto the wheel while preserving the snap axis.
                            translationY = sin(angle) * radius - position * stride
                            scaleY = cos(angle).coerceAtLeast(0.01f)
                            val emphasis = 1f - 0.553f * (abs(distance) * 2).coerceAtMost(1f)
                            val fade = (2f - 2f * abs(distance) / halfTurn).coerceIn(0f, 1f)
                            alpha = emphasis * fade * if (enabled) 1f else 0.4f
                        }
                        .clickable(interactionSource = null, indication = null, enabled = enabled) { select(row) }
                        .padding(horizontal = if (unit == null) 3.dp else 0.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (rowContent != null) rowContent(row, label)
                    else Text(
                        label,
                        modifier = if (unit == null) Modifier else Modifier.align(Alignment.CenterStart).fillMaxWidth(.4f),
                        textAlign = if (unit == null) TextAlign.Center else TextAlign.End,
                        style = IosTypography.title3, color = colors.content, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (unit != null) {
            Crossfade(
                targetState = unit,
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxWidth(.6f).padding(start = 6.dp),
                animationSpec = tween(200),
                label = "PickerUnit",
            ) { label ->
                Text(label, style = IosTypography.body, fontWeight = FontWeight.Bold,
                    color = colors.content.copy(alpha = if (enabled) 1f else .4f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

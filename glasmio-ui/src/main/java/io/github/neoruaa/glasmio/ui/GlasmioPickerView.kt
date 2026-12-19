package io.github.neoruaa.glasmio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** A wheel's row labels, caller-owned selection and relative width. */
data class GlasmioPickerComponent(
    val labels: List<String>,
    val selectedRow: Int,
    val contentDescription: String? = null,
    val weight: Float = 1f,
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
        if (components.any { it.labels.isNotEmpty() }) {
            val selectionColor = if (colors.isDark) Color(0xFF767680).copy(alpha = 0.18f)
            else Color(0xFF747480).copy(alpha = 0.08f)
            Box(
                Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 9.dp)
                    .height(minOf(maxHeight, measuredRowHeight + 2.dp))
                    .background(selectionColor, RoundedCornerShape(8.dp)),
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
                    projectedRowCount = maxOf(9, visibleRowCount),
                    rowContent = rowContent?.let { content -> { row, label -> content(index, row, label) } },
                )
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
    projectedRowCount: Int,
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
    LazyColumn(
        modifier = modifier
            .clearAndSetSemantics {
                component.contentDescription?.let { contentDescription = it }
                stateDescription = component.labels[selected]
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
            }
            .focusable(enabled),
        state = state,
        contentPadding = PaddingValues(vertical = verticalPadding),
        flingBehavior = rememberSnapFlingBehavior(state, SnapPosition.Center),
        userScrollEnabled = enabled && count > 1,
    ) {
        items(count) { row ->
            val label = component.labels[row]
            Box(
                Modifier.fillMaxWidth().height(rowHeight)
                    .graphicsLayer {
                        val info = state.layoutInfo
                        val center = (info.viewportStartOffset + info.viewportEndOffset) * 0.5f
                        val item = info.visibleItemsInfo.firstOrNull { it.index == row }
                        val distance = if (item == null) 0f
                        else (item.offset + item.size * 0.5f - center) / item.size.coerceAtLeast(1)
                        val halfTurn = (projectedRowCount / 2f)
                        val angle = (distance / halfTurn).coerceIn(-1f, 1f) * (Math.PI.toFloat() / 2)
                        val radius = projectedRowCount / 3f
                        // Project flat lazy-list rows onto the wheel while preserving the snap axis.
                        translationY = (sin(angle) * radius - distance) * (item?.size ?: 0)
                        scaleY = cos(angle).coerceAtLeast(0.01f)
                        val emphasis = 1f - 0.553f * (abs(distance) * 2).coerceAtMost(1f)
                        val fade = (2f - 2f * abs(distance) / halfTurn).coerceIn(0f, 1f)
                        alpha = emphasis * fade * if (enabled) 1f else 0.4f
                    }
                    .clickable(interactionSource = null, indication = null, enabled = enabled) { select(row) }
                    .padding(horizontal = 3.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (rowContent != null) rowContent(row, label)
                else Text(label, style = IosTypography.title3, color = colors.content, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

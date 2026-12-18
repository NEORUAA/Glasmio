package io.github.neoruaa.glasmio.ui

import io.github.neoruaa.glasmio.core.*
import io.github.neoruaa.glasmio.glass.*
import io.github.neoruaa.glasmio.icons.*

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import sh.calvin.reorderable.ReorderableColumn
import kotlin.math.abs

/**
 * Figma 5707:47196 grouped rows with a trailing iOS grabber.
 *
 * The grabber is the only drag target, so vertical scrolling remains available from the rest of
 * each row. The caller receives the complete reordered list and owns persistence.
 * [separatorStartInset] adds extra leading inset to slot dividers (e.g. to clear a leading icon).
 */
@Composable
fun <T> GlasmioReorderableGroup(
    items: List<T>,
    onReorder: (List<T>) -> Unit,
    dragHandleContentDescription: String,
    moveUpLabel: String,
    moveDownLabel: String,
    modifier: Modifier = Modifier,
    separatorStartInset: Dp = 0.dp,
    itemContent: @Composable RowScope.(T) -> Unit,
) {
    if (items.isEmpty()) return

    val colors = LocalGlassColors.current
    val hapticFeedback = LocalHapticFeedback.current
    val rowHeightPx = with(LocalDensity.current) { 52.dp.roundToPx() }
    var liftedIndex by remember { mutableStateOf<Int?>(null) }
    var dragging by remember { mutableStateOf(false) }
    var groupCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val rowCoordinates = remember { mutableMapOf<Int, LayoutCoordinates>() }
    LaunchedEffect(liftedIndex, dragging, rowHeightPx) {
        val index = liftedIndex ?: return@LaunchedEffect
        if (dragging) return@LaunchedEffect
        // A no-op drag has no onSettle callback in ReorderableColumn. Keep its opaque
        // surface until the actual rendered position stops at its original slot.
        var previousOffset: Float? = null
        while (true) {
            withFrameNanos { }
            val parent = groupCoordinates
            val row = rowCoordinates[index]
            if (parent?.isAttached != true || row?.isAttached != true) {
                liftedIndex = null
                break
            }
            val offset = parent.localPositionOf(row, Offset.Zero).y - rowHeightPx * index
            if (abs(offset) < 0.001f && offset == previousOffset) {
                liftedIndex = null
                break
            }
            previousOffset = offset
        }
    }
    val commitMove: (Int, Int) -> Boolean = { fromIndex, toIndex ->
        if (fromIndex !in items.indices || toIndex !in items.indices || fromIndex == toIndex) {
            false
        } else {
            val reordered = items.toMutableList()
            val moved = reordered.removeAt(fromIndex)
            reordered.add(toIndex, moved)
            onReorder(reordered)
            true
        }
    }

    GlasmioGroupedList(modifier = modifier) {
        ReorderableColumn(
            list = items,
            onSettle = { fromIndex, toIndex ->
                commitMove(fromIndex, toIndex)
                liftedIndex = null
            },
            onMove = {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            },
            modifier = Modifier.fillMaxWidth().onGloballyPositioned { groupCoordinates = it }.drawBehind {
                // Dividers describe the fixed list slots, not a moving item's surface.
                // isDragging resets before the settle animation, so hiding an item-owned
                // divider with that flag would make it reappear in mid-flight on release.
                val rowHeight = 52.dp.roundToPx()
                val inset = 20.dp.toPx()
                val startInset = inset + separatorStartInset.toPx().coerceAtLeast(0f)
                val leftInset = if (layoutDirection == LayoutDirection.Ltr) startInset else inset
                val rightInset = if (layoutDirection == LayoutDirection.Ltr) inset else startInset
                if (size.width <= leftInset + rightInset) return@drawBehind
                for (index in 1 until items.size) {
                    val y = (rowHeight * index).toFloat()
                    drawLine(
                        color = colors.separator,
                        start = Offset(leftInset, y),
                        end = Offset(size.width - rightInset, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
            },
        ) { index, item, isDragging ->
            ReorderableItem(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .onGloballyPositioned { rowCoordinates[index] = it }
                        .background(if (isDragging || liftedIndex == index) colors.elevatedBackground else Color.Transparent)
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    itemContent(item)
                    val accessibilityActions = buildList {
                        if (index > 0) {
                            add(
                                CustomAccessibilityAction(moveUpLabel) {
                                    commitMove(index, index - 1)
                                },
                            )
                        }
                        if (index < items.lastIndex) {
                            add(
                                CustomAccessibilityAction(moveDownLabel) {
                                    commitMove(index, index + 1)
                                },
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .swipeBackExcluded()
                            .width(38.dp)
                            .fillMaxHeight()
                            .draggableHandle(
                                onDragStarted = {
                                    liftedIndex = index
                                    dragging = true
                                    hapticFeedback.performHapticFeedback(
                                        HapticFeedbackType.GestureThresholdActivate,
                                    )
                                },
                                onDragStopped = {
                                    dragging = false
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureEnd)
                                },
                            )
                            .semantics {
                                contentDescription = dragHandleContentDescription
                                role = Role.Button
                                customActions = accessibilityActions
                            }
                            .padding(start = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        SfIcon(
                            systemName = "line.3.horizontal",
                            contentDescription = null,
                            tint = colors.tertiaryContent,
                            size = 22.dp,
                            fontSize = 17.sp,
                        )
                    }
                }
            }
        }
    }
}

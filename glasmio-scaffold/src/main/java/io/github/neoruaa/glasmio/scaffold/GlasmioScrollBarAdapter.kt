// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0
// Adapted from miuix ScrollBar.kt for single-mutation dragging and variable-size lazy content.

package io.github.neoruaa.glasmio.scaffold

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.lazy.LazyLayoutScrollScope as listScrollScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyLayoutScrollScope as gridScrollScope
import androidx.compose.foundation.lazy.layout.LazyLayoutScrollScope
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import kotlin.math.abs
import kotlin.math.roundToInt

internal data class GlasmioScrollBarMetrics(
    val viewportSize: Int,
    val contentSize: Int,
    val scrollOffset: Int,
) {
    val maxScrollOffset: Int get() = contentSize - viewportSize
}

internal fun interface GlasmioScrollBarDragScope {
    /** Absolute thumb position from the visual start of the track. */
    fun scrollToFraction(fraction: Float)
}

internal class GlasmioScrollBarAdapter(
    private val state: ScrollableState,
    private val reverseScrolling: Boolean = false,
) {
    val isScrollInProgress: Boolean get() = state.isScrollInProgress

    private val reversed: Boolean
        get() = when (state) {
            is LazyListState -> state.layoutInfo.reverseLayout
            is LazyGridState -> state.layoutInfo.reverseLayout
            else -> reverseScrolling
        }

    val metrics: GlasmioScrollBarMetrics? by derivedStateOf {
        if (!state.canScrollForward && !state.canScrollBackward) return@derivedStateOf null
        if (state is LazyListState && state.layoutInfo.orientation != Orientation.Vertical) return@derivedStateOf null
        if (state is LazyGridState) return@derivedStateOf gridMetrics(state)
        val indicator = state.scrollIndicatorState ?: return@derivedStateOf null
        val viewport = indicator.viewportSize
        val content = indicator.contentSize
        val offset = indicator.scrollOffset
        if (viewport !in 1 until Int.MAX_VALUE || content !in 1 until Int.MAX_VALUE ||
            offset == Int.MAX_VALUE
        ) return@derivedStateOf null
        visualMetrics(viewport, content, offset)
    }

    private fun visualMetrics(viewport: Int, content: Int, offset: Int): GlasmioScrollBarMetrics {
        // A lazy extent is an estimate. The host knows its actual endpoints.
        val extent = content.coerceAtLeast(viewport + 1)
        val range = extent - viewport
        val visualOffset = when {
            !state.canScrollBackward -> if (reversed) range else 0
            !state.canScrollForward -> if (reversed) 0 else range
            // Keep endpoint accessibility actions available if a lazy estimate hits an edge early.
            range > 1 -> offset.coerceIn(1, range - 1)
            else -> offset.coerceIn(0, range)
        }
        return GlasmioScrollBarMetrics(viewport, extent, visualOffset)
    }

    private fun gridMetrics(grid: LazyGridState): GlasmioScrollBarMetrics? {
        // Unseen items may have arbitrary spans. A dense column count loses full-width rows
        // (including large titles). Use the measured main-axis distance per visible item.
        val info = grid.layoutInfo
        if (info.orientation != Orientation.Vertical) return null
        val viewport = info.viewportSize.height
        if (viewport !in 1 until Int.MAX_VALUE) return null
        val first = grid.firstVisibleItemIndex
        var last = first - 1
        var end = Int.MIN_VALUE
        for (item in info.visibleItemsInfo) {
            if (item.index < first || item.row < 0) continue
            last = maxOf(last, item.index)
            end = maxOf(end, item.offset.y + item.size.height)
        }
        if (last < first) return null
        val measured = end.toDouble() + grid.firstVisibleItemScrollOffset + info.mainAxisItemSpacing
        val stride = measured.coerceAtLeast(1.0) / (last - first + 1)
        val content = (stride * info.totalItemsCount - info.mainAxisItemSpacing +
            info.beforeContentPadding + info.afterContentPadding).roundToInt()
        val logical = (stride * first + grid.firstVisibleItemScrollOffset).roundToInt()
        return visualMetrics(viewport, content, if (reversed) content - viewport - logical else logical)
    }

    suspend fun drag(priority: MutatePriority, block: suspend GlasmioScrollBarDragScope.() -> Unit) {
        state.scroll(priority) {
            val lazy = when (state) {
                is LazyListState -> listScrollScope(state, this)
                is LazyGridState -> gridScrollScope(state, this)
                else -> null
            }
            block(GlasmioScrollBarDragScope { fraction -> seek(fraction, this, lazy) })
        }
    }

    private fun seek(fraction: Float, scope: ScrollScope, lazy: LazyLayoutScrollScope?) {
        val current = metrics ?: return
        if (!fraction.isFinite()) return
        val visualFraction = fraction.toDouble().coerceIn(0.0, 1.0)
        val logicalFraction = if (reversed) 1.0 - visualFraction else visualFraction
        val target = logicalFraction * current.maxScrollOffset
        if (state is ScrollState) {
            scope.scrollBy((target - state.value).toFloat())
            return
        }
        if (lazy != null && lazy.itemCount > 0) {
            when (logicalFraction) {
                0.0 -> {
                    if (state.canScrollBackward) lazy.snapToItem(0)
                    return
                }
                1.0 -> {
                    if (state.canScrollForward) {
                        lazy.snapToItem(lazy.itemCount - 1)
                        if (state.canScrollForward) scope.scrollBy(trailingDistance().toFloat())
                    }
                    return
                }
            }
        }
        val delta = logicalDelta(visualFraction, current)
        if (lazy == null || lazy.itemCount == 0 || abs(delta) <= current.viewportSize) {
            scope.scrollBy(delta.toFloat())
            return
        }

        // A distant scrollBy would measure every intervening lazy item. Jump to an estimated
        // index first, then use the measured destination for the last viewport of adjustment.
        val itemExtent = when (state) {
            is LazyListState -> with(state.layoutInfo) {
                current.contentSize.toDouble() - beforeContentPadding - afterContentPadding + mainAxisItemSpacing
            }
            is LazyGridState -> with(state.layoutInfo) {
                current.contentSize.toDouble() - beforeContentPadding - afterContentPadding + mainAxisItemSpacing
            }
            else -> return
        }
        val stride = itemExtent.coerceAtLeast(1.0) / lazy.itemCount
        val index = (target / stride).toInt().coerceIn(0, lazy.itemCount - 1)
        lazy.snapToItem(index, (target - index * stride).roundToInt())
        val measured = metrics ?: return
        val correction = logicalDelta(visualFraction, measured)
        if (abs(correction) <= measured.viewportSize) scope.scrollBy(correction.toFloat())
    }

    private fun logicalDelta(visualFraction: Double, current: GlasmioScrollBarMetrics): Double {
        val delta = visualFraction * current.maxScrollOffset - current.scrollOffset
        return if (reversed) -delta else delta
    }

    // After snapping to the last item's leading edge, its trailing edge and the after-padding
    // can extend past the viewport. Grid cells in that last line can have different heights.
    private fun trailingDistance(): Int = when (state) {
        is LazyListState -> with(state.layoutInfo) {
            val end = visibleItemsInfo.maxOfOrNull { it.offset + it.size } ?: 0
            (end - viewportEndOffset + afterContentPadding).coerceAtLeast(0)
        }
        is LazyGridState -> with(state.layoutInfo) {
            val end = visibleItemsInfo.maxOfOrNull { it.offset.y + it.size.height } ?: 0
            (end - viewportEndOffset + afterContentPadding).coerceAtLeast(0)
        }
        else -> 0
    }
}

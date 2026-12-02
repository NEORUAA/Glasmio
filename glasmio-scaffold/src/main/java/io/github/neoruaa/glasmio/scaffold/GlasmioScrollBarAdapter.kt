// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0
// Adapted from miuix ScrollBar.kt for single-mutation dragging and variable-size lazy content.

package io.github.neoruaa.glasmio.scaffold

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.lazy.LazyLayoutScrollScope as listScrollScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyLayoutScrollScope as gridScrollScope
import androidx.compose.foundation.lazy.layout.LazyLayoutScrollScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.platform.LocalDensity

internal data class GlasmioScrollBarMetrics(val fraction: Double, val thumbProportion: Float)

@Composable
internal fun rememberGlasmioScrollBarAdapter(state: ScrollableState, reverseScrolling: Boolean): GlasmioScrollBarAdapter {
    val axis = remember(state) {
        val measure = GlasmioLazyScrollAxis.Measure()
        derivedStateOf {
            when (state) {
                is LazyListState -> measure.from(state)
                is LazyGridState -> measure.from(state)
                else -> null
            }
        }
    }
    val density = LocalDensity.current
    val layout by remember(state) {
        derivedStateOf(structuralEqualityPolicy()) {
            if (!state.canScrollBackward && !state.canScrollForward) null else when (state) {
                is LazyListState -> state.layoutInfo.viewportSize.width to 1
                is LazyGridState -> state.layoutInfo.viewportSize.width to state.layoutInfo.maxSpan
                else -> null
            }
        }
    }
    val stride = rememberUpdatedState(remember(state, layout, density) { axis.value?.initialItemStride })
    return remember(state, reverseScrolling) { GlasmioScrollBarAdapter(state, reverseScrolling, axis, stride) }
}

internal fun interface GlasmioScrollBarDragScope {
    /** Absolute thumb position from the visual start of the track. */
    fun scrollToFraction(fraction: Float)
}

internal class GlasmioScrollBarAdapter(
    private val state: ScrollableState,
    private val reverseScrolling: Boolean,
    measuredAxis: State<GlasmioLazyScrollAxis?>,
    private val itemStride: State<Double?>,
) {
    val isScrollInProgress: Boolean get() = state.isScrollInProgress

    private val reversed: Boolean
        get() = when (state) {
            is LazyListState -> state.layoutInfo.reverseLayout
            is LazyGridState -> state.layoutInfo.reverseLayout
            else -> reverseScrolling
        }

    private val axis by measuredAxis

    val metrics: GlasmioScrollBarMetrics? by derivedStateOf {
        if (!state.canScrollForward && !state.canScrollBackward) return@derivedStateOf null
        if (state is LazyListState || state is LazyGridState) {
            val measured = axis ?: return@derivedStateOf null
            val length = ((itemStride.value ?: measured.initialItemStride) * measured.itemCount + measured.paddingMinusSpacing)
                .coerceAtLeast(measured.viewportSize + 1.0)
            val fraction = when {
                !state.canScrollBackward -> 0.0
                !state.canScrollForward -> 1.0
                else -> measured.fraction
            }
            GlasmioScrollBarMetrics(if (reversed) 1.0 - fraction else fraction,
                (measured.viewportSize / length).toFloat())
        } else {
            val indicator = state.scrollIndicatorState ?: return@derivedStateOf null
            val viewport = indicator.viewportSize
            val content = indicator.contentSize
            val offset = indicator.scrollOffset
            if (viewport !in 1 until Int.MAX_VALUE || content !in 1 until Int.MAX_VALUE ||
                content <= viewport || offset == Int.MAX_VALUE
            ) return@derivedStateOf null
            val fraction = when {
                !state.canScrollBackward -> if (reversed) 1.0 else 0.0
                !state.canScrollForward -> if (reversed) 0.0 else 1.0
                else -> (offset.toDouble() / (content - viewport)).coerceIn(0.0, 1.0)
            }
            GlasmioScrollBarMetrics(fraction, viewport.toFloat() / content)
        }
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
        if (!fraction.isFinite()) return
        val current = metrics ?: return
        val visualFraction = fraction.toDouble().coerceIn(0.0, 1.0)
        val logical = if (reversed) 1.0 - visualFraction else visualFraction
        if (lazy == null) {
            val range = if (state is ScrollState) state.maxValue else state.scrollIndicatorState?.let {
                it.contentSize - it.viewportSize
            } ?: return
            val delta = if (state is ScrollState) logical * range - state.value
                else (visualFraction - current.fraction) * range * (if (reversed) -1 else 1)
            scope.scrollBy(delta.toFloat())
            return
        }
        if (lazy.itemCount == 0) return
        when (logical) {
            0.0 -> if (state.canScrollBackward) lazy.snapToItem(0)
            1.0 -> if (state.canScrollForward) {
                lazy.snapToItem(lazy.itemCount - 1)
                // Only the final line and its after-padding remain. A tall pinned last line
                // may have no public item bounds; let the scroll state clamp at its real end.
                var step = (axis?.viewportSize ?: 1).coerceAtLeast(1).toFloat()
                while (state.canScrollForward && scope.scrollBy(step) > 0f) {
                    step = (step * 2).coerceAtMost(1_048_576f)
                }
            }
            else -> {
                val target = logical * lazy.itemCount
                if (axis?.includes(target) != true) lazy.snapToItem(target.toInt().coerceIn(0, lazy.itemCount - 1))
                // A seek may reveal a differently sized boundary row. Refine against the new
                // measured viewport, without laying out every item between distant positions.
                repeat(4) {
                    val delta = axis?.distanceTo(logical) ?: return
                    if (delta == 0 || scope.scrollBy(delta.toFloat()) == 0f) return
                }
            }
        }
    }
}

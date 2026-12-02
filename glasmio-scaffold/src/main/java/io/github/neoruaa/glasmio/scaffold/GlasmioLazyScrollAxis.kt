package io.github.neoruaa.glasmio.scaffold

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import java.lang.ref.WeakReference
import kotlin.math.roundToInt

/**
 * One logical unit per item. Only the visible lines are needed to map the two viewport edges.
 * Interpolating inside each measured line keeps both edges continuous as rows enter or leave.
 */
internal class GlasmioLazyScrollAxis private constructor(
    val itemCount: Int,
    val viewportSize: Int,
    private val viewportStart: Double,
    private val beforePadding: Int,
    val paddingMinusSpacing: Long,
    private val lines: List<Line>,
) {
    private data class Line(val first: Int, val end: Int, val top: Double, val bottom: Double) {
        val stride get() = (bottom - top) / (end - first)
        fun unitsAt(pixel: Double) = first + (pixel - top) / stride
        fun pixelAt(units: Double) = top + (units - first) * stride
    }

    private val viewportEnd get() = viewportStart + viewportSize

    // Sample this once per layout width / column count, independently of thumb visibility.
    val initialItemStride: Double get() {
        val first = lines.first()
        val last = lines.last()
        val overlappedPadding = (if (first.first == 0) beforePadding.toLong() else 0L) +
            (if (last.end == itemCount) paddingMinusSpacing - beforePadding.toLong() else 0L)
        return ((last.bottom - first.top - overlappedPadding) / (last.end - first.first)).coerceAtLeast(1.0)
    }

    private fun unitsAt(pixel: Double): Double {
        val hit = lines.binarySearch { line -> when {
            pixel < line.top -> 1
            pixel >= line.bottom -> -1
            else -> 0
        } }
        return lines[if (hit >= 0) hit else (-hit - 1).coerceIn(lines.indices)].unitsAt(pixel)
    }

    private val before get() = unitsAt(viewportStart).coerceAtLeast(0.0)
    private val after get() = (itemCount - unitsAt(viewportEnd)).coerceAtLeast(0.0)
    val fraction: Double get() {
        val start = before
        val remaining = start + after
        return if (remaining > 0.0) start / remaining else 0.0
    }

    fun includes(units: Double) = units >= lines.first().first && units <= lines.last().end

    /** Invert the same two-edge mapping used to draw the thumb, using only measured lines. */
    fun distanceTo(fraction: Double): Int {
        val units = itemCount * fraction
        val hit = lines.binarySearch { line -> when {
            units < line.first -> 1
            units >= line.end -> -1
            else -> 0
        } }
        val anchor = lines[if (hit >= 0) hit else (-hit - 1).coerceIn(lines.indices)].pixelAt(units)
        var low = anchor - viewportEnd
        var high = anchor - viewportStart
        // At the target, (1 - fraction) * leadingUnits + fraction * trailingUnits = units.
        // The anchor must be inside the viewport. Bisect this local pixel interval, not the list.
        while (high - low > .5) {
            val mid = (low + high) / 2
            val leading = unitsAt(viewportStart + mid)
            val trailing = unitsAt(viewportEnd + mid)
            if (leading + fraction * (trailing - leading) < units) low = mid else high = mid
        }
        return ((low + high) / 2).roundToInt()
    }

    internal class Measure {
        // Foundation reuses its measured items when scrolling only translates their offsets.
        // Store natural line sizes with that exact window, never absolute screen positions.
        private class Window(
            items: List<*>, val anchor: Int, val count: Int, val before: Int, val after: Int,
            val spacing: Int, val lastSlot: Int, val lastTop: Double, val lines: List<Line>,
        ) {
            // The list owns the current items. A hidden scrollbar must not retain an old layout.
            val items = WeakReference(items)
        }
        private var window: Window? = null

        fun from(list: LazyListState): GlasmioLazyScrollAxis? = with(list.layoutInfo) {
            if (orientation != Orientation.Vertical) return null
            val items = visibleItemsInfo
            build(totalItemsCount, viewportStartOffset, viewportEndOffset, beforeContentPadding, afterContentPadding,
                mainAxisItemSpacing, list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset, items, position = { items[it].offset },
                index = { items[it].index }, size = { items[it].size }, row = { items[it].index })
        }

        fun from(grid: LazyGridState): GlasmioLazyScrollAxis? = with(grid.layoutInfo) {
            if (orientation != Orientation.Vertical) return null
            val items = visibleItemsInfo
            build(totalItemsCount, viewportStartOffset, viewportEndOffset, beforeContentPadding, afterContentPadding,
                mainAxisItemSpacing, grid.firstVisibleItemIndex, grid.firstVisibleItemScrollOffset, items, position = { items[it].offset.y },
                index = { items[it].index }, size = { items[it].size.height }, row = { items[it].row })
        }

        private inline fun build(
            count: Int, start: Int, end: Int, before: Int, after: Int, spacing: Int,
            anchor: Int, anchorOffset: Int, items: List<*>, position: (Int) -> Int,
            index: (Int) -> Int, size: (Int) -> Int, row: (Int) -> Int,
        ): GlasmioLazyScrollAxis? {
            if (count == 0 || end <= start) {
                window = null
                return null
            }
            val padding = before.toLong() + after - spacing
            val visible = items.size
            if (visible == 0) {
                window = null
                if (anchor !in 0 until count) return null
                // Foundation can omit a pinned header when no regular item intersects the
                // viewport. Its true height is unavailable; its logical offset is still exact.
                val viewport = end - start
                val top = if (anchor == 0) -before.toDouble() else 0.0
                val bottom = anchorOffset.toDouble() + end + if (anchor == count - 1) viewport else 0
                val line = Line(anchor, anchor + 1, top, bottom.coerceAtLeast(top + 1))
                return GlasmioLazyScrollAxis(count, viewport, start.toDouble() + anchorOffset,
                    before, padding, listOf(line))
            }
            val cached = window
            val measured = if (cached != null && cached.items.get() === items && cached.anchor == anchor &&
                cached.count == count && cached.before == before && cached.after == after && cached.spacing == spacing
            ) cached else {
                // A requested jump can update firstVisibleItemIndex before its layout is measured.
                // Always take the pixel origin from the measured window, never the pending index.
                val anchorSlot = (0 until visible).firstOrNull { index(it) == anchor && row(it) >= 0 }
                    ?: (visible - 1 downTo 0).firstOrNull { row(it) >= 0 } ?: return null
                var firstSlot = anchorSlot
                while (firstSlot > 0 && index(firstSlot - 1) + 1 == index(firstSlot) && row(firstSlot - 1) >= 0) firstSlot--
                val lines = ArrayList<Line>(visible)
                var top = 0.0
                var lastSlot = firstSlot
                var lastTop = 0.0
                var i = firstSlot
                while (i < visible && row(i) >= 0) {
                    // Work back from the last measured line, so a pinned header at the start
                    // of a contiguous window cannot replace its natural position.
                    lastSlot = i
                    lastTop = top
                    val first = index(i)
                    var height = size(i)
                    val line = row(i++)
                    while (i < visible && row(i) == line && index(i) == index(i - 1) + 1) {
                        height = maxOf(height, size(i++))
                    }
                    val next = index(i - 1) + 1
                    val extent = height.toLong() + if (next == count) after else spacing
                    val bottom = top + extent.coerceAtLeast(1L)
                    lines += Line(first, next, if (first == 0) top - before else top, bottom)
                    if (i < visible && index(i) != next) break
                    top = bottom
                }
                Window(items, anchor, count, before, after, spacing, lastSlot, lastTop, lines).also { window = it }
            }
            val lines = measured.lines
            var origin = position(measured.lastSlot) - measured.lastTop
            // A sticky header taller than the viewport can be the only measured line. While
            // pinned its placement stops moving, but its logical scroll offset keeps advancing.
            if (lines.size == 1 && origin == start.toDouble() &&
                anchor in lines[0].first until lines[0].end
            ) {
                origin = minOf(origin, -anchorOffset.toDouble())
            }
            return GlasmioLazyScrollAxis(count, end - start, start - origin, before,
                padding, lines)
        }
    }
}

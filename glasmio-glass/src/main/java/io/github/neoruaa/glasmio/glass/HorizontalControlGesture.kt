package io.github.neoruaa.glasmio.glass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import kotlin.math.abs

/**
 * Wait for a tap or horizontal drag from an unconsumed [down] on the Main pass. Vertical intent
 * yields the entire gesture to the parent. Once dragging, consume vertical drift as well.
 * The drag position stays continuous when another finger takes over at a different location.
 * Returning without invoking [onTap] or [onDragEnd] means the gesture was cancelled.
 */
suspend fun AwaitPointerEventScope.awaitHorizontalControlGesture(
    down: PointerInputChange,
    allowPointerHandoff: Boolean = true,
    onTap: ((up: PointerInputChange) -> Unit)? = null,
    onDrag: ((change: PointerInputChange, position: Offset, delta: Offset) -> Unit)? = null,
    onDragEnd: (up: PointerInputChange, position: Offset) -> Unit = { _, _ -> },
) {
    if (down.isConsumed) return
    // Compose Foundation uses 0.125 dp / 18 dp of the configured touch slop for a mouse.
    val slop = if (down.type == PointerType.Mouse) viewConfiguration.touchSlop / 144f else viewConfiguration.touchSlop
    var pointerId = down.id
    var tapCandidate = true
    var dragging = false
    var travel = Offset.Zero
    // Before a handoff, use real local positions, including transforms of a moving control.
    var handoffOffset = Offset.Zero
    while (true) {
        val event = awaitPointerEvent()
        val pointer = event.changes.firstOrNull { it.id == pointerId } ?: return
        if (pointer.isConsumed) return
        if (event.changes.size > 1) tapCandidate = false
        val position = pointer.position + handoffOffset
        val delta = pointer.position - pointer.previousPosition
        travel += delta
        if (!dragging && travel.getDistance() >= slop) {
            if (onDrag == null || abs(travel.x) <= abs(travel.y)) return
            dragging = true
            onDrag(pointer, position, Offset(travel.x, 0f))
        } else if (dragging && delta.x != 0f) {
            onDrag?.invoke(pointer, position, Offset(delta.x, 0f))
        }
        if (dragging) pointer.consume()
        val next = if (!pointer.pressed && allowPointerHandoff) {
            event.changes.firstOrNull { it.pressed && !it.isConsumed }
        } else null
        if (!pointer.pressed && next == null) {
            if (dragging) onDragEnd(pointer, position)
            else if (tapCandidate && onTap != null) {
                pointer.consume()
                onTap(pointer)
            }
            return
        }
        if (!dragging || next != null) {
            // An ancestor can claim a move later in Main, before we see the next event.
            val final = awaitPointerEvent(PointerEventPass.Final)
            val claimed = final.changes.any {
                it.isConsumed && (it.id == next?.id || (!dragging && it.id == pointerId))
            }
            if (claimed) {
                // A claimed replacement leaves the completed drag with its original finger.
                if (dragging) onDragEnd(pointer, position)
                return
            }
        }
        if (next != null) {
            pointerId = next.id
            handoffOffset = position - next.position
        }
    }
}

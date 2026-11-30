package io.github.neoruaa.glasmio.glass

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Consume pointer events after child controls and before ancestor scrollables until every pointer
 * is released. Cancellation, disabling, or removal from composition cancels the pointerInput
 * coroutine and leaves no lingering shared lock.
 */
fun Modifier.glassGestureOwnership(enabled: Boolean = true): Modifier =
    pointerInput(enabled) {
        if (!enabled) return@pointerInput
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
            do {
                val event = currentEvent
                event.changes.forEach { it.consume() }
                if (event.changes.none { it.pressed }) break
                awaitPointerEvent(PointerEventPass.Main)
            } while (true)
        }
    }

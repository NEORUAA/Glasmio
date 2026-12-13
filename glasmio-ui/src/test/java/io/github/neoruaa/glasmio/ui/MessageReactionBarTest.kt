package io.github.neoruaa.glasmio.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Density
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageReactionBarTest {
    private val density = Density(3f)
    private val tail = Offset(300f, 75f)

    @Test fun lobeWithoutAreaInPixelsIsLeftOut() {
        // 300 ± 0.000001 is 300 in Float: the radius is positive but the box is empty.
        assertNull(reactionLobeBounds(tail, 0.000001f, density))
        assertNull(reactionLobeBounds(tail, 0f, density))
        assertEquals(23.76f, reactionLobeBounds(tail, 3.96f, density)!!.width, .001f)
    }

    @Test fun dismissalTailPassesThroughRadiiThatRoundToNothing() {
        // The dismissal spring overshoots below zero and comes back before the retention ends,
        // so some frames give the small tail lobe a positive radius with no area in pixels.
        val emptyFrames = (0 until MessageContextMotion.ExitRetentionMillis * 1000).count { micros ->
            val radius = 3.96f * MessageContextMotion.value(MessageContextMotion.Channel.TailSize, micros * 1000, false)
            radius > 0f && reactionLobeBounds(tail, radius, density) == null
        }
        assertTrue(emptyFrames > 0)
    }
}

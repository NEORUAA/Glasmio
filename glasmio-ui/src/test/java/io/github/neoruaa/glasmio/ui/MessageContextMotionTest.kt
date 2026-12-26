package io.github.neoruaa.glasmio.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageContextMotionTest {
    @Test fun shrinkingMenuKeepsItsVisibleCornerIndependentOfTheShadowPadding() {
        for (right in listOf(false, true)) {
            for (padding in listOf(0f, 48f, 144f)) {
                val shell = Size(238f + 2 * padding, 160f + 2 * padding)
                val pivot = messageMenuOrigin(shell, padding, right)
                val x = if (right) shell.width - padding else padding
                assertEquals(x, pivot.pivotFractionX * shell.width, .001f)
                assertEquals(padding, pivot.pivotFractionY * shell.height, .001f)
            }
        }
    }

    @Test fun dismissalOmitsTailLobesThatRoundToEmptyPixelBounds() {
        val density = Density(3f)
        val center = Offset(300f, 75f)
        // Just after the spring crosses zero, only the smaller coordinate retains the radius.
        val radius = 3.96f * MessageContextMotion.value(MessageContextMotion.Channel.TailSize, 760_300_000L, false)
        assertTrue(radius > 0f && center.y + radius > center.y)
        assertNull(reactionLobeBounds(center, radius, density))
        assertNull(reactionLobeBounds(Offset(center.y, center.x), radius, density))
        assertNull(reactionLobeBounds(center, 0f, density))
        assertEquals(23.76f, reactionLobeBounds(center, 3.96f, density)!!.width, .001f)
    }

    @Test fun tapbackPartsKeepTheirNativeIndependentDelaysAndSettleExactly() {
        fun at(channel: MessageContextMotion.Channel, millis: Long) =
            MessageContextMotion.value(channel, millis * 1_000_000, true)
        assertEquals(0f, at(MessageContextMotion.Channel.Pill, 110), 0f)
        assertTrue(at(MessageContextMotion.Channel.Pill, 140) > 0f)
        assertEquals(0f, at(MessageContextMotion.Channel.EmojiSize, 190), 0f)
        assertTrue(at(MessageContextMotion.Channel.EmojiY, 190) > 0f)
        assertEquals(0f, at(MessageContextMotion.Channel.MediumY, 225), 0f)
        assertTrue(at(MessageContextMotion.Channel.SmallY, 225) > 0f)
        for (channel in MessageContextMotion.Channel.entries) {
            assertEquals(1f, at(channel, MessageContextMotion.EnterDurationMillis), 0f)
        }
    }

    @Test fun dismissalKeepsDelayedEmojiMotionAndReleasesEveryChannel() {
        val channels = MessageContextMotion.Channel.entries
        for (channel in channels) {
            assertEquals(1f, MessageContextMotion.value(channel, 0L, false), 0f)
            assertEquals(0f, MessageContextMotion.value(channel, MessageContextMotion.ExitRetentionMillis * 1_000_000, false), 0f)
        }
        assertEquals(1f, MessageContextMotion.value(MessageContextMotion.Channel.EmojiY, 90_000_000L, false), 0f)
        assertTrue(MessageContextMotion.value(MessageContextMotion.Channel.Pill, 90_000_000L, false) < 1f)
    }
}

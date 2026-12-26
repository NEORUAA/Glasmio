package io.github.neoruaa.glasmio.ui

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubmenuMotionTest {
    private val clock = BroadcastFrameClock()
    private val motion = SubmenuMotion()

    private suspend fun frame(millis: Long) {
        clock.sendFrame(millis * 1_000_000L)
        yield()
    }

    @Test fun openingAndClosingUseSeparateGeometryAndAppearanceResponses() = runBlocking(clock) {
        val opening = launch(start = CoroutineStart.UNDISPATCHED) { motion.animateTo(true) }
        frame(1000)
        frame(1100)
        // Closed-form step responses at 100 ms, not assumed completion times.
        assertEquals(0.50938f, motion.geometry.value, 0.0001f)
        assertEquals(0.82103f, motion.appearance.value, 0.0001f)
        frame(3000)
        assertTrue(opening.isCompleted)

        val closing = launch(start = CoroutineStart.UNDISPATCHED) { motion.animateTo(false) }
        frame(6000)
        frame(6100)
        assertEquals(0.53442f, motion.geometry.value, 0.0001f)
        assertEquals(0.64226f, motion.appearance.value, 0.0001f)
        frame(6600)
        assertFalse(closing.isCompleted)
        assertTrue(motion.appearance.value > 0f)
        frame(8000)
        assertTrue(closing.isCompleted)
        assertEquals(0f, motion.geometry.value, 0f)
        assertEquals(0f, motion.appearance.value, 0f)
    }

    @Test fun dismissalBeforeTheFirstSampleDoesNotWaitForAnotherFrame() = runBlocking(clock) {
        val opening = launch(start = CoroutineStart.UNDISPATCHED) { motion.animateTo(true) }
        opening.cancelAndJoin()
        val closing = launch(start = CoroutineStart.UNDISPATCHED) { motion.animateTo(false) }
        assertTrue(closing.isCompleted)
    }

    @Test fun reversingUsesBothLiveVelocitiesOnTheVeryNextFrame() = runBlocking(clock) {
        val opening = launch(start = CoroutineStart.UNDISPATCHED) { motion.animateTo(true) }
        frame(1000)
        frame(1050)
        opening.cancelAndJoin()
        val closing = launch(start = CoroutineStart.UNDISPATCHED) { motion.animateTo(false) }
        assertEquals(0.19759f, motion.geometry.value, 0.0001f)
        assertEquals(0.46558f, motion.appearance.value, 0.0001f)
        frame(1066)
        assertEquals(0.26882f, motion.geometry.value, 0.0001f)
        assertEquals(0.59158f, motion.appearance.value, 0.0001f)
        frame(3000)
        assertTrue(closing.isCompleted)
    }

    @Test fun disabledAnimationsSettleBothChannelsInOneFrame() = runBlocking(clock + NoMotion) {
        for (opened in listOf(true, false)) {
            val job = launch(start = CoroutineStart.UNDISPATCHED) { motion.animateTo(opened) }
            frame(if (opened) 1000 else 1016)
            assertTrue(job.isCompleted)
            val target = if (opened) 1f else 0f
            assertEquals(target, motion.geometry.value, 0f)
            assertEquals(target, motion.appearance.value, 0f)
        }
    }

    private object NoMotion : MotionDurationScale {
        override val scaleFactor = 0f
    }
}

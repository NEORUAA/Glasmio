package io.github.neoruaa.glasmio.scaffold

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlasmioOverscrollSpringTest {
    @Test
    fun touchDistanceInvertsDamping() {
        val range = 2640f
        for (touch in listOf(10f, 200f, 900f, 2000f)) {
            val offset = SpringMath.dampingDistance(touch / range, range)
            assertEquals(touch, SpringMath.touchDistance(offset, range), 0.5f)
        }
    }

    @Test
    fun edgeBounceContinuesAtFlingVelocity() {
        val spring = SpringEngine()
        val velocity = 3000f
        val frame = 1f / 120f
        spring.start(from = 12f, velocity = velocity)
        spring.step(frame)
        // The first frame moves on by most of one fling frame (the spring then decelerates it)
        // instead of holding the edge.
        val moved = spring.position - 12.0
        assertTrue("moved $moved", moved > 0.6 * velocity * frame && moved <= velocity * frame)
        var peak = spring.position
        var frames = 1
        while (!spring.step(frame)) {
            peak = maxOf(peak, spring.position)
            frames++
            assertTrue("spring must settle", frames < 600)
        }
        assertTrue(peak > 12.0 + velocity * frame)
        assertEquals(0.0, spring.position, 0.0)
    }

    @Test
    fun edgeFrameStartsBounceBeforeFlingReturns() = runBlocking {
        val effect = GlasmioOverscrollEffect().apply { framePeriodSeconds = 1f / 120f }
        val starts = mutableListOf<Float>()
        effect.launchAnimation = { starts += effect.y.offset; Job() }
        effect.applyToFling(Velocity(0f, -6000f)) { velocity ->
            // The list takes 20 of this frame's 50 px; the rest crosses the edge.
            val consumed = effect.applyToScroll(Offset(0f, -50f), NestedScrollSource.SideEffect) { Offset(0f, -20f) }
            assertEquals(-20f, consumed.y)
            assertEquals("the bounce must start on the edge frame", listOf(-30f), starts)
            velocity
        }
        assertEquals("the returning fling must not restart the running bounce", listOf(-30f), starts)
    }

    @Test
    fun flingFirstFrameMovesOneDisplayPeriod() = runBlocking {
        val effect = GlasmioOverscrollEffect().apply { framePeriodSeconds = 1f / 120f }
        val scrolled = mutableListOf<Float>()
        val starts = mutableListOf<Float>()
        effect.launchAnimation = { starts += effect.y.offset; Job() }
        effect.applyToFling(Velocity(0f, -6000f)) { velocity ->
            // Compose's decay scrolls about 0 px on its first frame, then the next frame's distance.
            for (delta in listOf(-.1f, -48f)) {
                val consumed = effect.applyToScroll(Offset(0f, delta), NestedScrollSource.SideEffect) { scrolled += it.y; it }
                assertEquals("the fling must see its own delta consumed", delta, consumed.y, .001f)
            }
            assertTrue("a fully consumed lead must not start a bounce", starts.isEmpty())
            velocity
        }
        assertEquals(2, scrolled.size)
        assertEquals("the first frame scrolls one display period", -50.1f, scrolled[0], .001f)
        assertEquals(-48f, scrolled[1], .001f)
    }
}

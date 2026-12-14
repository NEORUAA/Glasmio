package io.github.neoruaa.glasmio.scaffold

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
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
    fun edgeBounceStartsOnTheEdgeFrameAndYieldsToAParent() = runBlocking {
        val effect = GlasmioOverscrollEffect().apply { y.range = 2400f }
        val starts = mutableListOf<Float>()
        val jobs = mutableListOf<Job>()
        effect.launchAnimation = { starts += effect.y.offset; Job().also { jobs += it } }
        effect.applyToFling(Velocity(0f, -6000f)) { velocity ->
            val consumed = effect.applyToScroll(Offset(0f, -50f), NestedScrollSource.SideEffect) { Offset(0f, -20f) }
            assertEquals(-20f, consumed.y)
            // The rebound runs before the fling returns.
            assertEquals(listOf(-30f), starts)
            // A parent sheet owns the remaining velocity.
            velocity
        }
        // The rebound restarts without the parent's velocity.
        assertEquals(listOf(-30f, -30f), starts)
        assertTrue(jobs[0].isCancelled)
        // These springs never run; rest the edge before the next fling.
        effect.y.reset()
        effect.applyToFling(Velocity(0f, -6000f)) {
            effect.applyToScroll(Offset(0f, -50f), NestedScrollSource.SideEffect) { Offset(0f, -20f) }
            Velocity(0f, -2700f)
        }
        // Left to this edge, the edge frame's rebound keeps running.
        assertEquals(listOf(-30f, -30f, -30f), starts)
        assertTrue(jobs[2].isActive)
    }

    @Test
    fun snapFlingKeepsItsExactDistanceIncludingAZeroFirstStep() = runBlocking {
        val effect = GlasmioOverscrollEffect()
        effect.applyToFling(Velocity(6000f, 0f)) { velocity ->
            var position = 0f
            for (delta in listOf(0f, 12.5f, 37.5f, -2f)) {
                val step = Offset(delta, 0f)
                val consumed = effect.applyToScroll(step, NestedScrollSource.SideEffect) {
                    position += it.x
                    it
                }
                assertEquals(step, consumed)
            }
            assertEquals(48f, position, 0f)
            velocity
        }
    }

    @Test
    fun flingFirstFrameHasOneDisplayPeriodOfPlayTime() = runBlocking {
        val period = 8_333_333L
        val frames = object : MonotonicFrameClock {
            var next = System.nanoTime() + 2_000_000L
            override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R = onFrame(next).also { next += period }
        }
        val effect = GlasmioOverscrollEffect().apply { framePeriodSeconds = 1f / 120f }
        suspend fun firstFrames(scrolls: Boolean): List<Long> {
            val times = mutableListOf<Long>()
            withContext(frames) {
                effect.applyToFling(Velocity(0f, -6000f)) { velocity ->
                    repeat(3) {
                        times += withFrameNanos { time ->
                            if (scrolls) effect.applyToScroll(Offset.Zero, NestedScrollSource.SideEffect) { it }
                            time
                        }
                    }
                    velocity
                }
            }
            return times
        }
        // Released 2 ms before the next frame, the fling still moves a full period on it.
        val (start, first, second) = firstFrames(scrolls = true)
        assertEquals(period.toDouble(), (first - start).toDouble(), 10.0)
        assertEquals(period, second - first)
        // A parent's settle that does not scroll starts on its first frame as before.
        val (parentStart, parentFirst, parentSecond) = firstFrames(scrolls = false)
        assertEquals(0L, parentFirst - parentStart)
        assertEquals(period, parentSecond - parentFirst)
    }

    @Test
    fun newDragTakesOverBeforeParentFlingReturns() = runBlocking {
        val effect = GlasmioOverscrollEffect().apply { y.range = 2400f }
        var dragged = false
        effect.launchAnimation = { check(!dragged) { "Old fling restarted the spring" }; Job() }
        effect.applyToFling(Velocity(0f, -6000f)) {
            effect.applyToScroll(Offset(0f, -50f), NestedScrollSource.SideEffect) { Offset.Zero }
            val stretched = effect.y.offset
            dragged = true
            effect.applyToScroll(Offset(0f, 32f), NestedScrollSource.UserInput) { Offset.Zero }
            assertTrue(effect.y.offset > stretched)
            Velocity.Zero
        }
    }
}

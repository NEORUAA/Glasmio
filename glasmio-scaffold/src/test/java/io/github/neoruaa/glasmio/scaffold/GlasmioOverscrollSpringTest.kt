package io.github.neoruaa.glasmio.scaffold

import androidx.compose.animation.core.DecayAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.getVelocityFromNanos
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.runtime.MonotonicFrameClock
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
    fun pageFlingAdvancesOnReleaseAndKeepsTheDecayTargetAndEdgeVelocity() = runBlocking {
        val decay = exponentialDecay<Float>()
        for (hz in listOf(60, 90, 120)) {
            val period = 1_000_000_000L / hz
            val clock = object : MonotonicFrameClock {
                var frame = 0
                override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
                    // Skip one refresh after release to exercise elapsed-time sampling.
                    frame += if (frame == 1) 2 else 1
                    return onFrame(frame * period)
                }
            }
            val velocity = -3000f
            val animation = DecayAnimation(decay, Float.VectorConverter, 0f, velocity)
            val positions = mutableListOf<Float>()
            var stopAtEdge = true
            val scope = object : ScrollScope {
                override fun scrollBy(pixels: Float): Float {
                    positions += (positions.lastOrNull() ?: 0f) + pixels
                    return if (stopAtEdge && positions.size == 2) pixels / 2 else pixels
                }
            }
            withContext(clock) {
                val remaining = scope.performPageFling(decay, velocity, period)
                assertEquals(2, positions.size)
                assertEquals(animation.getValueFromNanos(period), positions.first(), .01f)
                assertEquals(animation.getValueFromNanos(3 * period), positions.last(), .01f)
                assertEquals(animation.getVelocityFromNanos(3 * period), remaining, .01f)

                positions.clear()
                stopAtEdge = false
                scope.performPageFling(decay, velocity, period)
                assertEquals(animation.targetValue, positions.last(), .01f)
            }
        }
    }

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
    fun edgeBounceUsesOnlyTheRemainderAfterNestedFling() = runBlocking {
        val effect = GlasmioOverscrollEffect().apply { y.range = 2400f }
        val starts = mutableListOf<Float>()
        effect.launchAnimation = { starts += effect.y.offset; Job() }
        effect.applyToFling(Velocity(0f, -6000f)) { velocity ->
            val consumed = effect.applyToScroll(Offset(0f, -50f), NestedScrollSource.SideEffect) { Offset(0f, -20f) }
            assertEquals(-20f, consumed.y)
            // A parent sheet owns the remaining velocity.
            velocity
        }
        assertTrue(starts.isEmpty())
        effect.applyToFling(Velocity(0f, -6000f)) {
            effect.applyToScroll(Offset(0f, -50f), NestedScrollSource.SideEffect) { Offset(0f, -20f) }
            Velocity(0f, -2700f)
        }
        assertEquals(listOf(-30f), starts)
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
    fun newDragTakesOverBeforeParentFlingReturns() = runBlocking {
        val effect = GlasmioOverscrollEffect().apply { y.range = 2400f }
        effect.launchAnimation = { error("Old fling restarted the spring") }
        effect.applyToFling(Velocity(0f, -6000f)) {
            effect.applyToScroll(Offset(0f, -50f), NestedScrollSource.SideEffect) { Offset.Zero }
            effect.applyToScroll(Offset(0f, 32f), NestedScrollSource.UserInput) { Offset.Zero }
            Velocity.Zero
        }
        assertTrue(effect.y.offset > 0f)
    }
}

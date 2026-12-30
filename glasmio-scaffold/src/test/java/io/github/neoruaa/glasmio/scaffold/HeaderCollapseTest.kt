package io.github.neoruaa.glasmio.scaffold

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import io.github.neoruaa.glasmio.glass.GlasmioHeaderOverscroll
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

class HeaderCollapseTest {
    private val enter = 56f
    private val exit = 24f

    @Test fun compactHeaderRevealsOnPositiveOverlap() {
        assertFalse(headerScrolled(0, 0, 0f))
        assertTrue(headerScrolled(0, 1, 0f))
        assertTrue(headerScrolled(0, 2, 1f))
        assertTrue(headerScrolled(1, 0, 1f))
        assertFalse(headerScrolled(0, 8, 8f))
        assertTrue(headerScrolled(0, 9, 8f))
        assertFalse(nextCollapsed(false, 0, 2, enter, exit))
    }

    @Test fun largeTitleAndMaterialWaitForTheEntireMeasuredInsertIncludingBounce() {
        assertFalse(headerReached(0, 53, 54, 0f))
        assertTrue(headerReached(0, 54, 54, 0f))
        assertFalse(headerReached(0, 54, 74, 0f))
        assertTrue(headerReached(0, 54, 74, 20f))
        assertFalse(headerReached(0, 0, 0, 0f))
        assertTrue(headerReached(1, 0, 0, 0f))
    }

    @Test fun inlineVisibilityCanFollowTheEdgeOrRemainFixed() {
        for (edge in listOf(false, true)) {
            assertEquals(edge, GlasmioTitleMode.Large.inlineVisible(edge))
            assertEquals(edge, GlasmioTitleMode.OnScroll.inlineVisible(edge))
            assertTrue(GlasmioTitleMode.Fixed.inlineVisible(edge))
        }
    }

    @Test fun titleSpringAcceleratesAndCapsInBothDirections() {
        val slow = titleSpring(0f)
        val fast = titleSpring(2000f)
        assertEquals(1f, slow.dampingRatio, .001f)
        assertEquals(.6f, fast.dampingRatio, .001f)
        assertEquals(slow.stiffness * 4, fast.stiffness, .01f)
        assertEquals(fast, titleSpring(-3000f))
        assertTrue(titleSpring(0f, showing = false).stiffness > slow.stiffness)
    }

    @Test fun inlineTitleFadesBothWaysOverTwoHundredMilliseconds() {
        fun fade(from: Float, to: Float) = TargetBasedAnimation(
            GlasmioHeaderCollapseDefaults.Crossfade, Float.VectorConverter, from, to,
        )
        val show = fade(0f, 1f)
        val hide = fade(1f, 0f)
        assertEquals(200_000_000L, show.durationNanos)
        assertEquals(show.durationNanos, hide.durationNanos)
        assertEquals(.5f, show.getValueFromNanos(100_000_000L), .001f)
        for (ms in 0L..200L step 10) {
            val t = ms * 1_000_000L
            assertEquals(1f, show.getValueFromNanos(t) + hide.getValueFromNanos(t), .001f)
        }
        val midway = show.getValueFromNanos(70_000_000L)
        val reversal = fade(midway, 0f)
        assertEquals(midway, reversal.getValueFromNanos(0), .001f)
        assertEquals(0f, reversal.getValueFromNanos(200_000_000L), .001f)
    }

    @Test fun shortContentRevealsOnlyWhileBouncingUpAndClearsOnDetach() {
        val edge = GlasmioHeaderOverscroll()
        val effect = GlasmioOverscrollEffect().apply {
            headerOverscroll = edge
            y.range = 1200f
            x.range = 800f
        }
        effect.x.drag(-100f)
        effect.y.drag(100f)
        assertFalse(edge.visible)
        effect.y.reset()
        effect.y.drag(-60f)
        assertTrue(edge.visible)
        effect.y.reset()
        assertFalse(edge.visible)
        effect.y.drag(-60f)
        effect.detach()
        assertFalse(edge.visible)
    }

    @Test fun activeOverscrollFollowsTheNewHeaderOwner() {
        val previous = GlasmioHeaderOverscroll()
        val current = GlasmioHeaderOverscroll()
        val effect = GlasmioOverscrollEffect().apply {
            headerOverscroll = previous
            y.range = 1200f
        }
        effect.y.drag(-60f)
        val raised = previous.raisedPx
        assertTrue(raised > 0f)

        effect.headerOverscroll = current
        assertFalse(previous.visible)
        assertEquals(raised, current.raisedPx, 0f)

        effect.detach()
        assertFalse(current.visible)
    }

    @Test fun enterBreakpointNeedsADeeperScrollThanExit() {
        assertFalse(nextCollapsed(false, 0, 55, enter, exit))
        assertTrue(nextCollapsed(false, 0, 56, enter, exit))
        assertTrue("A collapsed header stays collapsed inside the hysteresis band", nextCollapsed(true, 0, 25, enter, exit))
        assertFalse("Expanding needs the offset back above the exit breakpoint", nextCollapsed(true, 0, 24, enter, exit))
    }

    @Test fun anyLaterItemKeepsTheTitleCollapsed() {
        assertTrue(nextCollapsed(false, 1, 0, enter, exit))
        assertTrue(nextCollapsed(true, 1, 0, enter, exit))
    }

    @Test fun restingInsideTheBandNeverRetriggersTheMotion() {
        var collapsed = false
        collapsed = nextCollapsed(collapsed, 0, 60, enter, exit)
        assertTrue(collapsed)
        // Scrolling back into the band must not expand: the spring already played to collapsed.
        collapsed = nextCollapsed(collapsed, 0, 40, enter, exit)
        assertTrue(collapsed)
        collapsed = nextCollapsed(collapsed, 0, 25, enter, exit)
        assertTrue(collapsed)
        collapsed = nextCollapsed(collapsed, 0, 24, enter, exit)
        assertFalse(collapsed)
        // Once expanded, the band alone cannot collapse it again either.
        collapsed = nextCollapsed(collapsed, 0, 40, enter, exit)
        assertFalse(collapsed)
        collapsed = nextCollapsed(collapsed, 0, 56, enter, exit)
        assertTrue(collapsed)
    }

    @Test fun springMatchesTheIosNavigationSpring() {
        val spec = GlasmioHeaderCollapseDefaults.Spring as SpringSpec<Float>
        assertEquals(.75f, spec.dampingRatio, .000001f)
        val omega = (2.0 * PI / .416).toFloat()
        assertEquals(omega * omega, spec.stiffness, .01f)
    }
}

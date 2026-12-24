package io.github.neoruaa.glasmio.scaffold.navigation

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.Scene
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class GlasmioNavDisplayStateTest {
    private class FakeScene(
        override val key: Any,
        override val entries: List<NavEntry<String>>,
        override val previousEntries: List<NavEntry<String>> = emptyList(),
        override val metadata: Map<String, Any> = emptyMap(),
    ) : Scene<String> {
        override val content: @Composable () -> Unit = {}
    }

    private fun fakeScene(key: String, contentKeys: List<String> = listOf(key)): FakeScene =
        FakeScene(
            key = key,
            entries = contentKeys.map { entryKey ->
                NavEntry(key = entryKey, contentKey = entryKey) {}
            },
        )

    @Test
    fun popCompletionFrameClearsParallaxAndDimImmediately() {
        val state = resolveRetainedTabVisualState(
            tabKey = "Home",
            liveCurrentKey = "Home",
            liveTargetKey = "Home",
            retainedTabKeys = setOf("Home", "SettingsTab"),
            isTabTransition = false,
            tabAlpha = 0.25f,
            presentedProgress = 0f,
            parallaxOffsetPx = 300f,
            layoutSign = 1f,
            dimAmount = 0.1f,
        )
        assertEquals(
            RetainedTabVisualState(active = true, alpha = 1f, translationX = 0f, dimAlpha = 0f),
            state,
        )
    }

    @Test
    fun pushCompletionFrameHidesPreviousTab() {
        val state = resolveRetainedTabVisualState(
            tabKey = "Home",
            liveCurrentKey = "Detail",
            liveTargetKey = "Detail",
            retainedTabKeys = setOf("Home", "SettingsTab"),
            isTabTransition = false,
            tabAlpha = 1f,
            presentedProgress = 0f,
            parallaxOffsetPx = 300f,
            layoutSign = 1f,
            dimAmount = 0.1f,
        )
        assertEquals(
            RetainedTabVisualState(active = false, alpha = 0f, translationX = 0f, dimAlpha = 0f),
            state,
        )
    }

    @Test
    fun midPopAppliesParallaxAndDimInLtrAndRtl() {
        val incomingLtr = resolveRetainedTabVisualState(
            tabKey = "Home",
            liveCurrentKey = "Detail",
            liveTargetKey = "Home",
            retainedTabKeys = setOf("Home", "SettingsTab"),
            isTabTransition = false,
            tabAlpha = 0f,
            presentedProgress = 0.4f,
            parallaxOffsetPx = 300f,
            layoutSign = 1f,
            dimAmount = 0.1f,
        )
        assertTrue(incomingLtr.active)
        assertEquals(1f, incomingLtr.alpha, 1e-5f)
        assertEquals(-180f, incomingLtr.translationX, 1e-4f)
        assertEquals(0.06f, incomingLtr.dimAlpha, 1e-5f)

        val incomingRtl = resolveRetainedTabVisualState(
            tabKey = "Home",
            liveCurrentKey = "Detail",
            liveTargetKey = "Home",
            retainedTabKeys = setOf("Home", "SettingsTab"),
            isTabTransition = false,
            tabAlpha = 0f,
            presentedProgress = 0.4f,
            parallaxOffsetPx = 300f,
            layoutSign = -1f,
            dimAmount = 0.1f,
        )
        assertEquals(180f, incomingRtl.translationX, 1e-4f)
        assertEquals(0.06f, incomingRtl.dimAlpha, 1e-5f)

        val outgoingPushLtr = resolveRetainedTabVisualState(
            tabKey = "Home",
            liveCurrentKey = "Home",
            liveTargetKey = "Detail",
            retainedTabKeys = setOf("Home", "SettingsTab"),
            isTabTransition = false,
            tabAlpha = 0f,
            presentedProgress = 0.4f,
            parallaxOffsetPx = 300f,
            layoutSign = 1f,
            dimAmount = 0.1f,
        )
        assertEquals(-120f, outgoingPushLtr.translationX, 1e-4f)
        assertEquals(0.04f, outgoingPushLtr.dimAlpha, 1e-5f)
    }

    @Test
    fun tabTransitionFadesIncomingAndKeepsOutgoingOpaque() {
        val tabs = setOf<Any>("Home", "SettingsTab")
        val incoming = resolveRetainedTabVisualState(
            tabKey = "Home",
            liveCurrentKey = "SettingsTab",
            liveTargetKey = "Home",
            retainedTabKeys = tabs,
            isTabTransition = true,
            tabAlpha = 0.65f,
            presentedProgress = 0.5f,
            parallaxOffsetPx = 300f,
            layoutSign = 1f,
            dimAmount = 0.1f,
        )
        assertEquals(
            RetainedTabVisualState(active = true, alpha = 0.65f, translationX = 0f, dimAlpha = 0f),
            incoming,
        )

        val outgoing = resolveRetainedTabVisualState(
            tabKey = "SettingsTab",
            liveCurrentKey = "SettingsTab",
            liveTargetKey = "Home",
            retainedTabKeys = tabs,
            isTabTransition = true,
            tabAlpha = 0.35f,
            presentedProgress = 0.5f,
            parallaxOffsetPx = 300f,
            layoutSign = 1f,
            dimAmount = 0.1f,
        )
        assertEquals(
            RetainedTabVisualState(active = true, alpha = 1f, translationX = 0f, dimAlpha = 0f),
            outgoing,
        )
    }

    @Test
    fun committedSettleStopsAtBoundaryWithoutOvershoot() {
        assertTrue(shouldStopCommittedSettle(commitsPop = true, finalFraction = 1f, position = 1f))
        assertTrue(shouldStopCommittedSettle(commitsPop = true, finalFraction = 1f, position = 1.03f))
        assertFalse(shouldStopCommittedSettle(commitsPop = true, finalFraction = 1f, position = 0.999f))

        assertTrue(shouldStopCommittedSettle(commitsPop = true, finalFraction = 0f, position = 0f))
        assertTrue(shouldStopCommittedSettle(commitsPop = true, finalFraction = 0f, position = -0.02f))
        assertFalse(shouldStopCommittedSettle(commitsPop = true, finalFraction = 0f, position = 0.001f))

        assertFalse(shouldStopCommittedSettle(commitsPop = false, finalFraction = 1f, position = 1.05f))
        assertFalse(shouldStopCommittedSettle(commitsPop = false, finalFraction = 0f, position = -0.05f))
    }

    @Test
    fun cleanupWaitsUntilTransitionIsNotRunningAndKeysMatch() {
        val home = AnimatedSceneKey(fakeScene("Home"))
        val detail = AnimatedSceneKey(fakeScene("Detail"))

        assertFalse(shouldCleanupTransitionBookkeeping(isRunning = true, currentKey = home, targetKey = home))
        assertFalse(shouldCleanupTransitionBookkeeping(isRunning = false, currentKey = detail, targetKey = home))
        assertTrue(shouldCleanupTransitionBookkeeping(isRunning = false, currentKey = home, targetKey = home))
    }

    @Test
    fun resolveSnapTargetReusesExistingSceneInstancesWithSameIdentity() {
        val homeV1 = fakeScene("Home")
        val homeV2 = fakeScene("Home")
        val detailV1 = fakeScene("Detail")
        val other = fakeScene("SettingsTab")

        assertTrue(sameSceneIdentity(homeV1, homeV2))
        assertFalse(sameSceneIdentity(homeV1, fakeScene("Home", listOf("Other"))))

        assertSame(homeV1, resolveSnapTarget(homeV2, currentState = detailV1, targetState = homeV1, finalFraction = 1f))
        assertSame(homeV1, resolveSnapTarget(homeV2, currentState = homeV1, targetState = detailV1, finalFraction = 0f))
        assertSame(other, resolveSnapTarget(other, currentState = detailV1, targetState = homeV1, finalFraction = 1f))
        assertSame(other, resolveSnapTarget(other, currentState = homeV1, targetState = detailV1, finalFraction = 0f))
    }
}

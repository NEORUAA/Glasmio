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
    fun settledTabsClearParallaxAndDimWithoutReadingTheResetClock() {
        val home = RetainedTabTransition("Home", "Home", switching = false, fromTab = true)
        val detail = RetainedTabTransition("Detail", "Detail", switching = false, fromTab = false)
        assertEquals(1f, home.alpha("Home") { error("settled") }, 0f)
        assertEquals(0f, detail.alpha("Home") { error("hidden") }, 0f)
        assertEquals(0f, home.depth("Home") { error("settled") }, 0f)
        assertEquals(0f, detail.depth("Home") { error("hidden") }, 0f)
    }

    @Test
    fun parallaxAndDimShareTheFractionCoveredByTheDetail() {
        val pop = RetainedTabTransition("Detail", "Home", switching = false, fromTab = false)
        val push = RetainedTabTransition("Home", "Detail", switching = false, fromTab = true)
        assertEquals(0.6f, pop.depth("Home") { 0.4f }, 1e-5f)
        assertEquals(0.4f, push.depth("Home") { 0.4f }, 1e-5f)
        assertEquals(0f, push.depth("Other") { error("hidden") }, 0f)
    }

    @Test
    fun tabTransitionFadesOnlyTheIncomingTab() {
        val tabs = RetainedTabTransition("Settings", "Home", switching = true, fromTab = true)
        assertEquals(0.65f, tabs.alpha("Home") { 0.65f }, 0f)
        assertEquals(1f, tabs.alpha("Settings") { error("outgoing") }, 0f)
        assertEquals(0f, tabs.depth("Home") { error("switching") }, 0f)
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

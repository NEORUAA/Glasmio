package io.github.neoruaa.glasmio.sample

import androidx.activity.ComponentActivity
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.neoruaa.glasmio.core.GlassAppearance
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.glass.GlasmioBackdropProvider
import io.github.neoruaa.glasmio.glass.render.backdrops.emptyBackdrop
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.ui.GlasmioAdaptiveSlider
import io.github.neoruaa.glasmio.ui.GlasmioSegmentedControl
import io.github.neoruaa.glasmio.ui.GlasmioSlider
import io.github.neoruaa.glasmio.ui.GlasmioSwitch
import io.github.neoruaa.glasmio.ui.GlasmioTabBar
import io.github.neoruaa.glasmio.ui.GlasmioTabItem
import io.github.neoruaa.glasmio.ui.GlasmioVolumeSlider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class ControlGestureOwnershipTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var scroll: ScrollState
    private val control get() = rule.onNodeWithTag("control")
    private var value by mutableFloatStateOf(.3f)
    private var changes = 0
    private var commits = 0

    private fun changeValue(next: Float) {
        value = next
        changes++
    }

    private fun show(content: @Composable (Modifier) -> Unit) {
        rule.setContent {
            GlasmioTheme(appearance = GlassAppearance(reduceTransparency = true)) {
                GlasmioBackdropProvider(emptyBackdrop()) {
                    // Start away from either scroll limit so both swipe directions are observable.
                    scroll = rememberScrollState(with(LocalDensity.current) { 200.dp.roundToPx() })
                    Column(Modifier.size(320.dp, 400.dp).verticalScroll(scroll)) {
                        Spacer(Modifier.height(300.dp))
                        content(Modifier.testTag("control"))
                        Spacer(Modifier.height(1000.dp))
                    }
                }
            }
        }
    }

    private fun exerciseControl(swipeDown: Boolean = false, assertHorizontal: () -> Unit, assertTap: () -> Unit) {
        val start = rule.runOnIdle { scroll.value }
        control.performTouchInput {
            down(Offset(width * .25f, centerY))
            moveBy(Offset(width * .65f, -2f))
            moveBy(Offset(0f, -100f))
            up()
        }
        rule.runOnIdle {
            assertEquals(start, scroll.value)
            assertEquals(1, commits)
            assertHorizontal()
        }
        control.performTouchInput { click(Offset(width * .25f, centerY)) }
        val changesBeforeSwipe = rule.runOnIdle {
            assertEquals(2, commits)
            assertTap()
            changes
        }
        control.performTouchInput {
            val dy = if (swipeDown) 75f else -75f
            down(Offset(width * .25f, centerY))
            moveBy(Offset(7f, dy))
            moveBy(Offset(width * .5f, dy))
            advanceEventTime(200)
            up()
        }
        rule.runOnIdle {
            assertTrue(if (swipeDown) scroll.value < start else scroll.value > start)
            assertEquals("A page swipe must not preview a control value", changesBeforeSwipe, changes)
            assertEquals("A page swipe must not commit a control action", 2, commits)
        }
    }

    private fun exerciseSlider(swipeDown: Boolean = false) = exerciseControl(
        swipeDown,
        assertHorizontal = { assertTrue("Expected a drag toward the high end, got $value", value > .65f) },
        assertTap = { assertTrue("Expected a tap near the low end, got $value", value in 0.1f..0.4f) },
    )

    @Test fun sliderDistinguishesDragTapAndPageSwipe() {
        show { GlasmioSlider(value, ::changeValue, it.width(280.dp), onValueChangeFinished = { commits++ }) }
        exerciseSlider()
    }

    @Test fun volumeDistinguishesDragTapAndPageSwipe() {
        show { GlasmioVolumeSlider(value, ::changeValue, it.width(280.dp), onValueChangeFinished = { commits++ }) }
        exerciseSlider(swipeDown = true)
    }

    @Test fun adaptiveSliderDistinguishesDragTapAndPageSwipe() {
        show { GlasmioAdaptiveSlider(value, ::changeValue, it.width(280.dp), onValueChangeFinished = { commits++ }) }
        exerciseSlider()
    }

    @Test fun switchDistinguishesDragTapAndPageSwipe() {
        var checked by mutableStateOf(false)
        show { modifier ->
            GlasmioSwitch(checked, { next ->
                checked = next
                commits++
            }, modifier)
        }
        exerciseControl(
            swipeDown = true,
            assertHorizontal = { assertTrue(checked) },
            assertTap = { assertTrue(!checked) },
        )
    }

    @Test fun switchInsideClickableRowConsumesTapAndLetsPageScroll() {
        var checked by mutableStateOf(false)
        var rowClicks = 0
        show { modifier ->
            Row(
                Modifier.size(280.dp, 56.dp).testTag("row").clickable { rowClicks++ },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlasmioSwitch(checked, { next ->
                    checked = next
                    commits++
                }, modifier)
            }
        }
        val start = rule.runOnIdle { scroll.value }
        val switch = rule.onNodeWithTag("control", useUnmergedTree = true)
        switch.performTouchInput { click(center) }
        rule.runOnIdle {
            assertTrue(checked)
            assertEquals(1, commits)
            assertEquals(0, rowClicks)
            assertEquals(start, scroll.value)
        }
        rule.onNodeWithTag("row").performTouchInput { click(Offset(width * .8f, centerY)) }
        rule.runOnIdle { assertEquals(1, rowClicks) }
        switch.performTouchInput {
            down(center)
            moveBy(Offset(3f, -75f))
            moveBy(Offset(2f, -75f))
            up()
        }
        rule.runOnIdle {
            assertTrue(scroll.value > start)
            assertTrue(checked)
            assertEquals(1, commits)
            assertEquals(1, rowClicks)
        }
    }

    @Test fun segmentedControlDistinguishesDragTapAndPageSwipe() {
        var selected by mutableIntStateOf(0)
        show { modifier ->
            GlasmioSegmentedControl(
                items = listOf(0 to "First", 1 to "Second"), selected = selected,
                onSelected = { selected = it; commits++ }, modifier = modifier.width(280.dp),
            )
        }
        exerciseControl(assertHorizontal = { assertEquals(1, selected) }, assertTap = { assertEquals(0, selected) })
    }

    @Test fun canceledSwitchDragReleasesPageWithoutToggling() {
        show { GlasmioSwitch(false, { commits++ }, it) }
        val start = rule.runOnIdle { scroll.value }
        control.performTouchInput {
            down(Offset(width * .2f, centerY))
            moveBy(Offset(width * .65f, 0f))
            cancel()
        }
        control.performTouchInput {
            down(center)
            moveBy(Offset(0f, -80f))
            moveBy(Offset(0f, -80f))
            up()
        }
        rule.runOnIdle {
            assertEquals(0, commits)
            assertTrue(scroll.value > start)
        }
    }

    @Test fun volumeHandoffIgnoresFingerSpacingBeforeAndDuringDrag() {
        show { GlasmioVolumeSlider(value, ::changeValue, it.width(280.dp), onValueChangeFinished = { commits++ }) }
        val start = rule.runOnIdle { scroll.value }
        control.performTouchInput {
            down(0, Offset(width * .15f, centerY))
            down(1, Offset(width * .85f, centerY))
            up(0)
            moveBy(1, Offset(0f, 1f))
            up(1)
        }
        rule.runOnIdle {
            assertEquals(0, changes)
            assertEquals(0, commits)
        }
        control.performTouchInput {
            down(0, Offset(width * .15f, centerY))
            moveTo(0, Offset(width * .4f, centerY))
        }
        val beforeHandoff = rule.runOnIdle { value }
        assertTrue("First finger must start the drag", beforeHandoff in 0.35f..0.45f)
        control.performTouchInput {
            down(1, Offset(width * .75f, centerY))
            up(0)
            moveBy(1, Offset(0f, -100f))
        }
        rule.runOnIdle {
            assertEquals(beforeHandoff, value, .001f)
            assertEquals(0, commits)
            assertEquals(start, scroll.value)
        }
        control.performTouchInput {
            moveBy(1, Offset(width * .1f, 0f))
            up(1)
        }
        rule.runOnIdle {
            assertEquals(beforeHandoff + .1f, value, .01f)
            assertEquals(1, commits)
            assertEquals(start, scroll.value)
        }
    }

    @Test fun mouseCanFineTuneSliderBeforeRelease() {
        value = .5f
        show { GlasmioSlider(value, ::changeValue, it.width(280.dp), onValueChangeFinished = { commits++ }) }
        control.performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(4f, 0f))
        }
        rule.runOnIdle {
            assertTrue(value > .501f)
            assertEquals(0, commits)
        }
        control.performMouseInput { release() }
        rule.runOnIdle { assertEquals(1, commits) }
    }

    @Test fun discreteAdaptiveSliderUsesTapReleasePosition() {
        value = 0f
        show { modifier ->
            GlasmioAdaptiveSlider(value, ::changeValue, modifier.width(280.dp),
                discrete = true, onValueChangeFinished = { commits++ })
        }
        control.performTouchInput {
            down(Offset(width * .31f - 2f, centerY))
            moveBy(Offset(4f, 0f))
            up()
        }
        rule.runOnIdle {
            assertEquals(.5f, value, .001f)
            assertEquals(1, commits)
        }
    }

    @Test fun disabledAdaptiveCellLetsPageScroll() {
        show {
            GlasmioSegmentedControl(
                items = listOf(0 to "Mode", 1 to "Strength"), selected = 1, onSelected = { commits++ },
                adaptiveItem = 1, adaptiveValue = value, onAdaptiveValueChange = ::changeValue,
                modifier = it.width(280.dp), adaptiveEnabled = false,
            )
        }
        val start = rule.runOnIdle { scroll.value }
        rule.onNodeWithContentDescription("Strength").assertIsNotEnabled().performTouchInput {
            down(center)
            moveBy(Offset(0f, -80f))
            moveBy(Offset(0f, -80f))
            up()
        }
        rule.runOnIdle {
            assertTrue(scroll.value > start)
            assertEquals(0, changes)
            assertEquals(0, commits)
        }
    }

    @Test fun topTabsCommitHorizontalDragAndIgnorePageSwipe() {
        val items = listOf(GlasmioTabItem(0, "Home", SfSymbol.House), GlasmioTabItem(1, "Library", SfSymbol.Heart))
        var selected by mutableIntStateOf(0)
        val actions = mutableListOf<Int>()
        show { modifier ->
            GlasmioTabBar(
                items = items, selectedKey = selected,
                onSelected = { selected = it; actions.add(it) }, onReselect = { actions.add(it) },
                onSearchClick = { actions.add(2) }, searchKey = 2, modifier = modifier,
            )
        }
        val origin = control.fetchSemanticsNode().boundsInRoot.topLeft
        fun tabCenter(label: String) = rule.onNodeWithContentDescription(label).fetchSemanticsNode().boundsInRoot.center - origin
        val home = tabCenter("Home")
        val library = tabCenter("Library")
        val start = rule.runOnIdle { scroll.value }
        control.performTouchInput {
            down(home)
            moveTo(library)
            moveBy(Offset(0f, -80f))
            up()
        }
        rule.runOnIdle {
            assertEquals(listOf(1), actions)
            assertEquals(start, scroll.value)
        }
        control.performTouchInput {
            down(library)
            moveBy(Offset(2f, -80f))
            moveTo(home + Offset(0f, -120f))
            up()
        }
        rule.runOnIdle {
            assertEquals(listOf(1), actions)
            assertTrue(scroll.value > start)
        }
    }
}

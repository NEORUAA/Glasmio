package io.github.neoruaa.glasmio.sample

import androidx.activity.ComponentActivity
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.neoruaa.glasmio.core.GlassAppearance
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.ui.GlasmioAdaptiveSlider
import io.github.neoruaa.glasmio.ui.GlasmioSegmentedControl
import io.github.neoruaa.glasmio.ui.GlasmioSlider
import io.github.neoruaa.glasmio.ui.GlasmioSwitch
import io.github.neoruaa.glasmio.ui.GlasmioVolumeSlider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ControlGestureOwnershipTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var scroll: ScrollState
    private var checked by mutableStateOf(false)
    private var sliderValue by mutableFloatStateOf(0.3f)
    private var selectedSegment by mutableIntStateOf(0)

    private fun showControl(kind: String) {
        checked = false
        sliderValue = 0.3f
        selectedSegment = 0
        rule.setContent {
            GlasmioTheme(appearance = GlassAppearance(reduceTransparency = true)) {
                scroll = rememberScrollState()
                Column(
                    Modifier
                        .size(320.dp, 400.dp)
                        .testTag("page")
                        .verticalScroll(scroll),
                ) {
                    Spacer(Modifier.height(100.dp))
                    val controlModifier = Modifier
                        .width(280.dp)
                        .testTag("control")
                    when (kind) {
                        "switch" -> GlasmioSwitch(
                            checked = checked,
                            onCheckedChange = { checked = it },
                            modifier = Modifier.testTag("control"),
                        )
                        "slider" -> GlasmioSlider(
                            value = sliderValue,
                            onValueChange = { sliderValue = it },
                            modifier = controlModifier,
                        )
                        "volume" -> GlasmioVolumeSlider(
                            value = sliderValue,
                            onValueChange = { sliderValue = it },
                            modifier = controlModifier,
                        )
                        "adaptive" -> GlasmioAdaptiveSlider(
                            value = sliderValue,
                            onValueChange = { sliderValue = it },
                            modifier = controlModifier,
                        )
                        else -> GlasmioSegmentedControl(
                            items = listOf(0 to "First", 1 to "Second"),
                            selected = selectedSegment,
                            onSelected = { selectedSegment = it },
                            modifier = controlModifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.height(1200.dp))
                }
            }
        }
        rule.waitForIdle()
    }

    private fun assertPageScrollsAfterRelease() {
        rule.onNodeWithTag("page").performTouchInput {
            swipe(Offset(centerX, height - 30f), Offset(centerX, 40f), 400)
        }
        rule.runOnIdle {
            assertTrue("Enclosing scrollable must scroll after gesture release", scroll.value > 0)
        }
    }

    private fun assertVerticalThenHorizontalDragLocksPage(kind: String, cancelGesture: Boolean = false) {
        showControl(kind)
        val control = rule.onNodeWithTag("control")
        control.performTouchInput {
            down(Offset(width * 0.25f, centerY))
            advanceEventTime(150)
            moveBy(Offset(0f, -100f))
            moveBy(Offset(width * 0.65f, -80f))
            moveBy(Offset(0f, 40f))
        }
        rule.runOnIdle {
            assertEquals("Active $kind must lock enclosing vertical scroll", 0, scroll.value)
        }
        control.performTouchInput {
            if (cancelGesture) cancel() else up()
        }
        rule.runOnIdle {
            assertEquals(0, scroll.value)
            if (!cancelGesture) {
                when (kind) {
                    "switch" -> assertTrue(checked)
                    "slider", "volume", "adaptive" -> assertTrue("Expected value > 0.5f, got $sliderValue", sliderValue > 0.5f)
                    else -> assertEquals(1, selectedSegment)
                }
            }
        }
        assertPageScrollsAfterRelease()
    }

    @Test
    fun sliderLocksVerticalScrollDuringDiagonalDrag() {
        assertVerticalThenHorizontalDragLocksPage("slider")
    }

    @Test
    fun volumeSliderLocksVerticalScrollDuringDiagonalDrag() {
        assertVerticalThenHorizontalDragLocksPage("volume")
    }

    @Test
    fun adaptiveSliderLocksVerticalScrollDuringDiagonalDrag() {
        assertVerticalThenHorizontalDragLocksPage("adaptive")
    }

    @Test
    fun segmentedControlLocksVerticalScrollDuringDiagonalDrag() {
        assertVerticalThenHorizontalDragLocksPage("segmented")
    }

    @Test
    fun switchLocksVerticalScrollDuringDiagonalDrag() {
        assertVerticalThenHorizontalDragLocksPage("switch")
    }

    @Test
    fun canceledSliderGestureReleasesScrollLock() {
        assertVerticalThenHorizontalDragLocksPage("slider", cancelGesture = true)
    }

    @Test
    fun sliderMultiPointerHandoffKeepsScrollLockedUntilAllPointersUp() {
        showControl("slider")
        val control = rule.onNodeWithTag("control")
        control.performTouchInput {
            down(0, Offset(width * 0.25f, centerY))
            moveBy(0, Offset(0f, -80f))
            down(1, Offset(width * 0.5f, centerY))
            up(0)
            moveBy(1, Offset(width * 0.3f, -100f))
        }
        rule.runOnIdle {
            assertEquals(0, scroll.value)
        }
        control.performTouchInput { up(1) }
        assertPageScrollsAfterRelease()
    }
}

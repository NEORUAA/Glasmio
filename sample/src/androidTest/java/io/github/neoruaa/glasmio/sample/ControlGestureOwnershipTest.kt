package io.github.neoruaa.glasmio.sample

import androidx.activity.ComponentActivity
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.neoruaa.glasmio.core.GlassAppearance
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.defaultGlassColors
import io.github.neoruaa.glasmio.glass.GlasmioBackdropProvider
import io.github.neoruaa.glasmio.glass.render.backdrops.emptyBackdrop
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.scaffold.GlasmioNavigationBarWithTrailingItem
import io.github.neoruaa.glasmio.ui.GlasmioAdaptiveSlider
import io.github.neoruaa.glasmio.ui.GlasmioBarButtonItemBadge
import io.github.neoruaa.glasmio.ui.GlasmioContextualAction
import io.github.neoruaa.glasmio.ui.GlasmioContextualActionStyle
import io.github.neoruaa.glasmio.ui.GlasmioDatePicker
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.ui.GlasmioListSwipeActions
import io.github.neoruaa.glasmio.ui.GlasmioNavigationBarStyle
import io.github.neoruaa.glasmio.ui.GlasmioNavigationIcon
import io.github.neoruaa.glasmio.ui.GlasmioPageControl
import io.github.neoruaa.glasmio.ui.GlasmioPageControlDirection
import io.github.neoruaa.glasmio.ui.GlasmioPickerComponent
import io.github.neoruaa.glasmio.ui.GlasmioPickerView
import io.github.neoruaa.glasmio.ui.GlasmioSegmentedControl
import io.github.neoruaa.glasmio.ui.GlasmioSlider
import io.github.neoruaa.glasmio.ui.GlasmioSliderTrackConfiguration
import io.github.neoruaa.glasmio.ui.GlasmioSwipeActionsConfiguration
import io.github.neoruaa.glasmio.ui.GlasmioSwitch
import io.github.neoruaa.glasmio.ui.GlasmioTabBar
import io.github.neoruaa.glasmio.ui.GlasmioTabItem
import io.github.neoruaa.glasmio.ui.GlasmioVolumeSlider
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test fun customBottomBarIconsKeepTheFallbackNeutralWhenTheTrailingTabIsSelected() {
        var selected by mutableStateOf("home")
        val compact = mutableFloatStateOf(0f)
        val colors = defaultGlassColors(false).copy(accent = Color.Magenta, content = Color.Green)
        val homeIcon: GlasmioNavigationIcon = { modifier, size, tint ->
            Box(modifier.size(size).background(tint))
        }
        val searchIcon: GlasmioNavigationIcon = { modifier, size, _ ->
            Box(modifier.size(size).background(Color.Cyan))
        }
        val searchBadge = GlasmioBarButtonItemBadge.indicatorBadge("New results", Color.Blue)
        val libraryBadge = GlasmioBarButtonItemBadge.badgeWithCount(99, "99 updates", Color.Red)
        rule.setContent {
            GlasmioTheme(isDark = false, colors = colors, appearance = GlassAppearance(reduceTransparency = true)) {
                GlasmioBackdropProvider(emptyBackdrop()) {
                    GlasmioNavigationBarWithTrailingItem(
                        items = listOf(
                            GlasmioTabItem("home", "Home", SfSymbol.House),
                            GlasmioTabItem("library", "Library", SfSymbol.MusicNoteList, badge = libraryBadge),
                        ),
                        trailingItem = GlasmioTabItem("search", "Search", SfSymbol.Search, badge = searchBadge),
                        selectedKey = selected,
                        onSelected = { selected = it },
                        onExpand = { compact.floatValue = 0f },
                        compactProgress = compact,
                        iconOverrides = mapOf("home" to homeIcon, "search" to searchIcon),
                        modifier = Modifier.fillMaxWidth().testTag("custom-navigation"),
                    )
                }
            }
        }
        val tab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        val library = rule.onNode(tab and hasContentDescription("Library"))
        val search = rule.onNode(tab and hasContentDescription("Search"))
        fun hasPixelMatching(predicate: (Color) -> Boolean): Boolean {
            val pixels = rule.onNodeWithTag("custom-navigation").captureToImage().toPixelMap()
            return (0 until pixels.height).any { y -> (0 until pixels.width).any { x -> predicate(pixels[x, y]) } }
        }
        val isAccent: (Color) -> Boolean = { minOf(it.red, it.blue) - it.green > 0.6f }
        val isRed: (Color) -> Boolean = { it.red - maxOf(it.green, it.blue) > 0.6f }
        val isCyan: (Color) -> Boolean = { minOf(it.green, it.blue) - it.red > 0.6f }
        val isGreen: (Color) -> Boolean = { it.green - maxOf(it.red, it.blue) > 0.6f }
        rule.onNode(tab and hasContentDescription("Home")).assertIsSelected()
        library.assertIsDisplayed().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "99 updates"))
        assertTrue("The active custom icon uses the accent", hasPixelMatching(isAccent))
        assertTrue("The sibling SF-Symbol badge remains visible", hasPixelMatching(isRed))
        library.performClick().assertIsSelected()
        assertTrue("The selected SF-Symbol badge stays unclipped and untinted", hasPixelMatching(isRed))
        search.performClick().assertIsSelected()
        rule.runOnIdle { compact.floatValue = 1f }
        search.assertIsSelected().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "New results"))
        assertTrue("The custom trailing icon keeps its color", hasPixelMatching(isCyan))
        assertTrue("The unselected compact icon uses the content color", hasPixelMatching(isGreen))
        assertFalse("The compact fallback must not use the accent", hasPixelMatching(isAccent))
    }

    @Test fun disabledSegmentsAndReselectionDoNotSubmitNewValues() {
        show { modifier ->
            GlasmioSegmentedControl(
                items = listOf(0 to "First", 1 to "Locked", 2 to "Third"),
                selected = 0, onSelected = { commits++ }, modifier = modifier.width(270.dp),
                disabledItems = setOf(1), onReselect = { changes++ },
            )
        }
        control.performTouchInput { click(center) }
        control.performTouchInput { click(Offset(width / 6f, centerY)) }
        rule.runOnIdle {
            assertEquals(0, commits)
            assertEquals(1, changes)
        }
        control.performTouchInput { click(Offset(width * .85f, centerY)) }
        rule.runOnIdle { assertEquals(1, commits) }
    }

    @Test fun fullSwipeDoesNotRunReplacementAction() {
        var replacement by mutableStateOf(false)
        show { modifier ->
            val action = if (replacement) GlasmioContextualAction(title = "Delete") { commits++ }
            else GlasmioContextualAction(title = "Archive") { changes++ }
            GlasmioListSwipeActions(
                modifier = modifier.width(300.dp),
                trailingSwipeActions = GlasmioSwipeActionsConfiguration(listOf(action)),
            ) { GlasmioListRow("Message") }
        }
        control.performTouchInput {
            down(Offset(width * .95f, centerY))
            moveTo(Offset(width * .05f, centerY))
        }
        rule.runOnIdle { replacement = true }
        rule.waitForIdle()
        control.performTouchInput { up() }
        rule.runOnIdle { assertEquals(0, commits + changes) }
    }

    @Test fun returningToOriginalSwitchValueDoesNotNotify() {
        show { GlasmioSwitch(false, { commits++ }, it) }
        control.performTouchInput {
            down(center)
            moveTo(Offset(width * .95f, centerY))
            moveTo(center)
            up()
        }
        rule.runOnIdle { assertEquals(0, commits) }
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

    private fun exerciseControl(swipeDown: Boolean = false, tapCommits: Boolean = true, assertHorizontal: () -> Unit, assertTap: () -> Unit) {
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
            assertEquals(if (tapCommits) 2 else 1, commits)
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
            assertEquals("A page swipe must not commit a control action", if (tapCommits) 2 else 1, commits)
        }
    }

    private fun exerciseSlider(swipeDown: Boolean = false) = exerciseControl(
        swipeDown,
        assertHorizontal = { assertTrue("Expected a drag toward the high end, got $value", value > .65f) },
        assertTap = { assertTrue("Expected a tap near the low end, got $value", value in 0.1f..0.4f) },
    )

    @Test fun sliderDistinguishesDragTapAndPageSwipe() {
        // Start the shared quarter-width drag on the thumb, not the bare track.
        value = .25f
        show { GlasmioSlider(value, ::changeValue, it.width(280.dp), onValueChangeFinished = { commits++ }) }
        exerciseControl(
            tapCommits = false,
            assertHorizontal = { assertTrue(value > .65f) },
            assertTap = { assertTrue(value > .65f) },
        )
    }

    @Test fun sliderWithSymbolsKeepsThumbDragThroughVerticalDrift() {
        value = .5f
        show { modifier ->
            GlasmioSlider(
                value, ::changeValue, modifier.width(280.dp),
                trackConfiguration = GlasmioSliderTrackConfiguration(
                    numberOfTicks = 3, allowsTickValuesOnly = false,
                ),
                minimumValueContent = { Spacer(Modifier.size(22.dp)) },
                maximumValueContent = { Spacer(Modifier.size(22.dp)) },
                onValueChangeFinished = { commits++ },
            )
        }
        val initialScroll = rule.runOnIdle { scroll.value }
        control.performTouchInput {
            down(center)
            moveBy(Offset(4.dp.toPx(), -1.dp.toPx()))
            moveBy(Offset(1.dp.toPx(), -48.dp.toPx()))
            moveTo(Offset(width * .86f, centerY))
            up()
        }
        rule.runOnIdle {
            assertEquals(initialScroll, scroll.value)
            assertTrue(value > .85f)
            assertEquals(1, commits)
        }
    }

    @Test fun sliderRetainsTrackingAfterContinuousDetentUpdatesTheTheme() {
        value = .25f
        val track = GlasmioSliderTrackConfiguration(numberOfTicks = 3, allowsTickValuesOnly = false)
        show { modifier ->
            GlasmioTheme(appearance = GlassAppearance(reduceTransparency = true, glassDiffusion = value)) {
                GlasmioSlider(
                    value, ::changeValue, modifier.width(280.dp),
                    trackConfiguration = track,
                    minimumValueContent = { Spacer(Modifier.size(22.dp)) },
                    maximumValueContent = { Spacer(Modifier.size(22.dp)) },
                    onValueChangeFinished = { commits++ },
                )
            }
        }
        val initialScroll = rule.runOnIdle { scroll.value }
        control.performTouchInput {
            down(Offset(width * .342f, centerY))
            moveTo(center)
        }
        rule.runOnIdle {
            assertEquals(.5f, value, .001f)
            assertEquals(0, commits)
        }
        control.performTouchInput {
            moveBy(Offset(0f, -48.dp.toPx()))
            moveTo(Offset(width * .84f, centerY))
            up()
        }
        rule.runOnIdle {
            assertTrue(value > .85f)
            assertEquals(initialScroll, scroll.value)
            assertEquals(1, commits)
        }
    }

    @Test fun steppedSliderSnapsReleaseAndAccessibilityAdjustments() {
        value = 0.25f
        val track = GlasmioSliderTrackConfiguration(numberOfTicks = 5, allowsTickValuesOnly = true)
        show {
            GlasmioSlider(
                value, ::changeValue, it.width(280.dp),
                trackConfiguration = track,
                isContinuous = false,
                onValueChangeFinished = { commits++ },
            )
        }
        control.performTouchInput {
            down(Offset(width * .25f, centerY))
            moveTo(Offset(width * .72f, centerY))
        }
        rule.runOnIdle {
            assertEquals(0, changes)
            assertEquals(0, commits)
        }
        control.performTouchInput {
            advanceEventTime(200)
            up()
        }
        rule.runOnIdle {
            assertEquals(.75f, value, 0f)
            assertEquals(1, changes)
            assertEquals(1, commits)
        }
        control.performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(.58f)) }
        rule.runOnIdle {
            assertEquals(.5f, value, 0f)
            assertEquals(2, commits)
        }
    }

    @Test fun canceledSliderDragRestoresBothModesWithoutCommitting() {
        var continuous by mutableStateOf(true)
        show {
            GlasmioSlider(
                value, ::changeValue, it.width(280.dp),
                isContinuous = continuous,
                onValueChangeFinished = { commits++ },
            )
        }
        fun drag() {
            control.performTouchInput {
                down(Offset(width * .3f, centerY))
                moveTo(Offset(width * .8f, centerY))
            }
        }

        val initial = value
        drag()
        rule.runOnIdle {
            assertTrue(value > .65f)
            assertTrue(changes > 0)
            assertEquals(0, commits)
        }
        control.performTouchInput { cancel() }
        rule.runOnIdle {
            assertEquals(initial, value, 0f)
            assertEquals(0, commits)
            continuous = false
            value = .3f
            changes = 0
        }

        drag()
        control.performTouchInput { cancel() }
        rule.runOnIdle {
            assertEquals(.3f, value, 0f)
            assertEquals(0, changes)
            assertEquals(0, commits)
        }
    }

    @Test fun irregularAndTwoStopSlidersAdvanceWithAccessibilitySteps() {
        value = .25f
        var track by mutableStateOf(
            GlasmioSliderTrackConfiguration(
                ticks = listOf(
                    GlasmioSliderTrackConfiguration.Tick(0f, "Low"),
                    GlasmioSliderTrackConfiguration.Tick(.25f, "Medium"),
                    GlasmioSliderTrackConfiguration.Tick(1f, "High"),
                ),
                allowsTickValuesOnly = true,
            ),
        )
        show {
            GlasmioSlider(
                value, ::changeValue, it.width(280.dp),
                trackConfiguration = track,
                onValueChangeFinished = { commits++ },
            )
        }
        control.assert(SemanticsMatcher.expectValue(
            SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo(1f, 0f..2f, steps = 1),
        ))
        control.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Medium"))
        control.performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(2f)) }
        control.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "High"))
        rule.runOnIdle {
            assertEquals(1f, value, 0f)
            assertEquals(1, commits)
            track = GlasmioSliderTrackConfiguration(numberOfTicks = 2, allowsTickValuesOnly = true)
        }

        // Compose sends a five-percent range adjustment when there are no intermediate steps.
        control.performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(.95f)) }
        rule.runOnIdle { assertEquals(0f, value, 0f) }
        control.performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(.05f)) }
        rule.runOnIdle {
            assertEquals(1f, value, 0f)
            assertEquals(3, commits)
        }
    }

    @Test fun pageControlStepsScrubsAndAdjustsInBothDirections() {
        var page by mutableIntStateOf(5)
        var count by mutableIntStateOf(12)
        var enabled by mutableStateOf(true)
        var direction by mutableStateOf(GlasmioPageControlDirection.LeftToRight)
        show {
            GlasmioPageControl(
                numberOfPages = count,
                currentPage = page,
                onPageChange = { next ->
                    page = next
                    changes++
                },
                modifier = it.width(280.dp),
                hidesForSinglePage = true,
                enabled = enabled,
                direction = direction,
            )
        }
        control.performTouchInput { click(Offset(width * .8f, centerY)) }
        rule.runOnIdle {
            assertEquals(6, page)
            assertEquals(1, changes)
        }
        control.performTouchInput {
            down(center)
            moveTo(Offset(width * .68f, centerY))
            moveTo(Offset(width * .84f, centerY))
            up()
        }
        rule.runOnIdle {
            assertEquals(11, page)
            assertEquals(3, changes)
        }
        control.performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(4f)) }
        rule.runOnIdle {
            assertEquals(4, page)
            direction = GlasmioPageControlDirection.RightToLeft
        }
        control.performTouchInput { click(Offset(width * .8f, centerY)) }
        rule.runOnIdle {
            assertEquals(3, page)
            enabled = false
        }
        control.assertIsNotEnabled().performTouchInput { click(Offset(width * .8f, centerY)) }
        rule.runOnIdle {
            assertEquals(3, page)
            count = 1
        }
        control.assertDoesNotExist()
    }

    @Test fun pickerAndCountdownKeepEdgeDragsAndFlingsOutOfThePage() {
        var countdown by mutableStateOf(false)
        var last by mutableStateOf(false)
        var pageEvents = 0
        val observer = object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y != 0f) pageEvents++
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (available.y != 0f) pageEvents++
                return Velocity.Zero
            }
        }
        show { modifier ->
            val wheel = modifier.width(280.dp).nestedScroll(observer)
            if (countdown) {
                GlasmioDatePicker(
                    if (last) Duration.ofMinutes(1435) else Duration.ZERO,
                    { changes++ }, modifier = wheel, minuteInterval = 5,
                )
            } else {
                GlasmioPickerView(
                    listOf(GlasmioPickerComponent(listOf("A", "B", "C"), if (last) 2 else 0)),
                    { _, _ -> changes++ }, modifier = wheel,
                )
            }
        }
        val initial = rule.runOnIdle { scroll.value }
        for (timer in listOf(false, true)) {
            for (end in listOf(false, true)) {
                rule.runOnIdle { countdown = timer; last = end }
                rule.waitForIdle()
                for (fraction in listOf(.25f, .75f)) {
                    control.performTouchInput {
                        val y = if (end) height * .85f else height * .15f
                        swipe(Offset(width * fraction, y), Offset(width * fraction, height - y), 120)
                    }
                    rule.runOnIdle {
                        assertEquals(initial, scroll.value)
                        assertEquals(0, pageEvents)
                        assertEquals(0, changes)
                    }
                }
            }
        }
    }

    @Test fun pickerWheelSettlesIndependentlyAndTracksExternalSelection() {
        var first by mutableIntStateOf(2)
        var second by mutableIntStateOf(1)
        show { modifier ->
            GlasmioPickerView(
                components = listOf(
                    GlasmioPickerComponent(List(9) { "Row $it" }, first, "First wheel"),
                    GlasmioPickerComponent(listOf("Red", "Green", "Blue"), second, "Second wheel"),
                ),
                onSelectedRowChange = { column, row -> if (column == 0) first = row else second = row },
                modifier = modifier.width(280.dp),
            )
        }
        val firstWheel = rule.onNodeWithContentDescription("First wheel")
        val secondWheel = rule.onNodeWithContentDescription("Second wheel")
        val outerScroll = rule.runOnIdle { scroll.value }
        firstWheel.performTouchInput { swipe(Offset(centerX, height * .68f), Offset(centerX, height * .3f), 500) }
        rule.runOnIdle {
            assertTrue(first > 2)
            assertEquals(1, second)
            assertEquals(outerScroll, scroll.value)
        }
        secondWheel.performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(2f)) }
        secondWheel.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Blue"))
        secondWheel.performTouchInput { click(Offset(centerX, centerY - 24.dp.toPx())) }
        secondWheel.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Green"))
        rule.runOnIdle { first = 1 }
        firstWheel.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Row 1"))
    }

    @Test fun listSwipeActionsReplaceAnOpenRowAndRespectFullSwipeConfiguration() {
        val read = GlasmioSwipeActionsConfiguration(
            listOf(GlasmioContextualAction(title = "Read") { changes++ }),
            performsFirstActionWithFullSwipe = false,
        )
        val delete = GlasmioSwipeActionsConfiguration(
            listOf(GlasmioContextualAction(title = "Delete", style = GlasmioContextualActionStyle.Destructive) { commits++ }),
        )
        show { modifier ->
            GlasmioGroupedList(modifier.width(310.dp)) {
                GlasmioListSwipeActions(modifier = Modifier.testTag("first-swipe"), leadingSwipeActions = read) {
                    GlasmioListRow("First", showTopSeparator = false)
                }
                GlasmioListSwipeActions(modifier = Modifier.testTag("second-swipe"), trailingSwipeActions = delete) {
                    GlasmioListRow("Second")
                }
            }
        }
        val first = rule.onNodeWithTag("first-swipe")
        val second = rule.onNodeWithTag("second-swipe")
        val readAction = rule.onNodeWithContentDescription("Read", useUnmergedTree = true)
        val deleteAction = rule.onNodeWithContentDescription("Delete", useUnmergedTree = true)
        first.performTouchInput { swipe(Offset(width * .1f, centerY), Offset(width * .9f, centerY), 450) }
        rule.runOnIdle { assertEquals(0, changes) }
        readAction.assertExists()
        second.performTouchInput { swipe(Offset(width * .7f, centerY), Offset(width * .38f, centerY), 450) }
        readAction.assertDoesNotExist()
        deleteAction.assertExists()
        second.performTouchInput { swipe(Offset(width * .92f, centerY), Offset(width * .08f, centerY), 450) }
        rule.runOnIdle { assertEquals(1, commits) }
        deleteAction.assertDoesNotExist()
        first.performTouchInput { swipe(Offset(width * .45f, centerY), Offset(width * .78f, centerY), 450) }
        readAction.performClick()
        rule.runOnIdle { assertEquals(1, changes) }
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

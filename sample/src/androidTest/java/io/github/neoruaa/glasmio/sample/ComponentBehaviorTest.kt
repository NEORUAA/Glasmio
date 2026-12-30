package io.github.neoruaa.glasmio.sample

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.fonts.Font as NativeFont
import android.graphics.text.TextRunShaper
import android.view.KeyEvent
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.neoruaa.glasmio.core.DefaultGlassDiffusion
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.GlassAppearance
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.supportsLiquidGlassShaders
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.core.defaultGlassColors
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.glass.GlasmioMenuAnchorState
import io.github.neoruaa.glasmio.glass.GlasmioTopBarEffect
import io.github.neoruaa.glasmio.glass.LocalGlasmioTopBarEffect
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.glasmioMenuAnchor
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCanvasBackdrop
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioHeaderScrollEdge
import io.github.neoruaa.glasmio.scaffold.GlasmioAdaptiveNavigationDefaults
import io.github.neoruaa.glasmio.scaffold.GlasmioNavigationBarWithTrailingItem
import io.github.neoruaa.glasmio.scaffold.GlasmioVerticalScrollBar
import io.github.neoruaa.glasmio.scaffold.GlasmioListPage
import io.github.neoruaa.glasmio.scaffold.GlasmioPageBody
import io.github.neoruaa.glasmio.scaffold.GlasmioPinnedListPage
import io.github.neoruaa.glasmio.scaffold.GlasmioPinnedPage
import io.github.neoruaa.glasmio.scaffold.GlasmioScaffold
import io.github.neoruaa.glasmio.icons.GlasmioIconProvider
import io.github.neoruaa.glasmio.icons.GlasmioIconResolver
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.ui.*
import io.github.neoruaa.glasmio.preference.GlasmioEditTextPreference
import io.github.neoruaa.glasmio.preference.GlasmioListPreference
import io.github.neoruaa.glasmio.preference.GlasmioPreferenceEntry
import io.github.neoruaa.glasmio.preference.GlasmioPreferenceGroupTitle
import io.github.neoruaa.glasmio.preference.GlasmioSwitchPreference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Deliver an actual Back key to the focused window without Espresso root selection. */
private fun pressSystemBack(rule: ComposeContentTestRule) {
    rule.waitForIdle()
    InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
    rule.waitForIdle()
}

@RunWith(AndroidJUnit4::class)
class ComponentBehaviorTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun toastReplacesTheVisibleMessageAndRestartsItsTimeout() {
        val host = GlasmioToastHostState()
        content { GlasmioToastHost(host) }
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { host.show("Saved", durationMillis = 2000) }
        rule.mainClock.advanceTimeBy(1200)
        rule.onNodeWithText("Saved").assertIsDisplayed()
        rule.runOnIdle { host.show("Copied", "Two items", durationMillis = 2000) }
        rule.mainClock.advanceTimeBy(1200)
        rule.onNodeWithText("Saved").assertDoesNotExist()
        rule.onNodeWithText("Two items", useUnmergedTree = true).assertIsDisplayed()
        rule.mainClock.advanceTimeBy(2200)
        rule.onNodeWithText("Copied", useUnmergedTree = true).assertDoesNotExist()
    }

    private fun symbolBitmap(description: String): Bitmap =
        rule.onNodeWithContentDescription(description).captureToImage().asAndroidBitmap()

    private fun blackInk(bitmap: Bitmap): Rect {
        val bounds = Rect()
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                if (android.graphics.Color.red(bitmap.getPixel(x, y)) < 128) {
                    bounds.union(x, y, x + 1, y + 1)
                }
            }
        }
        return bounds
    }

    @Test fun sliderTrackExtendsBeyondBothEndsWithoutChangingTheInputBounds() {
        content {
            var current by remember { mutableFloatStateOf(.5f) }
            Box(Modifier.testTag("track-viewport").background(Color.White).padding(horizontal = 24.dp)) {
                GlasmioSlider(
                    current, { current = it }, Modifier.width(200.dp).testTag("elastic-slider"),
                    trackConfiguration = GlasmioSliderTrackConfiguration(
                        ticks = emptyList(), enabledRange = 0.25f..0.75f,
                    ),
                    minimumTrackTintColor = Color.Red, maximumTrackTintColor = Color.Red,
                )
            }
        }
        val slider = rule.onNodeWithTag("elastic-slider")
        val host = rule.onNodeWithTag("track-viewport")
        val initial = slider.fetchSemanticsNode().boundsInRoot
        val inset = with(rule.density) { 20.dp.roundToPx() }
        fun edge(left: Boolean): Color {
            val pixels = host.captureToImage().toPixelMap()
            return pixels[if (left) inset else pixels.width - inset - 1, pixels.height / 2]
        }
        for (left in listOf(true, false)) {
            assertEquals(Color.White, edge(left))
            slider.performTouchInput {
                down(if (left) center else Offset(18.5.dp.toPx() + (width - 37.dp.toPx()) * .25f, centerY))
                moveTo(Offset(if (left) 1f else width - 1f, centerY))
            }
            assertEquals(Color.Red, edge(left))
            assertEquals(initial, slider.fetchSemanticsNode().boundsInRoot)
            slider.performTouchInput { up() }
            rule.waitForIdle()
            assertEquals(Color.White, edge(left))
        }
    }

    @Test fun rgbTracksKeepOpacityAndMatchTheAlphaTrackHeight() {
        val changes = mutableListOf<Color>()
        content {
            GlasmioColorPicker(true, Color.Red.copy(alpha = .5f), { changes.add(it) }, {}, "Colors")
        }
        rule.onNode(hasText("Sliders") and hasClickAction()).performClick()
        val height = rule.onNodeWithContentDescription("Opacity").fetchSemanticsNode().boundsInRoot.height
        for (channel in listOf("Red", "Green", "Blue")) {
            val slider = rule.onNodeWithContentDescription(channel).performScrollTo()
            assertEquals(height, slider.fetchSemanticsNode().boundsInRoot.height, 1f)
            slider.performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(128f)) }
        }
        rule.runOnIdle {
            assertEquals(3, changes.size)
            assertEquals(Color(0xff808080).copy(alpha = .5f), changes.last())
        }
    }

    @Test fun stepperRepeatsWithoutAnExtraReleaseStep() {
        var count by mutableIntStateOf(0)
        content {
            GlasmioStepper(count, { count = it }, step = 2, range = 0..100)
        }
        val increase = rule.onNodeWithContentDescription("Increase")
        rule.mainClock.autoAdvance = false
        try {
            increase.performTouchInput { down(center) }
            rule.mainClock.advanceTimeBy(1250)
            val held = count
            assertTrue(held >= 4)
            increase.performTouchInput { up() }
            rule.mainClock.advanceTimeBy(700)
            assertEquals(held, count)
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    @Test fun sfComposeRendersCanonicalAndLegacyNamesWithoutAFont() {
        val blank = ImageVector.Builder("Blank", 24.dp, 24.dp, 24f, 24f).build()
        val fallbackNames = mutableSetOf<String>()
        val resolver = GlasmioIconResolver { name ->
            fallbackNames.add(name)
            blank.takeIf { name == "house" || name == "glasmio.unknown.symbol" }
        }
        content {
            GlasmioIconProvider(resolver = resolver) {
                Row(Modifier.background(Color.White)) {
                    for (name in listOf("mic", "microphone", "house", "glasmio.unknown.symbol")) {
                        SfIcon(name, name, size = 48.dp, tint = Color.Black, inkHeight = 20.dp)
                    }
                }
            }
        }
        // The generic vector fallback uses the whole 48 dp slot. The SF renderer normalizes the ink.
        val requestedHeight = with(rule.density) { 20.dp.toPx() }
        rule.waitUntil(20_000) { listOf("mic", "microphone").all {
            kotlin.math.abs(blackInk(symbolBitmap(it)).height() - requestedHeight) <= 2f
        } }
        val canonical = symbolBitmap("microphone")
        assertTrue("The legacy alias draws the canonical outline", canonical.sameAs(symbolBitmap("mic")))
        assertEquals(requestedHeight, blackInk(canonical).height().toFloat(), 2f)
        assertTrue(blackInk(symbolBitmap("house")).isEmpty)
        assertTrue(blackInk(symbolBitmap("glasmio.unknown.symbol")).isEmpty)
        rule.runOnIdle { assertTrue(fallbackNames.containsAll(listOf("house", "glasmio.unknown.symbol"))) }
    }

    @Test fun sfComposePreservesTheSuppliedFontInkBounds() {
        assertSymbolMatchesFontInk("microphone", 18.sp, FontWeight.SemiBold)
    }

    @Test fun sfComposeMeasuresVisibleInkAfterStackedAlbumMasks() {
        assertSymbolMatchesFontInk("music.note.square.stack.fill", 32.sp, FontWeight.Medium)
    }

    private fun assertSymbolMatchesFontInk(name: String, fontSize: TextUnit, weight: FontWeight) {
        val assets = rule.activity.assets
        assumeTrue("This build supplies the host SF Pro font", "glasmio_symbols.ttf" in assets.list("").orEmpty())
        val font = Typeface.createFromAsset(assets, "glasmio_symbols.ttf")
        content {
            GlasmioIconProvider(symbolTypeface = font) {
                Row(Modifier.background(Color.White)) {
                    SfIcon(name, "vector", size = 96.dp, tint = Color.Black,
                        fontSize = fontSize, weight = weight, fitGlyphToBounds = false)
                    // A supplementary OpenType feature intentionally selects the host-font renderer.
                    SfIcon(name, "font", size = 96.dp, tint = Color.Black,
                        fontSize = fontSize, weight = weight, fitGlyphToBounds = false,
                        fontFeatureSettings = "'ss16' 1, 'kern' 0")
                }
            }
        }
        val reference = blackInk(symbolBitmap("font"))
        assertFalse(reference.isEmpty)
        // The regular no-font case verifies renderer selection. Wait for a distinct vector raster
        // before comparing metrics so this check cannot pass on the initial font placeholder.
        rule.waitUntil(20_000) { !symbolBitmap("vector").sameAs(symbolBitmap("font")) }
        val vector = blackInk(symbolBitmap("vector"))
        assertEquals(reference.left.toFloat(), vector.left.toFloat(), 2f)
        assertEquals(reference.top.toFloat(), vector.top.toFloat(), 2f)
        assertEquals(reference.right.toFloat(), vector.right.toFloat(), 2f)
        assertEquals(reference.bottom.toFloat(), vector.bottom.toFloat(), 2f)
    }

    private fun content(body: @Composable () -> Unit) {
        rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        rule.setContent {
            GlasmioTheme(appearance = GlassAppearance(reduceTransparency = true)) {
                GlasmioBackdropHost(
                    modifier = Modifier.fillMaxSize(),
                    sampledContent = { Box(Modifier.fillMaxSize().background(Color.White)) },
                    overlayContent = {
                        GlasmioTextSelectionHost {
                            Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                body()
                            }
                        }
                    },
                )
            }
        }
        // Dialog fixtures can own focus before the activity's window does.
        rule.waitUntil(10_000) {
            rule.onAllNodes(isRoot()).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
    }

    private fun editingContent(
        additionalItems: List<GlasmioCascadingMenuItem> = emptyList(),
        body: @Composable () -> Unit,
    ) {
        rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        rule.setContent {
            GlasmioTheme(appearance = GlassAppearance(reduceTransparency = true)) {
                GlasmioBackdropHost(
                    modifier = Modifier.fillMaxSize(),
                    sampledContent = { Box(Modifier.fillMaxSize().background(Color.White)) },
                    overlayContent = {
                        GlasmioTextSelectionHost(additionalItems = additionalItems) {
                            Column(
                                Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 160.dp),
                                verticalArrangement = Arrangement.spacedBy(48.dp),
                            ) { body() }
                        }
                    },
                )
            }
        }
        rule.waitUntil(10_000) { rule.activity.hasWindowFocus() }
    }

    /** Android must lay out the dialog before the Compose clock can settle its detent. */
    private fun awaitSheetDetent(sheet: GlasmioSheetState, expected: GlasmioSheetValue) {
        rule.waitForIdle()
        try {
            rule.mainClock.advanceTimeUntil(5_000) {
                sheet.currentValue == expected && !sheet.isAnimationRunning
            }
        } catch (error: ComposeTimeoutException) {
            throw AssertionError(
                "Sheet did not settle at $expected: current=${sheet.currentValue}, " +
                    "target=${sheet.targetValue}, animating=${sheet.isAnimationRunning}, " +
                    "dragging=${sheet.isDragging}, medium=${sheet.hasMediumDetent}",
                error,
            )
        }
        rule.waitForIdle()
    }

    private fun editingAction(english: String, resource: Int): SemanticsMatcher =
        (hasText(english) or hasText(rule.activity.getString(resource))) and hasClickAction()

    private fun longPressWord(tag: String, character: Int = 1): TextLayoutResult {
        val field = rule.onNodeWithTag(tag)
        val layouts = mutableListOf<TextLayoutResult>()
        field.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val point = layouts.single().getBoundingBox(character).center
        field.performTouchInput { longClick(point) }
        val copy = editingAction("Copy", android.R.string.copy)
        rule.waitUntil(10_000) { rule.onAllNodes(copy).fetchSemanticsNodes().isNotEmpty() }
        return layouts.single()
    }

    @Test fun arbitraryTrailingNavigationKeepsSelectionAcrossStylesAndCompactStates() {
        var selected by mutableStateOf("home")
        var detached by mutableStateOf(true)
        var direction by mutableStateOf(LayoutDirection.Ltr)
        val compact = mutableFloatStateOf(0f)
        var selections = 0
        val items = listOf(
            GlasmioTabItem("home", "Home", SfSymbol.House),
            GlasmioTabItem("library", "Library", SfSymbol.MusicNoteList),
            GlasmioTabItem("favorites", "Favorites", SfSymbol.Heart),
            GlasmioTabItem("settings", "Settings", SfSymbol.Gearshape),
        )
        // A normal page item exercises the generic contract independently of search.
        val about = GlasmioTabItem("about", "About", SfSymbol.Heart)
        rule.setContent {
            GlasmioTheme(isDark = false) {
                GlasmioBackdropHost(
                    modifier = Modifier.fillMaxSize(),
                    sampledContent = { Box(Modifier.fillMaxSize().background(Color.Black)) },
                    overlayContent = {
                        CompositionLocalProvider(LocalLayoutDirection provides direction) {
                            Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                Text("page:$selected", color = Color.White)
                                GlasmioNavigationBarWithTrailingItem(
                                    items = items,
                                    trailingItem = about,
                                    selectedKey = selected,
                                    onSelected = { selected = it; selections++ },
                                    onExpand = { compact.floatValue = 0f },
                                    compactProgress = compact,
                                    detachTrailingItem = detached,
                                    modifier = Modifier.fillMaxWidth().testTag("generic-navigation"),
                                )
                            }
                        }
                    },
                )
            }
        }
        fun assertMaterialSpan(merged: Boolean) {
            val pixels = rule.onNodeWithTag("generic-navigation").captureToImage().toPixelMap()
            val y = with(rule.density) { 6.dp.roundToPx() }
            for (fraction in listOf(.3f, .5f, .7f)) {
                val x = (pixels.width * fraction).toInt()
                val brightness = (-1..1).sumOf { dy -> (-1..1).sumOf { dx ->
                    val color = pixels[x + dx, y + dy]
                    ((color.red + color.green + color.blue) / 3f).toDouble()
                } } / 9.0
                if (merged) assertTrue("The merged main platter must retain its material at $fraction: $brightness", brightness > .1)
                else assertTrue("The compact gap must retain the black page at $fraction: $brightness", brightness < .05)
            }
        }
        val tab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        val aboutTab = tab and hasContentDescription("About")
        val homeTab = tab and hasContentDescription("Home")
        for (layoutDirection in listOf(LayoutDirection.Ltr, LayoutDirection.Rtl)) {
            rule.runOnIdle {
                direction = layoutDirection
                detached = true
                compact.floatValue = 0f
                selected = "home"
                selections = 0
            }
            rule.onAllNodesWithText("About").assertCountEquals(0)
            rule.onNode(aboutTab).assertIsNotSelected().performTouchInput { click() }
            var expectedSelections = 1
            rule.onNodeWithText("page:about").assertIsDisplayed()
            rule.onNode(aboutTab).assertIsSelected()
            rule.onNode(homeTab).assertIsNotSelected()

            for (separate in listOf(false, true)) {
                rule.runOnIdle { detached = separate }
                rule.onAllNodes(aboutTab).assertCountEquals(1)
                rule.onNode(aboutTab).assertIsSelected()
                rule.onNode(homeTab).assertIsNotSelected()
                if (separate) rule.onAllNodesWithText("About").assertCountEquals(0)
                else {
                    rule.onNodeWithText("About").assertIsDisplayed()
                    assertMaterialSpan(merged = true)
                }
                rule.runOnIdle { assertEquals("Changing style must preserve the route", expectedSelections, selections) }

                // Hit-test the real target while it is emerging and at its final endpoint.
                // A transparent source or dummy selectable must not intercept these taps.
                for (progress in listOf(.12f, .6f, 1f)) {
                    rule.runOnIdle { compact.floatValue = progress }
                    rule.onAllNodes(aboutTab).assertCountEquals(1)
                    rule.onNode(aboutTab).assertIsSelected()
                    rule.onNode(homeTab).assertIsNotSelected()
                    rule.onAllNodesWithText("About").assertCountEquals(0)
                    if (progress == 1f) assertMaterialSpan(merged = false)
                    val mainBounds = rule.onNode(homeTab).fetchSemanticsNode().boundsInRoot
                    val auxiliaryBounds = rule.onNode(aboutTab).fetchSemanticsNode().boundsInRoot
                    assertEquals("The auxiliary keeps its physical trailing side", layoutDirection == LayoutDirection.Ltr,
                        auxiliaryBounds.center.x > mainBounds.center.x)
                    rule.onNode(aboutTab).performTouchInput { click() }
                    expectedSelections++
                    rule.runOnIdle { assertEquals(expectedSelections, selections) }
                    rule.onNode(homeTab).performTouchInput { click() }
                    rule.runOnIdle {
                        assertEquals(0f, compact.floatValue, 0f)
                        assertEquals("about", selected)
                        assertEquals("Expanding must not select another route", expectedSelections, selections)
                    }
                }
            }
            rule.runOnIdle { compact.floatValue = .5f; detached = false }
            rule.runOnIdle { detached = true }
            rule.runOnIdle { detached = false }
            rule.onAllNodes(aboutTab).assertCountEquals(1)
            rule.onNode(aboutTab).assertIsSelected().performTouchInput { click() }
            expectedSelections++
            rule.onNode(homeTab).performTouchInput { click() }
            rule.onNode(homeTab).performTouchInput { click() }
            expectedSelections++
            rule.onNodeWithText("page:home").assertIsDisplayed()
            rule.onNode(homeTab).assertIsSelected()
            rule.onNode(tab and hasContentDescription("Library")).performTouchInput { click() }
            expectedSelections++
            rule.onNodeWithText("page:library").assertIsDisplayed()
            rule.onNode(tab and hasContentDescription("Library")).assertIsSelected()
            rule.onNode(homeTab).assertIsNotSelected()
            rule.runOnIdle { assertEquals(expectedSelections, selections) }
        }
    }

    @Test fun horizontalNavigationCentersJoinedTabsAndSeparatesSearchAtTheWindowEdges() {
        var detached by mutableStateOf(false)
        var direction by mutableStateOf(LayoutDirection.Ltr)
        var selected by mutableStateOf("home")
        val compact = mutableFloatStateOf(0f)
        val items = listOf(
            GlasmioTabItem("home", "Home", SfSymbol.House),
            GlasmioTabItem("library", "Library", SfSymbol.MusicNoteList),
        )
        content {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                GlasmioNavigationBarWithTrailingItem(
                    items = items,
                    trailingItem = GlasmioTabItem("search", "Search", SfSymbol.Search),
                    selectedKey = selected,
                    onSelected = { selected = it },
                    onExpand = {},
                    compactProgress = compact,
                    style = GlasmioNavigationBarStyle.Horizontal,
                    detachTrailingItem = detached,
                    modifier = Modifier.fillMaxWidth().testTag("horizontal-navigation"),
                )
            }
        }
        val tab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        val home = rule.onNode(tab and hasContentDescription("Home"))
        val library = rule.onNode(tab and hasContentDescription("Library"))
        val search = rule.onNode(tab and hasContentDescription("Search"))
        val host = rule.onNodeWithTag("horizontal-navigation")
        val indicator = rule.onNodeWithTag("HorizontalNavigationIndicator", useUnmergedTree = true)
        val height = with(rule.density) { 44.dp.roundToPx().toFloat() }
        val contentInset = with(rule.density) { 4.dp.roundToPx().toFloat() }
        for (layoutDirection in LayoutDirection.entries) {
            rule.runOnIdle { direction = layoutDirection; detached = false; selected = "home" }
            val viewport = host.fetchSemanticsNode().boundsInRoot
            assertEquals(height, viewport.height, 1f)
            rule.onNodeWithText("Search", useUnmergedTree = true).assertIsDisplayed()
            val joinedHome = home.fetchSemanticsNode().boundsInRoot
            val joinedSearch = search.fetchSemanticsNode().boundsInRoot
            val left = minOf(joinedHome.left, joinedSearch.left)
            val right = maxOf(joinedHome.right, joinedSearch.right)
            assertEquals(viewport.center.x, (left + right) / 2f, 1f)
            assertTrue("Joined tabs must hug their contents", left - viewport.left > contentInset + 1f)

            val homeIndicator = indicator.fetchSemanticsNode().boundsInRoot
            assertEquals(joinedHome.width, homeIndicator.width, 1f)
            assertEquals(joinedHome.center.x, homeIndicator.center.x, 1f)
            library.performTouchInput { click() }.assertIsSelected()
            val libraryBounds = library.fetchSemanticsNode().boundsInRoot
            val libraryIndicator = indicator.fetchSemanticsNode().boundsInRoot
            assertTrue(libraryIndicator.width > homeIndicator.width)
            assertEquals(libraryBounds.width, libraryIndicator.width, 1f)
            assertEquals(libraryBounds.center.x, libraryIndicator.center.x, 1f)

            rule.runOnIdle { detached = true }
            rule.onNodeWithText("Search", useUnmergedTree = true).assertDoesNotExist()
            val detachedHome = home.fetchSemanticsNode().boundsInRoot
            val detachedSearch = search.fetchSemanticsNode().boundsInRoot
            assertEquals(height, detachedSearch.width, 1f)
            assertEquals(height, detachedSearch.height, 1f)
            if (layoutDirection == LayoutDirection.Ltr) {
                assertEquals(contentInset, detachedHome.left - viewport.left, 1f)
                assertEquals(viewport.right, detachedSearch.right, 1f)
            } else {
                assertEquals(contentInset, viewport.right - detachedHome.right, 1f)
                assertEquals(viewport.left, detachedSearch.left, 1f)
            }
        }
    }

    @Test fun largeTypeNavigationLabelsStaySeparateAndTabsRemainClickable() {
        var selected by mutableStateOf("home")
        var direction by mutableStateOf(LayoutDirection.Ltr)
        val compact = mutableFloatStateOf(0f)
        var selections = 0
        val items = listOf(
            GlasmioTabItem("home", "Home", SfSymbol.House),
            GlasmioTabItem("materials", "Materials", SfSymbol.Layers),
            GlasmioTabItem("settings", "Settings", SfSymbol.Gearshape),
            GlasmioTabItem("about", "About", SfSymbol.InfoCircle),
        )
        rule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 2f),
                LocalLayoutDirection provides direction,
            ) {
                GlasmioTheme(isDark = false, appearance = GlassAppearance(reduceTransparency = true)) {
                    GlasmioBackdropHost(
                        modifier = Modifier.fillMaxSize(),
                        sampledColor = Color.White,
                        overlayContent = {
                            Box(Modifier.width(360.dp).testTag("large-type-navigation-viewport").padding(horizontal = 20.dp)) {
                                GlasmioNavigationBarWithTrailingItem(
                                    items = items,
                                    trailingItem = GlasmioTabItem("search", "Search", SfSymbol.Search),
                                    selectedKey = selected,
                                    onSelected = { selected = it; selections++ },
                                    onExpand = { compact.floatValue = 0f },
                                    compactProgress = compact,
                                    detachTrailingItem = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        },
                    )
                }
            }
        }
        val tab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        for (layoutDirection in listOf(LayoutDirection.Ltr, LayoutDirection.Rtl)) {
            rule.runOnIdle { direction = layoutDirection }
            val viewport = rule.onNodeWithTag("large-type-navigation-viewport").fetchSemanticsNode().boundsInRoot
            assertEquals("Exercise the 360 dp phone viewport", with(rule.density) { 360.dp.toPx() }, viewport.width, 1f)
            val labelBounds = items.map { item ->
                val label = rule.onNode(hasText(item.label) and hasAnyAncestor(tab), useUnmergedTree = true)
                val layouts = mutableListOf<TextLayoutResult>()
                label.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
                val layout = layouts.single()
                assertEquals("Retain the requested font scale", 2f, layout.layoutInput.density.fontScale, 0f)
                assertEquals(10.sp, layout.layoutInput.style.fontSize)
                assertEquals(1, layout.lineCount)
                if (item.key == "materials") assertTrue("A long caption must ellipsize inside its slot", layout.isLineEllipsized(0))
                label.fetchSemanticsNode().boundsInRoot
            }.sortedBy { it.left }
            labelBounds.zipWithNext().forEach { (left, right) ->
                assertTrue("Large captions must not overlap in $layoutDirection: $left, $right", left.right <= right.left)
            }
            items.forEach { item ->
                rule.onNode(tab and hasContentDescription(item.label)).performTouchInput { click() }.assertIsSelected()
                rule.runOnIdle { assertEquals(item.key, selected) }
            }
            rule.onNode(tab and hasContentDescription("Search")).performTouchInput { click() }.assertIsSelected()
            rule.runOnIdle { assertEquals("search", selected) }
            rule.onNode(tab and hasContentDescription("Home")).performTouchInput { click() }.assertIsSelected()
            rule.runOnIdle { assertEquals("home", selected) }

            // The compact Home-shaped target expands the bar while Search keeps its route.
            rule.onNode(tab and hasContentDescription("Search")).performTouchInput { click() }.assertIsSelected()
            var beforeExpansion = 0
            rule.runOnIdle {
                beforeExpansion = selections
                compact.floatValue = 1f
            }
            rule.onAllNodes(tab).assertCountEquals(2)
            rule.onNode(tab and hasContentDescription("Home")).assertIsNotSelected().performTouchInput { click() }
            rule.runOnIdle {
                assertEquals("Expansion must keep the detached route", "search", selected)
                assertEquals("Expansion must not emit a selection", beforeExpansion, selections)
                assertEquals(0f, compact.floatValue, 0f)
            }
            rule.onAllNodes(tab).assertCountEquals(5)
            rule.onNode(tab and hasContentDescription("Home")).performTouchInput { click() }.assertIsSelected()
            rule.runOnIdle {
                assertEquals("home", selected)
                assertEquals("Select Home exactly once after expansion", beforeExpansion + 1, selections)
            }
        }
    }

    @Test fun selectionMenuCopiesCutsAndPastesThroughTheRealClipboard() {
        var source by mutableStateOf(TextFieldValue("Hello World"))
        var destination by mutableStateOf(TextFieldValue("Replace me"))
        val clipboard = rule.activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        var previousClip: ClipData? = null
        rule.runOnIdle {
            previousClip = clipboard.primaryClip
            clipboard.setPrimaryClip(ClipData.newPlainText("Editing fixture", "Seed"))
        }
        try {
            editingContent {
                GlasmioEditableText(source, { source = it }, Modifier.fillMaxWidth().testTag("copy-source"))
                GlasmioEditableText(destination, { destination = it }, Modifier.fillMaxWidth().testTag("paste-target"))
            }
            val sourceLayout = longPressWord("copy-source")
            rule.runOnIdle { assertEquals(TextRange(0, 5), source.selection) }
            val sourceBounds = rule.onNodeWithTag("copy-source").fetchSemanticsNode().boundsInRoot
            val cutBounds = rule.onNode(editingAction("Cut", android.R.string.cut)).fetchSemanticsNode().boundsInRoot
            assertEquals(sourceBounds.left + with(rule.density) { 20.dp.toPx() }, cutBounds.left, 1f)
            assertEquals(sourceBounds.top + sourceLayout.getCursorRect(0).bottom + with(rule.density) { 24.dp.toPx() }, cutBounds.top, 1f)
            rule.onNode(editingAction("Copy", android.R.string.copy)).performClick()
            rule.runOnIdle { assertEquals("Hello", clipboard.primaryClip?.getItemAt(0)?.text?.toString()) }

            longPressWord("copy-source")
            rule.onNode(editingAction("Cut", android.R.string.cut)).performClick()
            rule.waitUntil(10_000) { source.text == " World" }
            rule.runOnIdle { assertEquals("Hello", clipboard.primaryClip?.getItemAt(0)?.text?.toString()) }

            longPressWord("paste-target")
            rule.onNode(editingAction("Paste", android.R.string.paste)).performClick()
            rule.waitUntil(10_000) { destination.text == "Hello me" }
            rule.runOnIdle {
                assertEquals(TextRange(5), destination.selection)
                assertEquals(" World", source.text)
            }
        } finally {
            rule.runOnIdle {
                previousClip?.let(clipboard::setPrimaryClip) ?: clipboard.clearPrimaryClip()
            }
        }
    }

    @Test fun expandedSelectionMenuKeepsSelectAllHandlesAndRunsItsEditingCallback() {
        var value by mutableStateOf(TextFieldValue("Hello World"))
        val selectionChanges = mutableListOf<TextRange>()
        var replacements = 0
        val replacement = GlasmioCascadingMenuItem("Replace selection", onClick = {
            val range = value.selection
            value = TextFieldValue(value.text.replaceRange(range.min, range.max, "Welcome"), TextRange(range.min + 7))
            replacements++
        })
        editingContent(additionalItems = listOf(replacement)) {
            GlasmioEditableText(value, {
                selectionChanges += it.selection
                value = it
            }, Modifier.fillMaxWidth().testTag("expanded-editor"))
        }
        longPressWord("expanded-editor")
        rule.onNodeWithContentDescription("More").performClick()
        val selectAll = editingAction("Select All", android.R.string.selectAll)
        rule.onNode(selectAll).assertIsDisplayed().performClick()
        try {
            rule.waitUntil(10_000) {
                value.selection.min == 0 && value.selection.max == value.text.length &&
                    rule.onAllNodesWithText("Replace selection").fetchSemanticsNodes().isEmpty()
            }
        } catch (error: ComposeTimeoutException) {
            val current = value
            val changes = rule.runOnIdle { selectionChanges.toList() }
            val remainingExpandedActions = runCatching {
                rule.onAllNodesWithText("Replace selection")
                    .fetchSemanticsNodes(atLeastOneRootRequired = false).size
            }.getOrNull()
            throw AssertionError(
                "Select All did not complete: selection=${current.selection}, " +
                    "textLength=${current.text.length}, remainingExpandedActions=$remainingExpandedActions, " +
                    "selectionChanges=$changes",
                error,
            )
        }
        rule.onNodeWithContentDescription("Selection start").assertIsDisplayed()
        rule.onNodeWithContentDescription("Selection end").assertIsDisplayed()
        rule.onNodeWithContentDescription("More").performClick()
        rule.onNodeWithText("Replace selection").assertIsDisplayed().performClick()
        rule.waitUntil(10_000) { value.text == "Welcome" }
        rule.runOnIdle { assertEquals(1, replacements) }
    }

    @Test fun selectionHandlesChangeTheRealRangeAndSurviveCrossingTheOtherEndpoint() {
        var value by mutableStateOf(TextFieldValue("Hello World"))
        editingContent {
            GlasmioEditableText(value, { value = it }, Modifier.fillMaxWidth().testTag("handle-editor"))
        }
        longPressWord("handle-editor")
        val layouts = mutableListOf<TextLayoutResult>()
        rule.onNodeWithTag("handle-editor").performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val text = layouts.single()
        val startX = text.getCursorRect(0).left
        val endX = text.getCursorRect(5).left
        val fullX = text.getCursorRect(11).left
        val endHandle = rule.onNodeWithContentDescription("Selection end").assertIsDisplayed()
        // Cross the start endpoint, then move out again in the same real pointer stream.
        endHandle.performTouchInput {
            down(center)
            moveBy(Offset(startX - endX, 0f), delayMillis = 160)
            moveBy(Offset(fullX - startX, 0f), delayMillis = 240)
            up()
        }
        rule.waitUntil(10_000) { value.selection.min == 0 && value.selection.max == 11 }
        rule.onNodeWithContentDescription("Selection start").assertIsDisplayed()
        rule.onNodeWithContentDescription("Selection end").assertIsDisplayed()
        rule.runOnIdle { assertEquals("Hello World", value.text) }
    }

    @Test fun multilineEditorWrapsScrollsAndKeepsItsCustomSelectionChrome() {
        val text = (1..24).joinToString("\n") { "Line $it: editable text that wraps within this narrow editor." }
        var value by mutableStateOf(TextFieldValue(text))
        editingContent {
            GlasmioEditableText(
                value, { value = it }, Modifier.width(220.dp).height(160.dp).testTag("multiline-editor"),
                singleLine = false,
                keyboardOptions = KeyboardOptions(showKeyboardOnFocus = false),
            )
        }
        val layout = longPressWord("multiline-editor")
        assertTrue("Text must wrap as well as honor explicit newlines", layout.lineCount > 24)
        rule.onNodeWithContentDescription("Selection start").assertIsDisplayed()
        rule.onNodeWithContentDescription("Selection end").assertIsDisplayed()
        val field = rule.onNodeWithTag("multiline-editor")
        val scroll = field.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        assertTrue("Long text must have a vertical scroll range", scroll.maxValue() > 0f)
        val before = scroll.value()
        field.performTouchInput { swipeUp() }
        rule.waitUntil(5_000) { scroll.value() > before }
        rule.onNodeWithContentDescription("Selection start").assertDoesNotExist()
    }

    @Test fun multilineSelectionHandleCrossesLinesAndTheOppositeEndpoint() {
        var value by mutableStateOf(TextFieldValue("Hello World\nSecond line\nThird line"))
        editingContent {
            GlasmioEditableText(
                value, { value = it }, Modifier.fillMaxWidth().height(200.dp).testTag("multiline-handles"),
                singleLine = false,
                keyboardOptions = KeyboardOptions(showKeyboardOnFocus = false),
            )
        }
        val layout = longPressWord("multiline-handles")
        val origin = layout.getCursorRect(5).center
        val target = layout.getCursorRect(18).center
        val endHandle = rule.onNodeWithContentDescription("Selection end")
        endHandle.performTouchInput {
            down(center)
            moveBy(target - origin, delayMillis = 160)
            up()
        }
        rule.runOnIdle { assertEquals(TextRange(0, 18), value.selection) }
        val crossing = layout.getCursorRect(2).center
        val startHandle = rule.onNodeWithContentDescription("Selection start")
        startHandle.performTouchInput {
            down(center)
            moveBy(layout.getCursorRect(23).center - layout.getCursorRect(0).center, delayMillis = 160)
            moveBy(crossing - layout.getCursorRect(23).center, delayMillis = 160)
            up()
        }
        rule.runOnIdle { assertEquals(TextRange(2, 18), value.selection) }
        rule.onNodeWithContentDescription("Selection start").assertIsDisplayed()
        rule.onNodeWithContentDescription("Selection end").assertIsDisplayed()
    }

    @Test fun unboundedEditorsScrollWithTheirParents() {
        val vertical = androidx.compose.foundation.ScrollState(0)
        val horizontal = androidx.compose.foundation.ScrollState(0)
        var value by mutableStateOf(TextFieldValue((1..40).joinToString("\n") { "Line $it editable text" }))
        editingContent {
            Box(Modifier.fillMaxWidth().height(160.dp).verticalScroll(vertical)) {
                GlasmioEditableText(
                    value, { value = it }, Modifier.fillMaxWidth().testTag("unbounded"),
                    singleLine = false, keyboardOptions = KeyboardOptions(showKeyboardOnFocus = false),
                )
            }
            Box(Modifier.width(120.dp).horizontalScroll(horizontal)) {
                GlasmioEditableText(TextFieldValue("long text ".repeat(20)), {}, singleLine = true)
            }
        }
        rule.runOnIdle {
            assertTrue(vertical.maxValue in 1 until Int.MAX_VALUE)
            assertTrue(horizontal.maxValue in 1 until Int.MAX_VALUE)
        }
        val layout = longPressWord("unbounded")
        val origin = layout.getCursorRect(value.selection.end).center
        val bottom = with(rule.density) { 159.dp.toPx() }
        val handle = rule.onNodeWithContentDescription("Selection end")
        rule.mainClock.autoAdvance = false
        try {
            handle.performTouchInput {
                down(center)
                moveBy(Offset(0f, bottom - origin.y), delayMillis = 160)
            }
            rule.mainClock.advanceTimeBy(320)
            rule.runOnIdle { assertTrue(vertical.value > 0) }
        } finally {
            handle.performTouchInput { up() }
            rule.mainClock.autoAdvance = true
        }
    }

    @Test fun multilineHandleAutoScrollsAtBothVerticalEdges() {
        val text = (1..40).joinToString("\n") { "Line $it editable text" }
        var value by mutableStateOf(TextFieldValue(text))
        editingContent {
            GlasmioEditableText(
                value, { value = it }, Modifier.fillMaxWidth().height(160.dp).testTag("edge-multiline"),
                singleLine = false,
                keyboardOptions = KeyboardOptions(showKeyboardOnFocus = false),
            )
        }
        val layout = longPressWord("edge-multiline")
        val field = rule.onNodeWithTag("edge-multiline")
        val bounds = field.fetchSemanticsNode().boundsInRoot
        val scroll = field.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        val endHandle = rule.onNodeWithContentDescription("Selection end")
        val origin = layout.getCursorRect(value.selection.end).center
        val bottom = Offset(bounds.width - 1f, bounds.height - 1f)
        rule.mainClock.autoAdvance = false
        try {
            endHandle.performTouchInput {
                down(center)
                moveBy(bottom - origin, delayMillis = 160)
            }
            rule.mainClock.advanceTimeBy(1_800)
            rule.runOnIdle {
                assertEquals("Holding the lower edge must reach the scroll limit", scroll.maxValue(), scroll.value(), 1f)
                assertEquals("The endpoint must reach the final character", text.length, value.selection.max)
            }
            endHandle.performTouchInput { moveBy(Offset(-bounds.width + 2f, -bounds.height + 2f), delayMillis = 160) }
            rule.mainClock.advanceTimeBy(1_800)
            rule.runOnIdle {
                assertEquals("Holding the upper edge must reach the start", 0f, scroll.value(), 1f)
                assertEquals(TextRange.Zero, value.selection)
            }
        } finally {
            endHandle.performTouchInput { up() }
            rule.mainClock.autoAdvance = true
        }
    }

    @Test fun changingLineModeWhileFocusedKeepsCustomEditingChrome() {
        var value by mutableStateOf(TextFieldValue("Hello World\nSecond line"))
        var singleLine by mutableStateOf(true)
        editingContent {
            GlasmioEditableText(
                value, { value = it }, Modifier.fillMaxWidth().height(160.dp).testTag("switching-editor"),
                singleLine = singleLine,
                keyboardOptions = KeyboardOptions(showKeyboardOnFocus = false),
            )
        }
        val field = rule.onNodeWithTag("switching-editor")
        field.performClick().assertIsFocused()
        rule.runOnIdle { singleLine = false }
        field.assertIsFocused()
        longPressWord("switching-editor")
        rule.onNodeWithContentDescription("Selection start").assertIsDisplayed()
        rule.onNodeWithContentDescription("Selection end").assertIsDisplayed()
        rule.runOnIdle { singleLine = true }
        field.assertIsFocused()
        longPressWord("switching-editor")
        rule.onNodeWithContentDescription("Selection start").assertIsDisplayed()
        rule.onNodeWithContentDescription("Selection end").assertIsDisplayed()
    }

    @Test fun multilineMaxLinesLimitsTheViewportWithoutTruncatingItsText() {
        var value by mutableStateOf(TextFieldValue("First line\nSecond line\nThird line\nFourth line"))
        var layout: TextLayoutResult? = null
        editingContent {
            GlasmioEditableText(
                value, { value = it }, Modifier.fillMaxWidth().testTag("limited-multiline"),
                singleLine = false, maxLines = 2,
                keyboardOptions = KeyboardOptions(showKeyboardOnFocus = false),
                onTextLayout = { layout = it },
            )
        }
        val field = rule.onNodeWithTag("limited-multiline")
        val bounds = field.fetchSemanticsNode().boundsInRoot
        rule.runOnIdle {
            val result = requireNotNull(layout)
            assertEquals(4, result.lineCount)
            assertEquals(result.getLineBottom(1), bounds.height, 1f)
        }
        val scroll = field.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        assertTrue(scroll.maxValue() > 0f)
        field.performClick()
        field.performSemanticsAction(SemanticsActions.SetSelection) { it(value.text.length, value.text.length, false) }
        rule.waitUntil(5_000) { scroll.value() > 0f }
    }

    @Test fun textEditingDemoAcceptsFocusFromItsBlankAreaAndKeepsNewlines() {
        val value = mutableStateOf(TextFieldValue("Hello World"))
        editingContent {
            Box(Modifier.fillMaxSize()) { TextEditingDemo(value, PaddingValues()) }
        }
        val field = rule.onNodeWithContentDescription("Editable text")
        field.performTouchInput { click(Offset(center.x, height - 32f)) }
        field.assertIsFocused().performTextInput("\nSecond paragraph")
        rule.runOnIdle { assertEquals("Hello World\nSecond paragraph", value.value.text) }
    }

    @Test fun selectionMenuFitsBelowTopAndAboveBottomSafeDrawingEditors() {
        var upper by mutableStateOf(TextFieldValue("Upper edge"))
        var lower by mutableStateOf(TextFieldValue("Lower edge"))
        rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        rule.setContent {
            GlasmioTheme(appearance = GlassAppearance(reduceTransparency = true)) {
                GlasmioBackdropHost(
                    modifier = Modifier.fillMaxSize(),
                    sampledContent = { Box(Modifier.fillMaxSize().background(Color.White)) },
                    overlayContent = {
                        GlasmioTextSelectionHost {
                            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                                Box(Modifier.fillMaxSize().testTag("safe-editor-viewport")) {
                                    GlasmioEditableText(
                                        upper, { upper = it },
                                        Modifier.align(Alignment.TopStart).fillMaxWidth().testTag("upper-edge-editor"),
                                        keyboardOptions = KeyboardOptions(showKeyboardOnFocus = false),
                                    )
                                    GlasmioEditableText(
                                        lower, { lower = it },
                                        Modifier.align(Alignment.BottomStart).fillMaxWidth().testTag("lower-edge-editor"),
                                        keyboardOptions = KeyboardOptions(showKeyboardOnFocus = false),
                                    )
                                }
                            }
                        }
                    },
                )
            }
        }
        rule.waitUntil(10_000) { rule.activity.hasWindowFocus() }
        val clipboard = rule.activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        var previousClip: ClipData? = null
        rule.runOnIdle { previousClip = clipboard.primaryClip }
        try {
            val copy = editingAction("Copy", android.R.string.copy)
            longPressWord("upper-edge-editor")
            val upperBounds = rule.onNodeWithTag("upper-edge-editor").fetchSemanticsNode().boundsInRoot
            val upperCopy = rule.onNode(copy).assertIsDisplayed().assertHasClickAction()
            assertTrue("The top-edge selection menu must fit below its editor",
                upperCopy.fetchSemanticsNode().boundsInRoot.top >= upperBounds.bottom - 1f)
            rule.runOnIdle { assertEquals(TextRange(0, 5), upper.selection) }
            upperCopy.performClick()
            rule.runOnIdle { assertEquals("Upper", clipboard.primaryClip?.getItemAt(0)?.text?.toString()) }

            longPressWord("lower-edge-editor")
            val lowerBounds = rule.onNodeWithTag("lower-edge-editor").fetchSemanticsNode().boundsInRoot
            val viewport = rule.onNodeWithTag("safe-editor-viewport").fetchSemanticsNode().boundsInRoot
            val lowerCopy = rule.onNode(copy).assertIsDisplayed().assertHasClickAction()
            val menuBounds = lowerCopy.fetchSemanticsNode().boundsInRoot
            assertTrue("The bottom-edge selection menu must fit above its editor", menuBounds.bottom <= lowerBounds.top + 1f)
            assertTrue("The copy action must remain inside the safe drawing viewport",
                menuBounds.top >= viewport.top - 1f && menuBounds.bottom <= viewport.bottom + 1f)
            rule.runOnIdle { assertEquals(TextRange(0, 5), lower.selection) }
            lowerCopy.performClick()
            rule.runOnIdle {
                assertEquals("Lower", clipboard.primaryClip?.getItemAt(0)?.text?.toString())
                assertEquals("Upper edge", upper.text)
                assertEquals("Lower edge", lower.text)
            }
        } finally {
            rule.runOnIdle { previousClip?.let(clipboard::setPrimaryClip) ?: clipboard.clearPrimaryClip() }
        }
    }

    @Test fun passiveSidebarRowExposesSelectionAndKeepsChildControlsInteractive() {
        var selected by mutableStateOf(true)
        content {
            GlasmioSidebarRow(
                title = "Playlist", selected = selected, leading = {},
                modifier = Modifier.testTag("playlist-row"),
                leadingControl = {
                    Text("Toggle", Modifier.clickable { selected = !selected })
                },
            )
        }
        val row = rule.onNodeWithTag("playlist-row")
        row.assertIsSelected().assertHasNoClickAction()
        rule.onNodeWithText("Toggle").performClick()
        row.assertIsNotSelected()
    }

    @Test fun switchPreferenceOnlyAcceptsSwitchTapsUnlessTheRowIsClickable() {
        var checked by mutableStateOf(false)
        var rowClickable by mutableStateOf(false)
        var changes = 0
        content {
            GlasmioSwitchPreference(
                modifier = Modifier.testTag("switch-preference"),
                title = { Text("Notifications") },
                checked = checked,
                onCheckedChange = {
                    changes++
                    checked = it
                },
                rowClickable = rowClickable,
                switchContentDescription = "Notifications",
            )
        }
        val row = rule.onNodeWithTag("switch-preference")
        val switch = rule.onNodeWithContentDescription("Notifications")
        row.assertHasNoClickAction().performTouchInput { click(Offset(2f, center.y)) }
        rule.onNodeWithText("Notifications").performTouchInput { click() }
        switch.assertIsOff().performTouchInput { click() }
        switch.assertIsOn()
        rule.runOnIdle {
            assertEquals(1, changes)
            rowClickable = true
        }
        row.assertHasClickAction().performTouchInput { click(Offset(2f, center.y)) }
        switch.assertIsOff().performTouchInput { click() }
        switch.assertIsOn()
        rule.runOnIdle { assertEquals(3, changes) }
    }

    @Test fun switchAndDisabledControlsExposeAndRespectTheirState() {
        var disabledCalls = 0
        var dark by mutableStateOf(false)
        val foregrounds = mutableMapOf<String, Color>()
        content {
            val colors = defaultGlassColors(dark, accent = Color.Magenta)
            CompositionLocalProvider(LocalGlassColors provides colors) {
                Column(Modifier.background(colors.elevatedBackground), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    var checked by remember { mutableStateOf(false) }
                    GlasmioSwitch(checked, { checked = it }, Modifier.testTag("switch"))
                    GlasmioSwitch(false, {}, Modifier.testTag("off-switch"))
                    GlasmioSwitch(true, { disabledCalls++ }, Modifier.testTag("disabled-switch"), enabled = false)
                    GlasmioSwitch(true, {}, Modifier.testTag("tinted-switch"), onTintColor = Color.Cyan)
                    GlasmioButton({}, Modifier.width(140.dp).testTag("enabled-button")) {
                        val color = LocalContentColor.current
                        SideEffect { foregrounds["enabled"] = color }
                        Text("Enabled")
                    }
                    GlasmioButton({ disabledCalls++ }, Modifier.width(140.dp).testTag("disabled-button"), enabled = false) {
                        val color = LocalContentColor.current
                        SideEffect { foregrounds["regular"] = color }
                        Text("Disabled")
                    }
                    GlasmioButton({ disabledCalls++ }, Modifier.width(140.dp).testTag("disabled-prominent"),
                        enabled = false, emphasis = GlassEmphasis.Prominent, destructive = true,
                        navigationSurfaceColor = Color.Red, detailAction = true) {
                        val color = LocalContentColor.current
                        SideEffect { foregrounds["prominent"] = color }
                        Text("Disabled")
                    }
                    GlasmioIconButton({ disabledCalls++ }, Modifier.testTag("disabled-icon"),
                        enabled = false, emphasis = GlassEmphasis.Prominent) {
                        val color = LocalContentColor.current
                        SideEffect { foregrounds["icon"] = color }
                        Text("+")
                    }
                }
            }
        }
        fun assertColor(expected: Color, actual: Color) {
            assertEquals(expected.red, actual.red, .015f)
            assertEquals(expected.green, actual.green, .015f)
            assertEquals(expected.blue, actual.blue, .015f)
        }
        fun trackColor(tag: String, position: Float = .1f): Color {
            val pixels = rule.onNodeWithTag(tag).captureToImage().toPixelMap()
            return pixels[(pixels.width * position).toInt(), pixels.height / 2]
        }
        rule.onNodeWithTag("switch").assertIsOff().performClick().assertIsOn()
        listOf(false, true).forEach { isDark ->
            rule.runOnIdle { dark = isDark }
            rule.waitForIdle()
            val green = if (isDark) Color(0xFF30D158) else Color(0xFF34C759)
            val background = defaultGlassColors(isDark).elevatedBackground
            assertColor(green, trackColor("switch"))
            assertColor(if (isDark) Color(0xFF59595E) else Color(0xFFC5C5C7), trackColor("off-switch", .9f))
            assertColor(Color.Cyan, trackColor("tinted-switch"))
            val halfGreen = Color((green.red + background.red) / 2f,
                (green.green + background.green) / 2f, (green.blue + background.blue) / 2f)
            assertColor(halfGreen, trackColor("disabled-switch"))
            val disabled = if (isDark) Color(0xFF404040) else Color(0xFFBFBFBF)
            rule.runOnIdle {
                assertEquals(defaultGlassColors(isDark).content, foregrounds["enabled"])
                listOf("regular", "prominent", "icon").forEach { assertEquals(disabled, foregrounds[it]) }
            }
            // Explicit accent and destructive paths must not survive a disabled prominent control.
            fun surfaceColor(tag: String): Color {
                val pixels = rule.onNodeWithTag(tag).captureToImage().toPixelMap()
                return pixels[(pixels.width * .1f).toInt(), pixels.height / 2]
            }
            assertColor(surfaceColor("disabled-button"), surfaceColor("disabled-prominent"))
        }
        rule.onNodeWithTag("disabled-switch").assertIsNotEnabled()
            .performSemanticsAction(SemanticsActions.OnClick) { it() }
        listOf("disabled-button", "disabled-prominent", "disabled-icon").forEach {
            rule.onNodeWithTag(it).assertIsNotEnabled().performTouchInput { click() }
        }
        rule.runOnIdle { assertEquals(0, disabledCalls) }
    }

    @Test fun sliderSupportsAccessibilityAdjustmentAndRtlPointerInput() {
        var value = 0.5f
        var finished = 0
        var disabledCalls = 0
        content {
            var current by remember { mutableFloatStateOf(0.5f) }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                GlasmioSlider(current, { current = it; value = it }, Modifier.testTag("slider"), onValueChangeFinished = { finished++ })
            }
            GlasmioSlider(0.25f, { disabledCalls++ }, Modifier.testTag("disabled-slider"), enabled = false)
        }
        rule.onNodeWithTag("slider").performSemanticsAction(SemanticsActions.SetProgress) { it(0.75f) }
        rule.runOnIdle { assertEquals(0.75f, value, 0.001f); assertEquals(1, finished) }
        rule.onNodeWithTag("slider").performTouchInput {
            click(Offset(width * 0.1f, height / 2f))
        }
        rule.runOnIdle { assertEquals(.75f, value, .001f); assertEquals(1, finished) }
        rule.onNodeWithTag("slider").performTouchInput {
            down(Offset(18.5.dp.toPx() + (width - 37.dp.toPx()) * .25f, centerY))
            moveTo(Offset(width * .1f, centerY))
            up()
        }
        rule.runOnIdle { assertTrue(value > 0.8f); assertTrue(finished >= 2) }
        rule.onNodeWithTag("disabled-slider").assertIsNotEnabled()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.9f) }
        rule.runOnIdle { assertEquals(0, disabledCalls) }
    }

    @Test fun liftedSliderSamplesBothEndpointsInLtrAndRtl() {
        assumeTrue(supportsLiquidGlassShaders())
        var value by mutableFloatStateOf(0.5f)
        var direction by mutableStateOf(LayoutDirection.Ltr)
        var sampledCenter = Float.NaN
        var sampledWidth = 0
        val scene = object : Backdrop {
            override val isCoordinatesDependent = true

            override fun DrawScope.drawBackdrop(
                density: Density,
                coordinates: LayoutCoordinates?,
                layerBlock: (GraphicsLayerScope.() -> Unit)?,
            ) {
                if (coordinates != null && coordinates.isAttached) {
                    sampledWidth = coordinates.size.width
                    sampledCenter = coordinates.localToRoot(Offset(sampledWidth / 2f, 0f)).x
                }
                drawRect(Color.Gray)
            }
        }
        rule.setContent {
            GlasmioTheme {
                CompositionLocalProvider(LocalLayoutDirection provides direction) {
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        GlasmioSlider(value, { value = it }, Modifier.width(200.dp).testTag("sampling-slider"), backdrop = scene)
                    }
                }
            }
        }
        val slider = rule.onNodeWithTag("sampling-slider")
        val thumbWidth = with(rule.density) { 37.dp.roundToPx() }
        for (layout in listOf(LayoutDirection.Ltr, LayoutDirection.Rtl)) {
            rule.runOnIdle { direction = layout; value = 0.5f }
            val bounds = slider.fetchSemanticsNode().boundsInRoot
            slider.performTouchInput { down(center); moveTo(Offset(1f, centerY)) }
            rule.runOnIdle {
                assertEquals(if (layout == LayoutDirection.Ltr) 0f else 1f, value, 0f)
                assertTrue(sampledWidth > thumbWidth)
                assertTrue(sampledCenter < bounds.left + thumbWidth / 2f - 1f)
            }
            slider.performTouchInput { moveTo(Offset(width - 1f, centerY)) }
            rule.runOnIdle {
                assertEquals(if (layout == LayoutDirection.Ltr) 1f else 0f, value, 0f)
                assertTrue(sampledCenter > bounds.right - thumbWidth / 2f + 1f)
            }
            slider.performTouchInput { up() }
            rule.runOnIdle {
                sampledWidth = 0
                sampledCenter = Float.NaN
            }

            // Resting and missed presses must not sample the backdrop.
            slider.performTouchInput { down(center) }
            rule.runOnIdle { assertEquals(0, sampledWidth) }
            slider.performTouchInput { up() }

            val restingCenter = bounds.width - thumbWidth / 2f
            slider.performTouchInput { down(Offset(restingCenter, centerY)) }
            rule.runOnIdle {
                assertTrue(sampledWidth > thumbWidth)
                assertEquals(bounds.left + restingCenter, sampledCenter, 1f)
            }
            slider.performTouchInput {
                moveTo(Offset(restingCenter - width / 4f, centerY))
                up()
            }
            rule.runOnIdle {
                assertTrue("A second drag must move the slider away from the endpoint", value in 0.1f..0.9f)
            }
        }
    }

    @Test fun stepperStopsAtRangeAndIntegerLimits() {
        content {
            var bounded by remember { mutableIntStateOf(0) }
            GlasmioStepper(bounded, { bounded = it }, range = 0..1,
                decreaseContentDescription = "Bounded decrease", increaseContentDescription = "Bounded increase")
            var maximum by remember { mutableIntStateOf(Int.MAX_VALUE - 1) }
            GlasmioStepper(maximum, { maximum = it },
                decreaseContentDescription = "Maximum decrease", increaseContentDescription = "Maximum increase")
            var minimum by remember { mutableIntStateOf(Int.MIN_VALUE + 1) }
            GlasmioStepper(minimum, { minimum = it },
                decreaseContentDescription = "Minimum decrease", increaseContentDescription = "Minimum increase")
        }
        rule.onNodeWithContentDescription("Bounded decrease").assertIsNotEnabled()
        rule.onNodeWithContentDescription("Bounded increase").performClick().assertIsNotEnabled()
        rule.onNodeWithContentDescription("Bounded decrease").performClick().assertIsNotEnabled()
        rule.onNodeWithContentDescription("Maximum increase").performClick().assertIsNotEnabled()
        rule.onNodeWithContentDescription("Minimum decrease").performClick().assertIsNotEnabled()
    }

    @Test fun alertRetainsItsContentUntilTheExitAnimationFinishes() {
        var visible by mutableStateOf(false)
        var mounts = 0
        var disposals = 0
        content {
            GlasmioAlertDialog(
                visible = visible,
                onDismissRequest = { visible = false },
                title = "Retained alert",
                buttons = listOf(GlasmioAlertButtonSpec("Close retained alert", { visible = false })),
            ) {
                DisposableEffect(Unit) {
                    mounts++
                    onDispose { disposals++ }
                }
            }
        }
        rule.onNode(isDialog()).assertDoesNotExist()
        rule.runOnIdle { visible = true }
        rule.onNodeWithText("Retained alert").assertIsDisplayed()
        rule.runOnIdle { assertEquals(1, mounts); assertEquals(0, disposals) }

        rule.mainClock.autoAdvance = false
        try {
            rule.onNodeWithText("Close retained alert").performClick()
            rule.mainClock.advanceTimeBy(160)
            rule.onNode(isDialog()).assertExists()
            rule.onNodeWithText("Close retained alert").assertDoesNotExist()
            rule.runOnIdle { assertEquals(0, disposals) }

            rule.mainClock.advanceTimeBy(1_000)
            rule.onNode(isDialog()).assertDoesNotExist()
            rule.runOnIdle { assertEquals(1, mounts); assertEquals(1, disposals) }
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    @Test fun reopeningAlertDuringExitKeepsTheSameContentAndCancelsRemoval() {
        var visible by mutableStateOf(false)
        var mounts = 0
        var disposals = 0
        var dismissals = 0
        content {
            GlasmioAlertDialog(
                visible = visible,
                onDismissRequest = { dismissals++; visible = false },
                title = "Interruptible alert",
                buttons = listOf(GlasmioAlertButtonSpec("Close interruptible alert", {
                    dismissals++
                    visible = false
                })),
            ) {
                DisposableEffect(Unit) {
                    mounts++
                    onDispose { disposals++ }
                }
            }
        }
        rule.runOnIdle { visible = true }
        rule.onNodeWithText("Interruptible alert").assertIsDisplayed()
        rule.mainClock.autoAdvance = false
        try {
            rule.onNodeWithText("Close interruptible alert").performClick()
            rule.mainClock.advanceTimeBy(128)
            rule.runOnIdle { visible = true }
            rule.mainClock.advanceTimeByFrame()
            rule.onNodeWithText("Interruptible alert").assertExists()
            rule.onNodeWithText("Close interruptible alert").assertIsEnabled()
            rule.mainClock.advanceTimeBy(1_000)
            rule.onNodeWithText("Interruptible alert").assertIsDisplayed()
            rule.runOnIdle {
                assertEquals(1, mounts)
                assertEquals(0, disposals)
                assertEquals(1, dismissals)
            }

            rule.runOnIdle { visible = false }
            rule.mainClock.advanceTimeBy(1_000)
            rule.onNode(isDialog()).assertDoesNotExist()
            rule.runOnIdle { assertEquals(1, disposals); assertEquals(1, dismissals) }
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    @Test fun preferenceEditorSubmitsOncePerOpeningEvenWhileItsExitIsRetained() {
        var stored = "Initial name"
        val commits = mutableListOf<String>()
        content {
            var value by remember { mutableStateOf(stored) }
            GlasmioEditTextPreference(
                title = { Text("Repeated editor") },
                value = value,
                onValueChange = { value = it; stored = it; commits += it },
            )
        }
        val editable = SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText)
        fun editor() = rule.onNode(editable and hasAnyAncestor(isDialog()))

        rule.onNodeWithText("Repeated editor").performClick()
        editor().assertTextEquals("Initial name").performTextReplacement("First committed name")
        val firstSubmit = checkNotNull(editor().fetchSemanticsNode().config[SemanticsActions.OnImeAction].action)
        rule.mainClock.autoAdvance = false
        try {
            rule.runOnIdle { firstSubmit(); firstSubmit() }
            rule.mainClock.advanceTimeBy(128)
            rule.onNode(isDialog()).assertExists()
            rule.runOnIdle { assertEquals(listOf("First committed name"), commits) }
            rule.mainClock.advanceTimeBy(1_000)
            rule.onNode(isDialog()).assertDoesNotExist()
        } finally {
            rule.mainClock.autoAdvance = true
        }

        rule.onNodeWithText("Repeated editor").performClick()
        editor().assertTextEquals("First committed name").performTextReplacement("Second committed name")
        val secondSubmit = checkNotNull(editor().fetchSemanticsNode().config[SemanticsActions.OnImeAction].action)
        rule.mainClock.autoAdvance = false
        try {
            rule.runOnIdle { secondSubmit(); secondSubmit() }
            rule.mainClock.advanceTimeBy(1_000)
            rule.onNode(isDialog()).assertDoesNotExist()
            rule.runOnIdle {
                assertEquals("Second committed name", stored)
                assertEquals(listOf("First committed name", "Second committed name"), commits)
            }
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    @Test fun preferenceEditorKeepsItsDraftUntilValidConfirmation() {
        var stored = "Initial name"
        var commits = 0
        content {
            var value by remember { mutableStateOf(stored) }
            GlasmioEditTextPreference(
                title = { Text("Display name") },
                value = value,
                onValueChange = { value = it; stored = it; commits++ },
                isInputValid = { it.isNotBlank() },
            )
        }
        val cancel = rule.activity.getString(android.R.string.cancel)
        val confirm = rule.activity.getString(android.R.string.ok)
        val editable = SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText)
        fun editor() = rule.onNode(editable and hasAnyAncestor(isDialog()))

        rule.onNodeWithText("Display name").performClick()
        rule.onNode(hasText("Display name") and hasAnyAncestor(isDialog())).assertIsDisplayed()
        editor().assertIsDisplayed().performTextReplacement("Uncommitted draft")
        rule.onNodeWithText(cancel).performClick()
        rule.onNode(isDialog()).assertDoesNotExist()
        rule.runOnIdle { assertEquals("Initial name", stored); assertEquals(0, commits) }

        rule.onNodeWithText("Display name").performClick()
        editor().assertTextEquals("Initial name").performTextReplacement("")
        rule.onNodeWithText(confirm).assertIsNotEnabled()
        editor().performTextReplacement("Updated name")
        rule.onNodeWithText(confirm).assertIsEnabled().performClick()
        rule.onNode(isDialog()).assertDoesNotExist()
        rule.runOnIdle { assertEquals("Updated name", stored); assertEquals(1, commits) }

        rule.onNodeWithText("Display name").performClick()
        editor().performTextReplacement("Keyboard confirmation")
        editor().performImeAction()
        rule.onNode(isDialog()).assertDoesNotExist()
        rule.runOnIdle { assertEquals("Keyboard confirmation", stored); assertEquals(2, commits) }
    }

    @Test fun preferenceChoicesHaveATitleAndCancelWithoutSelection() {
        var selected = "System"
        var selections = 0
        content {
            var value by remember { mutableStateOf(selected) }
            GlasmioListPreference(
                title = { Text("Appearance choice") },
                selectedValue = value,
                values = listOf("System", "Light", "Dark"),
                valueText = { it },
                onValueSelected = { value = it; selected = it; selections++ },
            )
        }
        rule.onNodeWithText("Appearance choice").performClick()
        rule.onNode(hasText("Appearance choice") and hasAnyAncestor(isDialog())).assertIsDisplayed()
        rule.onNode(hasText("System") and hasAnyAncestor(isDialog())).assertIsSelected()
        rule.onNodeWithText(rule.activity.getString(android.R.string.cancel)).performClick()
        rule.runOnIdle { assertEquals("System", selected); assertEquals(0, selections) }
        rule.onNodeWithText("Appearance choice").performClick()
        rule.onNode(hasText("Dark") and hasAnyAncestor(isDialog())).performClick()
        rule.onNode(isDialog()).assertDoesNotExist()
        rule.runOnIdle { assertEquals("Dark", selected); assertEquals(1, selections) }
    }

    @Test fun alertFieldLeavesTheSpecifiedGapBeforeItsButtons() {
        content {
            var value by remember { mutableStateOf(TextFieldValue("Name")) }
            GlasmioAlertDialog(
                onDismissRequest = {},
                title = "Input geometry",
                buttons = listOf(GlasmioAlertButtonSpec("Confirm geometry", {})),
            ) {
                GlasmioAlertFieldGroup {
                    GlasmioAlertTextField(value, { value = it }, modifier = Modifier.testTag("alert-field"))
                }
            }
        }
        val field = rule.onNodeWithTag("alert-field").fetchSemanticsNode().boundsInRoot
        val button = rule.onNodeWithText("Confirm geometry").fetchSemanticsNode().boundsInRoot
        val expectedGap = with(rule.density) { 19.dp.toPx() }
        assertEquals(expectedGap, button.top - field.bottom, 1f)
        val fieldInset = with(rule.density) { 16.dp.toPx() }
        assertEquals(button.left + fieldInset, field.left, 1f)
        assertEquals(button.right - fieldInset, field.right, 1f)
    }

    @Test fun stepperKeepsIts92dpCapsuleWhilePressed() {
        content {
            Box(Modifier.testTag("stepper-region").background(Color.White).padding(8.dp)) {
                GlasmioStepper(
                    1, {}, Modifier.testTag("stepper-geometry"), range = 0..2,
                    decreaseContentDescription = "Geometry decrease", increaseContentDescription = "Geometry increase",
                )
            }
        }
        rule.onNodeWithTag("stepper-geometry").assertWidthIsEqualTo(92.dp).assertHeightIsEqualTo(32.dp)
        val increase = rule.onNodeWithContentDescription("Geometry increase")
        increase.performTouchInput { down(center) }
        try {
            rule.mainClock.advanceTimeBy(160)
            val pixels = rule.onNodeWithTag("stepper-region").captureToImage().toPixelMap()
            val inset = with(rule.density) { 8.dp.toPx() }
            val corner = with(rule.density) { 1.dp.toPx() }
            val width = with(rule.density) { 92.dp.toPx() }
            val height = with(rule.density) { 32.dp.toPx() }
            // These four pixels are inside the control's rectangle and outside its capsule.
            for (x in listOf(inset + corner, inset + width - corner)) {
                for (y in listOf(inset + corner, inset + height - corner)) {
                    val pixel = pixels[x.toInt(), y.toInt()]
                    assertEquals(1f, pixel.red, 0.01f)
                    assertEquals(1f, pixel.green, 0.01f)
                    assertEquals(1f, pixel.blue, 0.01f)
                }
            }
        } finally {
            increase.performTouchInput { up() }
        }
    }

    @Test fun pageFlingMovesOnReleaseAndHandsOffAtTheEdgeWithoutStretchingUnderAParent() {
        val state = LazyListState()
        val clock = rule.mainClock
        var crossing: Long? = null
        var handoff: Long? = null
        val parent = object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.SideEffect && available.y < -.5f && crossing == null) {
                    crossing = clock.currentTime
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                handoff = clock.currentTime
                repeat(6) { withFrameNanos { } }
                return available
            }
        }
        content {
            GlasmioListPage(Modifier.size(300.dp, 312.dp).nestedScroll(parent).testTag("page"), state = state) {
                items(10) { Spacer(Modifier.fillMaxWidth().height(52.dp).testTag("row-$it")) }
            }
        }
        val page = rule.onNodeWithTag("page")
        clock.autoAdvance = false
        try {
            page.performTouchInput {
                down(Offset(centerX, height * .86f))
                repeat(10) { moveBy(Offset(0f, -height * .053f), 16) }
            }
            val released = rule.onNodeWithTag("row-4").fetchSemanticsNode().positionInRoot.y
            page.performTouchInput { up() }
            clock.advanceTimeByFrame()
            assertTrue(rule.onNodeWithTag("row-4").fetchSemanticsNode().positionInRoot.y < released)
            clock.advanceTimeUntil(1000) { handoff != null }
            assertNotNull(crossing)
            assertEquals(crossing, handoff)
            val bottom = page.fetchSemanticsNode().boundsInRoot.bottom
            repeat(6) {
                clock.advanceTimeByFrame()
                val last = rule.onNodeWithTag("row-9").fetchSemanticsNode()
                assertEquals(bottom, last.positionInRoot.y + last.size.height, 1f)
            }
        } finally {
            clock.autoAdvance = true
        }
    }

    @Test fun pinnedPagesCanHideAndRestoreTheScrollBarWithoutMovingTheList() {
        var show by mutableStateOf(false)
        var nested by mutableStateOf(false)
        lateinit var list: LazyListState
        content {
            list = rememberLazyListState()
            if (nested) {
                GlasmioPinnedPage(title = "Items", scrollBarState = list, showScrollBar = show) { padding ->
                    GlasmioListPage(state = list, contentPadding = padding) {
                        items(100) { Spacer(Modifier.height(48.dp)) }
                    }
                }
            } else {
                GlasmioPinnedListPage(title = "Items", listState = list, showScrollBar = show) {
                    items(100) { Spacer(Modifier.height(48.dp)) }
                }
            }
        }
        val bar = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
        val body = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex))
        for (useNestedList in listOf(false, true)) {
            rule.runOnIdle { nested = useNestedList }
            bar.assertDoesNotExist()
            body.performScrollToIndex(if (useNestedList) 50 else 20)
            bar.assertDoesNotExist()
            val position = rule.runOnIdle { list.firstVisibleItemIndex.also { assertTrue(it > 0) } }
            rule.runOnIdle { show = true }
            bar.assertExists()
            rule.runOnIdle { show = false }
            bar.assertDoesNotExist()
            rule.runOnIdle { assertEquals(position, list.firstVisibleItemIndex) }
        }
    }

    @Test fun pageScrollBarLetsEdgeTapsThroughAndDragsTheListToBothEnds() {
        var clicked = -1
        lateinit var list: LazyListState
        content {
            list = rememberLazyListState()
            Box(Modifier.size(245.dp, 360.dp).testTag("viewport")) {
                GlasmioPageBody(contentPadding = PaddingValues(0.dp), scrollBarState = list) { padding ->
                    GlasmioListPage(state = list, contentPadding = padding) {
                        items(100) { index ->
                            Box(Modifier.fillMaxWidth().height(45.dp).clickable { clicked = index }) {
                                Text("Item $index")
                            }
                        }
                    }
                }
            }
        }
        val viewport = rule.onNodeWithTag("viewport")
        val bar = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
        // The hidden bar overlaps this row. The click must still reach the content.
        viewport.performTouchInput { click(Offset(right - 5f, centerY)) }
        rule.runOnIdle { assertTrue(clicked >= 0) }
        val edgeClicks = clicked
        rule.mainClock.autoAdvance = false
        try {
            // Move the list without a fling so the thumb becomes visible at a known position.
            rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex)).performScrollToIndex(10)
            rule.mainClock.advanceTimeBy(32)
            fun dragToEnd(bottom: Boolean) {
                val page = viewport.fetchSemanticsNode().boundsInRoot
                val thumb = bar.fetchSemanticsNode().boundsInRoot
                viewport.performTouchInput {
                    down(thumb.center - page.topLeft)
                    moveTo(Offset(thumb.center.x - page.left, if (bottom) height - 1f else 1f))
                    up()
                }
                rule.mainClock.advanceTimeBy(32)
            }
            dragToEnd(true)
            rule.runOnIdle { assertFalse(list.canScrollForward) }
            dragToEnd(false)
            rule.runOnIdle {
                assertFalse(list.canScrollBackward)
                assertEquals(edgeClicks, clicked)
            }
            // Grab a moving thumb immediately after a touch fling, while the list can intercept down.
            viewport.performTouchInput { swipeUp(durationMillis = 100) }
            rule.mainClock.advanceTimeByFrame()
            rule.runOnIdle { assertTrue(list.isScrollInProgress) }
            dragToEnd(true)
            rule.runOnIdle { assertFalse(list.canScrollForward) }
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    @Test fun scrollBarResizesSmoothlyAsNavigationAndMixedRowsMove() {
        var navigationHeight by mutableIntStateOf(32)
        var itemCount by mutableIntStateOf(15)
        lateinit var list: LazyListState
        content {
            list = rememberLazyListState()
            GlasmioScaffold(
                modifier = Modifier.size(240.dp, 280.dp).testTag("page"),
                bottomBar = { Spacer(Modifier.fillMaxWidth().height(navigationHeight.dp)) },
                contentWindowInsets = WindowInsets(0),
            ) { padding ->
                GlasmioListPage(state = list, contentPadding = padding) {
                    items(itemCount) { index ->
                        Spacer(Modifier.height(if (index == 6) 280.dp else 48.dp))
                    }
                }
            }
        }
        val thumb = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
        val page = rule.onNodeWithTag("page")
        var previousHeight = thumb.fetchSemanticsNode().boundsInRoot.height
        val tolerance = with(rule.density) { 5.dp.toPx() }
        fun checkFrame() {
            rule.mainClock.advanceTimeByFrame()
            val height = thumb.fetchSemanticsNode().boundsInRoot.height
            assertEquals("Thumb height jumped between frames", previousHeight, height, tolerance)
            previousHeight = height
        }

        rule.mainClock.autoAdvance = false
        try {
            // Change the real bottom bar's measured height in animation-sized steps at rest.
            for (height in (36..60 step 4) + (56 downTo 32 step 4)) {
                rule.runOnIdle { navigationHeight = height }
                checkFrame()
            }
            rule.runOnIdle {
                assertEquals(0, list.firstVisibleItemScrollOffset)
                assertTrue(list.layoutInfo.visibleItemsInfo.none { it.index == 6 })
            }
            // Bringing a tall row into view should move the thumb without abruptly resizing it.
            page.performTouchInput { down(center) }
            repeat(12) {
                page.performTouchInput { moveBy(Offset(0f, -8.dp.toPx())) }
                checkFrame()
            }
            page.performTouchInput { cancel() }
            rule.runOnIdle { assertTrue(list.layoutInfo.visibleItemsInfo.any { it.index == 6 }) }
            // The thumb fades completely before the next drag starts among the taller rows.
            rule.mainClock.advanceTimeBy(1_100)
            page.performTouchInput {
                down(center)
                moveBy(Offset(0f, -24.dp.toPx()))
            }
            checkFrame()
            rule.runOnIdle {
                assertTrue(list.isScrollInProgress)
                itemCount += 30
            }
            page.performTouchInput { cancel() }
            rule.mainClock.advanceTimeBy(32)
            val resized = thumb.fetchSemanticsNode().boundsInRoot
            assertTrue("Appending a page should shorten the visible thumb", resized.height < previousHeight)
            val grab = resized.center - page.fetchSemanticsNode().boundsInRoot.topLeft
            page.performTouchInput {
                down(grab)
                moveTo(Offset(grab.x, height - navigationHeight.dp.toPx() - 1f))
                up()
            }
            rule.mainClock.advanceTimeBy(32)
            rule.runOnIdle {
                assertEquals(itemCount, list.layoutInfo.totalItemsCount)
                assertFalse(list.canScrollForward)
            }
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    @Test fun scrollBarFollowsSlowForwardAndReverseDragsThroughMixedRows() {
        lateinit var list: LazyListState
        content {
            list = rememberLazyListState(initialFirstVisibleItemIndex = 12)
            Box(Modifier.size(240.dp, 280.dp).testTag("page")) {
                GlasmioListPage(state = list, contentPadding = PaddingValues(bottom = 32.dp)) {
                    items(26) { index -> Spacer(Modifier.height(if (index == 19) 260.dp else 44.dp)) }
                }
            }
        }
        val page = rule.onNodeWithTag("page")
        val thumb = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
        fun geometry() = thumb.fetchSemanticsNode().let {
            it.boundsInRoot to it.config[SemanticsProperties.ProgressBarRangeInfo].current
        }
        var previous = geometry()
        val step = with(rule.density) { 8.dp.roundToPx().toFloat() }
        val trackHeight = page.fetchSemanticsNode().boundsInRoot.height - with(rule.density) { 32.dp.toPx() }
        fun move(direction: Int) {
            page.performTouchInput { moveBy(Offset(0f, -direction * step), delayMillis = 32) }
            rule.mainClock.advanceTimeByFrame()
            val current = geometry()
            val motion = direction * (current.first.top - previous.first.top)
            val progressMotion = direction * (current.second - previous.second) * (trackHeight - current.first.height)
            // One pixel of tolerance covers rounding from fractional positions to layout coordinates.
            assertTrue("Thumb moved $motion px for a $step px scroll", motion in -1f..(step + 1f))
            assertTrue("Progress moved $progressMotion px for a $step px scroll", progressMotion in -1f..(step + 1f))
            previous = current
        }

        rule.mainClock.autoAdvance = false
        try {
            page.performTouchInput { down(center) }
            repeat(2) { move(1) }
            val checkpoint = previous
            val offset = rule.runOnIdle { list.firstVisibleItemScrollOffset }
            rule.runOnIdle { assertTrue(list.layoutInfo.visibleItemsInfo.none { it.index == 19 }) }
            repeat(8) { move(1) }
            rule.runOnIdle { assertTrue(list.layoutInfo.visibleItemsInfo.any { it.index == 19 }) }
            assertTrue(previous.first.top > checkpoint.first.top)
            repeat(8) { move(-1) }
            rule.runOnIdle {
                assertEquals(12, list.firstVisibleItemIndex)
                assertEquals(offset, list.firstVisibleItemScrollOffset)
            }
            assertEquals("Returning to the same content offset should restore the thumb position",
                checkpoint.first.top, previous.first.top, 1f)
            page.performTouchInput { cancel() }
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    @Test fun listAndPreferenceRowsUseInsetsForTheirHost() {
        var frame by mutableStateOf("bare")
        var preference by mutableStateOf(false)
        var withIcon by mutableStateOf(false)
        content {
            val row: @Composable () -> Unit = {
                val title: @Composable () -> Unit = { Text("Option", Modifier.testTag("option-title")) }
                val trailing: @Composable () -> Unit = { Box(Modifier.size(12.dp).testTag("option-trailing")) }
                val modifier = Modifier.testTag("option-row")
                if (preference) {
                    GlasmioPreferenceEntry(
                        modifier = modifier,
                        title = title,
                        icon = if (withIcon) { { SfIcon("gearshape", null) } } else null,
                        trailingContent = trailing,
                        showTopSeparator = false,
                    )
                } else {
                    GlasmioListRow(
                        modifier = modifier,
                        titleContent = title,
                        systemName = if (withIcon) "gearshape" else null,
                        trailing = trailing,
                        showTopSeparator = false,
                    )
                }
            }
            Box(Modifier.width(220.dp).testTag("option-host")) {
                when (frame) {
                    "grouped" -> GlasmioGroupedList(content = { row() })
                    "external" -> Box(Modifier.glasmioGroupedListBackground()) {
                        GlasmioGroupedList(framed = false) { row() }
                    }
                    "card" -> GlasmioCard { row() }
                    "swipe" -> GlasmioListSwipeActions(false, {}, actions = {}, content = row)
                    "sheet", "sheet-grouped" -> GlasmioBottomSheet(onDismissRequest = {}, fitContent = true) {
                        if (frame == "sheet-grouped") GlasmioGroupedList { row() } else row()
                    }
                    else -> row()
                }
            }
        }
        for (host in listOf("bare", "grouped", "external", "card", "swipe", "sheet", "sheet-grouped")) {
            for (isPreference in listOf(false, true)) {
                for (hasIcon in listOf(false, true)) {
                    rule.runOnIdle {
                        frame = host
                        preference = isPreference
                        withIcon = hasIcon
                    }
                    val rowBounds = rule.onNodeWithTag("option-row").fetchSemanticsNode().boundsInRoot
                    val titleLeft = rule.onNodeWithTag("option-title").fetchSemanticsNode().boundsInRoot.left
                    val trailingRight = rule.onNodeWithTag("option-trailing").fetchSemanticsNode().boundsInRoot.right
                    val inset = with(rule.density) {
                        16.dp.roundToPx() +
                            if (hasIcon) 30.dp.roundToPx() + 12.dp.roundToPx() else 0
                    }
                    val endInset = with(rule.density) { 16.dp.roundToPx() }
                    val case = "host=$host preference=$isPreference icon=$hasIcon"
                    assertEquals(case, inset.toFloat(), titleLeft - rowBounds.left, 1f)
                    assertEquals(case, endInset.toFloat(), rowBounds.right - trailingRight, 1f)
                    if (host == "bare") {
                        val hostBounds = rule.onNodeWithTag("option-host").fetchSemanticsNode().boundsInRoot
                        assertEquals(hostBounds.left, rowBounds.left, 1f)
                        assertEquals(hostBounds.right, rowBounds.right, 1f)
                    }
                }
            }
        }
    }

    @Test fun cardTitlesAndFootersAlignWithIconlessRows() {
        content {
            Column(Modifier.testTag("card-label-page").padding(horizontal = 16.dp)) {
                GlasmioCardTitle("Card title")
                GlasmioGroupedList {
                    GlasmioListRow("Iconless option", showTopSeparator = false)
                }
                GlasmioGroupedTableFooter("Card footer")
                GlasmioPreferenceGroupTitle("Preference title")
            }
        }
        val page = rule.onNodeWithTag("card-label-page").fetchSemanticsNode().boundsInRoot
        val row = rule.onNodeWithText("Iconless option", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(with(rule.density) { 36.dp.toPx() }, row.left - page.left, 0.5f)
        fun labelStyle(label: String): TextStyle {
            val node = rule.onNodeWithText(label, useUnmergedTree = true)
            assertEquals(row.left, node.fetchSemanticsNode().boundsInRoot.left, 0.5f)
            val textLayouts = mutableListOf<TextLayoutResult>()
            node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(textLayouts) }
            return textLayouts.single().layoutInput.style
        }
        for (label in listOf("Card title", "Preference title")) {
            val style = labelStyle(label)
            assertEquals(17.sp, style.fontSize)
            assertEquals(22.sp, style.lineHeight)
            assertEquals(FontWeight(590), style.fontWeight)
            assertEquals(defaultGlassColors(isDark = false).secondaryContent, style.color)
        }
        val footer = labelStyle("Card footer")
        assertEquals(13.sp, footer.fontSize)
        assertEquals(18.sp, footer.lineHeight)
        assertEquals(LineHeightStyle.Default, footer.lineHeightStyle)
        assertEquals(FontWeight.Normal, footer.fontWeight)
        assertEquals(0.4.sp, footer.letterSpacing)
        assertEquals(Color(0x993C3C43), footer.color)
    }

    @Test fun framedAndUnframedOptionAccessoriesUseTheirInsets() {
        content {
            Column {
                for (framed in listOf(true, false)) {
                    GlasmioGroupedList(Modifier.testTag("group-$framed"), framed = framed) {
                        GlasmioListRow("Plain-$framed")
                        GlasmioListRow("Title-$framed", systemName = "house", detail = "Value-$framed")
                        GlasmioListRow("Arrow-$framed", detail = "Arrow value-$framed", showDisclosure = true)
                        GlasmioListRow("Icon-$framed", trailing = {
                            SfIcon("checkmark", "Check-$framed", modifier = Modifier.testTag("check-$framed"))
                        })
                        GlasmioListRow("Switch-$framed", trailing = {
                            GlasmioSwitch(false, {}, Modifier.testTag("switch-$framed"))
                        })
                        GlasmioListRow("Disabled-$framed", enabled = false, trailing = {
                            GlasmioSwitch(true, {}, Modifier.testTag("disabled-row-switch-$framed"), enabled = false)
                        })
                        GlasmioListRow("Stepper-$framed", trailing = {
                            GlasmioStepper(0, {}, Modifier.testTag("stepper-$framed"))
                        })
                        GlasmioListRow("Pill-$framed", trailing = {
                            GlasmioListValuePill("Date", {}, Modifier.testTag("pill-$framed"))
                        })
                        GlasmioTextField("", {}, placeholder = "Field-$framed")
                    }
                }
            }
        }
        fun bounds(tag: String) = rule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        fun textBounds(value: String) = rule.onNodeWithText(value, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        with(rule.density) {
            for (framed in listOf(true, false)) {
                val group = bounds("group-$framed")
                assertEquals(20.dp.toPx(), textBounds("Plain-$framed").left - group.left, 0.5f)
                assertEquals(60.dp.toPx(), textBounds("Title-$framed").left - group.left, 0.5f)
                assertEquals(20.dp.toPx(), group.right - textBounds("Value-$framed").right, 0.5f)
                assertEquals(12.dp.toPx(), group.right - 30.dp.toPx() - textBounds("Arrow value-$framed").right, 0.5f)
                assertEquals(22.dp.toPx(), group.right - bounds("check-$framed").right, 0.5f)
                assertEquals(18.dp.toPx(), group.right - bounds("switch-$framed").right, 0.5f)
                assertEquals(18.dp.toPx(), group.right - bounds("disabled-row-switch-$framed").right, 0.5f)
                assertEquals(18.dp.toPx(), group.right - bounds("stepper-$framed").right, 0.5f)
                assertEquals(18.dp.toPx(), group.right - bounds("pill-$framed").right, 0.5f)
                assertEquals(20.dp.toPx(), textBounds("Field-$framed").left - group.left, 0.5f)
            }
        }
    }

    @Test fun optionAdjustmentSitsBelowLabelsWithCardInsets() {
        content {
            GlasmioGroupedList(Modifier.testTag("adjustment-card")) {
                GlasmioListRow(
                    title = "Adjustment title",
                    subtitle = "Adjustment subtitle",
                    systemName = "house",
                    adjustment = {
                        GlasmioSlider(0.5f, {}, Modifier.fillMaxWidth().testTag("row-adjustment"))
                    },
                )
            }
        }
        val card = rule.onNodeWithTag("adjustment-card").fetchSemanticsNode().boundsInRoot
        val title = rule.onNodeWithText("Adjustment title", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val subtitle = rule.onNodeWithText("Adjustment subtitle", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val slider = rule.onNodeWithTag("row-adjustment", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        with(rule.density) {
            assertEquals(60.dp.toPx(), title.left - card.left, 0.5f)
            assertEquals(title.left, subtitle.left, 0.5f)
            assertEquals(20.dp.toPx(), slider.left - card.left, 0.5f)
            assertEquals(20.dp.toPx(), card.right - slider.right, 0.5f)
            assertEquals(12.dp.toPx(), card.bottom - slider.bottom, 0.5f)
            assertEquals(12.dp.toPx(), title.top - card.top, 0.5f)
            assertTrue(slider.top >= subtitle.bottom)
        }
    }

    @Test fun darkSwipeRowUsesCardColorAndLeavesItsCornersTransparent() {
        val pageColor = 0xFF141824.toInt()
        content {
            GlasmioTheme(isDark = true) {
                Box(Modifier.width(220.dp).background(Color(pageColor)).testTag("swipe-page")) {
                    GlasmioListSwipeActions(false, {}, actions = {}) {
                        Spacer(Modifier.height(52.dp))
                    }
                }
            }
        }
        val bitmap = rule.onNodeWithTag("swipe-page").captureToImage().asAndroidBitmap()
        assertEquals(0xFF1C1C1E.toInt(), bitmap.getPixel(bitmap.width / 2, bitmap.height / 2))
        assertEquals(pageColor, bitmap.getPixel(1, 1))
    }

    @Test fun optionAccessoriesKeepTwelveDpBeforeDisclosureSlot() {
        content {
            GlasmioGroupedList(Modifier.width(300.dp).testTag("accessory-group")) {
                GlasmioListRow("Detail row", detail = "Detail value", showDisclosure = true)
                GlasmioListRow("Trailing row", trailing = { Text("Trailing value") }, showDisclosure = true)
                GlasmioListRow("Icon row", detail = "Icon detail", showDisclosure = true, trailing = {
                    SfIcon("star", "Star", modifier = Modifier.testTag("accessory-star"), size = 22.dp)
                })
            }
        }
        val group = rule.onNodeWithTag("accessory-group").fetchSemanticsNode().boundsInRoot
        fun textBounds(value: String) = rule.onNodeWithText(value, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val star = rule.onNodeWithTag("accessory-star", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        with(rule.density) {
            val arrowStart = group.right - 30.dp.toPx()
            assertEquals(12.dp.toPx(), arrowStart - textBounds("Detail value").right, 0.5f)
            assertEquals(12.dp.toPx(), arrowStart - textBounds("Trailing value").right, 0.5f)
            assertEquals(12.dp.toPx(), arrowStart - star.right, 0.5f)
            assertEquals(12.dp.toPx(), star.left - textBounds("Icon detail").right, 0.5f)
        }
    }

    @Test fun swipeRowUsesTheSameInsetsAsAFramedGroup() {
        content {
            Column(Modifier.width(300.dp)) {
                GlasmioGroupedList {
                    GlasmioListRow("Reference", modifier = Modifier.testTag("reference-option"),
                        subtitle = "Subtitle", detail = "Reference detail", showDisclosure = true)
                }
                GlasmioListSwipeActions(revealed = false, onRevealedChange = {}, actions = {}) {
                    GlasmioListRow("Swipe", modifier = Modifier.testTag("swipe-option"),
                        subtitle = "Subtitle", detail = "Swipe detail", showDisclosure = true)
                }
            }
        }
        val reference = rule.onNodeWithTag("reference-option").fetchSemanticsNode().boundsInRoot
        val swipe = rule.onNodeWithTag("swipe-option").fetchSemanticsNode().boundsInRoot
        val referenceTitle = rule.onNodeWithText("Reference", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val swipeTitle = rule.onNodeWithText("Swipe", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val referenceDetail = rule.onNodeWithText("Reference detail", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val swipeDetail = rule.onNodeWithText("Swipe detail", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(referenceTitle.left - reference.left, swipeTitle.left - swipe.left, 0.5f)
        assertEquals(reference.right - referenceDetail.right, swipe.right - swipeDetail.right, 0.5f)
    }

    @Test fun disclosureGlyphKeepsItsPositionForDifferentRowContents() {
        content {
            GlasmioGroupedList(Modifier.width(300.dp)) {
                GlasmioListRow("First", showTopSeparator = false)
                GlasmioListRow("Title", modifier = Modifier.testTag("disclosure-subtitle"),
                    subtitle = "Subtitle", detail = "Detail", systemName = "house",
                    trailing = { SfIcon("star", null, size = 22.dp) }, showDisclosure = true)
                GlasmioListRow("A long row title stays inside its layout and truncates cleanly",
                    modifier = Modifier.testTag("disclosure-long"), onClick = {})
                GlasmioListRow("Liquid Glass", modifier = Modifier.testTag("disclosure-settings"),
                    trailing = { Text("Default") }, showDisclosure = true, onClick = {})
                GlasmioListRow("Last")
            }
        }
        val images = listOf("disclosure-subtitle", "disclosure-long", "disclosure-settings").map {
            rule.onNodeWithTag(it).captureToImage().toPixelMap()
        }
        with(rule.density) {
            val start = 42.dp.roundToPx()
            val end = 20.dp.roundToPx()
            val halfHeight = 10.dp.roundToPx()
            val reference = images.first()
            val background = reference[reference.width - 8.dp.roundToPx(), reference.height / 2]
            var contrast = 0f
            var difference = 0f
            var samples = 0
            for (x in end..start) for (y in -halfHeight..halfHeight) {
                val expected = reference[reference.width - x, reference.height / 2 + y]
                contrast += kotlin.math.abs(expected.red - background.red)
                for (other in images.drop(1)) {
                    val actual = other[other.width - x, other.height / 2 + y]
                    difference += kotlin.math.abs(actual.red - expected.red)
                    samples++
                }
            }
            assertTrue("The comparison must include the disclosure glyph", contrast > 1f)
            assertTrue("Disclosure glyphs must render at the same horizontal position", difference / samples < 0.02f)
        }
    }

    @Test fun disclosureRowWrapsItsWholeSubtitleAndKeepsCompactRowsAtTheirUsualHeight() {
        val description = "重启系统设置、系统界面、小米蓝牙和设备互联，需要 Root 权限"
        var clicks = 0
        content {
            GlasmioGroupedList(Modifier.width(220.dp)) {
                GlasmioListRow("Title", modifier = Modifier.testTag("plain-row"))
                GlasmioListRow("Title", modifier = Modifier.testTag("short-row"), subtitle = "Details")
                GlasmioListRow("重启作用域", modifier = Modifier.testTag("wrap-row"),
                    subtitle = description, onClick = { clicks++ })
            }
        }
        rule.onNodeWithTag("plain-row").assertHeightIsEqualTo(52.dp)
        rule.onNodeWithTag("short-row").assertHeightIsEqualTo(68.dp)
        val row = rule.onNodeWithTag("wrap-row")
        val subtitle = rule.onNodeWithText(description, useUnmergedTree = true)
        val layouts = mutableListOf<TextLayoutResult>()
        subtitle.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        assertTrue(layout.lineCount > 1)
        assertFalse(layout.hasVisualOverflow)
        assertEquals(description.length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
        val bounds = row.fetchSemanticsNode().boundsInRoot
        assertTrue(bounds.height > with(rule.density) { 68.dp.toPx() })
        assertTrue(subtitle.fetchSemanticsNode().boundsInRoot.bottom < bounds.bottom)
        row.performTouchInput { click(bottomCenter - Offset(0f, 2f)) }
        rule.runOnIdle { assertEquals(1, clicks) }
    }

    @Test fun reversedColumnScrollBarUsesTheRtlEdgeAndDisappearsWhenContentFits() {
        var longContent by mutableStateOf(true)
        lateinit var column: androidx.compose.foundation.ScrollState
        content {
            column = rememberScrollState()
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Box(Modifier.size(220.dp, 180.dp).testTag("column-viewport")) {
                    Column(Modifier.verticalScroll(column, reverseScrolling = true)) {
                        Spacer(Modifier.height(if (longContent) 900.dp else 120.dp))
                    }
                    GlasmioVerticalScrollBar(column, Modifier.align(Alignment.CenterEnd), reverseScrolling = true)
                }
            }
        }
        val thumb = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
        val bounds = rule.onNodeWithTag("column-viewport").fetchSemanticsNode().boundsInRoot
        assertEquals(bounds.left, thumb.fetchSemanticsNode().boundsInRoot.left, 1f)
        thumb.performSemanticsAction(SemanticsActions.SetProgress) { it(.25f) }
        rule.runOnIdle { assertEquals(column.maxValue * .75f, column.value.toFloat(), 1f) }
        val position = thumb.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current
        assertEquals(.25f, position, .001f)
        rule.runOnIdle { longContent = false }
        thumb.assertDoesNotExist()
    }

    private fun SemanticsNodeInteraction.seekAndCheckProgress(vararg targets: Float) {
        for (target in targets) {
            performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(target)) }
            val actual = fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current
            assertEquals("Progress after seeking to $target", target, actual, .002f)
        }
    }

    @Test fun scrollBarTracksScrollingWithinASingleTallStickyHeader() {
        lateinit var list: LazyListState
        content {
            list = rememberLazyListState()
            GlasmioListPage(modifier = Modifier.size(240.dp, 200.dp), state = list) {
                stickyHeader { _ -> Spacer(Modifier.fillMaxWidth().height(480.dp).testTag("tall-sticky")) }
                items(8) { Spacer(Modifier.height(48.dp)) }
                stickyHeader { _ -> Spacer(Modifier.height(480.dp)) }
            }
        }
        val thumb = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
        fun atOffset(offset: Int): Pair<Float, Float> {
            rule.runOnIdle { list.requestScrollToItem(0, offset) }
            rule.runOnIdle {
                assertEquals(offset, list.firstVisibleItemScrollOffset)
                assertTrue(list.layoutInfo.visibleItemsInfo.all { it.index == 0 })
            }
            return thumb.fetchSemanticsNode().let {
                it.boundsInRoot.top to it.config[SemanticsProperties.ProgressBarRangeInfo].current
            }
        }
        val step = with(rule.density) { 64.dp.roundToPx() }
        val first = atOffset(step)
        val pinnedTop = rule.onNodeWithTag("tall-sticky").fetchSemanticsNode().boundsInRoot.top
        val second = atOffset(step * 2)
        assertEquals(pinnedTop, rule.onNodeWithTag("tall-sticky").fetchSemanticsNode().boundsInRoot.top, 0f)
        assertTrue(second.first > first.first && second.second > first.second)
        assertEquals(first, atOffset(step))
        thumb.performSemanticsAction(SemanticsActions.SetProgress) { it(1f) }
        rule.runOnIdle { assertFalse(list.canScrollForward) }
    }

    @Test fun scrollBarSeeksThroughReversedListWithTallLastItemAndPadding() {
        lateinit var list: LazyListState
        content {
            list = rememberLazyListState()
            Box(Modifier.size(260.dp, 196.dp)) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = list,
                    reverseLayout = true,
                    contentPadding = PaddingValues(top = 35.dp, bottom = 11.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(24) { Spacer(Modifier.height(if (it % 3 == 0) 89.dp else 35.dp)) }
                    item { Spacer(Modifier.height(430.dp)) }
                }
                GlasmioVerticalScrollBar(list, Modifier.align(Alignment.CenterEnd))
            }
        }
        val thumb = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
        assertEquals(1f, thumb.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current, 0f)
        thumb.seekAndCheckProgress(.62f, .98f, .012f)
        rule.runOnIdle {
            assertEquals(list.layoutInfo.totalItemsCount - 1, list.firstVisibleItemIndex)
            assertTrue(list.firstVisibleItemScrollOffset > 0 && list.canScrollForward)
        }
        thumb.performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        rule.runOnIdle {
            assertFalse(list.canScrollForward)
            val info = list.layoutInfo
            val last = info.visibleItemsInfo.single { it.index == info.totalItemsCount - 1 }
            assertTrue(last.size > info.viewportSize.height)
            assertEquals(info.viewportEndOffset - info.afterContentPadding, last.offset + last.size)
        }
        thumb.performSemanticsAction(SemanticsActions.SetProgress) { it(1f) }
        rule.runOnIdle {
            assertFalse(list.canScrollBackward)
            assertEquals(0, list.firstVisibleItemIndex)
            assertEquals(0, list.firstVisibleItemScrollOffset)
        }
    }

    @Test fun scrollBarSeeksAdaptiveGridWithFullSpanRows() {
        lateinit var grid: LazyGridState
        content {
            grid = rememberLazyGridState()
            Box(Modifier.size(260.dp, 196.dp)) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(72.dp),
                    state = grid,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 19.dp, bottom = 31.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    items(
                        count = 96,
                        span = { GridItemSpan(if (it % 9 == 0) maxLineSpan else 1) },
                    ) { Spacer(Modifier.height(if (it % 9 == 0) 33.dp else 56.dp)) }
                }
                GlasmioVerticalScrollBar(grid, Modifier.align(Alignment.CenterEnd))
            }
        }
        rule.runOnIdle {
            val info = grid.layoutInfo
            assertTrue(info.maxSpan >= 2)
            assertEquals(info.maxSpan, info.visibleItemsInfo.first { it.index == 0 }.span)
        }
        val thumb = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
        thumb.seekAndCheckProgress(.97f, .025f, .55f)
        rule.runOnIdle {
            assertTrue(grid.firstVisibleItemIndex in 25..75)
            assertTrue(grid.canScrollForward && grid.canScrollBackward)
        }
        thumb.performSemanticsAction(SemanticsActions.SetProgress) { it(1f) }
        rule.runOnIdle {
            assertFalse(grid.canScrollForward)
            val info = grid.layoutInfo
            assertTrue(info.visibleItemsInfo.any { it.index == info.totalItemsCount - 1 })
            val trailingEdge = info.visibleItemsInfo.maxOf { it.offset.y + it.size.height }
            assertEquals(info.viewportEndOffset - info.afterContentPadding, trailingEdge)
        }
        thumb.performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        rule.runOnIdle {
            assertFalse(grid.canScrollBackward)
            assertEquals(0, grid.firstVisibleItemIndex)
            assertEquals(0, grid.firstVisibleItemScrollOffset)
        }
    }

    @Test fun nestedCardSeparatorUsesTheFramedGroupInset() {
        content {
            Column {
                for (framed in listOf(true, false)) {
                    GlasmioGroupedList(Modifier.width(220.dp).testTag("nested-group-$framed"), framed = framed) {
                        GlasmioCard(Modifier.fillMaxWidth().height(52.dp)) {}
                        GlasmioCard(Modifier.fillMaxWidth().height(52.dp).testTag("nested-card-$framed")) {}
                    }
                }
            }
        }
        fun contrastAt(framed: Boolean, distanceFromEnd: Dp): Float {
            val group = rule.onNodeWithTag("nested-group-$framed")
            val groupBounds = group.fetchSemanticsNode().boundsInRoot
            val cardBounds = rule.onNodeWithTag("nested-card-$framed").fetchSemanticsNode().boundsInRoot
            val pixels = group.captureToImage().toPixelMap()
            val x = pixels.width - with(rule.density) { distanceFromEnd.roundToPx() }
            val y = (cardBounds.top - groupBounds.top).toInt()
            val reference = pixels[x, (y + with(rule.density) { 4.dp.roundToPx() }).coerceAtMost(pixels.height - 1)]
            return (-2..2).maxOf { delta ->
                val actual = pixels[x, (y + delta).coerceIn(0, pixels.height - 1)]
                (kotlin.math.abs(actual.red - reference.red) + kotlin.math.abs(actual.green - reference.green) +
                    kotlin.math.abs(actual.blue - reference.blue)) / 3f
            }
        }
        assertTrue(contrastAt(true, 18.dp) < 0.01f)
        assertTrue(contrastAt(true, 24.dp) > 0.02f)
        assertTrue(contrastAt(false, 18.dp) < 0.01f)
        assertTrue(contrastAt(false, 24.dp) > 0.02f)
    }

    @Test fun groupedPreferenceSeparatorIsVisibleAndKeepsTheOuterGutterClear() {
        var secondEnabled by mutableStateOf(true)
        content {
            GlasmioGroupedList(Modifier.testTag("preference-separator-group")) {
                GlasmioPreferenceEntry(title = { Text("First preference") })
                GlasmioPreferenceEntry(
                    title = { Text("Second preference") },
                    modifier = Modifier.testTag("second-preference"),
                    isEnabled = secondEnabled,
                    showTopSeparator = true,
                )
            }
        }
        val groupNode = rule.onNodeWithTag("preference-separator-group")
        val groupBounds = groupNode.fetchSemanticsNode().boundsInRoot
        val secondBounds = rule.onNodeWithTag("second-preference").fetchSemanticsNode().boundsInRoot
        val pixels = groupNode.captureToImage().toPixelMap()
        val y = ((secondBounds.top - groupBounds.top) * pixels.height / groupBounds.height).toInt()
        val sampleOffset = with(rule.density) { 4.dp.roundToPx() }
        fun contrastAt(x: Int): Float {
            val reference = pixels[x, (y + sampleOffset).coerceAtMost(pixels.height - 1)]
            return (-2..2).maxOf { delta ->
                val actual = pixels[x, (y + delta).coerceIn(0, pixels.height - 1)]
                (kotlin.math.abs(actual.red - reference.red) +
                    kotlin.math.abs(actual.green - reference.green) +
                    kotlin.math.abs(actual.blue - reference.blue)) / 3f
            }
        }
        assertTrue("The row boundary must contain a visible separator", contrastAt((pixels.width * 0.8f).toInt()) > 0.02f)
        val gutterX = with(rule.density) { 8.dp.roundToPx() }
        assertTrue("The separator must not extend through the outer gutter", contrastAt(gutterX) < 0.01f)
        rule.runOnIdle { secondEnabled = false }
        val disabledPixels = groupNode.captureToImage().toPixelMap()
        val dividerX = (pixels.width * 0.8f).toInt()
        for (delta in -1..1) {
            val row = (y + delta).coerceIn(0, pixels.height - 1)
            val before = pixels[dividerX, row]
            val after = disabledPixels[dividerX, row]
            assertEquals("Disabling content cannot fade a structural separator", before.red, after.red, 0.01f)
            assertEquals(before.green, after.green, 0.01f)
            assertEquals(before.blue, after.blue, 0.01f)
        }
    }

    @Test fun popUpButtonSelectsOnceAndKeepsTheSelectionAfterDismissal() {
        var commits = 0
        content {
            var selected by remember { mutableStateOf("Default") }
            GlasmioPopUpButton(selected, listOf("Default", "Recent"), {
                selected = it
                commits++
            }, { it })
        }
        rule.onNodeWithText("Default").performSemanticsAction(SemanticsActions.OnClick) { it() }
        val popupRow = hasAnyAncestor(isPopup()) and hasClickAction()
        rule.onNode(popupRow and hasText("Default")).assertIsSelected()
        rule.onNode(popupRow and hasText("Recent")).assertIsNotSelected()
        rule.onNodeWithText("Recent").assertIsDisplayed().performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithText("Default").fetchSemanticsNodes().isEmpty() }
        rule.runOnIdle { assertEquals(1, commits) }
        rule.onNodeWithText("Recent").assertIsDisplayed().performSemanticsAction(SemanticsActions.OnClick) { it() }
        rule.onNodeWithText("Default").assertIsDisplayed()
        pressSystemBack(rule)
        rule.waitUntil(10_000) { rule.onAllNodesWithText("Default").fetchSemanticsNodes().isEmpty() }
        rule.onNodeWithText("Recent").assertIsDisplayed()
        rule.runOnIdle { assertEquals(1, commits) }
    }

    @Test fun cascadingMenuAlignsMixedRowsAndExposesOnlyExplicitSelection() {
        var iconComposed = false
        val oldItem = GlasmioCascadingMenuItem("Name") {
            SideEffect { iconComposed = true }
            Box(Modifier.size(18.dp))
        }
        val name = oldItem.copy(checked = true).copy(title = "By name")
        val rows = mutableStateListOf(GlasmioCascadingMenuItem("By name"), GlasmioCascadingMenuItem("Cancel"))
        content {
            GlasmioCascadingMenu(
                anchorBounds = androidx.compose.ui.geometry.Rect(80f, 120f, 144f, 184f),
                items = rows,
                title = "Sort", expandedDescription = "Expanded", collapsedDescription = "Collapsed",
                onDismiss = {},
            )
        }
        rule.onNodeWithText("By name").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
        rule.runOnIdle {
            rows[0] = name.copy(icon = null)
            rows.add(1, GlasmioCascadingMenuItem("By date", checked = false))
        }
        rule.onNodeWithText("By name").assertIsSelected()
        rule.onNodeWithText("By date").assertIsNotSelected()
        rule.onNodeWithText("Cancel").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
        fun titleLeft(title: String) = rule.onNodeWithText(title, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.left
        assertEquals(titleLeft("By name"), titleLeft("By date"), 1f)
        assertEquals(titleLeft("By name"), titleLeft("Cancel"), 1f)
        rule.runOnIdle { rows[0] = name }
        val iconAndGap = with(rule.density) { (20.dp.roundToPx() + 12.dp.roundToPx()).toFloat() }
        assertEquals(iconAndGap, titleLeft("By name") - titleLeft("By date"), 1f)
        assertEquals(titleLeft("By date"), titleLeft("Cancel"), 1f)
        rule.runOnIdle { assertTrue(iconComposed) }
    }

    @Test fun cascadingMenuMovesOneTriggerThroughOpenAndClose() {
        var iconMounts = 0
        var nameSelections = 0
        val assets = rule.activity.assets
        val typography = if ("glasmio_symbols.ttf" in assets.list("").orEmpty()) {
            sampleTypography(NativeFont.Builder(assets, "glasmio_symbols.ttf").build(), null)
        } else null
        lateinit var resolver: FontFamily.Resolver
        val sortBy = GlasmioCascadingMenuItem(
            title = "Sort By",
            children = listOf(
                GlasmioCascadingMenuItem("Name", onClick = { nameSelections++ }),
                GlasmioCascadingMenuItem("Recent"),
            ),
            icon = {
                DisposableEffect(Unit) {
                    iconMounts++
                    onDispose { }
                }
                Box(Modifier.size(20.dp))
            },
        )
        content {
            resolver = LocalFontFamilyResolver.current
            GlasmioTheme(
                typography = typography ?: MaterialTheme.typography,
                appearance = GlassAppearance(reduceTransparency = true),
            ) {
                val anchor = with(LocalDensity.current) {
                    androidx.compose.ui.geometry.Rect(80.dp.toPx(), 120.dp.toPx(), 144.dp.toPx(), 184.dp.toPx())
                }
                GlasmioCascadingMenu(
                    anchorBounds = anchor,
                    headerActions = listOf(GlasmioCascadingMenuItem("First")),
                    items = listOf(sortBy, GlasmioCascadingMenuItem("Favorite", systemName = "heart")),
                    title = "Options", expandedDescription = "Expanded", collapsedDescription = "Collapsed",
                    onDismiss = {},
                )
            }
        }
        fun titleLeft(label: String) = rule.onNodeWithText(label, useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot.left
        val triggerTitle = rule.onNodeWithText("Sort By", useUnmergedTree = true)
        val originalTitleId = triggerTitle.fetchSemanticsNode().id
        fun titleTop() = triggerTitle.fetchSemanticsNode().boundsInRoot.top
        val transitions = mutableListOf<List<TextLayoutResult>>()
        fun titleLayout(label: String): TextLayoutResult {
            val layouts = mutableListOf<TextLayoutResult>()
            rule.onNodeWithText(label, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            return layouts.single()
        }
        fun triggerLayout(): TextLayoutResult {
            val result = titleLayout("Sort By")
            assertEquals(originalTitleId, triggerTitle.fetchSemanticsNode().id)
            return result
        }
        fun toggleSubmenuAndCheckMotion(opening: Boolean) {
            val startTop = titleTop()
            val animatedTops = mutableListOf<Float>()
            val before = triggerLayout()
            val frames = mutableListOf(before)
            rule.mainClock.autoAdvance = false
            try {
                rule.onNode(hasText("Sort By") and hasClickAction()).performClick()
                rule.mainClock.advanceTimeByFrame()
                val first = triggerLayout()
                if (opening) {
                    rule.onNode(
                        SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Expanded"),
                        useUnmergedTree = true,
                    ).assertExists()
                    assertEquals(before.layoutInput.style, first.layoutInput.style)
                    assertEquals(before.getLineRight(0), first.getLineRight(0), 0.01f)
                }
                frames += first
                repeat(26) { index ->
                    rule.mainClock.advanceTimeByFrame()
                    if (index >= 12) rule.mainClock.advanceTimeByFrame()
                    if (index < 6) animatedTops += titleTop()
                    frames += triggerLayout()
                }
            } finally {
                rule.mainClock.autoAdvance = true
            }
            frames += triggerLayout()
            transitions += frames
            val endTop = titleTop()
            val headingRange = (minOf(startTop, endTop) - 2f)..(maxOf(startTop, endTop) + 2f)
            animatedTops.forEach { top ->
                assertTrue("Submenu heading must stay between $startTop and $endTop, was $top", top in headingRange)
            }
        }

        val iconAndGap = with(rule.density) { (20.dp.roundToPx() + 12.dp.roundToPx()).toFloat() }
        assertEquals(titleLeft("Favorite"), titleLeft("Sort By"), 1f)
        val ordinaryTitleStyle = titleLayout("Favorite").layoutInput.style
        val header = titleLayout("First")
        assertEquals(FontWeight.Normal, header.layoutInput.style.fontWeight)
        assertEquals(FontWeight.Normal, ordinaryTitleStyle.fontWeight)
        assertEquals(ordinaryTitleStyle, triggerLayout().layoutInput.style)
        toggleSubmenuAndCheckMotion(opening = true)
        rule.onNodeWithText("Name").assertIsDisplayed()
        assertEquals(iconAndGap, titleLeft("Sort By") - titleLeft("Name"), 1f)
        assertEquals(titleLeft("Name"), titleLeft("Recent"), 1f)
        toggleSubmenuAndCheckMotion(opening = false)
        rule.onNodeWithText("Name").assertDoesNotExist()
        assertEquals(ordinaryTitleStyle, triggerLayout().layoutInput.style)
        toggleSubmenuAndCheckMotion(opening = true)
        rule.onNodeWithText("Name").assertIsDisplayed()
        rule.onNodeWithText("Name").assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnLongClick))
        val trigger = rule.onNode(hasText("Sort By") and hasClickAction())
        repeat(2) {
            trigger.assert(SemanticsMatcher.keyIsDefined(SemanticsActions.OnLongClick))
                .performTouchInput {
                    down(center)
                    move(delayMillis = viewConfiguration.longPressTimeoutMillis + 100)
                }
            try {
                rule.onNodeWithText("Name").assertDoesNotExist()
            } finally {
                trigger.performTouchInput { up() }
            }
            trigger.performTouchInput { longClick() }
            rule.onNodeWithText("Name").assertIsDisplayed()
        }
        rule.mainClock.autoAdvance = false
        try {
            trigger.performClick()
            val name = rule.onNodeWithText("Name")
            // Down lands on the old heading after most of the close animation has run.
            rule.mainClock.advanceTimeBy(600)
            name.assertExists()
            var longPressTimeout = 0L
            trigger.performTouchInput {
                longPressTimeout = viewConfiguration.longPressTimeoutMillis
                down(center)
            }
            try {
                // The parent gets its row back while the same finger is still down.
                rule.mainClock.advanceTimeBy(176)
                name.assertDoesNotExist()
                rule.mainClock.advanceTimeBy(longPressTimeout + 640)
                name.assertIsDisplayed()
            } finally {
                trigger.performTouchInput { up() }
            }
            rule.mainClock.advanceTimeBy(800)
            name.assertIsDisplayed()
        } finally {
            rule.mainClock.autoAdvance = true
        }
        rule.runOnIdle { assertEquals(1, iconMounts) }
        fun nativeWeightAndAdvance(frame: TextLayoutResult): Pair<Float, Float> {
            val style = frame.layoutInput.style
            val paint = android.graphics.Paint().apply {
                typeface = resolver.resolve(style.fontFamily, requireNotNull(style.fontWeight), FontStyle.Normal)
                    .value as Typeface
                textSize = 64f
                isSubpixelText = true
                isLinearText = true
            }
            val text = frame.layoutInput.text.text
            val glyphs = TextRunShaper.shapeTextRun(text, 0, text.length, 0, text.length, 0f, 0f, false, paint)
            val font = glyphs.getFont(0)
            val axes = font.axes.orEmpty().associate { it.tag to it.styleValue }
            if (typography != null && style.fontFamily !is FontListFontFamily) {
                assertEquals(17f, requireNotNull(axes["opsz"]), 0.001f)
            }
            return (axes["wght"] ?: font.style.weight.toFloat()) to glyphs.advance
        }
        val shapedTransitions = rule.runOnIdle {
            if (typography != null) assertEquals(400f, nativeWeightAndAdvance(header).first, 0.01f)
            transitions.map { frames -> frames.map(::nativeWeightAndAdvance) }
        }
        val weights = shapedTransitions.map { frames -> frames.map { it.first } }
        val regularWeight = weights.first().first()
        val expandedWeight = weights.first().last()
        if (typography != null) {
            val opening = shapedTransitions.first()
            assertEquals(600f, opening.last().first, 0.01f)
            val regularAdvance = opening.first().second
            val expandedAdvance = opening.last().second
            assertTrue(opening.any { (_, advance) -> advance > regularAdvance && advance < expandedAdvance })
        }
        weights.forEachIndexed { index, motion ->
            val opening = index != 1
            assertEquals(if (opening) regularWeight else expandedWeight, motion.first(), 0.01f)
            assertEquals(if (opening) expandedWeight else regularWeight, motion.last(), 0.01f)
            if (regularWeight == expandedWeight) {
                assertTrue(motion.all { it == regularWeight })
            } else {
                assertEquals(400f, regularWeight, 0.01f)
                assertEquals(600f, expandedWeight, 0.01f)
                assertTrue(motion.any { it > regularWeight + 1f && it < expandedWeight - 1f })
            }
            val maximumStep = (expandedWeight - regularWeight) * 0.25f
            motion.zipWithNext().forEach { (before, after) ->
                val step = if (opening) after - before else before - after
                assertTrue("Unexpected font weight step: $before to $after", step in -0.05f..maximumStep)
            }
        }
        transitions.flatten().forEach { frame ->
            assertEquals(ordinaryTitleStyle.letterSpacing, frame.layoutInput.style.letterSpacing)
            assertEquals(TextMotion.Animated, frame.layoutInput.style.textMotion)
        }
        val name = rule.onNodeWithText("Name")
        val headingCenter = trigger.fetchSemanticsNode().boundsInRoot.center
        val nameCenter = name.fetchSemanticsNode().boundsInRoot.center
        name.performTouchInput {
            down(center)
            moveBy(headingCenter - nameCenter)
        }
        try {
            rule.mainClock.advanceTimeBy(600)
            name.assertDoesNotExist()
        } finally {
            trigger.performTouchInput { up() }
        }
        name.assertDoesNotExist()
        trigger.assertIsDisplayed()

        val collapsedCenter = trigger.fetchSemanticsNode().boundsInRoot.center
        trigger.performTouchInput {
            down(center)
            move(delayMillis = viewConfiguration.longPressTimeoutMillis + 100)
        }
        try {
            rule.mainClock.advanceTimeBy(800)
            val expandedNameCenter = name.assertIsDisplayed().fetchSemanticsNode().boundsInRoot.center
            trigger.performTouchInput { moveBy(expandedNameCenter - collapsedCenter) }
        } finally {
            trigger.performTouchInput { up() }
        }
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Sort By").fetchSemanticsNodes().isEmpty() }
        rule.runOnIdle { assertEquals(1, nameSelections) }
    }

    @Test fun cascadingMenuKeepsTheButtonsDragThroughBothDisclosureDirections() {
        val anchor = GlasmioMenuAnchorState()
        var open by mutableStateOf(false)
        var selected = 0
        val items = listOf(
            GlasmioCascadingMenuItem("Sort By", children = listOf(
                GlasmioCascadingMenuItem("Name", children = listOf(GlasmioCascadingMenuItem("Ascending"))),
            )),
            GlasmioCascadingMenuItem("Favorite", onClick = { selected++ }),
        )
        content {
            GlasmioButton(
                onClick = { open = true },
                modifier = Modifier.testTag("cascading-drag-button")
                    .glasmioMenuAnchor(anchor, onOpenMenu = { open = true }),
            ) { Text("Open options") }
            if (open) {
                GlasmioCascadingMenu(
                    anchorBounds = anchor.bounds, menuAnchorState = anchor, items = items,
                    title = "Options", expandedDescription = "Expanded", collapsedDescription = "Collapsed",
                    onDismiss = { open = false },
                )
            }
        }
        fun SemanticsNodeInteraction.screenCenter(): Offset {
            val node = fetchSemanticsNode()
            return node.positionOnScreen + (node.boundsInRoot.center - node.positionInRoot)
        }
        val button = rule.onNodeWithTag("cascading-drag-button")
        val heading = rule.onNodeWithText("Sort By")
        val child = rule.onNodeWithText("Name")
        var finger = button.screenCenter()
        fun slideTo(target: SemanticsNodeInteraction) {
            val next = target.screenCenter()
            button.performTouchInput { moveBy(next - finger) }
            finger = next
        }
        button.performTouchInput {
            down(center)
            move(delayMillis = viewConfiguration.longPressTimeoutMillis + 100)
        }
        try {
            heading.assertIsDisplayed()
            slideTo(heading)
            rule.mainClock.advanceTimeBy(900)
            child.assertIsDisplayed()
            slideTo(child)
            slideTo(heading)
            rule.mainClock.advanceTimeBy(900)
            child.assertDoesNotExist()
            slideTo(rule.onNodeWithText("Favorite"))
        } finally {
            button.performTouchInput { up() }
        }
        rule.waitUntil(5_000) { !open }
        rule.runOnIdle { assertEquals(1, selected) }

        button.performClick()
        heading.performClick()
        child.performClick()
        rule.onNodeWithText("Ascending").assertIsDisplayed()
        rule.onNode(androidx.compose.ui.test.isPopup()).performTouchInput { click(Offset(2f, 2f)) }
        rule.waitUntil(5_000) { !open }
        heading.assertDoesNotExist()
        rule.runOnIdle { assertEquals(1, selected) }
    }

    @Test fun openSubmenuFollowsLiveEntriesAndReleasesItsParentWhenRemoved() {
        val first = GlasmioCascadingMenuItem("First", children = listOf(GlasmioCascadingMenuItem("First child")))
        val second = GlasmioCascadingMenuItem("Second", children = listOf(GlasmioCascadingMenuItem("Second child")))
        val items = mutableStateListOf(first, second)
        var executions = 0
        var expectedHeaderFontSize = TextUnit.Unspecified
        content {
            expectedHeaderFontSize = IosTypography.footnote.fontSize
            GlasmioCascadingMenu(
                anchorBounds = androidx.compose.ui.geometry.Rect(80f, 120f, 144f, 184f),
                items = items,
                headerActions = listOf(
                    GlasmioCascadingMenuItem("Sort by release", systemName = "arrowshape.left", checked = true),
                    GlasmioCascadingMenuItem("Filter"),
                ),
                title = "Edit", expandedDescription = "Expanded", collapsedDescription = "Collapsed",
                onDismiss = {},
            )
        }
        val layouts = mutableListOf<TextLayoutResult>()
        rule.onNodeWithText("Sort by release", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val label = layouts.single()
        assertEquals(expectedHeaderFontSize, label.layoutInput.style.fontSize)
        assertEquals(FontWeight.Normal, label.layoutInput.style.fontWeight)
        val windowWidth = rule.activity.resources.displayMetrics.widthPixels / rule.density.density
        if (rule.density.fontScale <= 1f) {
            val actionHeight = rule.onNode(hasText("Sort by release") and hasClickAction()).fetchSemanticsNode().boundsInRoot.height
            with(rule.density) { assertTrue(actionHeight in 48.dp.toPx()..68.dp.toPx()) }
        }
        if (windowWidth >= 360f && rule.density.fontScale <= 1f) assertFalse(label.isLineEllipsized(0))
        rule.onNodeWithText("Second").performClick()
        rule.onNodeWithText("Second child").assertIsDisplayed()
        rule.runOnIdle {
            items.add(0, GlasmioCascadingMenuItem("Inserted"))
            items[2] = second.copy(checked = true)
        }
        rule.onNodeWithText("Second child").assertIsDisplayed()
        rule.onNodeWithText("First child").assertDoesNotExist()
        rule.runOnIdle { items.removeAt(2) }
        rule.onNodeWithText("Second child").assertDoesNotExist()
        rule.onNodeWithText("First").performClick()
        rule.onNodeWithText("First child").assertIsDisplayed()
        rule.runOnIdle { items[1] = GlasmioCascadingMenuItem("First", onClick = { executions++ }) }
        rule.onNodeWithText("First child").assertDoesNotExist()
        rule.onNodeWithText("First").performClick()
        rule.runOnIdle { assertEquals(1, executions) }
    }

    @Test fun glassMenuAcquiresThePressedBoundsAndReturnsToTheRestingButton() {
        val anchor = GlasmioMenuAnchorState()
        var expanded by mutableStateOf(false)
        var drawnWidth = 0f
        var triggerTop = Float.NaN
        var menuTop = Float.NaN
        content {
            GlassSurface(
                modifier = Modifier.offset(y = 40.dp).size(44.dp).testTag("menu-anchor")
                    .onGloballyPositioned { triggerTop = it.localToScreen(Offset.Zero).y }
                    .glasmioMenuAnchor(anchor),
                onVisualBoundsChanged = { bounds, _ -> drawnWidth = bounds.width },
                onClick = { expanded = true },
            ) {}
            GlasmioMenu(
                expanded = expanded,
                onExpandedChange = { expanded = it },
                itemCount = 1,
                menuAnchorState = anchor,
                onMenuBoundsChanged = { menuTop = it.top },
                anchor = {},
            ) { backdrop, close ->
                GlasmioMenuItem("Close menu", close, backdrop = backdrop)
            }
        }
        val resting = rule.runOnIdle { requireNotNull(anchor.liveBounds) }
        val restingTop = rule.runOnIdle { triggerTop }
        val button = rule.onNodeWithTag("menu-anchor")
        rule.mainClock.autoAdvance = false
        val pressed = try {
            button.performTouchInput { down(center) }
            rule.mainClock.advanceTimeBy(160)
            rule.runOnIdle {
                requireNotNull(anchor.liveBounds).also {
                    assertTrue(it.width > resting.width + 1f)
                    assertEquals(drawnWidth, it.width, 0.5f)
                }
            }.also { button.performTouchInput { up() } }
        } finally {
            rule.mainClock.autoAdvance = true
        }
        rule.waitUntil(10_000) { anchor.isLiveSourceHidden }
        rule.runOnIdle {
            assertEquals(pressed, anchor.bounds)
            assertEquals("The popup aligns with the resting trigger", restingTop, menuTop, 1f)
        }
        rule.onNodeWithText("Close menu").performClick()
        rule.waitUntil(10_000) { !anchor.isAcquired }
        rule.runOnIdle { assertEquals(resting, anchor.liveBounds) }
    }

    @Test fun iconlessMenuTitleStartsAtTheIconInsetByDefault() {
        content {
            GlasmioContextMenu(visible = true, itemCount = 3, compact = true) { backdrop ->
                GlasmioMenuItem("Text only", {}, backdrop = backdrop)
                GlasmioMenuItem("With icon", {}, systemName = "heart", backdrop = backdrop)
                GlasmioMenuItem("Reserved icon space", {}, backdrop = backdrop, reserveIconSpace = true)
            }
        }
        fun titleLeft(label: String) = rule.onNodeWithText(label, useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot.left

        val iconAndGap = with(rule.density) { (20.dp.roundToPx() + 12.dp.roundToPx()).toFloat() }
        assertEquals(iconAndGap, titleLeft("With icon") - titleLeft("Text only"), 1f)
        assertEquals(titleLeft("With icon"), titleLeft("Reserved icon space"), 1f)
    }

    @Test fun menuCheckmarkInkStartsOneDpBeforeTheDividerInset() {
        var direction by mutableStateOf(LayoutDirection.Ltr)
        content {
            GlasmioTheme(isDark = false) {
                CompositionLocalProvider(LocalLayoutDirection provides direction) {
                    Column(Modifier.width(180.dp).background(Color.White).testTag("checkmark-divider")) {
                        GlasmioMenuItem("Selected", {}, checked = true, reserveIconSpace = false)
                        GlasmioMenuSeparator()
                    }
                }
            }
        }
        val fixture = rule.onNodeWithTag("checkmark-divider")
        val rowHeight = with(rule.density) { 44.dp.roundToPx() }
        val columnWidth = with(rule.density) { 34.dp.roundToPx() }
        val shift = with(rule.density) { 1.dp.roundToPx() }
        for (layoutDirection in listOf(LayoutDirection.Ltr, LayoutDirection.Rtl)) {
            rule.runOnIdle { direction = layoutDirection }
            val pixels = fixture.captureToImage().toPixelMap()
            fun inkStart(rows: IntRange): Float {
                val offset = (0 until columnWidth).first { offset ->
                    val x = if (layoutDirection == LayoutDirection.Ltr) offset else pixels.width - 1 - offset
                    rows.any { y -> pixels[x, y].red < 0.96f }
                }
                return offset.toFloat()
            }
            assertEquals(inkStart(rowHeight until pixels.height) - shift, inkStart(0 until rowHeight), 1f)
        }
    }

    @Test fun popupContentChangesKeepTheSameInkAsAFreshMenu() {
        var expanded by mutableStateOf(false)
        var entries by mutableStateOf((1..6).map { "Entry $it" })
        var measuredMenu: androidx.compose.ui.geometry.Rect? = null
        content {
            GlasmioTheme(isDark = false, appearance = GlassAppearance(reduceTransparency = true)) {
                GlasmioMenu(
                    expanded = expanded,
                    onExpandedChange = { expanded = it },
                    itemCount = entries.size,
                    forceBelowAnchor = true,
                    alignToAnchorStart = true,
                    menuWidth = 180.dp,
                    exportChildBackdrop = false,
                    onMenuBoundsChanged = { measuredMenu = it },
                    anchor = { open ->
                        Text("Dynamic menu", color = LocalGlassColors.current.accent,
                            modifier = Modifier.height(44.dp).clickable(onClick = open))
                    },
                ) { backdrop, close ->
                    entries.forEach { entry -> GlasmioMenuItem(entry, close, backdrop = backdrop) }
                }
            }
        }
        data class Ink(val bounds: androidx.compose.ui.geometry.Rect, val rows: List<IntRange>, val pixels: Int)
        fun ink(): Ink {
            val image = rule.onNode(isPopup()).captureToImage().toPixelMap()
            var left = image.width
            var top = image.height
            var right = -1
            var bottom = -1
            var total = 0
            val rows = ArrayList<IntRange>()
            var rowStart = -1
            for (y in 0 until image.height) {
                var count = 0
                for (x in 0 until image.width) {
                    val color = image[x, y]
                    if (color.alpha > .8f && maxOf(color.red, color.green, color.blue) < .25f) {
                        left = minOf(left, x); right = maxOf(right, x)
                        top = minOf(top, y); bottom = maxOf(bottom, y)
                        count++
                    }
                }
                total += count
                if (count > 0 && rowStart < 0) rowStart = y
                if (count == 0 && rowStart >= 0) {
                    rows += rowStart until y
                    rowStart = -1
                }
            }
            if (rowStart >= 0) rows += rowStart until image.height
            assertTrue("The Popup capture must contain actual menu text", total > 0)
            return Ink(androidx.compose.ui.geometry.Rect(left.toFloat(), top.toFloat(),
                (right + 1).toFloat(), (bottom + 1).toFloat()), rows, total)
        }
        fun open(settled: Boolean) {
            rule.runOnIdle { measuredMenu = null; expanded = true }
            rule.waitUntil(10_000) {
                rule.mainClock.advanceTimeByFrame()
                measuredMenu != null && rule.onAllNodes(isPopup()).fetchSemanticsNodes().size == 1
            }
            rule.mainClock.advanceTimeBy(if (settled) 3_500 else 64)
            rule.waitForIdle()
        }
        fun close() {
            rule.runOnIdle { expanded = false }
            rule.mainClock.advanceTimeBy(3_500)
            rule.waitUntil(10_000) { rule.onAllNodes(isPopup()).fetchSemanticsNodes().isEmpty() }
        }
        rule.mainClock.autoAdvance = false
        try {
            for (duringOpening in listOf(true, false)) for ((before, after) in listOf(6 to 2, 2 to 6)) {
                rule.runOnIdle { entries = (1..before).map { "Entry $it" } }
                open(settled = !duringOpening)
                rule.runOnIdle { entries = (1..after).map { "Entry $it" } }
                rule.mainClock.advanceTimeBy(3_500)
                rule.waitForIdle()
                val scenario = "$before->$after, duringOpening=$duringOpening"
                val changed = ink()
                // A full-screen Popup can contain ink unrelated to its text labels.
                assertEquals("$scenario: the menu must render all current labels", after,
                    rule.onAllNodesWithText("Entry ", substring = true).fetchSemanticsNodes().size)
                entries.forEach { rule.onNodeWithText(it).assertIsDisplayed() }
                close()
                open(settled = true)
                val fresh = ink()
                assertEquals("$scenario: content changes must match fresh-menu ink bands", fresh.rows.size, changed.rows.size)
                assertEquals("$scenario: rendered menu width", fresh.bounds.width, changed.bounds.width, 2f)
                assertEquals("$scenario: rendered menu height", fresh.bounds.height, changed.bounds.height, 2f)
                fresh.rows.zip(changed.rows).forEachIndexed { index, (expected, actual) ->
                    assertEquals("$scenario: label $index must retain its actual raster height",
                        (expected.last - expected.first).toFloat(), (actual.last - actual.first).toFloat(), 2f)
                    assertEquals("$scenario: label $index must retain its physical row spacing",
                        (expected.first - fresh.rows.first().first).toFloat(),
                        (actual.first - changed.rows.first().first).toFloat(), 2f)
                }
                assertEquals("$scenario: text cannot stretch or compress while its layout remains unchanged",
                    fresh.pixels.toFloat(), changed.pixels.toFloat(), fresh.pixels * .08f)
                close()
            }
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    @Test fun popUpButtonInheritsHostTypographyChanges() {
        var updatedTypography by mutableStateOf(false)
        content {
            val hostTypography = MaterialTheme.typography
            GlasmioTheme(
                typography = hostTypography.copy(
                    bodyLarge = hostTypography.bodyLarge.copy(
                        fontSize = if (updatedTypography) 21.sp else 17.sp,
                        lineHeight = if (updatedTypography) 28.sp else 22.sp,
                        fontWeight = if (updatedTypography) FontWeight.Medium else FontWeight.Normal,
                        letterSpacing = if (updatedTypography) 1.5.sp else 0.5.sp,
                        fontFamily = FontFamily.Monospace,
                    ),
                ),
                appearance = GlassAppearance(reduceTransparency = true),
            ) {
                Text("Body sample", style = MaterialTheme.typography.bodyLarge)
                GlasmioPopUpButton("Default", listOf("Default", "Recent"), {}, { it })
            }
        }

        fun layoutFor(text: String): TextLayoutResult {
            val layouts = mutableListOf<TextLayoutResult>()
            rule.onNodeWithText(text, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            return layouts.single()
        }

        fun assertMatchesBody(text: String) {
            val body = layoutFor("Body sample").layoutInput.style
            val actual = layoutFor(text).layoutInput.style
            assertEquals("Font size must match body text", body.fontSize, actual.fontSize)
            assertEquals("Font weight must match body text", body.fontWeight, actual.fontWeight)
            assertEquals("Letter spacing must match body text", body.letterSpacing, actual.letterSpacing)
            assertEquals("Font family must match body text", body.fontFamily, actual.fontFamily)
            assertEquals("Line height must match body text", body.lineHeight, actual.lineHeight)
        }

        val initialBody = layoutFor("Body sample").layoutInput.style
        assertMatchesBody("Default")
        rule.runOnIdle { updatedTypography = true }
        val updatedBody = layoutFor("Body sample").layoutInput.style
        assertNotEquals(initialBody.fontSize, updatedBody.fontSize)
        assertNotEquals(initialBody.fontWeight, updatedBody.fontWeight)
        assertNotEquals(initialBody.letterSpacing, updatedBody.letterSpacing)
        assertMatchesBody("Default")
        rule.onNodeWithText("Default").performSemanticsAction(SemanticsActions.OnClick) { it() }
        assertMatchesBody("Recent")
        pressSystemBack(rule)
        rule.waitUntil(10_000) { rule.onAllNodesWithText("Recent").fetchSemanticsNodes().isEmpty() }
    }

    @Test fun searchEditsSubmitsAndKeepsDisabledInputInactive() {
        var submitted = ""
        var disabledActivations = 0
        content {
            var query by remember { mutableStateOf(TextFieldValue()) }
            var active by remember { mutableStateOf(true) }
            GlasmioSearchBar(query, { query = it }, active, { active = it }, { active = false },
                "Search", "Close search", Modifier.testTag("search"), onSearch = { submitted = it })
            GlasmioSearchBar(TextFieldValue(), {}, false, { disabledActivations++ }, {},
                "Disabled search", "Close disabled search", Modifier.testTag("disabled-search"), enabled = false)
        }
        rule.onNodeWithTag("search").assertHeightIsEqualTo(44.dp)
        val editable = SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText)
        val input = rule.onNode(hasAnyAncestor(hasTestTag("search")) and editable)
        input.performTextInput("Liquid glass")
        input.performImeAction()
        rule.runOnIdle { assertEquals("Liquid glass", submitted) }
        rule.onNode(hasAnyAncestor(hasTestTag("disabled-search")) and editable).assertIsNotEnabled()
        rule.onNodeWithTag("disabled-search").performTouchInput { click() }
        rule.runOnIdle { assertEquals(0, disabledActivations) }
    }

    @Test fun sheetDetentsResizeTheViewportAndHandOffScrolling() {
        lateinit var sheet: GlasmioSheetState
        lateinit var list: androidx.compose.foundation.lazy.LazyListState
        lateinit var scope: CoroutineScope
        var scrollingExpands by mutableStateOf(true)
        content {
            sheet = rememberGlasmioSheetState(skipPartiallyExpanded = false)
            list = rememberLazyListState()
            scope = rememberCoroutineScope()
            GlasmioBottomSheet(onDismissRequest = {}, sheetState = sheet, modifier = Modifier.testTag("sheet"),
                prefersScrollingExpandsWhenScrolledToEdge = scrollingExpands,
                topBar = { Text("Sheet header", Modifier.fillMaxWidth().height(44.dp)) },
            ) {
                LazyColumn(
                    Modifier.fillMaxWidth().weight(1f).testTag("sheet-list"),
                    state = list,
                    contentPadding = PaddingValues(top = LocalGlasmioSheetContentPadding.current.calculateTopPadding()),
                ) {
                    items(40) { Text("Row $it", Modifier.fillMaxWidth().height(52.dp)) }
                }
                Text("Sheet footer", Modifier.fillMaxWidth().height(44.dp))
            }
        }
        awaitSheetDetent(sheet, GlasmioSheetValue.Medium)
        val mediumTop = rule.onNodeWithText("Sheet header").fetchSemanticsNode().boundsInRoot.top
        val sheetList = rule.onNodeWithTag("sheet-list")
        val startingMediumOffset = rule.runOnIdle { sheet.offset }
        val travel = with(rule.density) { 48.dp.toPx() }
        sheetList.performTouchInput {
            down(Offset(centerX, height * 0.65f))
            moveBy(Offset(0f, -travel), 180)
        }
        val expandedOffset = rule.runOnIdle {
            assertTrue(sheet.offset < startingMediumOffset)
            assertFalse(list.canScrollBackward)
            sheet.offset
        }
        sheetList.performTouchInput { moveBy(Offset(0f, travel / 4f), 160) }
        rule.runOnIdle {
            assertTrue(sheet.offset > expandedOffset)
            assertFalse(list.canScrollBackward)
        }
        sheetList.performTouchInput { advanceEventTime(200); up() }
        awaitSheetDetent(sheet, GlasmioSheetValue.Medium)
        sheetList.performTouchInput {
            swipe(Offset(centerX, height * 0.85f), Offset(centerX, height * 0.15f), 700)
        }
        awaitSheetDetent(sheet, GlasmioSheetValue.Large)
        val largeTop = rule.onNodeWithText("Sheet header").fetchSemanticsNode().boundsInRoot.top
        val detentTravel = mediumTop - largeTop
        assertTrue(detentTravel > 0f)
        val headerPixels = rule.onNodeWithText("Sheet header").captureToImage().toPixelMap()
        assertTrue((0 until headerPixels.height).any { y ->
            (0 until headerPixels.width).any { x ->
                val pixel = headerPixels[x, y]
                pixel.alpha > 0.9f && maxOf(pixel.red, pixel.green, pixel.blue) < 0.3f
            }
        })
        rule.runOnIdle { scope.launch { list.scrollToItem(12) } }
        rule.waitUntil(10_000) { list.firstVisibleItemIndex == 12 }
        rule.onNodeWithTag("sheet-list").performTouchInput {
            swipe(Offset(centerX, height * 0.3f), Offset(centerX, height * 0.6f), 800)
        }
        rule.runOnIdle {
            assertEquals(GlasmioSheetValue.Large, sheet.currentValue)
            assertTrue(list.firstVisibleItemIndex < 12)
            assertTrue(list.firstVisibleItemIndex > 0)
        }
        val nearTop = with(rule.density) { 24.dp.roundToPx() }
        rule.runOnIdle { scope.launch { list.scrollToItem(0, nearTop) } }
        rule.waitUntil(10_000) { list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == nearTop }
        val largeOffset = rule.runOnIdle { sheet.offset }
        val headerTravel = Offset(0f, detentTravel * 0.8f)
        sheetList.performTouchInput {
            down(Offset(centerX, height * 0.2f))
            moveBy(headerTravel, 800)
        }
        rule.runOnIdle {
            assertFalse(list.canScrollBackward)
            assertEquals(largeOffset, sheet.offset, 0.5f)
            assertFalse(sheet.isDragging)
        }
        val topRow = rule.onNodeWithText("Row 0")
        val settleGap = with(rule.density) { 2.dp.toPx() }
        rule.mainClock.autoAdvance = false
        try {
            sheetList.performTouchInput { up() }
            rule.mainClock.advanceTimeBy(48)
            val reboundingRowTop = topRow.fetchSemanticsNode().boundsInRoot.top
            val expandedHeader = rule.onNodeWithText("Sheet header")
            assertTrue(reboundingRowTop > expandedHeader.fetchSemanticsNode().boundsInRoot.bottom + settleGap)
            sheetList.performTouchInput {
                down(Offset(centerX, height * 0.45f))
                moveBy(headerTravel * .25f, 16)
            }
            rule.runOnIdle { assertEquals(largeOffset, sheet.offset, 0.5f) }
            sheetList.performTouchInput { up() }
        } finally {
            rule.mainClock.autoAdvance = true
        }
        val reentryDeadline = android.os.SystemClock.uptimeMillis() + 410L
        rule.waitUntil(3_000) { android.os.SystemClock.uptimeMillis() >= reentryDeadline }
        sheetList.performTouchInput { swipe(center, center + headerTravel, 800) }
        awaitSheetDetent(sheet, GlasmioSheetValue.Medium)
        rule.onNodeWithText("Sheet footer").assertIsDisplayed()
        rule.runOnIdle { scrollingExpands = false }
        rule.onNodeWithTag("sheet-list").performTouchInput {
            swipe(Offset(centerX, height * 0.8f), Offset(centerX, height * 0.2f), 700)
        }
        rule.runOnIdle {
            assertEquals(GlasmioSheetValue.Medium, sheet.currentValue)
            assertTrue(list.firstVisibleItemIndex > 0)
        }
        val header = rule.onNodeWithText("Sheet header")
        header.performTouchInput { swipe(center, center - headerTravel, 800) }
        awaitSheetDetent(sheet, GlasmioSheetValue.Large)
        rule.runOnIdle { assertTrue(list.firstVisibleItemIndex > 0) }
        header.performTouchInput { swipe(center, center + headerTravel, 800) }
        awaitSheetDetent(sheet, GlasmioSheetValue.Medium)
        rule.runOnIdle { assertTrue(list.firstVisibleItemIndex > 0) }
        header.performTouchInput { swipe(center, center - headerTravel, 800) }
        awaitSheetDetent(sheet, GlasmioSheetValue.Large)
        rule.runOnIdle { scope.launch { list.scrollToItem(0) } }
        rule.waitUntil(10_000) { list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0 }
        rule.onNodeWithTag("sheet-list").performTouchInput {
            val start = Offset(centerX, height * 0.2f)
            swipe(start, start + headerTravel, 800)
        }
        awaitSheetDetent(sheet, GlasmioSheetValue.Medium)

        val mediumOffset = rule.runOnIdle { sheet.offset }
        val mediumViewportHeight = rule.runOnIdle { list.layoutInfo.viewportSize.height }
        val pull = sheetList.fetchSemanticsNode().boundsInRoot.height * 0.2f
        sheetList.performTouchInput {
            down(center)
            moveBy(Offset(0f, pull), 240)
            moveBy(Offset(0f, -pull * 0.25f), 160)
        }
        rule.runOnIdle {
            assertTrue(sheet.offset > mediumOffset)
            assertFalse(list.canScrollBackward)
        }
        sheetList.performTouchInput {
            moveBy(Offset(0f, -pull), 480)
        }
        rule.runOnIdle {
            assertTrue(sheet.offset < mediumOffset)
            assertFalse(list.canScrollBackward)
            assertEquals(mediumViewportHeight, list.layoutInfo.viewportSize.height)
        }
        sheetList.performTouchInput { up() }
        awaitSheetDetent(sheet, GlasmioSheetValue.Medium)

        rule.onNodeWithText("Sheet header").performTouchInput {
            down(center)
            moveBy(Offset(0f, -600f), 300)
            cancel()
        }
        rule.waitUntil(10_000) { !sheet.isAnimationRunning && !sheet.isDragging }
        rule.runOnIdle { assertEquals(GlasmioSheetValue.Medium, sheet.currentValue) }
    }

    @Test fun sheetGrabberCyclesVisibleDetents() {
        lateinit var sheet: GlasmioSheetState
        content {
            sheet = rememberGlasmioSheetState(skipPartiallyExpanded = false)
            GlasmioBottomSheet(onDismissRequest = {}, sheetState = sheet) {
                Text("Sheet content")
            }
        }
        val grabber = rule.onNodeWithContentDescription("Sheet grabber")
        awaitSheetDetent(sheet, GlasmioSheetValue.Medium)
        grabber.performTouchInput { click() }
        awaitSheetDetent(sheet, GlasmioSheetValue.Large)
        grabber.performTouchInput { click() }
        awaitSheetDetent(sheet, GlasmioSheetValue.Medium)
    }

    @Test fun sheetBodyOnlySpacesAdjacentCardGroups() {
        lateinit var sheet: GlasmioSheetState
        var withToolbar by mutableStateOf(false)
        content {
            sheet = rememberGlasmioSheetState()
            GlasmioBottomSheet(
                onDismissRequest = {},
                sheetState = sheet,
                contentNavigationBarInsets = { WindowInsets(0, 0, 0, 0) },
                topBar = if (withToolbar) ({ Text("Sheet toolbar") }) else null,
            ) {
                Spacer(Modifier.fillMaxWidth().height(80.dp).testTag("group-start"))
                GlasmioCard(Modifier.fillMaxWidth().height(32.dp).testTag("group-card")) { }
                GlasmioGroupedList(Modifier.testTag("group-list")) {
                    GlasmioListRow("List row", showTopSeparator = false)
                }
                Spacer(Modifier.height(12.dp).testTag("group-separator"))
                GlasmioCard(Modifier.fillMaxWidth().height(32.dp).testTag("group-last")) { }
                Box(Modifier.width(72.dp).weight(1f).align(Alignment.End).testTag("group-footer"))
            }
        }
        awaitSheetDetent(sheet, GlasmioSheetValue.Large)
        fun bounds(tag: String) = rule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
        fun assertSpacing() {
            val start = bounds("group-start")
            val card = bounds("group-card")
            val list = bounds("group-list")
            val separator = bounds("group-separator")
            val last = bounds("group-last")
            val footer = bounds("group-footer")
            assertEquals(start.bottom, card.top, 0.5f)
            assertEquals(with(rule.density) { 20.dp.roundToPx().toFloat() }, list.top - card.bottom, 0.5f)
            assertEquals(list.bottom, separator.top, 0.5f)
            assertEquals(separator.bottom, last.top, 0.5f)
            assertEquals(last.bottom, footer.top, 0.5f)
            assertEquals(last.right, footer.right, 0.5f)
            assertTrue(footer.height > 0f)
        }
        assertSpacing()
        rule.runOnIdle { withToolbar = true }
        assertSpacing()
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Test fun expandableSheetFollowsKeyboardDetentsWithoutDismissing() {
        lateinit var sheet: GlasmioSheetState
        lateinit var scope: CoroutineScope
        lateinit var hideKeyboard: () -> Unit
        var keyboardVisible by mutableStateOf(false)
        var avoidKeyboard by mutableStateOf(true)
        var detentWhenInputStarted: GlasmioSheetValue? = null
        var dismissCount = 0
        content {
            sheet = rememberGlasmioSheetState(skipPartiallyExpanded = false)
            scope = rememberCoroutineScope()
            val observeInputStart = remember(sheet) {
                PlatformTextInputInterceptor { request, nextHandler ->
                    if (detentWhenInputStarted == null) detentWhenInputStarted = sheet.targetValue
                    nextHandler.startInputMethod(request)
                }
            }
            InterceptPlatformTextInput(observeInputStart) {
                GlasmioBottomSheet(
                    onDismissRequest = { dismissCount++ },
                    avoidKeyboard = avoidKeyboard,
                    modifier = Modifier.testTag("ime-sheet"),
                    sheetState = sheet,
                ) {
                    val keyboard = requireNotNull(LocalSoftwareKeyboardController.current)
                    val imeVisible = WindowInsets.isImeVisible
                    SideEffect {
                        keyboardVisible = imeVisible
                        hideKeyboard = keyboard::hide
                    }
                    var value by remember { mutableStateOf(TextFieldValue("Draft")) }
                    GlasmioEditableText(value, { value = it }, Modifier.fillMaxWidth().testTag("sheet-editor"))
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.fillMaxWidth().height(8.dp).testTag("ime-sheet-footer"))
                }
            }
        }

        awaitSheetDetent(sheet, GlasmioSheetValue.Medium)
        rule.runOnIdle { scope.launch { sheet.expand() } }
        awaitSheetDetent(sheet, GlasmioSheetValue.Large)
        val sheetNode = rule.onNodeWithTag("ime-sheet")
        val footer = rule.onNodeWithTag("ime-sheet-footer")
        val bottomWithoutKeyboard = sheetNode.fetchSemanticsNode().boundsInRoot.bottom
        val footerWithoutKeyboard = footer.fetchSemanticsNode().boundsInRoot.bottom
        rule.runOnIdle { scope.launch { sheet.partialExpand() } }
        awaitSheetDetent(sheet, GlasmioSheetValue.Medium)
        val editor = rule.onNodeWithTag("sheet-editor").assertIsNotFocused()
        rule.runOnIdle { assertFalse(keyboardVisible) }
        editor.performTouchInput { click() }
        rule.waitUntil(10_000) { keyboardVisible }
        awaitSheetDetent(sheet, GlasmioSheetValue.Large)
        rule.runOnIdle { assertEquals(GlasmioSheetValue.Medium, detentWhenInputStarted) }
        assertEquals(bottomWithoutKeyboard, sheetNode.fetchSemanticsNode().boundsInRoot.bottom, 1f)
        editor.assertIsFocused()
        editor.performTextInput(" text")
        rule.waitUntil(10_000) { footer.fetchSemanticsNode().boundsInRoot.bottom < footerWithoutKeyboard - 1f }
        rule.runOnIdle { avoidKeyboard = false }
        assertEquals(footerWithoutKeyboard, footer.fetchSemanticsNode().boundsInRoot.bottom, 1f)
        assertEquals(bottomWithoutKeyboard, sheetNode.fetchSemanticsNode().boundsInRoot.bottom, 1f)

        rule.runOnIdle { hideKeyboard() }
        rule.waitUntil(10_000) { !keyboardVisible }
        awaitSheetDetent(sheet, GlasmioSheetValue.Medium)
        editor.assertIsDisplayed().assertTextContains(" text", substring = true)
        rule.runOnIdle { assertEquals(0, dismissCount) }
    }

    @Test fun sheetWindowOverlayAcceptsInputWithoutResizingFitContent() {
        lateinit var sheet: GlasmioSheetState
        var showOverlay by mutableStateOf(false)
        var taps = 0
        content {
            sheet = rememberGlasmioSheetState(skipPartiallyExpanded = true)
            GlasmioBottomSheet(
                onDismissRequest = {},
                sheetState = sheet,
                modifier = Modifier.testTag("overlay-sheet"),
                fitContent = true,
                windowOverlay = {
                    if (showOverlay) Box(
                        Modifier.fillMaxSize().testTag("window-overlay").clickable { taps++ },
                    )
                },
            ) { Text("Sheet content", Modifier.height(72.dp)) }
        }
        awaitSheetDetent(sheet, GlasmioSheetValue.Large)
        val sheetNode = rule.onNodeWithTag("overlay-sheet")
        val originalBounds = sheetNode.fetchSemanticsNode().boundsInRoot
        rule.runOnIdle { showOverlay = true }
        val overlay = rule.onNodeWithTag("window-overlay")
        val dialogBounds = rule.onNode(isDialog()).fetchSemanticsNode().boundsInRoot
        assertEquals(dialogBounds, overlay.fetchSemanticsNode().boundsInRoot)
        assertEquals(originalBounds, sheetNode.fetchSemanticsNode().boundsInRoot)
        // Tap inside the sheet to verify that the overlay is above it in hit-test order.
        overlay.performTouchInput { click(originalBounds.center - dialogBounds.topLeft) }
        rule.runOnIdle { assertEquals(1, taps) }
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Test fun fittedEditorDismissesDirectlyFromItsKeyboardExpandedHeight() {
        var visible by mutableStateOf(true)
        var keyboardVisible by mutableStateOf(false)
        var dismissalStart: Float? = null
        lateinit var sheet: GlasmioSheetState
        content {
            sheet = rememberGlasmioSheetState(dragEnabled = false, expandFittedForKeyboard = true)
            GlasmioBottomSheet(visible = visible, onDismissRequest = {}, sheetState = sheet, fitContent = true) {
                val showing = WindowInsets.isImeVisible
                SideEffect { keyboardVisible = showing }
                LaunchedEffect(sheet) {
                    snapshotFlow { sheet.targetValue }.collect { value ->
                        if (value == GlasmioSheetValue.Hidden && sheet.isAnimationRunning && dismissalStart == null) {
                            dismissalStart = sheet.offset
                        }
                    }
                }
                var text by remember { mutableStateOf(TextFieldValue("Draft")) }
                GlasmioEditableText(text, { text = it }, Modifier.fillMaxWidth().testTag("fitted-sheet-editor"))
            }
        }
        awaitSheetDetent(sheet, GlasmioSheetValue.Large)
        val fittedOffset = rule.runOnIdle { sheet.offset }
        rule.onNodeWithTag("fitted-sheet-editor").performTouchInput { click() }
        rule.waitUntil(10_000) { keyboardVisible && sheet.offset < fittedOffset - 1f }
        rule.runOnIdle { visible = false }
        rule.waitUntil(10_000) { dismissalStart != null }
        assertTrue("Dismissal starts above the fitted detent", requireNotNull(dismissalStart) < fittedOffset - 1f)
        awaitSheetDetent(sheet, GlasmioSheetValue.Hidden)
    }

    @Test fun standaloneSheetSharesTheContentBackdropWithItsWindowOverlay() {
        lateinit var pageBackdrop: Backdrop
        lateinit var contentBackdrop: Backdrop
        lateinit var overlayBackdrop: Backdrop
        rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        rule.setContent {
            GlasmioTheme(appearance = GlassAppearance(liquidGlassEnabled = false)) {
                val page = rememberCanvasBackdrop(Color.Blue)
                SideEffect { pageBackdrop = page }
                GlasmioBottomSheet(
                    onDismissRequest = {},
                    backdrop = page,
                    fitContent = true,
                    contentBackground = {
                        Box(Modifier.fillMaxSize().background(Color.Green).testTag("standalone-sheet-background"))
                    },
                    windowOverlay = {
                        val source = LocalGlassBackdrop.current
                        SideEffect { overlayBackdrop = source }
                    },
                ) {
                    val source = LocalGlassBackdrop.current
                    SideEffect { contentBackdrop = source }
                    Spacer(Modifier.height(96.dp))
                }
            }
        }

        val background = rule.onNodeWithTag("standalone-sheet-background").assertIsDisplayed()
        rule.runOnIdle {
            assertSame(contentBackdrop, overlayBackdrop)
            assertNotSame(pageBackdrop, contentBackdrop)
        }
        val pixels = background.captureToImage().toPixelMap()
        assertEquals(Color.Green, pixels[pixels.width / 2, pixels.height / 2])
    }

    @Test fun colorPickerCanReopenWithoutLeavingItsPage() {
        var visible by mutableStateOf(false)
        content {
            GlasmioButton(onClick = { visible = true }) { Text("Color Picker") }
            GlasmioColorWell(Color.Red, { visible = true }, "Choose color")
            GlasmioColorPicker(
                visible = visible,
                selectedColor = Color.Red,
                onColorSelected = {},
                onDismiss = { visible = false },
                title = "Colors",
            )
        }

        val button = rule.onNodeWithText("Color Picker")
        val well = rule.onNodeWithContentDescription("Choose color")
        val title = rule.onNodeWithText("Colors")
        val close = rule.onNodeWithContentDescription("Close")
        for (trigger in listOf(button, well, button)) {
            trigger.performClick()
            title.assertIsDisplayed()
            close.performClick()
            title.assertDoesNotExist()
        }
    }

    @Test fun colorPickerModeChangesKeepSheetContentInPlace() {
        content {
            GlasmioColorPicker(
                visible = true,
                selectedColor = Color.Red,
                onColorSelected = {},
                onDismiss = {},
                title = "Colors",
            )
        }
        val title = rule.onNodeWithText("Colors").assertIsDisplayed()
        val opacity = rule.onNodeWithText("OPACITY")
        val titleBounds = title.fetchSemanticsNode().boundsInRoot
        val opacityBounds = opacity.fetchSemanticsNode().boundsInRoot
        for (label in listOf("Spectrum", "Grid", "Sliders", "Grid")) {
            rule.onNode(hasText(label) and hasClickAction()).performClick().assertIsSelected()
            assertEquals(titleBounds, title.fetchSemanticsNode().boundsInRoot)
            assertEquals(opacityBounds, opacity.fetchSemanticsNode().boundsInRoot)
        }
    }

    @Test fun colorPickerOpacityKeepsTrackBoundsAndDoesNotMoveOnThumbHold() {
        val changes = mutableListOf<Color>()
        content {
            GlasmioColorPicker(
                visible = true,
                selectedColor = Color.Red.copy(alpha = 0.5f),
                onColorSelected = { changes.add(it) },
                onDismiss = {},
                title = "Colors",
            )
        }
        val slider = rule.onNodeWithContentDescription("Opacity").performScrollTo()
        val initialBounds = slider.fetchSemanticsNode().boundsInRoot
        slider.performTouchInput {
            down(center - Offset(5.dp.toPx(), 0f))
            advanceEventTime(600)
            up()
        }
        rule.runOnIdle { assertTrue(changes.isEmpty()) }
        slider.performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(0f)) }
        rule.onNodeWithText("0%").assertExists()
        slider.performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(1f)) }
        rule.onNodeWithText("100%").assertExists()
        assertEquals(initialBounds, slider.fetchSemanticsNode().boundsInRoot)
        rule.runOnIdle { assertEquals(listOf(Color.Red.copy(alpha = 0f), Color.Red), changes) }
    }

    @Test fun sheetClosingRetainsItsWindowAndCanReverseBeforeRemoval() {
        lateinit var sheet: GlasmioSheetState
        lateinit var scope: CoroutineScope
        var visible by mutableStateOf(true)
        var dismissals = 0
        content {
            sheet = rememberGlasmioSheetState(skipPartiallyExpanded = false)
            scope = rememberCoroutineScope()
            GlasmioBottomSheet(
                visible = visible,
                sheetState = sheet,
                onDismissRequest = { dismissals++; visible = false },
            ) { Text("Retained sheet", Modifier.height(100.dp)) }
        }
        awaitSheetDetent(sheet, GlasmioSheetValue.Medium)
        rule.runOnIdle { scope.launch { sheet.expand() } }
        awaitSheetDetent(sheet, GlasmioSheetValue.Large)
        val restingBounds = rule.onNodeWithText("Retained sheet").fetchSemanticsNode().boundsInRoot
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { visible = false }
        rule.mainClock.advanceTimeBy(80)
        rule.onNodeWithText("Retained sheet").assertExists()
        val closingBounds = rule.onNodeWithText("Retained sheet").fetchSemanticsNode().boundsInRoot
        assertEquals(restingBounds.width, closingBounds.width, 1f)
        assertEquals(restingBounds.height, closingBounds.height, 1f)
        assertTrue(closingBounds.top > restingBounds.top)
        rule.runOnIdle { assertTrue(sheet.isVisible); visible = true }
        rule.mainClock.advanceTimeBy(1_500)
        rule.mainClock.autoAdvance = true
        awaitSheetDetent(sheet, GlasmioSheetValue.Large)
        rule.onNodeWithText("Retained sheet").assertIsDisplayed()
        rule.runOnIdle { assertEquals(0, dismissals); scope.launch { sheet.hide() } }
        awaitSheetDetent(sheet, GlasmioSheetValue.Hidden)
        rule.runOnIdle { assertEquals(1, dismissals); assertFalse(sheet.isVisible) }
        rule.onNodeWithText("Retained sheet").assertDoesNotExist()
    }

    @Test fun shortFittedSheetKeepsItsBoundsAcrossScrollEdgeChanges() {
        lateinit var sheet: GlasmioSheetState
        var effect by mutableStateOf(GlasmioTopBarEffect.ProgressiveBlur)
        var progress by mutableFloatStateOf(0f)
        rule.setContent {
            GlasmioTheme {
                CompositionLocalProvider(LocalGlasmioTopBarEffect provides effect) {
                    sheet = rememberGlasmioSheetState()
                    GlasmioBottomSheet(
                        onDismissRequest = {},
                        modifier = Modifier.testTag("short-sheet"),
                        sheetState = sheet,
                        fitContent = true,
                        topBar = { Spacer(Modifier.fillMaxWidth().height(54.dp)) },
                        topBarBlurProgress = progress,
                    ) { Spacer(Modifier.height(20.dp)) }
                }
            }
        }
        awaitSheetDetent(sheet, GlasmioSheetValue.Large)
        fun bounds() = rule.onNodeWithTag("short-sheet").fetchSemanticsNode().boundsInRoot
        val original = bounds()
        rule.runOnIdle { progress = 1f }
        assertEquals(original, bounds())
        rule.runOnIdle { effect = GlasmioTopBarEffect.UIKit }
        assertEquals(original, bounds())
        rule.runOnIdle { progress = 0f }
        assertEquals(original, bounds())
    }

    @Test fun sheetHeaderBlursUnderlappingContentAndKeepsNavigationAreaImmersive() {
        lateinit var sheet: GlasmioSheetState
        lateinit var list: androidx.compose.foundation.lazy.LazyListState
        lateinit var scope: CoroutineScope
        var effect by mutableStateOf(GlasmioTopBarEffect.ProgressiveBlur)
        var reduceTransparency by mutableStateOf(false)
        var density = 1f
        var headerHeightPx = 0f
        var canvas = Color.Unspecified
        var bodyColor by mutableStateOf(Color(0xFF004488))
        var actionClicks = 0
        rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        rule.runOnUiThread { rule.activity.enableEdgeToEdge() }
        val screen: @Composable () -> Unit = {
            GlasmioTheme(appearance = GlassAppearance(reduceTransparency = reduceTransparency)) {
                density = LocalDensity.current.density
                GlasmioBackdropHost(
                    modifier = Modifier.fillMaxSize(),
                    sampledContent = { Box(Modifier.fillMaxSize().background(Color.White)) },
                    overlayContent = {
                        sheet = rememberGlasmioSheetState()
                        list = rememberLazyListState()
                        scope = rememberCoroutineScope()
                        GlasmioBottomSheet(
                            onDismissRequest = {},
                            sheetState = sheet,
                            modifier = Modifier.testTag("sheet-chrome"),
                            contentWindowInsets = { WindowInsets(top = 50.dp) },
                            contentNavigationBarInsets = { WindowInsets(bottom = 34.dp) },
                            topBarBlurProgress = rememberGlasmioHeaderScrollEdge(list),
                            contentBackground = { Box(Modifier.fillMaxSize().background(bodyColor)) },
                            topBar = {
                                GlasmioSheetTopToolbar("Pinned", Modifier.testTag("sheet-chrome-header"), actions = {
                                    GlasmioSheetToolbarButton(onClick = { actionClicks++ },
                                        modifier = Modifier.testTag("sheet-chrome-action")) {}
                                })
                            },
                        ) {
                            canvas = LocalGlassColors.current.groupedBackground
                            val padding = LocalGlasmioSheetContentPadding.current
                            headerHeightPx = with(LocalDensity.current) { padding.calculateTopPadding().toPx() }
                            Column(Modifier.fillMaxSize()) {
                                LazyColumn(
                                    Modifier.fillMaxWidth().weight(1f).testTag("sheet-chrome-list"),
                                    state = list,
                                    contentPadding = PaddingValues(top = padding.calculateTopPadding()),
                                ) {
                                    items(40) { index ->
                                        Text("Row $index", color = Color.White,
                                            modifier = Modifier.fillMaxWidth().height(52.dp)
                                                .testTag("sheet-chrome-row-$index").drawBehind {
                                                    drawRect(Color.White, topLeft = Offset(40.dp.toPx(), 0f),
                                                        size = Size(80.dp.toPx(), size.height))
                                                }.padding(start = 200.dp))
                                    }
                                }
                                Box(Modifier.fillMaxWidth().padding(bottom = padding.calculateBottomPadding())) {
                                    Text("Footer", color = Color.White, modifier = Modifier.height(44.dp).padding(start = 200.dp))
                                }
                            }
                        }
                    },
                )
            }
        }
        rule.setContent { CompositionLocalProvider(LocalGlasmioTopBarEffect provides effect, content = screen) }
        awaitSheetDetent(sheet, GlasmioSheetValue.Large)
        val restingHeader = rule.onNodeWithTag("sheet-chrome-header").fetchSemanticsNode().boundsInRoot
        val bounds = rule.onNodeWithTag("sheet-chrome").fetchSemanticsNode().boundsInRoot
        fun pixel(image: androidx.compose.ui.graphics.PixelMap, xDp: Float, y: Float): Color =
            image[(bounds.left + xDp * density).toInt(), y.toInt()]
        fun assertColor(expected: Color, actual: Color) {
            assertEquals(expected.red, actual.red, 3f / 255f)
            assertEquals(expected.green, actual.green, 3f / 255f)
            assertEquals(expected.blue, actual.blue, 3f / 255f)
        }
        val upperY = bounds.top + 24f * density
        val headerTopPx = 20f * density
        val fadeHeightPx = headerHeightPx - headerTopPx
        val middleY = bounds.top + headerTopPx + fadeHeightPx * 0.5f
        val partialY = bounds.top + headerTopPx + fadeHeightPx * 0.8f
        val bodyY = bounds.top + headerHeightPx + 17f * density
        val tailY = bounds.top + headerHeightPx + 8f * density
        val backgroundX = bounds.width * 0.72f / density
        fun whiteOverBackground(alpha: Float) = Color(
            bodyColor.red + (1f - bodyColor.red) * alpha,
            bodyColor.green + (1f - bodyColor.green) * alpha,
            bodyColor.blue + (1f - bodyColor.blue) * alpha,
        )
        val restingPixels = rule.onNode(isDialog()).captureToImage().toPixelMap()
        val actionBounds = rule.onNodeWithTag("sheet-chrome-action").fetchSemanticsNode().boundsInRoot
        fun actionColor(image: androidx.compose.ui.graphics.PixelMap) =
            image[actionBounds.center.x.toInt(), actionBounds.center.y.toInt()]
        val blueAction = actionColor(restingPixels)
        assertColor(bodyColor, pixel(restingPixels, backgroundX, upperY))
        assertColor(Color.White, pixel(restingPixels, 80f, bodyY))
        rule.runOnIdle { scope.launch { list.scrollToItem(0, (28f * density).toInt()) } }
        rule.waitUntil(10_000) { list.firstVisibleItemScrollOffset >= (27f * density).toInt() }
        rule.waitForIdle()
        val partialPixels = rule.onNode(isDialog()).captureToImage().toPixelMap()
        val partialForeground = pixel(partialPixels, 80f, partialY)
        assertEquals("A short scroll must finish the entire timed reveal",
            0.85f, partialForeground.red, 0.04f)
        assertColor(bodyColor, pixel(partialPixels, backgroundX, upperY))

        rule.runOnIdle { scope.launch { list.scrollToItem(12) } }
        rule.waitUntil(10_000) { list.firstVisibleItemIndex == 12 }
        val header = rule.onNodeWithTag("sheet-chrome-header").fetchSemanticsNode().boundsInRoot
        val underlappingRow = rule.onNodeWithTag("sheet-chrome-row-11").fetchSemanticsNode().boundsInRoot
        assertEquals(restingHeader.top, header.top, 1f)
        assertTrue("Scrolled rows must pass behind the pinned header", underlappingRow.top < header.bottom)
        assertTrue("The list must extend into the header's viewport", underlappingRow.bottom > header.top)
        val pixels = rule.onNode(isDialog()).captureToImage().toPixelMap()
        val upperAlpha = 0.25f + 0.75f * ((upperY - bounds.top - headerTopPx) / fadeHeightPx)
        assertColor(whiteOverBackground(upperAlpha), pixel(pixels, 80f, upperY))
        assertColor(bodyColor, pixel(pixels, backgroundX, upperY))
        val middle = pixel(pixels, 80f, middleY)
        assertEquals("The fade midpoint must retain half the range above the 25% floor", 0.625f, middle.red, 0.05f)
        val fullPartialPosition = pixel(pixels, 80f, partialY)
        assertEquals("The mask must reach its final linear opacity inside the solid-header bounds", 0.85f, fullPartialPosition.red, 0.04f)
        assertEquals("Further scrolling must not change a revealed header",
            partialForeground.red, fullPartialPosition.red, .03f)
        assertColor(Color.White, pixel(pixels, 80f, tailY))
        assertColor(bodyColor, pixel(pixels, backgroundX, tailY))
        assertColor(bodyColor, pixel(pixels, backgroundX, bounds.bottom - 8f * density))

        rule.runOnIdle { effect = GlasmioTopBarEffect.UIKit }
        val film = rule.onNode(isDialog()).captureToImage().toPixelMap()
        assertTrue("The film samples the unfaded row", pixel(film, 80f, upperY).red > .85f)
        assertColor(bodyColor, pixel(film, backgroundX, tailY))
        assertEquals(12, list.firstVisibleItemIndex)
        assertEquals(header, rule.onNodeWithTag("sheet-chrome-header").fetchSemanticsNode().boundsInRoot)
        rule.runOnIdle { effect = GlasmioTopBarEffect.ProgressiveBlur }
        assertColor(middle, pixel(rule.onNode(isDialog()).captureToImage().toPixelMap(), 80f, middleY))

        rule.runOnIdle { reduceTransparency = true }
        rule.waitForIdle()
        val reduced = rule.onNode(isDialog()).captureToImage().toPixelMap()
        assertColor(canvas, pixel(reduced, backgroundX, upperY))
        assertColor(canvas, pixel(reduced, backgroundX, bounds.top + headerHeightPx - 4f * density))
        assertColor(Color.White, pixel(reduced, 80f, tailY))
        assertColor(bodyColor, pixel(reduced, backgroundX, bounds.bottom - 8f * density))
        rule.runOnIdle { scope.launch { list.scrollToItem(0) } }
        rule.waitUntil(10_000) { list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0 }
        val returned = rule.onNode(isDialog()).captureToImage().toPixelMap()
        assertColor(bodyColor, pixel(returned, backgroundX, upperY))
        assertColor(Color.White, pixel(returned, 80f, bodyY))
        rule.runOnIdle { reduceTransparency = false; bodyColor = Color(0xFFAA2211) }
        rule.waitForIdle()
        val redAction = actionColor(rule.onNode(isDialog()).captureToImage().toPixelMap())
        assertTrue("Sheet actions must sample the sheet body while the outside scene remains white: " +
            "blue=$blueAction, red=$redAction", maxOf(kotlin.math.abs(blueAction.red - redAction.red),
            kotlin.math.abs(blueAction.blue - redAction.blue)) > .08f)
        rule.onNodeWithTag("sheet-chrome-action").performClick()
        rule.runOnIdle { assertEquals("The sampling plane must not intercept sheet actions", 1, actionClicks) }
    }

    @Test fun sheetMaterialRendersOverTheNativeReferenceGradient() {
        lateinit var sheet: GlasmioSheetState
        lateinit var scope: CoroutineScope
        var visible by mutableStateOf(false)
        var dark by mutableStateOf(false)
        var table by mutableStateOf(false)
        var tableAlpha = 0f
        var density = 1f
        rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        rule.runOnUiThread { rule.activity.enableEdgeToEdge() }
        rule.setContent {
            GlasmioTheme(isDark = dark) {
                density = LocalDensity.current.density
                val gradient = remember {
                    Brush.verticalGradient(0f to Color(0xFF0088FF), 0.55f to Color(0xFF32ADE6), 1f to Color(0xFFFF8D28))
                }
                GlasmioBackdropHost(
                    modifier = Modifier.fillMaxSize(),
                    sampledContent = { Box(Modifier.fillMaxSize().background(gradient)) },
                    overlayContent = {
                        sheet = rememberGlasmioSheetState(skipPartiallyExpanded = false)
                        scope = rememberCoroutineScope()
                        GlasmioBottomSheet(
                            onDismissRequest = {},
                            visible = visible,
                            sheetState = sheet,
                            contentWindowInsets = { WindowInsets(top = 50.dp) },
                            contentNavigationBarInsets = { WindowInsets(bottom = 34.dp) },
                        ) {
                            val groupedBackground = LocalGlassColors.current.groupedBackground
                            SideEffect { tableAlpha = groupedBackground.alpha }
                            Column(Modifier.fillMaxSize().then(
                                if (table) Modifier.background(groupedBackground) else Modifier,
                            )) {
                                Text("Native material reference", Modifier.fillMaxWidth().height(80.dp).padding(24.dp))
                                if (table) {
                                    GlasmioSheetCardGroups(
                                        Modifier.fillMaxWidth().testTag("material-reference-card-groups"),
                                    ) {
                                        GlasmioCard(
                                            Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(40.dp)
                                                .testTag("material-reference-card"),
                                        ) { }
                                        GlasmioGroupedList(Modifier.padding(horizontal = 16.dp).testTag("material-reference-rows")) {
                                            repeat(6) { index -> GlasmioListRow("Item ${index + 1}",
                                                subtitle = "UIKit native sheet", showTopSeparator = index > 0) }
                                        }
                                    }
                                }
                            }
                        }
                    },
                )
            }
        }
        fun save(name: String, modal: Boolean = true) {
            val bitmap = (if (modal) rule.onNode(isDialog()) else rule.onRoot()).captureToImage().asAndroidBitmap()
            java.io.File(rule.activity.getExternalFilesDir(null), name).outputStream().use {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
        }
        fun rowSample(): Offset {
            val row = rule.onNodeWithTag("material-reference-rows").fetchSemanticsNode().boundsInRoot
            return Offset(row.right - 12f * density, row.top + 40f * density)
        }
        fun cardSample(): Offset =
            rule.onNodeWithTag("material-reference-card").fetchSemanticsNode().boundsInRoot.center
        fun sample(pixels: androidx.compose.ui.graphics.PixelMap, point: Offset): Color =
            pixels[point.x.toInt().coerceIn(0, pixels.width - 1), point.y.toInt().coerceIn(0, pixels.height - 1)]
        fun assertLightFill(bare: androidx.compose.ui.graphics.PixelMap) {
            rule.runOnIdle { assertEquals(0.55f, tableAlpha, 0.001f) }
            val drawn = rule.onNode(isDialog()).captureToImage().toPixelMap()
            val tableFill = Color(0xFFE2E2E7).copy(alpha = 0.55f)
            val cellFill = Color.White.copy(alpha = 0.55f)
            for (point in listOf(rowSample(), cardSample())) {
                val actual = sample(drawn, point)
                val expected = cellFill.compositeOver(tableFill.compositeOver(sample(bare, point)))
                assertEquals(expected.red * 255f, actual.red * 255f, 3f)
                assertEquals(expected.green * 255f, actual.green * 255f, 3f)
                assertEquals(expected.blue * 255f, actual.blue * 255f, 3f)
            }
        }
        fun assertDarkGlassTable(bare: androidx.compose.ui.graphics.PixelMap) {
            rule.runOnIdle { assertEquals(0f, tableAlpha, 0.001f) }
            val drawn = rule.onNode(isDialog()).captureToImage().toPixelMap()
            for (point in listOf(rowSample(), cardSample())) {
                val original = sample(bare, point)
                val transformed = sample(drawn, point)
                listOf(original.red to transformed.red, original.green to transformed.green, original.blue to transformed.blue).forEach { (base, result) ->
                    assertEquals((base + 0.06f).coerceAtMost(1f) * 255f, result * 255f, 3f)
                }
            }
        }
        fun assertOpaqueTable(cell: Color, canvas: Color) {
            val pixels = rule.onNode(isDialog()).captureToImage().toPixelMap()
            val point = rowSample()
            val actualCell = sample(pixels, point)
            val card = rule.onNodeWithTag("material-reference-card").fetchSemanticsNode().boundsInRoot
            val rows = rule.onNodeWithTag("material-reference-rows").fetchSemanticsNode().boundsInRoot
            val groups = rule.onNodeWithTag("material-reference-card-groups").fetchSemanticsNode().boundsInRoot
            assertEquals(groups.top, card.top, 0.5f)
            assertEquals(20f * density, rows.top - card.bottom, 0.5f)
            assertEquals(groups.bottom, rows.bottom, 0.5f)
            val actualCanvas = sample(pixels, Offset(card.center.x, card.top - 32f * density))
            val actualCard = sample(pixels, cardSample())
            listOf(actualCell to cell, actualCard to cell, actualCanvas to canvas).forEach { (actual, expected) ->
                assertEquals(expected.red * 255f, actual.red * 255f, 1f)
                assertEquals(expected.green * 255f, actual.green * 255f, 1f)
                assertEquals(expected.blue * 255f, actual.blue * 255f, 1f)
            }
        }
        rule.waitForIdle()
        save("sheet-reference-baseline.png", modal = false)
        rule.runOnIdle { visible = true }
        awaitSheetDetent(sheet, GlasmioSheetValue.Medium)
        val lightBare = rule.onNode(isDialog()).captureToImage().toPixelMap()
        save("sheet-reference-medium.png")
        rule.runOnIdle { scope.launch { sheet.expand() } }
        awaitSheetDetent(sheet, GlasmioSheetValue.Large)
        rule.waitForIdle()
        rule.onNodeWithText("Native material reference").assertIsDisplayed()
        val lightExpanded = rule.onNode(isDialog()).captureToImage().toPixelMap()
        assertEquals(Color(0xFFF5F5F4), lightExpanded[lightExpanded.width / 2, lightExpanded.height / 2])
        save("sheet-reference-large.png")
        rule.runOnIdle { scope.launch { sheet.partialExpand() } }
        awaitSheetDetent(sheet, GlasmioSheetValue.Medium)
        rule.runOnIdle { table = true }
        rule.waitForIdle()
        save("sheet-reference-table-medium.png")
        assertLightFill(lightBare)
        rule.mainClock.autoAdvance = false
        try {
            rule.runOnIdle { scope.launch { sheet.expand() } }
            rule.mainClock.advanceTimeUntil(1_000) { sheet.expansionProgress > 0.5f }
            rule.mainClock.advanceTimeBy(64)
            rule.runOnIdle {
                assertTrue("Expected the grouped background to fade in, alpha was $tableAlpha",
                    tableAlpha > 0.55f && tableAlpha < 1f)
            }
            val pixels = rule.onNode(isDialog()).captureToImage().toPixelMap()
            for (point in listOf(rowSample(), cardSample())) {
                val carrier = sample(pixels, point)
                assertTrue("The cell background must still be blending, color was $carrier",
                    minOf(carrier.red, carrier.green, carrier.blue) < 1f)
            }
        } finally {
            rule.mainClock.autoAdvance = true
        }
        awaitSheetDetent(sheet, GlasmioSheetValue.Large)
        save("sheet-reference-table-large.png")
        assertOpaqueTable(Color.White, Color(0xFFF5F5F4))
        rule.runOnIdle { scope.launch { sheet.partialExpand() } }
        awaitSheetDetent(sheet, GlasmioSheetValue.Medium)
        assertLightFill(lightBare)
        rule.runOnIdle { visible = false }
        awaitSheetDetent(sheet, GlasmioSheetValue.Hidden)
        rule.runOnIdle { assertFalse(sheet.isVisible) }
        rule.runOnIdle { dark = true; table = false; visible = true }
        awaitSheetDetent(sheet, GlasmioSheetValue.Medium)
        save("sheet-reference-dark-medium.png")
        val darkBare = rule.onNode(isDialog()).captureToImage().toPixelMap()
        rule.runOnIdle { table = true }
        rule.waitForIdle()
        save("sheet-reference-dark-table-medium.png")
        assertDarkGlassTable(darkBare)
        rule.runOnIdle { scope.launch { sheet.expand() } }
        awaitSheetDetent(sheet, GlasmioSheetValue.Large)
        save("sheet-reference-dark-table-large.png")
        assertOpaqueTable(Color(0xFF272729), Color(0xFF1C1C1E))
    }

    @Test fun systemBackDismissesAlertAndSheet() {
        content {
            var stage by remember { mutableIntStateOf(0) }
            if (stage == 0) {
                GlasmioAlertDialog(onDismissRequest = { stage = 1 }, title = "Alert fixture")
            }
            if (stage == 1) {
                GlasmioBottomSheet(onDismissRequest = { stage = 2 }) { Text("Sheet fixture") }
            }
            if (stage == 2) Text("Dismissed fixture")
        }
        rule.onNodeWithText("Alert fixture").assertIsDisplayed()
        pressSystemBack(rule)
        rule.waitUntil(10_000) {
            rule.onAllNodesWithText("Alert fixture").fetchSemanticsNodes().isEmpty() &&
                rule.onAllNodesWithText("Sheet fixture").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText("Alert fixture").assertDoesNotExist()
        rule.onNodeWithText("Sheet fixture").assertIsDisplayed()
        pressSystemBack(rule)
        rule.waitUntil(10_000) {
            rule.onAllNodesWithText("Sheet fixture").fetchSemanticsNodes().isEmpty() &&
                rule.onAllNodesWithText("Dismissed fixture").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText("Sheet fixture").assertDoesNotExist()
        rule.onNodeWithText("Dismissed fixture").assertIsDisplayed()
    }
}

@RunWith(AndroidJUnit4::class)
class SampleNavigationBehaviorTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private val tab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    private fun awaitSampleHome() {
        rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        try {
            rule.waitUntil(30_000) {
                rule.onAllNodes(tab and hasContentDescription("Home") and isSelected())
                    .fetchSemanticsNodes(atLeastOneRootRequired = false).size == 1 &&
                    rule.onAllNodesWithTag("catalog-materials-preview")
                        .fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
            }
        } catch (error: ComposeTimeoutException) {
            throw AssertionError("The sample's Home navigation did not become ready.\n" +
                searchNavigationDiagnostics("sample launch"), error)
        }
    }

    private fun awaitDisplayed(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        rule.waitUntil(10_000) {
            rule.onAllNodes(matcher).fetchSemanticsNodes(atLeastOneRootRequired = false).size == 1 &&
                rule.onNode(matcher).isDisplayed()
        }
        return rule.onNode(matcher).assertIsDisplayed()
    }

    private fun openCatalogEntry(route: String) {
        val entry = hasTestTag("catalog-$route")
        rule.onNode(hasScrollAction() and SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex) and
            hasAnyAncestor(hasTestTag("component-catalog"))).performScrollToNode(entry)
        rule.onNode(entry).assertIsDisplayed().performClick()
    }

    @Test fun sheetExamplesReopenAtTheTopWithoutLeavingTheDemo() {
        awaitSampleHome()
        openCatalogEntry("Sheets")
        val list = hasAnyAncestor(isDialog()) and SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex)
        fun range() = rule.onNode(list).fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        for (title in listOf("Full Sheet", "Sheet", "Non-Draggable Sheet")) {
            repeat(2) {
                awaitDisplayed(hasText(title) and hasClickAction()).performClick()
                awaitDisplayed(list)
                assertEquals(title, 0f, range().value(), 0f)
                // The fixed sheet can fit both cards without scrolling on a tall display.
                if (range().maxValue() > 0f) {
                    rule.onNode(list).performScrollToIndex(1)
                    assertTrue(title, range().value() > 0f)
                }
                rule.onNode(hasText("Done") and hasAnyAncestor(isDialog())).performClick()
                rule.waitUntil(10_000) { rule.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
            }
        }
    }

    @Test fun syncProgressUsesItsThinTrackAndCompactCardSpacing() {
        awaitSampleHome()
        openCatalogEntry("Indicators")
        val title = awaitDisplayed(hasText("Sync · 35%")).fetchSemanticsNode().boundsInRoot
        val track = awaitDisplayed(hasContentDescription("Sync progress")).fetchSemanticsNode().boundsInRoot
        val action = awaitDisplayed(hasText("Sync") and hasClickAction()).fetchSemanticsNode().boundsInRoot

        with(rule.density) {
            assertEquals(4.dp.toPx(), track.height, 1f)
            assertEquals(8.dp.toPx(), track.top - title.bottom, 1f)
            assertEquals(12.dp.toPx(), action.top - track.bottom, 1f)
        }
    }

    @Test fun liquidGlassSettingsSliderPersistsContinuousValuesAndItsDefaultDetent() {
        val context = rule.activity.applicationContext
        val initial = DemoPreferences.load(context, systemDark = false)
        try {
            initial.copy(reduceTransparency = false, glassDiffusion = DefaultGlassDiffusion).save(context)
            rule.activityRule.scenario.recreate()
            awaitSampleHome()
            rule.onNode(tab and hasContentDescription("Settings")).performClick()
            awaitDisplayed(hasTestTag("settings-liquid-glass")).performClick()

            val slider = hasTestTag("liquid-glass-diffusion-slider")
            awaitDisplayed(hasTestTag("liquid-glass-settings-content")).performScrollToNode(slider)
            awaitDisplayed(slider).performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(.37f)) }
            rule.runOnIdle {
                assertEquals(.37f, DemoPreferences.load(context, systemDark = false).glassDiffusion, .001f)
            }
            rule.onNode(slider).performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(DefaultGlassDiffusion)) }
            rule.runOnIdle {
                assertEquals(DefaultGlassDiffusion, DemoPreferences.load(context, systemDark = false).glassDiffusion, .001f)
            }
            val control = rule.onNode(slider)
            val initialTop = control.fetchSemanticsNode().boundsInRoot.top
            control.performTouchInput {
                down(center)
                moveTo(Offset(width * .7f, centerY))
                moveTo(Offset(width * .3f, centerY))
                cancel()
            }
            rule.runOnIdle {
                assertEquals(DefaultGlassDiffusion, DemoPreferences.load(context, systemDark = false).glassDiffusion, .001f)
            }
            assertEquals(DefaultGlassDiffusion, control.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current, .001f)
            control.performTouchInput {
                down(center)
                moveTo(Offset(width * .67f, centerY))
            }
            rule.runOnIdle {
                assertEquals(DefaultGlassDiffusion, DemoPreferences.load(context, systemDark = false).glassDiffusion, .001f)
            }
            control.performTouchInput {
                moveTo(center)
            }
            rule.runOnIdle {
                assertEquals(DefaultGlassDiffusion, DemoPreferences.load(context, systemDark = false).glassDiffusion, .001f)
            }
            control.performTouchInput {
                moveBy(Offset(0f, 42.dp.toPx()))
                moveTo(Offset(width * .8f, centerY))
            }
            assertTrue(control.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current > .75f)
            rule.runOnIdle {
                assertEquals(DefaultGlassDiffusion, DemoPreferences.load(context, systemDark = false).glassDiffusion, .001f)
            }
            control.performTouchInput { up() }
            rule.runOnIdle {
                assertTrue(DemoPreferences.load(context, systemDark = false).glassDiffusion > .8f)
            }
            assertEquals(initialTop, control.fetchSemanticsNode().boundsInRoot.top, 1f)
            val saved = rule.runOnIdle { DemoPreferences.load(context, systemDark = false).glassDiffusion }
            control.performTouchInput {
                click(Offset(26.dp.toPx(), centerY))
                click(Offset(width - 26.dp.toPx(), centerY))
            }
            rule.runOnIdle {
                assertEquals(saved, DemoPreferences.load(context, systemDark = false).glassDiffusion, .001f)
            }
        } finally {
            initial.save(context)
            rule.activityRule.scenario.recreate()
        }
    }

    @Test fun catalogGlassPreviewOpensMaterialsAndReturnsHome() {
        awaitSampleHome()
        val previewButton = hasClickAction() and hasAnyAncestor(hasTestTag("catalog-materials-preview"))
        awaitDisplayed(previewButton).performTouchInput { click() }
        awaitDisplayed(hasText("Regular Small"))
        awaitDisplayed(tab and hasContentDescription("Home")).assertIsSelected()
        rule.onNode(tab and hasContentDescription("Search")).assertIsDisplayed()
        awaitDisplayed(hasContentDescription("Back") and hasClickAction()).performTouchInput { click() }
        awaitSampleHome()
        awaitDisplayed(previewButton)
        rule.onNode(tab and hasContentDescription("Home")).assertIsSelected()
    }

    @Test fun materialsEllipsisSeparatesItsCheckableRowAndAlignsTheActionIcons() {
        awaitSampleHome()
        rule.onNode(tab and hasContentDescription("Materials")).performClick()
        awaitDisplayed(hasText("Regular Small"))
        val anchor = hasContentDescription("Example menu") and hasClickAction()
        rule.onNode(hasScrollAction() and SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex))
            .performScrollToNode(anchor)
        awaitDisplayed(anchor).performTouchInput { click() }

        val inPopup = hasAnyAncestor(isPopup())
        val popupRow = inPopup and hasClickAction()
        val merge = awaitDisplayed(popupRow and hasText("Merge Actions")).assertIsSelected()
        rule.onNode(popupRow and hasText("Separate Actions")).assertDoesNotExist()
        val like = awaitDisplayed(popupRow and hasText("Like"))
        like.assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
        awaitDisplayed(popupRow and hasText("Reset"))
        fun titleLeft(title: String) = rule.onNode(inPopup and hasText(title), useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot.left

        val titleInset = with(rule.density) {
            val leadingInset = 16.dp.roundToPx()
            val checkAndGap = 20.dp.roundToPx() + 2.dp.roundToPx()
            val iconAndGap = 20.dp.roundToPx() + 12.dp.roundToPx()
            (leadingInset + checkAndGap + iconAndGap).toFloat()
        }
        assertEquals(titleInset, titleLeft("Merge Actions") - merge.fetchSemanticsNode().boundsInRoot.left, 1f)
        assertEquals(titleLeft("Like"), titleLeft("Merge Actions"), 1f)
        assertEquals(titleLeft("Like"), titleLeft("Reset"), 1f)
        val rowGap = like.fetchSemanticsNode().boundsInRoot.top - merge.fetchSemanticsNode().boundsInRoot.bottom
        assertEquals(with(rule.density) { 20.dp.roundToPx().toFloat() }, rowGap, 1f)

        merge.performClick()
        rule.waitUntil(10_000) { rule.onAllNodes(isPopup()).fetchSemanticsNodes().isEmpty() }
        awaitDisplayed(anchor).performTouchInput { click() }
        awaitDisplayed(popupRow and hasText("Merge Actions")).assertIsNotSelected()
        assertEquals(titleLeft("Like"), titleLeft("Merge Actions"), 1f)
    }

    @Test fun sampleLaunchesAndNavigatesWithItsRealAssets() {
        awaitSampleHome()
        rule.onNode(tab and hasContentDescription("Materials")).performClick()
        awaitDisplayed(hasText("Regular Small"))
        rule.onNode(tab and hasContentDescription("About")).performClick().assertIsSelected()
        awaitDisplayed(hasText("Apache License 2.0"))
        rule.activityRule.scenario.recreate()
        rule.waitUntil(30_000) {
            rule.onAllNodesWithText("Apache License 2.0").fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
        rule.onNode(tab and hasContentDescription("About")).assertIsSelected()
        rule.onNodeWithContentDescription("Search").performClick()
        awaitDisplayed(hasText("Search Components"))
        rule.waitUntil(10_000) {
            var focused = false
            rule.activityRule.scenario.onActivity { focused = it.hasWindowFocus() }
            focused
        }
        // Navigation owns this assertion; make platform keyboard startup independent of Back.
        rule.waitForIdle()
        rule.activityRule.scenario.onActivity { activity ->
            val input = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            input.hideSoftInputFromWindow(activity.window.decorView.windowToken, 0)
        }
        rule.waitUntil(10_000) { !imeVisible() }
        rule.waitForIdle()
        val beforeBack = searchNavigationDiagnostics("before Back")
        // The IME can still consume legacy Back keys after its inset disappears.
        // Exercise the Activity's navigation callback, as the predictive Back fixture does.
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        val selectedAboutTab = tab and hasContentDescription("About") and isSelected()
        try {
            rule.waitUntil(10_000) {
                rule.onAllNodes(selectedAboutTab).fetchSemanticsNodes().size == 1 &&
                    rule.onAllNodesWithText("Search Components").fetchSemanticsNodes().isEmpty()
            }
        } catch (error: ComposeTimeoutException) {
            val afterBack = searchNavigationDiagnostics("after Back")
            android.util.Log.e("GlasmioDeviceTest", afterBack)
            throw AssertionError("Back did not restore the About page.\n$beforeBack\n$afterBack", error)
        }
        rule.onNode(tab and hasContentDescription("About")).assertIsSelected()
        rule.onNodeWithText("Search Components").assertDoesNotExist()
        rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText)).assertDoesNotExist()
    }

    private fun searchNavigationDiagnostics(stage: String): String {
        var window = ""
        rule.activityRule.scenario.onActivity { activity ->
            val input = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            val view = activity.window.decorView
            window = "lifecycle=${activity.lifecycle.currentState}, windowFocus=${activity.hasWindowFocus()}, " +
                "currentFocus=${activity.currentFocus}, ime=" +
                "${view.rootWindowInsets?.isVisible(android.view.WindowInsets.Type.ime())}, " +
                "inputActive=${input.isActive}, acceptingText=${input.isAcceptingText}"
        }
        val semantics = runCatching { rule.onRoot(useUnmergedTree = true).printToString(maxDepth = 8) }
            .getOrElse { "Semantics unavailable: $it" }
        return "$stage at Compose time ${rule.mainClock.currentTime}: $window\n$semantics"
    }

    private fun imeVisible(): Boolean {
        var visible = false
        rule.activityRule.scenario.onActivity {
            visible = it.window.decorView.rootWindowInsets?.isVisible(android.view.WindowInsets.Type.ime()) == true
        }
        return visible
    }

    @Test fun floatingSearchFiltersCancelsAndStartsEmptyOnReentry() {
        awaitSampleHome()
        rule.onNodeWithContentDescription("Search").performClick()
        val editor = SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText)
        val input = awaitDisplayed(editor)
        val searchSurface = rule.onNodeWithTag("GlasmioSearchFieldSurface", useUnmergedTree = true).assertHeightIsEqualTo(44.dp)
        val cancelSurface = rule.onNodeWithTag("GlasmioSearchCancelSurface", useUnmergedTree = true).assertHeightIsEqualTo(44.dp)
        rule.onNode(hasContentDescription("Back") and hasClickAction()).assertDoesNotExist()
        val screen = rule.onRoot().fetchSemanticsNode().boundsInRoot
        fun assertPortraitSearchSpacing(sideMargin: Dp) {
            val searchBounds = searchSurface.fetchSemanticsNode().boundsInRoot
            val cancelBounds = cancelSurface.fetchSemanticsNode().boundsInRoot
            val gap = maxOf(searchBounds.left, cancelBounds.left) - minOf(searchBounds.right, cancelBounds.right)
            assertEquals(with(rule.density) { 10.dp.toPx() }, gap, 1f)
            var navInsets = android.graphics.Insets.NONE
            rule.activityRule.scenario.onActivity {
                navInsets = it.window.decorView.rootWindowInsets?.getInsets(android.view.WindowInsets.Type.navigationBars())
                    ?: android.graphics.Insets.NONE
            }
            val margin = with(rule.density) { sideMargin.roundToPx() }
            assertEquals((margin + navInsets.left).toFloat(), minOf(searchBounds.left, cancelBounds.left) - screen.left, 1f)
            assertEquals((margin + navInsets.right).toFloat(), screen.right - maxOf(searchBounds.right, cancelBounds.right), 1f)
        }
        val portrait = screen.width < screen.height
        if (portrait) {
            rule.waitUntil(10_000) { imeVisible() }
            rule.waitUntil(10_000) { runCatching { assertPortraitSearchSpacing(8.dp) }.isSuccess }
        }
        val inputBounds = input.fetchSemanticsNode().boundsInRoot
        assertTrue("Search must float in the lower half of the screen", inputBounds.top > screen.height * 0.4f)
        input.performTextInput("Controls")
        awaitDisplayed(hasText("Controls") and hasClickAction() and !editor)
        if (portrait) {
            input.performImeAction()
            rule.waitUntil(10_000) { !imeVisible() }
            rule.waitUntil(10_000) {
                runCatching { assertPortraitSearchSpacing(GlasmioAdaptiveNavigationDefaults.PortraitLayoutSideMargin) }.isSuccess
            }
        }
        rule.onNodeWithContentDescription("Cancel").performClick()
        rule.waitUntil(10_000) {
            rule.onAllNodesWithContentDescription("Search").fetchSemanticsNodes().isNotEmpty() &&
                rule.onAllNodes(editor).fetchSemanticsNodes().isEmpty()
        }
        rule.onNode(editor).assertDoesNotExist()
        rule.onNodeWithContentDescription("Search").performClick()
        awaitDisplayed(editor).assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
        rule.onNodeWithContentDescription("Cancel").performClick()
    }

    @Test fun toolbarBackMenuListsAncestorsAndReturnsToTheSelectedPage() {
        awaitSampleHome()
        openCatalogEntry("Search")
        val editor = SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText)
        val back = hasContentDescription("Back") and hasClickAction()
        awaitDisplayed(editor)
        awaitDisplayed(back)
        awaitDisplayed(hasText("Materials") and hasText("Light, depth, and refraction") and hasClickAction())
            .performClick()
        awaitDisplayed(hasText("Adaptive Glass") and hasClickAction()).performClick()
        awaitDisplayed(hasTestTag("adaptive-glass-block"))

        awaitDisplayed(back).assert(SemanticsMatcher.keyIsDefined(SemanticsActions.OnLongClick))
            .performTouchInput { longClick() }
        val popupRow = hasAnyAncestor(isPopup()) and hasClickAction()
        val materials = awaitDisplayed(popupRow and hasText("Materials"))
        val search = awaitDisplayed(popupRow and hasText("Search"))
        val home = awaitDisplayed(popupRow and hasText("Glasmio"))
        val rowTops = listOf(materials, search, home).map { it.fetchSemanticsNode().boundsInRoot.top }
        assertTrue("Parents appear from nearest to farthest", rowTops.zipWithNext().all { (a, b) -> a < b })
        rule.onNode(popupRow and hasText("Adaptive Glass")).assertDoesNotExist()

        rule.mainClock.autoAdvance = false
        try {
            search.performClick()
            rule.mainClock.advanceTimeBy(48)
            // The destination becomes active while the menu is still retracting.
            rule.onNode(editor).assertExists()
            rule.onNode(isPopup()).assertExists()
        } finally {
            rule.mainClock.autoAdvance = true
        }
        awaitDisplayed(editor)
        rule.onNode(isPopup()).assertDoesNotExist()
        awaitDisplayed(back).performTouchInput { longClick() }
        awaitDisplayed(popupRow and hasText("Glasmio")).performClick()
        awaitDisplayed(hasTestTag("component-catalog"))
        rule.onNode(isPopup()).assertDoesNotExist()
        rule.onNode(back).assertDoesNotExist()
    }

    @Test fun siblingComponentsUseTabMotionButTheirBackUsesPageMotion() {
        val home = sampleEntryKey("Home")
        val lists = sampleEntryKey("Lists", "Home", level = 1)
        val menus = sampleEntryKey("Menus", "Home", level = 1)
        val search = sampleEntryKey("Search", "Home", level = 2)
        assertTrue(sampleUsesTabTransition(lists, menus))
        assertTrue(sampleUsesTabTransition("Lists#Home#legacy-entry", menus))
        assertTrue(sampleUsesTabTransition(menus, sampleEntryKey("SettingsTab")))
        assertFalse(sampleUsesTabTransition(lists, search))
        assertFalse(sampleUsesTabTransition(menus, home))
    }

    @Test fun floatingSearchCanScrollTheLastBrowseRowAboveTheKeyboard() {
        awaitSampleHome()
        rule.onNodeWithContentDescription("Search").performClick()
        awaitDisplayed(hasImeAction(ImeAction.Search))
        rule.waitUntil(10_000) { imeVisible() }

        val lastRow = hasText("Typography") and hasClickAction()
        val list = rule.onNode(hasScrollAction() and SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex))
        list.performScrollToNode(lastRow)
        list.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 10_000f) }

        var keyboardTop = 0f
        rule.activityRule.scenario.onActivity { activity ->
            val decor = activity.window.decorView
            val ime = requireNotNull(decor.rootWindowInsets).getInsets(android.view.WindowInsets.Type.ime())
            keyboardTop = (decor.height - ime.bottom).toFloat()
        }
        val rowBottom = rule.onNode(lastRow).assertIsDisplayed().fetchSemanticsNode().boundsInWindow.bottom
        assertTrue("The final browse row must be fully above the IME", rowBottom <= keyboardTop + 1f)
    }

    @Test fun floatingSearchFindsDescriptionsAndKeepsOriginalRoutes() {
        awaitSampleHome()
        rule.onNodeWithContentDescription("Search").performClick()
        val editor = SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText)
        val input = awaitDisplayed(editor)
        input.performTextInput("  sLiDeRs  ")
        awaitDisplayed(hasText("Controls") and hasClickAction() and !editor)
        rule.onNode(hasText("Navigation") and hasClickAction() and !editor).assertDoesNotExist()
        // These independently exercise the display title and the retained route name.
        for (query in listOf("  TYPOGRAPHY  ", "Dynamic Type")) {
            input.performTextReplacement(query)
            awaitDisplayed(hasText("Typography") and hasClickAction() and !editor)
            rule.onNode(hasText("Controls") and hasClickAction() and !editor).assertDoesNotExist()
        }
        rule.onNode(hasText("Typography") and hasClickAction() and !editor).performTouchInput { click() }
        awaitDisplayed(hasContentDescription("Dynamic Type size"))
        rule.onNode(editor).assertDoesNotExist()
    }

    @Test fun floatingSearchRecoversFromNoResultsWithWhitespaceQuery() {
        awaitSampleHome()
        rule.onNodeWithContentDescription("Search").performTouchInput { click() }
        val editor = hasImeAction(ImeAction.Search)
        val input = awaitDisplayed(editor)
        input.performTextInput("__no_such_component__")
        awaitDisplayed(hasText("No Results"))
        rule.onNode(hasText("Controls") and hasClickAction() and !editor).assertDoesNotExist()
        input.performTextReplacement("   ")
        val controls = awaitDisplayed(hasText("Controls") and hasClickAction() and !editor)
        rule.onNodeWithText("No Results").assertDoesNotExist()
        controls.performTouchInput { click() }
        awaitDisplayed(hasText("Enabled"))
        rule.onNode(editor).assertDoesNotExist()
    }

    @Test fun dynamicTypePickerChangesTheRenderedSemanticStyle() {
        awaitSampleHome()
        openCatalogEntry("Text Styles and Dynamic Type")
        val initialHeight = rule.onAllNodesWithText("Large Title")[0]
            .fetchSemanticsNode().boundsInRoot.height
        rule.onNode(hasText("Large") and hasClickAction()).performClick()
        rule.onNodeWithText("AX1").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithText("Large").fetchSemanticsNodes().isEmpty() }
        val title = rule.onAllNodesWithText("Large Title")[0].performScrollTo()
        val layouts = mutableListOf<TextLayoutResult>()
        title.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val style = layouts.single().layoutInput.style
        assertEquals(with(rule.density) { 44.dp.toSp() }, style.fontSize)
        assertEquals(with(rule.density) { 52.dp.toSp() }, style.lineHeight)
        // Android preserves the loaded font's rounded ascent/descent outside the
        // requested line box. Verify growth without forcing the glyphs to clip.
        assertTrue(title.fetchSemanticsNode().boundsInRoot.height > initialHeight)
    }

    @Test fun rootNavigationCompactsOnScrollAndExpandsWithoutChangingTheTab() {
        awaitSampleHome()
        rule.onAllNodes(tab).assertCountEquals(5)
        rule.onNode(hasScrollAction() and SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex)).performTouchInput {
            swipeUp(startY = height * 0.75f, endY = height * 0.3f, durationMillis = 400)
        }
        rule.waitUntil(10_000) { rule.onAllNodes(tab).fetchSemanticsNodes().size == 2 }
        rule.onNode(tab and hasContentDescription("Home")).assertIsSelected()
        // A short interior reversal must retain UIKit's minimized state. Reveal the existing
        // destinations through the compact control, without selecting a different route.
        rule.onNode(hasScrollAction() and SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex)).performTouchInput {
            swipeDown(startY = height * 0.45f, endY = height * 0.55f, durationMillis = 1_000)
        }
        rule.onAllNodes(tab).assertCountEquals(2)
        rule.onNode(tab and hasContentDescription("Home")).assertIsSelected().performClick()
        rule.waitUntil(10_000) { rule.onAllNodes(tab).fetchSemanticsNodes().size == 5 }
        rule.onNode(tab and hasContentDescription("Home")).assertIsSelected()
        rule.onNode(tab and hasContentDescription("Materials")).performClick().assertIsSelected()
        awaitDisplayed(hasText("Regular Small"))
        rule.onAllNodes(tab).assertCountEquals(5)
    }

    @Test fun tabSwitchRestoresItsLastPageAndTheDetailDrivesBottomBarScroll() {
        awaitSampleHome()
        openCatalogEntry("Lists")
        awaitDisplayed(hasContentDescription("Show grid")).performClick()
        val grid = hasTestTag("lists-demo-grid")
        awaitDisplayed(grid).performTouchInput {
            swipeUp(startY = height * 0.75f, endY = height * 0.3f, durationMillis = 400)
        }
        rule.waitUntil(10_000) { rule.onAllNodes(tab).fetchSemanticsNodes().size == 2 }
        awaitDisplayed(tab and hasContentDescription("Home")).assertIsSelected().performTouchInput { click() }
        rule.waitUntil(10_000) { rule.onAllNodes(tab).fetchSemanticsNodes().size == 5 }
        awaitDisplayed(grid)
        awaitDisplayed(hasContentDescription("Show list"))
        awaitDisplayed(tab and hasContentDescription("Materials")).performClick()
        awaitDisplayed(hasText("Regular Small"))
        rule.onNode(hasText("Adaptive Glass") and hasClickAction()).performScrollTo().performClick()
        awaitDisplayed(hasTestTag("adaptive-glass-block"))
        awaitDisplayed(tab and hasContentDescription("Home")).performClick().assertIsSelected()
        awaitDisplayed(hasContentDescription("Show list"))
        awaitDisplayed(tab and hasContentDescription("Materials")).performClick()
        awaitDisplayed(hasTestTag("adaptive-glass-block"))
        awaitDisplayed(tab and hasContentDescription("Home")).performClick()
        awaitDisplayed(hasContentDescription("Show list"))
        awaitDisplayed(tab and hasContentDescription("Home")).assertIsSelected().performTouchInput { click() }
        awaitSampleHome()
        awaitDisplayed(tab and hasContentDescription("Materials")).performTouchInput { click() }
        awaitDisplayed(hasTestTag("adaptive-glass-block"))
        awaitDisplayed(tab and hasContentDescription("Home")).performTouchInput { click() }
        awaitSampleHome()

        awaitDisplayed(tab and hasContentDescription("Materials")).performTouchInput { click() }
        awaitDisplayed(hasTestTag("adaptive-glass-block"))
        awaitDisplayed(tab and hasContentDescription("Materials")).assertIsSelected().performTouchInput { click() }
        awaitDisplayed(hasText("Regular Small"))
        awaitDisplayed(tab and hasContentDescription("Home")).performTouchInput { click() }
        awaitSampleHome()
        awaitDisplayed(tab and hasContentDescription("Materials")).performTouchInput { click() }
        awaitDisplayed(hasText("Regular Small"))
    }

    @Test fun toolbarMenuOpensAndClosesFromItsRealAnchor() {
        awaitSampleHome()
        openCatalogEntry("Menus")
        awaitDisplayed(hasContentDescription("Menu")).performClick()
        rule.onNodeWithText("Favorite").assertIsDisplayed()
        rule.onNodeWithText("Unavailable").assertIsNotEnabled()
        rule.onNodeWithText("Favorite").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithText("Favorite").fetchSemanticsNodes().isEmpty() }
        rule.onNodeWithContentDescription("Menu").assertIsDisplayed().performClick()
        rule.onNodeWithText("Favorite").assertIsDisplayed()
        pressSystemBack(rule)
        rule.waitUntil(10_000) { rule.onAllNodesWithText("Favorite").fetchSemanticsNodes().isEmpty() }
        rule.onNodeWithContentDescription("Menu").assertIsDisplayed()
    }

    @Test fun popoverDarkModeOnlyRespondsToTheSwitch() {
        awaitSampleHome()
        openCatalogEntry("Menus")
        awaitDisplayed(hasText("Popover") and hasClickAction()).performTouchInput { click() }
        val label = awaitDisplayed(hasText("Dark Mode"))
        val row = rule.onNodeWithTag("popover-dark-mode").assertHeightIsEqualTo(44.dp)
        val rowLeft = row.fetchSemanticsNode().boundsInRoot.left
        val labelLeft = label.fetchSemanticsNode().boundsInRoot.left
        val menuInset = with(rule.density) { 16.dp.roundToPx().toFloat() }
        assertEquals(menuInset, labelLeft - rowLeft, 1f)
        val darkMode = awaitDisplayed(hasContentDescription("Dark Mode") and
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
        fun switchState() = darkMode.fetchSemanticsNode().config[SemanticsProperties.ToggleableState]
        val initial = switchState()
        label.assertHasNoClickAction().performTouchInput { click() }
        assertEquals(initial, switchState())

        try {
            darkMode.performTouchInput { click() }
            assertNotEquals(initial, switchState())
            label.assertIsDisplayed()
        } finally {
            if (switchState() != initial) darkMode.performClick()
        }
    }


    @Test fun fpsLowUsesActiveFrameCostsAndRetainsRealStalls() {
        val period = 16_666_667L
        val onTime = activeFrameDurationNanos(24_000_000L, 33_333_334L, period, false)!!
        assertEquals(period, onTime)
        assertEquals(-1, onePercentLowFps(LongArray(99) { onTime }))
        assertEquals(60, onePercentLowFps(LongArray(100) { onTime }))
        assertNull(activeFrameDurationNanos(5_000_000_000L, period, period, true))
        assertNull(activeFrameDurationNanos(-1L, period, period, false))
        assertNull(activeFrameDurationNanos(period, 0L, period, false))

        val stalled = activeFrameDurationNanos(100_000_000L, period, period, false)!!
        assertEquals(100_000_000L, stalled)
        assertEquals(10, onePercentLowFps(LongArray(100) { if (it == 0) stalled else onTime }))
        assertEquals(13, onePercentLowFps(LongArray(200) {
            when (it) { 0 -> stalled; 1 -> 50_000_000L; else -> onTime }
        }))
        val highRefresh = activeFrameDurationNanos(6_000_000L, 8_333_333L, 8_333_333L, false)!!
        assertEquals(120, onePercentLowFps(LongArray(100) { highRefresh }))
    }

    @Test fun settingsControlDemoOptionsAndKeepPreferenceExamplesInControls() {
        awaitSampleHome()
        val context = rule.activity.applicationContext
        val systemDark = (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val initial = DemoPreferences.load(context, systemDark)
        val toggle = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)
        fun option(tag: String) = rule.onNode(toggle and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true)
        fun awaitSettings(previous: MainActivity? = null) {
            rule.waitUntil(30_000) {
                runCatching {
                    (previous == null || rule.activity !== previous) &&
                        rule.onAllNodesWithTag("settings-hdr-effects")
                            .fetchSemanticsNodes(atLeastOneRootRequired = false).size == 1 &&
                        rule.onAllNodes(tab and hasContentDescription("Settings") and isSelected())
                            .fetchSemanticsNodes(atLeastOneRootRequired = false).size == 1
                }.getOrDefault(false)
            }
        }
        try {
            DemoPreferences(dark = false).save(context)
            rule.activityRule.scenario.recreate()
            awaitSampleHome()
            rule.activityRule.scenario.onActivity {
                assertEquals(android.content.pm.ActivityInfo.COLOR_MODE_DEFAULT, it.window.colorMode)
            }
            rule.onNodeWithTag("demo-fps-counter").assertDoesNotExist()
            rule.onNode(tab and hasContentDescription("Settings")).performClick().assertIsSelected()
            awaitSettings()
            option("settings-top-app-bar-progressive-blur").assertIsOff().performScrollTo().performClick()
            option("settings-top-app-bar-progressive-blur").assertIsOn()
            assertTrue(DemoPreferences.load(context, systemDark).topAppBarProgressiveBlur)
            option("settings-hdr-effects").assertIsOff()
            option("settings-fps-counter").assertIsOff()
            rule.onNodeWithText("Disabled Preference").assertDoesNotExist()
            rule.onNodeWithText("Name").assertDoesNotExist()
            rule.onNodeWithContentDescription("Dark Appearance").performScrollTo().performClick()
            rule.onNodeWithContentDescription("Right to Left").performScrollTo().performClick()
            rule.onNodeWithContentDescription("Separate Navigation Item").performScrollTo().performClick()
            val alwaysExpand = rule.onNodeWithContentDescription("Always Expand Navigation Bar")
            assertFalse(DemoPreferences.load(context, systemDark).alwaysExpandNavigationBar)
            alwaysExpand.performScrollTo().performClick()
            val beforeHdr = rule.activity
            option("settings-hdr-effects").performScrollTo().performClick()
            awaitSettings(beforeHdr)
            option("settings-hdr-effects").assertIsOn()
            option("settings-top-app-bar-progressive-blur").assertIsOn().performScrollTo().performClick()
            assertFalse(DemoPreferences.load(context, systemDark).topAppBarProgressiveBlur)

            val beforeReduce = rule.activity
            rule.onNodeWithContentDescription("Reduce Transparency").performScrollTo().performClick()
            awaitSettings(beforeReduce)
            option("settings-hdr-effects").assertIsOn().assertIsNotEnabled()
            rule.activityRule.scenario.onActivity {
                assertEquals(android.content.pm.ActivityInfo.COLOR_MODE_DEFAULT, it.window.colorMode)
            }
            assertEquals(DemoPreferences(dark = true, reduceTransparency = true, hdrEffects = true,
                rtl = true, separateNavigationItem = false, alwaysExpandNavigationBar = true),
                DemoPreferences.load(context, systemDark = false))
            val beforeRestore = rule.activity
            rule.onNodeWithContentDescription("Reduce Transparency").performScrollTo().performClick()
            awaitSettings(beforeRestore)
            option("settings-hdr-effects").assertIsEnabled().assertIsOn()
            option("settings-fps-counter").performScrollTo().performClick()
            option("settings-fps-counter").assertIsOn()
            rule.onNodeWithTag("demo-fps-counter").assertIsDisplayed()
            assertEquals(DemoPreferences(dark = true, hdrEffects = true, fpsCounter = true,
                rtl = true, separateNavigationItem = false, alwaysExpandNavigationBar = true),
                DemoPreferences.load(context, systemDark = false))

            rule.activityRule.scenario.recreate()
            awaitSettings()
            option("settings-hdr-effects").assertIsOn()
            option("settings-fps-counter").assertIsOn()
            rule.onNodeWithTag("demo-fps-counter").assertIsDisplayed()
            option("settings-fps-counter").performScrollTo().performClick()
            rule.onNodeWithTag("demo-fps-counter").assertDoesNotExist()
            val beforeSdr = rule.activity
            option("settings-hdr-effects").performScrollTo().performClick()
            awaitSettings(beforeSdr)
            option("settings-hdr-effects").assertIsOff()
            rule.activityRule.scenario.onActivity {
                assertEquals(android.content.pm.ActivityInfo.COLOR_MODE_DEFAULT, it.window.colorMode)
            }
            if (rule.onAllNodes(tab).fetchSemanticsNodes().size < 5) {
                rule.onNode(tab and hasContentDescription("Settings")).performClick()
                rule.waitUntil(10_000) { rule.onAllNodes(tab).fetchSemanticsNodes().size == 5 }
            }
            rule.onNode(tab and hasContentDescription("Home")).performClick().assertIsSelected()
            val scrollable = hasScrollAction() and SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex)
            rule.onNode(scrollable).performTouchInput {
                swipeUp(startY = height * 0.75f, endY = height * 0.3f, durationMillis = 400)
            }
            rule.onAllNodes(tab).assertCountEquals(5)
            rule.onNodeWithText("Preferences").assertDoesNotExist()
            openCatalogEntry("Controls")
            awaitDisplayed(hasText("Enabled"))
            rule.onNode(scrollable).performScrollToNode(hasText("Preference Rows"))
            rule.onNodeWithText("Preference Rows").assertIsDisplayed()
            rule.onNode(scrollable).performScrollToNode(hasText("Switch Preference"))
            rule.onNodeWithText("Switch Preference").assertIsDisplayed()
            rule.onNode(scrollable).performScrollToNode(hasText("Name"))
            rule.onNodeWithText("Name").assertIsDisplayed()
            rule.onNode(scrollable).performScrollToNode(hasText("Appearance Choice"))
            rule.onNodeWithText("Appearance Choice").assertIsDisplayed()
            rule.onNode(scrollable).performScrollToNode(hasText("Disabled Preference"))
            rule.onNodeWithContentDescription("Disabled Preference").assertIsDisplayed().assertIsNotEnabled()
            rule.onNodeWithText("HDR Effects").assertDoesNotExist()
            rule.onNodeWithText("FPS Counter").assertDoesNotExist()
        } finally {
            initial.save(context)
            rule.activityRule.scenario.recreate()
        }
    }

    @Test fun headerTitleUsesThePageStyleBeforeItsScrollStateIsBound() {
        val home = SampleHeaderEntry(alwaysCompact = false)
        val compact = SampleHeaderEntry(alwaysCompact = true)
        val homeHeader = home.scroll
        assertEquals(0f, homeHeader.collapseProgress(), 0f)
        assertEquals(1f, compact.scroll.collapseProgress(), 0f)

        val scrolledProgress = mutableFloatStateOf(1f)
        home.collapseProgress = scrolledProgress
        assertEquals(1f, homeHeader.collapseProgress(), 0f)
        scrolledProgress.floatValue = 0f
        assertEquals(0f, homeHeader.collapseProgress(), 0f)
    }

    @Test fun settingsScrollShowsTheCenteredTitleAndSurvivesRootTabSwitches() {
        awaitSampleHome()
        rule.onNode(tab and hasContentDescription("Settings")).performClick().assertIsSelected()
        val scrollable = hasScrollAction() and SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex)
        val titleInBody = hasText("Settings") and hasAnyAncestor(scrollable)
        val toolbarTitle = hasText("Settings") and !hasAnyAncestor(scrollable) and !tab and !hasAnyAncestor(tab)
        awaitDisplayed(titleInBody)
        val initialLarge = rule.onAllNodes(titleInBody).fetchSemanticsNodes().maxByOrNull { it.boundsInRoot.height }
            ?: error("Settings must initially show its large title")
        assertTrue(initialLarge.boundsInRoot.height > with(rule.density) { 28.dp.toPx() })
        val initialContrast = visibleContrast(rule.onNode(toolbarTitle))

        // Exercise the real LazyColumn action. A page shorter than its viewport cannot satisfy this transition.
        rule.onNode(scrollable).performScrollToIndex(1)
        rule.waitForIdle()
        val compactTitle = rule.onNode(toolbarTitle).assertIsDisplayed()
        val titleBounds = compactTitle.fetchSemanticsNode().boundsInRoot
        val viewport = rule.onRoot().fetchSemanticsNode().boundsInRoot
        assertEquals(viewport.center.x, titleBounds.center.x, with(rule.density) { 1.dp.toPx() })
        val afterContrast = visibleContrast(compactTitle)
        assertTrue("The toolbar title must actually become visible after scrolling", afterContrast > 0.25f && afterContrast > initialContrast + 0.15f)
        val oldLarge = rule.onAllNodes(SemanticsMatcher("original Settings large title") { it.id == initialLarge.id })
            .fetchSemanticsNodes()
        val toolbarBottom = titleBounds.bottom + with(rule.density) { 20.dp.toPx() }
        assertTrue("The large title must leave the body viewport", oldLarge.isEmpty() || oldLarge.all { it.boundsInRoot.bottom <= toolbarBottom })

        rule.onNode(tab and hasContentDescription("About")).performClick().assertIsSelected()
        rule.onNode(tab and hasContentDescription("Settings")).performClick().assertIsSelected()
        rule.onAllNodes(tab).assertCountEquals(5)
        awaitDisplayed(toolbarTitle)
        assertTrue("Returning to Settings must retain its scrolled title state", visibleContrast(rule.onNode(toolbarTitle)) > 0.25f)
    }

    private fun visibleContrast(node: SemanticsNodeInteraction): Float {
        val pixels = node.captureToImage().toPixelMap()
        var darkest = 1f
        var lightest = 0f
        for (y in 0 until pixels.height) for (x in 0 until pixels.width) {
            val pixel = pixels[x, y]
            val brightness = (pixel.red + pixel.green + pixel.blue) / 3f * pixel.alpha + 0.5f * (1f - pixel.alpha)
            darkest = minOf(darkest, brightness)
            lightest = maxOf(lightest, brightness)
        }
        return lightest - darkest
    }

}

package io.github.neoruaa.glasmio.sample

import android.os.Build
import android.os.Bundle
import android.graphics.Typeface
import android.graphics.BitmapFactory
import android.graphics.fonts.Font as NativeFont
import android.graphics.fonts.FontFamily as NativeFontFamily
import android.graphics.fonts.FontStyle as NativeFontStyle
import android.content.pm.PackageManager
import android.content.Context
import android.content.res.Configuration
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.AndroidFont
import androidx.compose.ui.text.font.FontLoadingStrategy
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.core.view.WindowCompat
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.Scene
import io.github.neoruaa.glasmio.scaffold.navigation.GlasmioDecoratedNavDisplay
import io.github.neoruaa.glasmio.scaffold.navigation.GlasmioNavHeaderMotion
import androidx.navigation3.ui.NavDisplay
import androidx.navigation3.ui.NavDisplayTransitionEffects
import io.github.neoruaa.glasmio.scaffold.navigation.iosTransitionSpec
import io.github.neoruaa.glasmio.scaffold.navigation.iosPopTransitionSpec
import io.github.neoruaa.glasmio.scaffold.navigation.iosPredictivePopTransitionSpec
import com.kyant.capsule.ContinuousRoundedRectangle
import io.github.neoruaa.glasmio.glass.render.isRuntimeShaderSupported
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.LocalGlassAdaptiveLuminanceRange
import io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberStaticLayerBackdrop
import com.kyant.shapes.Capsule
import io.github.neoruaa.glasmio.core.*
import io.github.neoruaa.glasmio.glass.*
import io.github.neoruaa.glasmio.icons.*
import io.github.neoruaa.glasmio.icons.R as GlasmioIconsR
import io.github.neoruaa.glasmio.preference.*
import io.github.neoruaa.glasmio.scaffold.*
import io.github.neoruaa.glasmio.ui.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.Duration
import java.time.LocalDateTime
import kotlin.math.roundToInt

private data class SampleAssets(
    val symbolTypeface: Typeface?,
    val typography: Typography,
    val lightWallpaper: ImageBitmap,
    val darkWallpaper: ImageBitmap,
)

/** Process-owned immutable assets; no Activity, View, or Context is retained. */
private object SampleAssetCache {
    private var assets: SampleAssets? = null

    @Synchronized
    fun load(applicationContext: Context): SampleAssets {
        assets?.let { return it }
        val baseFont = try {
            NativeFont.Builder(applicationContext.assets, "glasmio_symbols.ttf").build()
        } catch (_: IOException) {
            null
        }
        val italicFont = if (baseFont == null) null else try {
            NativeFont.Builder(applicationContext.assets, "glasmio_italic.ttf").build()
        } catch (_: IOException) {
            null
        }
        return SampleAssets(
            symbolTypeface = baseFont?.let(::sampleTypeface),
            typography = baseFont?.let { sampleTypography(it, italicFont) } ?: glasmioTypography(),
            lightWallpaper = requireNotNull(BitmapFactory.decodeResource(applicationContext.resources, R.drawable.ios27_wallpaper_light)).apply { prepareToDraw() }.asImageBitmap(),
            darkWallpaper = requireNotNull(BitmapFactory.decodeResource(applicationContext.resources, R.drawable.ios27_wallpaper_dark)).apply { prepareToDraw() }.asImageBitmap(),
        ).also { assets = it }
    }
}

private val LocalSampleAssets = staticCompositionLocalOf<SampleAssets> { error("Sample assets are not loaded") }
private const val SearchTab = "SearchTab"
private val topLevelRoutes = listOf("Home", "MaterialTab", "SettingsTab", "About", SearchTab)
private val wallpaperRoutes = setOf("MaterialTab", "Materials")

private fun String.isSampleSearch() = this == "Search" || this == SearchTab

private fun samplePageTitle(route: String): String = when (route) {
    "Home" -> "Glasmio"
    "MaterialTab" -> "Materials"
    "SettingsTab" -> "Settings"
    SearchTab -> "Search"
    else -> route
}

class MainActivity : ComponentActivity() {
    private var appDarkAppearance: Boolean? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initialPreferences = DemoPreferences.load(this,
            (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES)
        appDarkAppearance = initialPreferences.dark
        io.github.neoruaa.glasmio.glass.render.configureGlassDynamicRange(window, initialPreferences.hdrOutput)
        val systemBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) { resources ->
            appDarkAppearance ?: ((resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES)
        }
        enableEdgeToEdge(statusBarStyle = systemBarStyle, navigationBarStyle = systemBarStyle)
        val contentHost = requireViewById<View>(android.R.id.content)
        setContent {
            // Install Compose's insets receiver while the loading background is still visible.
            val systemBarInsets = WindowInsets.systemBars
            var insetsDispatched by remember { mutableStateOf(false) }
            DisposableEffect(contentHost) {
                val showContent = Runnable { insetsDispatched = true }
                contentHost.setOnApplyWindowInsetsListener { host, insets ->
                    host.setOnApplyWindowInsetsListener(null)
                    // The parent receives insets before Compose. Resume after they reach its view.
                    host.post(showContent)
                    host.onApplyWindowInsets(insets)
                }
                contentHost.requestApplyInsets()
                onDispose {
                    contentHost.setOnApplyWindowInsetsListener(null)
                    contentHost.removeCallbacks(showContent)
                }
            }
            // Persistent host settings take precedence over an old saved-instance snapshot.
            var preferences by remember { mutableStateOf(initialPreferences) }
            fun updatePreferences(next: DemoPreferences, synchronous: Boolean = true) {
                if (next == preferences) return
                val outputChanged = next.hdrOutput != preferences.hdrOutput
                next.save(applicationContext, synchronous = synchronous || outputChanged)
                preferences = next
                if (outputChanged) recreate()
            }
            val dark = preferences.dark
            val reduceTransparency = preferences.reduceTransparency
            val glassDiffusion = preferences.glassDiffusion
            val rtl = preferences.rtl
            val context = LocalContext.current.applicationContext
            val fontResolver = LocalFontFamilyResolver.current
            val assets by produceState<SampleAssets?>(null, context, fontResolver) {
                value = withContext(Dispatchers.IO) {
                    val cachedAssets = SampleAssetCache.load(context)
                    val typography = cachedAssets.typography
                    listOf(
                        typography.displayLarge, typography.displayMedium, typography.displaySmall,
                        typography.headlineLarge, typography.headlineMedium, typography.headlineSmall,
                        typography.titleLarge, typography.titleMedium, typography.titleSmall,
                        typography.bodyLarge, typography.bodyMedium, typography.bodySmall,
                        typography.labelLarge, typography.labelMedium, typography.labelSmall,
                    ).mapNotNull { it.fontFamily }.distinct().forEach { fontResolver.preload(it) }
                    cachedAssets
                }
            }
            val darkAppearance = dark
            SideEffect {
                appDarkAppearance = darkAppearance
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !darkAppearance
                    isAppearanceLightNavigationBars = !darkAppearance
                }
            }
            val loadedAssets = assets
            if (loadedAssets == null || !insetsDispatched) {
                Box(Modifier.fillMaxSize().background(if (dark) Color.Black else Color.White)
                    .consumeWindowInsets(systemBarInsets))
            } else {
                GlasmioIconProvider(symbolTypeface = loadedAssets.symbolTypeface) {
                    GlasmioTheme(
                        isDark = dark,
                        typography = loadedAssets.typography,
                        appearance = GlassAppearance(
                            reduceTransparency = reduceTransparency,
                            glassDiffusion = glassDiffusion,
                        ),
                    ) {
                        CompositionLocalProvider(
                            LocalSampleAssets provides loadedAssets,
                            LocalGlasmioTopBarEffect provides if (preferences.topAppBarProgressiveBlur) {
                                GlasmioTopBarEffect.ProgressiveBlur
                            } else GlasmioTopBarEffect.UIKit,
                            LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
                        ) {
                            Box(Modifier.fillMaxSize()) {
                                SampleNavigation(
                                    dark, { updatePreferences(preferences.copy(dark = it)) },
                                    reduceTransparency, { updatePreferences(preferences.copy(reduceTransparency = it)) },
                                    glassDiffusion, { updatePreferences(preferences.copy(glassDiffusion = it), synchronous = false) },
                                    rtl, { updatePreferences(preferences.copy(rtl = it)) },
                                    preferences.hdrEffects, { updatePreferences(preferences.copy(hdrEffects = it)) },
                                    preferences.fpsCounter, { updatePreferences(preferences.copy(fpsCounter = it)) },
                                    preferences.separateNavigationItem, { updatePreferences(preferences.copy(separateNavigationItem = it)) },
                                    preferences.alwaysExpandNavigationBar, { updatePreferences(preferences.copy(alwaysExpandNavigationBar = it)) },
                                    onTopAppBarProgressiveBlur = { updatePreferences(preferences.copy(topAppBarProgressiveBlur = it)) },
                                )
                                if (preferences.fpsCounter) DemoFpsCounter(
                                    Modifier.align(Alignment.TopEnd).statusBarsPadding()
                                        .windowInsetsPadding(WindowInsets.captionBar.only(WindowInsetsSides.Top))
                                        .padding(top = 70.dp, end = 12.dp).testTag("demo-fps-counter"),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Every variation retains the same native font buffer; the asset is read only once. */
private fun sampleTypeface(font: NativeFont): Typeface =
    Typeface.CustomFallbackBuilder(NativeFontFamily.Builder(font).build()).setStyle(font.style).build()

private class SampleFont(
    override val weight: FontWeight,
    val typeface: Typeface,
    override val style: FontStyle,
    variations: FontVariation.Settings,
) : AndroidFont(
    loadingStrategy = FontLoadingStrategy.Blocking,
    typefaceLoader = SampleFontLoader,
    variationSettings = variations,
)

private object SampleFontLoader : AndroidFont.TypefaceLoader {
    override fun loadBlocking(context: Context, font: AndroidFont): Typeface = (font as SampleFont).typeface
    override suspend fun awaitLoad(context: Context, font: AndroidFont): Typeface = loadBlocking(context, font)
}

/** Compose sees real weight entries; their Typefaces clone the shared native Font data. */
internal fun sampleTypography(baseFont: NativeFont, italicFont: NativeFont?): Typography {
    val base = glasmioTypography()
    val families = mutableMapOf<Float, FontFamily>()
    val typefaces = mutableMapOf<Triple<Float, Float, FontStyle>, Typeface>()
    val weights = listOf(400 to 400f, 500 to 510f, 510 to 510f, 590 to 590f, 591 to 590.7999878f, 600 to 590f, 700 to 700f)
    val fontStyles = if (italicFont == null) listOf(FontStyle.Normal) else listOf(FontStyle.Normal, FontStyle.Italic)
    fun resolve(style: TextStyle): TextStyle {
        val opticalSize = style.fontSize.value.coerceIn(17f, 28f)
        val family = families.getOrPut(opticalSize) {
            FontFamily(weights.flatMap { (request, axis) ->
                fontStyles.map { fontStyle ->
                    // Named SF Pro Italic instances carry a YAXS value as well as weight.
                    val (weightAxis, italicYAxis) = if (fontStyle == FontStyle.Italic) {
                        when (request) {
                            500, 510 -> 508f to 436f
                            590, 591, 600 -> 590.800003f to 419.199997f
                            700 -> 700f to 430f
                            else -> axis to 400f
                        }
                    } else axis to 400f
                    val variations = FontVariation.Settings(*buildList {
                        add(FontVariation.Setting("wght", weightAxis))
                        add(FontVariation.Setting("opsz", opticalSize))
                        if (fontStyle == FontStyle.Italic) add(FontVariation.Setting("YAXS", italicYAxis))
                    }.toTypedArray())
                    val typeface = typefaces.getOrPut(Triple(weightAxis, opticalSize, fontStyle)) {
                        val source = if (fontStyle == FontStyle.Italic) requireNotNull(italicFont) else baseFont
                        val axes = variations.settings.joinToString { "'${it.axisName}' ${it.toVariationValue(null)}" }
                        val variation = NativeFont.Builder(source)
                            .setWeight(weightAxis.roundToInt())
                            .setSlant(if (fontStyle == FontStyle.Italic) NativeFontStyle.FONT_SLANT_ITALIC else NativeFontStyle.FONT_SLANT_UPRIGHT)
                            .setFontVariationSettings(axes)
                            .build()
                        sampleTypeface(variation)
                    }
                    SampleFont(FontWeight(request), typeface, fontStyle, variations)
                }
            })
        }
        return style.copy(fontFamily = family)
    }
    return base.copy(
        displayLarge = resolve(base.displayLarge),
        displayMedium = resolve(base.displayMedium),
        displaySmall = resolve(base.displaySmall),
        headlineLarge = resolve(base.headlineLarge),
        headlineMedium = resolve(base.headlineMedium),
        headlineSmall = resolve(base.headlineSmall),
        titleLarge = resolve(base.titleLarge),
        titleMedium = resolve(base.titleMedium),
        titleSmall = resolve(base.titleSmall),
        bodyLarge = resolve(base.bodyLarge),
        bodyMedium = resolve(base.bodyMedium),
        bodySmall = resolve(base.bodySmall),
        labelLarge = resolve(base.labelLarge),
        labelMedium = resolve(base.labelMedium),
        labelSmall = resolve(base.labelSmall),
    )
}

@Composable
private fun SampleNavigation(
    dark: Boolean,
    onDark: (Boolean) -> Unit,
    reduceTransparency: Boolean,
    onReduceTransparency: (Boolean) -> Unit,
    glassDiffusion: Float,
    onGlassDiffusion: (Float) -> Unit,
    rtl: Boolean,
    onRtl: (Boolean) -> Unit,
    hdrEffects: Boolean,
    onHdrEffects: (Boolean) -> Unit,
    fpsCounter: Boolean,
    onFpsCounter: (Boolean) -> Unit,
    detachTrailingItem: Boolean,
    onDetachTrailingItem: (Boolean) -> Unit,
    alwaysExpandNavigationBar: Boolean,
    onAlwaysExpandNavigationBar: (Boolean) -> Unit,
    onTopAppBarProgressiveBlur: (Boolean) -> Unit,
) {
    val toastHost = rememberGlasmioToastHostState()
    val currentOnTopAppBarProgressiveBlur by rememberUpdatedState(onTopAppBarProgressiveBlur)
    val layoutDirection = LocalLayoutDirection.current
    val navigationDensity = LocalDensity.current.density
    val topLevelKeys = rememberSaveable(
        saver = listSaver<Map<String, String>, String>(
            save = { map -> map.entries.flatMap { listOf(it.key, it.value) } },
            restore = { list ->
                val saved = list.chunked(2).associate { (k, v) -> k to v }
                topLevelRoutes.associateWith { saved[it] ?: sampleEntryKey(it) }
            },
        ),
    ) { topLevelRoutes.associateWith { sampleEntryKey(it) } }
    val retainedTopLevelKeys = remember(topLevelKeys) { topLevelKeys.values.toSet() }
    var selectedRoot by rememberSaveable { mutableStateOf("Home") }
    var searchReturnTab by rememberSaveable { mutableStateOf("Home") }
    val tabStacks = rememberSaveable(
        saver = listSaver<Map<String, SnapshotStateList<String>>, String>(
            save = { stacks -> topLevelRoutes.map { stacks.getValue(it).joinToString("\n") } },
            restore = { saved ->
                // The original four tabs keep their saved stacks when the Search tab is added.
                topLevelRoutes.mapIndexed { index, tab ->
                    val root = topLevelKeys.getValue(tab)
                    val keys = saved.getOrNull(index)?.split('\n')
                    tab to (keys?.takeIf { it.firstOrNull() == root } ?: listOf(root)).toMutableStateList()
                }.toMap()
            },
        ),
    ) { topLevelRoutes.associateWith { mutableStateListOf(topLevelKeys.getValue(it)) } }
    val activeStack = tabStacks.getValue(selectedRoot)
    val currentKey by rememberUpdatedState(activeStack.last())
    val currentRoute = rememberUpdatedState(currentKey.sampleRouteName())
    val headerEntries = remember { mutableMapOf<String, SampleHeaderEntry>() }
    fun headerEntry(key: String): SampleHeaderEntry = headerEntries.getOrPut(key) {
        val route = key.sampleRouteName()
        SampleHeaderEntry(alwaysCompact = route == "Text Editing" || route == "Adaptive Glass")
    }
    var searchQuery by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    var searchSourceBounds by remember { mutableStateOf<Rect?>(null) }
    val searchTransition = rememberGlasmioSearchTransition(currentRoute.value.isSampleSearch())
    val navigationScrollState = rememberGlasmioNavigationScrollState(
        scrollState = headerEntry(currentKey).pageScroll,
        enabled = !alwaysExpandNavigationBar && !currentRoute.value.isSampleSearch(),
    )
    LaunchedEffect(alwaysExpandNavigationBar, navigationScrollState) {
        if (alwaysExpandNavigationBar) navigationScrollState.expand()
    }
    val compactProgress = navigationScrollState.compactProgress
    val currentDark by rememberUpdatedState(dark)
    val currentOnDark by rememberUpdatedState(onDark)
    val currentReduceTransparency by rememberUpdatedState(reduceTransparency)
    val currentOnReduceTransparency by rememberUpdatedState(onReduceTransparency)
    val currentGlassDiffusion by rememberUpdatedState(glassDiffusion)
    val currentOnGlassDiffusion by rememberUpdatedState(onGlassDiffusion)
    val currentRtl by rememberUpdatedState(rtl)
    val currentOnRtl by rememberUpdatedState(onRtl)
    val currentHdrEffects by rememberUpdatedState(hdrEffects)
    val currentOnHdrEffects by rememberUpdatedState(onHdrEffects)
    val currentFpsCounter by rememberUpdatedState(fpsCounter)
    val currentOnFpsCounter by rememberUpdatedState(onFpsCounter)
    val currentDetachTrailingItem by rememberUpdatedState(detachTrailingItem)
    val currentOnDetachTrailingItem by rememberUpdatedState(onDetachTrailingItem)
    val currentAlwaysExpandNavigationBar by rememberUpdatedState(alwaysExpandNavigationBar)
    val currentOnAlwaysExpandNavigationBar by rememberUpdatedState(onAlwaysExpandNavigationBar)
    val navigate: (String) -> Unit = { route ->
        val stack = tabStacks.getValue(selectedRoot)
        if (stack.last().sampleRouteName() != route) stack.add(sampleEntryKey(route, selectedRoot, level = stack.size))
    }
    val navigateBack: () -> Unit = {
        val stack = tabStacks.getValue(selectedRoot)
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
        else selectedRoot = if (selectedRoot == SearchTab) searchReturnTab else "Home"
    }
    fun selectTab(route: String) {
        if (route !in topLevelRoutes) return
        if (route == selectedRoot) {
            val stack = tabStacks.getValue(route)
            if (stack.size > 1) stack.subList(1, stack.size).clear()
        } else {
            if (route == SearchTab) searchReturnTab = selectedRoot
            selectedRoot = route
        }
    }
    fun selectComponent(route: String) {
        val stack = tabStacks.getValue("Home")
        if (stack.getOrNull(1)?.sampleRouteName() == route) {
            if (stack.size > 2) stack.subList(2, stack.size).clear()
        } else {
            stack.subList(1, stack.size).clear()
            stack.add(sampleEntryKey(route, "Home", level = 1))
        }
        selectedRoot = "Home"
    }
    val navigationBackdrop = rememberLayerBackdrop()
    val headerMotion = remember {
        GlasmioNavHeaderMotion(currentKey) { from, to, pop ->
            if (sampleUsesTabTransition(from as String, to as String)) GlasmioNavigationOperation.Tab
            else if (pop) GlasmioNavigationOperation.Pop else GlasmioNavigationOperation.Push
        }
    }
    SideEffect {
        val frame = headerMotion.frame.value
        headerEntries.keys.retainAll(tabStacks.values.flatten().toSet() + setOf(frame.fromEntryKey, frame.toEntryKey))
    }
    val bottomBackdrop = rememberSharedGlassBackdrop(navigationBackdrop, navigationBackdrop)
    val modalBackdrop = rememberDetachedSharedGlassBackdrop(bottomBackdrop) { true }
    val adaptiveNavigation = rememberGlasmioAdaptiveNavigationState()
    val navigationLayout = glasmioNavigationLayout()
    val topTabs = navigationLayout == GlasmioNavigationLayout.TopTabs
    val currentTopTabs by rememberUpdatedState(topTabs)
    val bottomBarStyle = glasmioNavigationBarStyle()
    val bottomSafeInsets = WindowInsets.navigationBars.union(WindowInsets.displayCutout.only(WindowInsetsSides.Bottom))
    val bottomBarInsets = if (bottomBarStyle == GlasmioNavigationBarStyle.Horizontal) {
        bottomSafeInsets.only(WindowInsetsSides.Bottom)
    } else bottomSafeInsets
    val bottomBarMargin = glasmioNavigationBarBottomMargin(bottomBarInsets)
    val bottomPadding by rememberUpdatedState(
        if (topTabs) WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        else bottomBarInsets.asPaddingValues().calculateBottomPadding() +
            bottomBarStyle.surfaceHeight + bottomBarMargin,
    )
    val tabItems = sampleTabItems(selectedRoot)
    val editingValue = rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue("Hello World"))
    }
    val editingActions = textEditingDemoActions(editingValue, navigationBackdrop)
    GlasmioTextSelectionHost(
        backdrop = navigationBackdrop,
        additionalItems = if (currentRoute.value == "Text Editing") editingActions.items else emptyList(),
    ) {
        editingActions.dialog()
        GlasmioAdaptiveNavigationScaffold(
            state = adaptiveNavigation,
            contentBackdrop = navigationBackdrop,
            layout = navigationLayout,
            extendContentUnderSidebar = topTabs && currentRoute.value != "Materials" && currentRoute.value != "MaterialTab",
            sidebar = {
                SampleSidebar(adaptiveNavigation, tabItems, selectedRoot, ::selectTab, ::selectComponent, { selectTab(SearchTab) })
            },
        ) {
        GlasmioFloatingSearch(
            active = currentRoute.value.isSampleSearch(),
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            onSearch = {},
            onDismiss = navigateBack,
            placeholder = "Search Components",
            cancelLabel = "Cancel",
            backdrop = navigationBackdrop,
            transition = searchTransition,
            sourceBoundsInWindow = searchSourceBounds,
            results = { padding -> SearchResults(searchQuery.text, padding, navigate) },
        ) {
            GlasmioNavigationBackMenu(
                backStack = activeStack,
                pageTitle = { samplePageTitle(it.sampleRouteName()) },
                onBackStackChange = { retained ->
                    if (tabStacks.getValue(selectedRoot) === activeStack) {
                        activeStack.subList(retained.size, activeStack.size).clear()
                    }
                },
                backdrop = navigationBackdrop,
            ) { backAction ->
            Box(Modifier.fillMaxSize()) {
                GlasmioNavigationScaffold(
                    contentBackdrop = navigationBackdrop,
                    motion = headerMotion,
                    header = { entryKey ->
                        val key = entryKey as String
                        val route = key.sampleRouteName()
                        val entry = headerEntry(key)
                        val appearanceAction = GlasmioHeaderAction(
                            key = "appearance.toggle", visualKey = if (dark) "sun.max" else "moon",
                            contentDescription = if (dark) "Light appearance" else "Dark appearance",
                            onClick = { currentOnDark(!currentDark) },
                        ) { SfIcon(if (dark) "sun.max" else "moon", null) }
                        GlasmioHeaderSpec(
                            title = samplePageTitle(route),
                            leading = if (route in topLevelRoutes) emptyList() else listOf(
                                GlasmioHeaderGroup("navigation", listOf(backAction(key))),
                            ),
                            trailing = listOf(GlasmioHeaderGroup("primary", entry.actions ?: listOf(appearanceAction))),
                            scrollState = entry.scroll,
                        )
                    },
                    topBarPreferredWidth = if (topTabs) minOf(560.dp, GlasmioTabBarDefaults.preferredWidth(tabItems, showsSidebar = true)) else null,
                    topBar = if (topTabs) ({ availableWidth ->
                        GlasmioTabBar(
                            items = tabItems,
                            selectedKey = selectedRoot,
                            searchKey = SearchTab,
                            onSelected = ::selectTab,
                            onReselect = ::selectTab,
                            onSearchClick = { selectTab(SearchTab) },
                            onSidebarToggle = adaptiveNavigation::toggleSidebar,
                            sidebarToggleLabel = if (adaptiveNavigation.sidebarExpanded) "Hide Sidebar" else "Show Sidebar",
                            onSearchBoundsChanged = { searchSourceBounds = it },
                            modifier = Modifier.widthIn(max = minOf(560.dp, availableWidth))
                                .onGloballyPositioned { adaptiveNavigation.tabBarBounds.value = it.boundsInWindow() },
                        )
                    }) else null,
                ) { headerPadding ->
                CompositionLocalProvider(LocalSampleBodyPadding provides headerPadding) {
                Box(Modifier.fillMaxSize()) {
                    val entryProvider: (String) -> NavEntry<String> = { entryKey ->
                            NavEntry(key = entryKey, contentKey = entryKey) {
                                val route = entryKey.sampleRouteName()
                                CompositionLocalProvider(LocalSampleHeaderEntry provides headerEntry(entryKey)) {
                                val wallpaper = route in wallpaperRoutes
                                val overlay: @Composable BoxScope.(LayerBackdrop) -> Unit = { source ->
                                        // Reuse the shared detached page backdrop for modal blur consumers so
                                        // cross-window sheets sample a flattened 0.5x texture instead of re-traversing
                                        // the host window's live glass chrome on every frame.
                                        CompositionLocalProvider(LocalBlurBackdrop provides modalBackdrop) {
                                            Box(Modifier.fillMaxSize().then(if (currentKey == entryKey)
                                                Modifier.nestedScroll(navigationScrollState.nestedScrollConnection) else Modifier)) {
                                                Box(Modifier.fillMaxSize()) {
                                                    if (route == "Adaptive Glass") {
                                                        AdaptiveGlassDemo(bottomPadding)
                                                    } else if (route == "Lists") {
                                                        ListDemo(bottomPadding + 24.dp)
                                                    } else if (route == "Menus") {
                                                        MenusDemo(bottomPadding, currentDark, currentOnDark)
                                                    } else {
                                                        var titleMode by rememberSaveable { mutableStateOf(GlasmioTitleMode.Large) }
                                                        SamplePinnedPage(
                                                            title = samplePageTitle(route),
                                                            titleMode = titleMode,
                                                            bottomPadding = bottomPadding,
                                                            wallpaper = source.takeIf { wallpaper },
                                                            topPaddingAdjustment = if (currentTopTabs && route.isSampleSearch())
                                                                GlasmioAdaptiveNavigationDefaults.SearchTopPadding +
                                                                    LocalGlassDimensions.current.iconButtonSize + 8.dp - 72.dp else 0.dp,
                                                            showScrollBar = !route.isSampleSearch(),
                                                            backgroundColor = if (route == "Text Editing") {
                                                                if (LocalGlassColors.current.isDark) Color.Black else Color.White
                                                            } else LocalGlassColors.current.groupedBackground,
                                                        ) { layout ->
                                                            when (route) {
                                                                "Home" -> Catalog(layout, navigate)
                                                                "MaterialTab", "Materials" -> MaterialsDemo(layout, navigate)
                                                                "Controls" -> ControlsDemo(layout)
                                                                "Navigation" -> NavigationDemo(layout, titleMode) { titleMode = it }
                                                                "Indicators" -> IndicatorsDemo(layout)
                                                                "Toast" -> ToastDemo(layout, toastHost)
                                                                "Pickers" -> PickersDemo(layout)
                                                                "SettingsTab" -> DemoSettings(
                                                                    layout, currentDark, currentOnDark, currentReduceTransparency,
                                                                    currentOnReduceTransparency, currentGlassDiffusion,
                                                                    currentRtl, currentOnRtl,
                                                                    currentDetachTrailingItem, currentOnDetachTrailingItem,
                                                                    currentAlwaysExpandNavigationBar, currentOnAlwaysExpandNavigationBar,
                                                                    currentHdrEffects, currentOnHdrEffects,
                                                                    currentFpsCounter, currentOnFpsCounter,
                                                                    currentOnTopAppBarProgressiveBlur, navigate,
                                                                )
                                                                "Liquid Glass" -> LiquidGlassDemo(
                                                                    listState = layout.listState,
                                                                    contentPadding = layout.padding,
                                                                    largeTitle = { SampleLargeTitle(layout.title, layout.collapseProgress) },
                                                                    glassDiffusion = currentGlassDiffusion,
                                                                    onGlassDiffusion = currentOnGlassDiffusion,
                                                                )
                                                                "Search", SearchTab -> SearchLanding(layout, navigate)
                                                                "Text Styles and Dynamic Type" -> TypographyDemo(layout.listState, layout.padding) {
                                                                    SampleLargeTitle(layout.title, layout.collapseProgress)
                                                                }
                                                                "Text Editing" -> TextEditingDemo(editingValue, layout.padding)
                                                                "Messages" -> MessageBubblesDemo(layout.listState, layout.padding) {
                                                                    SampleLargeTitle(layout.title, layout.collapseProgress)
                                                                }
                                                                "Sheets" -> SheetsDemo(layout)
                                                                "About" -> AboutDemo(layout)
                                                            }
                                                        }
                                                    }
                                                }
                                                GlasmioPageTitle(entryKey)
                                            }
                                        }
                                    }
                                if (route == "Adaptive Glass") {
                                    AdaptiveGlassBackdropHost(overlay)
                                } else if (!wallpaper) {
                                    // Declaring the uniform source lets moving glass keep its result.
                                    GlasmioBackdropHost(
                                        sampledColor = LocalGlassColors.current.groupedBackground,
                                        modifier = Modifier.fillMaxSize(),
                                        overlayContent = overlay,
                                    )
                                } else {
                                    GlasmioBackdropHost(
                                        modifier = Modifier.fillMaxSize(),
                                        sampledContentClipped = true,
                                        sampledContent = { source ->
                                            // The page background replays this image, including in modal captures.
                                            SampleWallpaper(Modifier.drawWithContent {
                                                if (drawContext.graphicsLayer === source.graphicsLayer) drawContent()
                                            }.graphicsLayer())
                                        },
                                        overlayContent = overlay,
                                    )
                                }
                                }
                            }
                    }
                    // Decorate every stack independently so parked pages keep their saveable state.
                    val tabEntries = topLevelRoutes.associateWith { tab ->
                        key(tab) {
                            rememberDecoratedNavEntries(
                                backStack = tabStacks.getValue(tab),
                                entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
                                entryProvider = entryProvider,
                            )
                        }
                    }
                    val selectedEntries = tabEntries.getValue(selectedRoot)
                    val activeEntries = when (selectedRoot) {
                        "Home" -> selectedEntries
                        SearchTab -> listOf(tabEntries.getValue(searchReturnTab).last()) + selectedEntries
                        else -> listOf(tabEntries.getValue("Home").last()) + selectedEntries
                    }
                    GlasmioDecoratedNavDisplay<String>(
                        motion = headerMotion,
                        entries = activeEntries,
                        modifier = Modifier.fillMaxSize(),
                        retainedTabKeys = retainedTopLevelKeys,
                        onBack = navigateBack,
                        transitionSpec = {
                            if (usesTabTransition()) rootTabTransition()
                            else iosTransitionSpec<String>(layoutDirection, navigationDensity).invoke(this)
                        },
                        popTransitionSpec = {
                            if (usesTabTransition()) rootTabTransition()
                            else iosPopTransitionSpec<String>(layoutDirection, navigationDensity).invoke(this)
                        },
                        predictivePopTransitionSpec = { swipeEdge ->
                            if (usesTabTransition()) rootTabTransition()
                            else iosPredictivePopTransitionSpec<String>(layoutDirection, navigationDensity).invoke(this, swipeEdge)
                        },
                    )
                }
                }
                }
                val activeRoute = currentRoute.value
                val searchMorph = searchTransition.progressState.value.coerceIn(0f, 1f)
                if (!topTabs && (!activeRoute.isSampleSearch() || searchMorph > 0f)) {
                    GlasmioBackdropProvider(bottomBackdrop) {
                        SampleBottomBar(
                            selected = selectedRoot,
                            style = bottomBarStyle,
                            windowInsets = bottomBarInsets,
                            bottomMargin = bottomBarMargin,
                            onSelected = ::selectTab,
                            onReselect = ::selectTab,
                            detachTrailingItem = detachTrailingItem,
                            onItemBoundsChanged = { key, bounds -> if (key == SearchTab) searchSourceBounds = bounds },
                            modifier = Modifier.align(Alignment.BottomCenter)
                                .graphicsLayer {
                                    alpha = 1f - searchMorph
                                    val scale = 1f - 0.08f * searchMorph
                                    scaleX = scale
                                    scaleY = scale
                                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(
                                        if (layoutDirection == LayoutDirection.Rtl) 0f else 1f,
                                        1f,
                                    )
                                },
                            backdrop = bottomBackdrop,
                            compactProgress = compactProgress,
                            scrollHintProgress = navigationScrollState.scrollHintProgress,
                            onExpand = navigationScrollState::expand,
                        )
                    }
                }
            }
            }
        }
        }
    }
    GlasmioToastHost(toastHost)
}

@Composable
private fun sampleTabItems(selected: String): List<GlasmioTabItem<String>> = listOf(
    GlasmioTabItem("Home", "Home", if (selected == "Home") SfSymbol.HouseFilled else SfSymbol.House),
    GlasmioTabItem("MaterialTab", "Materials", SfSymbol.Layers),
    GlasmioTabItem("SettingsTab", "Settings", SfSymbol.Gearshape),
    GlasmioTabItem("About", "About", SfSymbol.InfoCircle),
)

@Composable
private fun SampleSidebar(
    state: GlasmioAdaptiveNavigationState,
    tabs: List<GlasmioTabItem<String>>,
    selected: String,
    onSelected: (String) -> Unit,
    onComponentSelected: (String) -> Unit,
    onSearch: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var componentsExpanded by rememberSaveable { mutableStateOf(true) }
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
            .windowInsetsPadding(WindowInsets.captionBar.only(WindowInsetsSides.Top))
            .padding(horizontal = 10.dp),
    ) {
        GlasmioSidebarToolbar(
            leading = { Text("Glasmio", style = IosTypography.headline, modifier = Modifier.padding(start = 12.dp)) },
            trailing = {
                GlasmioIconButton(onClick = { state.sidebarExpanded = false },
                    modifier = Modifier.semantics { contentDescription = "Hide Sidebar" }) {
                    GlasmioSidebarToggleIcon()
                }
            },
        )
        GlasmioSidebarSearchField(query, { query = it }, onSearch = onSearch, placeholder = "Search Components")
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 10.dp)) {
            items(tabs.filter { it.label.contains(query, ignoreCase = true) }, key = { it.key }) { tab ->
                GlasmioSidebarRow(tab.label, tab.symbol, selected == tab.key, onClick = { onSelected(tab.key) }, badge = tab.badge)
            }
            item {
                GlasmioSidebarSectionHeader("Components", componentsExpanded, { componentsExpanded = it })
            }
            if (componentsExpanded) {
                items(listOf("Controls", "Navigation", "Lists", "Menus", "Sheets", "Text Editing", "Text Styles and Dynamic Type",
                    "Messages", "Indicators", "Pickers")
                    .filter { it.contains(query, ignoreCase = true) }) { route ->
                    GlasmioSidebarRow(route, SfSymbol.Layers, onClick = { onComponentSelected(route) })
                }
            }
        }
    }
}

private fun AnimatedContentTransitionScope<Scene<String>>.usesTabTransition(): Boolean {
    val from = initialState.entries.last().contentKey as String
    val to = targetState.entries.last().contentKey as String
    return sampleUsesTabTransition(from, to)
}

private fun AnimatedContentTransitionScope<Scene<String>>.rootTabTransition(): ContentTransform =
    fadeIn() togetherWith fadeOut()

@Composable
private fun SampleWallpaper(modifier: Modifier = Modifier) {
    val assets = LocalSampleAssets.current
    Image(
        bitmap = if (LocalGlassColors.current.isDark) assets.darkWallpaper else assets.lightWallpaper,
        contentDescription = null,
        modifier = Modifier.fillMaxSize().then(modifier),
        contentScale = ContentScale.Crop,
    )
}

private data class SamplePageLayout(
    val title: String,
    val padding: PaddingValues,
    val listState: LazyListState,
    val collapseProgress: State<Float>,
)

@Composable
private fun SamplePinnedPage(
    title: String,
    bottomPadding: Dp,
    wallpaper: LayerBackdrop?,
    listState: LazyListState? = null,
    titleMode: GlasmioTitleMode = GlasmioTitleMode.Large,
    topPaddingAdjustment: Dp = 0.dp,
    backgroundColor: Color = LocalGlassColors.current.groupedBackground,
    showScrollBar: Boolean = true,
    content: @Composable (SamplePageLayout) -> Unit,
) {
    val state = listState ?: rememberLazyListState()
    val entry = LocalSampleHeaderEntry.current
    if (!entry.alwaysCompact) BindSamplePageScroll(state)
    val motion = rememberGlasmioTitleTransitionState(
        state, if (entry.alwaysCompact) GlasmioTitleMode.Fixed else titleMode,
        clearance = topPaddingAdjustment.coerceAtLeast(0.dp) + if (titleMode == GlasmioTitleMode.Large) 0.dp else 10.dp,
    )
    val collapseProgress = motion.title
    SideEffect { entry.collapseProgress = collapseProgress }
    val hostPadding = LocalSampleBodyPadding.current
    val bodyPadding = PaddingValues(
        start = IosPageHorizontalPadding, top = hostPadding.calculateTopPadding() + topPaddingAdjustment,
        end = IosPageHorizontalPadding, bottom = bottomPadding + 24.dp,
    )
    GlasmioPageBody(
        contentPadding = bodyPadding,
        scrollBarState = state.takeIf { showScrollBar && !entry.alwaysCompact },
        backgroundColor = backgroundColor,
        topBarBlurProgress = motion,
        background = wallpaper?.let { source ->
            { Box(Modifier.fillMaxSize().drawWithContent { drawLayer(source.graphicsLayer) }) }
        },
    ) { padding ->
        content(SamplePageLayout(title, padding, state, collapseProgress))
    }
}

@Composable
private fun SampleLargeTitle(title: String, collapse: State<Float>) {
    Text(
        title,
        style = IosTypography.largeTitle,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.fillMaxWidth()
            .glasmioTitleTransition(large = true) { collapse.value }
            .offset(y = (-10).dp)
            .padding(horizontal = 4.dp, vertical = 6.dp),
    )
}

@Composable
private fun DemoList(layout: SamplePageLayout, largeTitle: Boolean = true, content: LazyListScope.() -> Unit) {
    LazyColumn(
        state = layout.listState,
        flingBehavior = rememberGlasmioFlingBehavior(),
        modifier = Modifier.fillMaxSize().glasmioHorizontalEdgeToEdge()
            .consumeWindowInsets(layout.padding),
        contentPadding = glasmioHorizontalContentPadding(layout.padding),
        verticalArrangement = Arrangement.spacedBy(IosCardGroupSpacing),
    ) {
        if (largeTitle) item(key = "sample-large-title") { SampleLargeTitle(layout.title, layout.collapseProgress) }
        content()
    }
}

@Composable
private fun LazyItemScope.ViewportBody(
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box {
        // Give short pages room to scroll their title away without capping taller content.
        Spacer(Modifier.fillParentMaxHeight())
        Column(verticalArrangement = verticalArrangement, content = content)
    }
}

@Composable
private fun SampleBottomBar(
    selected: String,
    style: GlasmioNavigationBarStyle,
    windowInsets: WindowInsets,
    bottomMargin: Dp,
    onSelected: (String) -> Unit,
    onReselect: (String) -> Unit,
    backdrop: Backdrop,
    compactProgress: State<Float>,
    scrollHintProgress: State<Float>,
    onExpand: () -> Unit,
    detachTrailingItem: Boolean,
    modifier: Modifier = Modifier,
    onItemBoundsChanged: ((String, Rect) -> Unit)? = null,
) {
    val items = sampleTabItems(selected)
    val horizontalMargin = if (style == GlasmioNavigationBarStyle.Horizontal) {
        GlasmioAdaptiveNavigationDefaults.HorizontalLayoutSideMargin
    } else GlasmioAdaptiveNavigationDefaults.PortraitLayoutSideMargin
    GlasmioNavigationBarWithTrailingItem(
        items = items,
        trailingItem = GlasmioTabItem(SearchTab, "Search", SfSymbol.Search),
        selectedKey = selected,
        onSelected = onSelected,
        onReselect = onReselect,
        onExpand = onExpand,
        compactProgress = compactProgress,
        style = style,
        detachTrailingItem = detachTrailingItem,
        backdrop = backdrop,
        onItemBoundsChanged = onItemBoundsChanged,
        modifier = modifier.fillMaxWidth()
            .padding(horizontal = horizontalMargin)
            .padding(bottom = bottomMargin)
            .glasmioNavigationScrollHint(scrollHintProgress)
            .windowInsetsPadding(windowInsets),
    )
}

@Composable
private fun AboutDemo(layout: SamplePageLayout) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val version = remember(context) {
        val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        packageInfo.versionName.orEmpty()
    }
    DemoList(layout) {
        item {
            GlasmioGroupedList {
                GlasmioListRow("Glasmio", detail = version, showTopSeparator = false)
                GlasmioListRow("Apache License 2.0", onClick = { uriHandler.openUri("https://www.apache.org/licenses/LICENSE-2.0") })
                GlasmioListRow("GitHub", onClick = { uriHandler.openUri("https://github.com/NEORUAA/Glasmio") })
            }
        }
    }
}

@Immutable
private data class CatalogEntry(
    val route: String,
    val icon: String,
    val subtitle: String,
    val title: String = route,
)

private val catalog = listOf(
    CatalogEntry("Materials", "square.stack.3d.up", "Light, depth, and refraction"),
    CatalogEntry("Controls", "slider.horizontal.3", "Switches and sliders"),
    CatalogEntry("Navigation", "rectangle.3.group", "Tabs and toolbars"),
    CatalogEntry("Lists", "list.bullet", "Rows and swipe actions"),
    CatalogEntry("Search", "magnifyingglass", "Find a component"),
    CatalogEntry("Menus", "ellipsis", "Actions and context"),
    CatalogEntry("Sheets", "inset.filled.bottomthird.rectangle", "Layers and gestures"),
    CatalogEntry("Text Styles and Dynamic Type", "textformat.size", "Type and hierarchy", "Typography"),
    CatalogEntry("Text Editing", "character.cursor.ibeam", "Selection and input"),
    CatalogEntry("Messages", "message", "Bubbles and reactions"),
    CatalogEntry("Indicators", "ellipsis.circle", "Pages, progress, and empty states"),
    CatalogEntry("Toast", "bell", "Brief confirmations and updates"),
    CatalogEntry("Pickers", "calendar", "Wheels, dates, and times"),
)
private val catalogComponents = catalog.drop(1)

@Composable
private fun Catalog(layout: SamplePageLayout, onOpen: (String) -> Unit) {
    val colors = LocalGlassColors.current
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxSize().testTag("component-catalog")) {
        val columns = when {
            maxWidth < 360.dp || fontScale > 1.3f -> 1
            maxWidth >= 720.dp -> 3
            else -> 2
        }
        val rows = remember(columns) { catalogComponents.chunked(columns) }
        DemoList(layout) {
            item(key = "catalog-intro") {
                Text("A little depth. A lighter touch.", style = IosTypography.subheadline,
                    color = colors.secondaryContent, modifier = Modifier.padding(horizontal = 4.dp))
            }
            item(key = "catalog-materials") { CatalogMaterialPreview { onOpen("Materials") } }
            item(key = "catalog-heading") {
                Text("Explore components", style = IosTypography.headline,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp))
            }
            items(rows, key = { it.first().route }, contentType = { "catalog-row" }) { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { entry ->
                        GlasmioCard(Modifier.weight(1f).fillMaxHeight().heightIn(min = 124.dp)
                            .testTag("catalog-${entry.route}"), onClick = { onOpen(entry.route) }) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                SfIcon(entry.icon, null, size = 25.dp, tint = colors.accent)
                                Spacer(Modifier.height(7.dp))
                                Text(entry.title, style = IosTypography.headline)
                                Text(entry.subtitle, style = IosTypography.caption1, color = colors.secondaryContent)
                            }
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun CatalogMaterialPreview(onOpen: () -> Unit) {
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    GlasmioBackdropHost(
        modifier = Modifier.fillMaxWidth().height(172.dp * fontScale)
            .clip(ContinuousRoundedRectangle(28.dp)).testTag("catalog-materials-preview"),
        sampledContent = { SampleWallpaper() },
        overlayContent = {
            GlassSurface(
                modifier = Modifier.align(Alignment.Center).padding(18.dp).fillMaxWidth(),
                material = NavigationGlassMaterial.RegularMedium,
                shape = ContinuousRoundedRectangle(24.dp),
                onClick = onOpen,
            ) {
                Row(Modifier.fillMaxWidth().padding(22.dp), horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Materials", style = IosTypography.title2)
                        Text("Light, depth, and refraction", style = IosTypography.subheadline)
                    }
                    SfIcon("chevron.right", null, size = 20.dp, mirrored = true)
                }
            }
        },
    )
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = IosTypography.headline, color = LocalGlassColors.current.secondaryContent,
            modifier = Modifier.padding(horizontal = 20.dp))
        content()
    }
}

@Composable
private fun SettingsCardGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        GlasmioPreferenceGroupTitle(title)
        GlasmioGroupedList(content = content)
    }
}

@Composable
private fun MaterialsDemo(layout: SamplePageLayout, onOpen: (String) -> Unit) {
    var separated by rememberSaveable { mutableStateOf(false) }
    var glassFusion by rememberSaveable { mutableStateOf(false) }
    var favorite by rememberSaveable { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    DemoList(layout) {
        item(key = "adaptive-glass") {
            GlasmioGroupedList {
                GlasmioListRow(
                    "Adaptive Glass",
                    subtitle = "Drag a surface through light and shade",
                    onClick = { onOpen("Adaptive Glass") },
                    showTopSeparator = false,
                )
            }
        }
        items(NavigationGlassMaterial.entries, key = { it.name }) { material ->
            GlassSurface(
                modifier = Modifier.fillMaxWidth().heightIn(min = 148.dp),
                shape = ContinuousRoundedRectangle(32.dp),
                material = material,
                onClick = {},
            ) {
                Column(Modifier.align(Alignment.CenterStart).padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = when (material) {
                            NavigationGlassMaterial.RegularSmall -> "Regular Small"
                            NavigationGlassMaterial.RegularMedium -> "Regular Medium"
                            NavigationGlassMaterial.RegularLarge -> "Regular Large"
                            NavigationGlassMaterial.Clear -> "Clear"
                        },
                        style = IosTypography.title2,
                    )
                    Text(
                        text = when (material) {
                            NavigationGlassMaterial.RegularSmall -> "Compact surfaces"
                            NavigationGlassMaterial.RegularMedium -> "Floating controls"
                            NavigationGlassMaterial.RegularLarge -> "Large surfaces"
                            NavigationGlassMaterial.Clear -> "Minimal diffusion"
                        },
                        style = IosTypography.subheadline,
                        color = LocalGlassColors.current.secondaryContent,
                    )
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                GlasmioButton(onClick = {}, modifier = Modifier.fillMaxWidth(), size = GlasmioButtonSize.Large) { Text("Glass") }
                GlasmioButton(onClick = {}, modifier = Modifier.fillMaxWidth(), emphasis = GlassEmphasis.Prominent, size = GlasmioButtonSize.Large) { Text("Glass Prominent") }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                GlasmioGroupedList(modifier = Modifier.glasmioGroupedListClip(), framed = false) {
                    MaterialsSwitchRow(
                        title = "Separate Actions",
                        checked = separated,
                        onCheckedChange = { separated = it },
                        showTopSeparator = false,
                    )
                    MaterialsSwitchRow(
                        title = "Glass Fusion",
                        checked = glassFusion,
                        onCheckedChange = { glassFusion = it },
                    )
                }
                GlasmioToolbarContactRow(enabled = glassFusion) {
                    GlasmioToolbarActionGroup(style = if (separated) GlasmioToolbarActionStyle.Separated else GlasmioToolbarActionStyle.Merged) {
                        GlasmioIconButton(onClick = {}) { SfIcon("plus", "Add") }
                        GlasmioIconButton(onClick = { favorite = false }) { SfIcon("arrow.counterclockwise", "Reset") }
                        GlasmioIconButton(onClick = { favorite = !favorite }) {
                            SfIcon(if (favorite) "heart.fill" else "heart", if (favorite) "Unlike" else "Like")
                        }
                    }
                    GlasmioMenu(
                        expanded = menuExpanded,
                        onExpandedChange = { menuExpanded = it },
                        itemCount = 3,
                        separatorCount = 1,
                        reserveCheckmarkSpace = true,
                        anchor = { open -> GlasmioIconButton(open) { SfIcon("ellipsis", "Example menu") } },
                    ) { backdrop, close ->
                        GlasmioMenuItem(
                            title = "Merge Actions",
                            onClick = { separated = !separated; close() },
                            checked = !separated,
                            systemName = "circle.on.square.merge",
                            backdrop = backdrop,
                        )
                        GlasmioMenuSeparator()
                        GlasmioMenuItem(if (favorite) "Unlike" else "Like", { favorite = !favorite; close() },
                            systemName = if (favorite) "heart.fill" else "heart", backdrop = backdrop)
                        GlasmioMenuItem("Reset", { favorite = false; separated = false; close() },
                            systemName = "arrow.counterclockwise", backdrop = backdrop)
                    }
                }
            }
        }
        item(key = "materials-popover") {
            var visible by remember { mutableStateOf(false) }
            GlasmioPopover(
                visible = visible,
                onDismissRequest = { visible = false },
                adaptToSheet = false,
                anchor = {
                    GlasmioButton(
                        onClick = { visible = true },
                        size = GlasmioButtonSize.Medium,
                    ) { Text("Popover") }
                },
            ) {
                Text("Glass picks up the colors behind it.")
            }
        }
    }
}

@Composable
private fun AdaptiveGlassBackdropHost(overlayContent: @Composable BoxScope.(LayerBackdrop) -> Unit) {
    val backdrop = rememberStaticLayerBackdrop()
    GlasmioBackdropProvider(backdrop) {
        Box(Modifier.fillMaxSize()) {
            // The wallpaper draws identically in both scopes and has one recording owner.
            Box(
                Modifier.fillMaxSize()
                    .layerBackdrop(backdrop, reuseContent = true)
                    .trackBackdropPosition(backdrop),
            ) {
                val assets = LocalSampleAssets.current
                Box(Modifier.fillMaxSize()) {
                    listOf(assets.lightWallpaper, assets.darkWallpaper).forEachIndexed { index, wallpaper ->
                        Image(
                            bitmap = wallpaper,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize().drawWithContent {
                                val middle = (size.height * .5f).roundToInt().toFloat()
                                clipRect(
                                    top = if (index == 0) 0f else middle,
                                    bottom = if (index == 0) middle else size.height,
                                ) { this@drawWithContent.drawContent() }
                            },
                            contentScale = ContentScale.Crop,
                        )
                    }
                }
            }
            overlayContent(backdrop)
        }
    }
}

@Composable
private fun AdaptiveGlassDemo(bottomPadding: Dp) {
    var horizontalPosition by rememberSaveable { mutableFloatStateOf(.5f) }
    var verticalPosition by rememberSaveable { mutableFloatStateOf(.5f) }
    val headerPadding = LocalSampleBodyPadding.current
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .padding(
                start = IosPageHorizontalPadding,
                top = headerPadding.calculateTopPadding(),
                end = IosPageHorizontalPadding,
                bottom = bottomPadding + 20.dp,
            ),
        contentAlignment = AbsoluteAlignment.TopLeft,
    ) {
        val width = minOf(180.dp, maxWidth)
        val height = minOf(132.dp, maxHeight)
        val density = LocalDensity.current
        val horizontalTravel = with(density) { (maxWidth - width).toPx().coerceAtLeast(0f) }
        val verticalTravel = with(density) { (maxHeight - height).toPx().coerceAtLeast(0f) }
        CompositionLocalProvider(
            LocalGlassAppearance provides LocalGlassAppearance.current.copy(adaptiveColorScheme = true),
            LocalGlassAdaptiveLuminanceRange provides (0.2f..0.5f),
        ) {
        GlassSurface(
            modifier = Modifier
                .absoluteOffset {
                    IntOffset(
                        (horizontalPosition * horizontalTravel).roundToInt(),
                        (verticalPosition * verticalTravel).roundToInt(),
                    )
                }
                .size(width, height)
                .testTag("adaptive-glass-block")
                .swipeBackExcluded()
                .pointerInput(horizontalTravel, verticalTravel) {
                    detectDragGestures { change, amount ->
                        change.consume()
                        if (horizontalTravel > 0f) {
                            horizontalPosition = (horizontalPosition + amount.x / horizontalTravel).coerceIn(0f, 1f)
                        }
                        if (verticalTravel > 0f) {
                            verticalPosition = (verticalPosition + amount.y / verticalTravel).coerceIn(0f, 1f)
                        }
                    }
                },
            shape = ContinuousRoundedRectangle(32.dp),
            material = NavigationGlassMaterial.RegularMedium,
        ) {}
        }
    }
}

@Composable
private fun MaterialsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    showTopSeparator: Boolean = true,
) {
    GlasmioListRow(
        title = title,
        modifier = Modifier.glasmioGroupedListRowBackground(),
        showTopSeparator = showTopSeparator,
        trailing = { GlasmioSwitch(checked, onCheckedChange) },
    )
}

@Composable
private fun ControlsDemo(layout: SamplePageLayout) {
    var enabled by rememberSaveable { mutableStateOf(true) }
    var checked by rememberSaveable { mutableStateOf(true) }
    var value by rememberSaveable { mutableFloatStateOf(0.45f) }
    var steppedValue by rememberSaveable { mutableFloatStateOf(0.5f) }
    var continuousWithIcons by rememberSaveable { mutableFloatStateOf(0.45f) }
    var steppedWithIcons by rememberSaveable { mutableFloatStateOf(0.5f) }
    var magneticValue by rememberSaveable { mutableFloatStateOf(0.5f) }
    var balance by rememberSaveable { mutableFloatStateOf(0f) }
    val steppedTrack = remember {
        GlasmioSliderTrackConfiguration(numberOfTicks = 5, allowsTickValuesOnly = true)
    }
    val magneticTrack = remember { steppedTrack.copy(allowsTickValuesOnly = false) }
    val balanceTrack = remember {
        GlasmioSliderTrackConfiguration(
            allowsTickValuesOnly = false,
            neutralValue = 0.5f,
            ticks = emptyList(),
        )
    }
    var step by rememberSaveable { mutableIntStateOf(3) }
    var text by rememberSaveable { mutableStateOf("") }
    var segment by rememberSaveable { mutableIntStateOf(0) }
    var iconSegment by rememberSaveable { mutableIntStateOf(1) }
    var adaptivePosition by rememberSaveable { mutableFloatStateOf(.5f) }
    var adaptiveMode by rememberSaveable { mutableIntStateOf(4) }
    var groupedAdaptivePosition by rememberSaveable { mutableFloatStateOf(.4f) }
    var color by remember { mutableStateOf(Color(0xFF0088FF)) }
    var colorPicker by rememberSaveable { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    LaunchedEffect(loading) {
        if (loading) {
            delay(1400)
            loading = false
        }
    }
    var preferenceChecked by rememberSaveable { mutableStateOf(false) }
    var preferenceName by rememberSaveable { mutableStateOf("Glasmio") }
    var preferenceChoice by rememberSaveable { mutableStateOf("System") }
    DemoList(layout) {
        item {
            GlasmioGroupedList {
                GlasmioListRow("Enabled", showTopSeparator = false, trailing = { GlasmioSwitch(enabled, { enabled = it }) })
                GlasmioListRow("Switch", trailing = { GlasmioSwitch(checked, { checked = it }, enabled = enabled) })
                GlasmioListRow("Stepper", trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("$step", style = IosTypography.body, color = LocalGlassColors.current.secondaryContent)
                        GlasmioStepper(step, { step = it }, range = 0..10, enabled = enabled)
                    }
                })
                GlasmioTextField(text, { text = it }, placeholder = "Text Field", enabled = enabled)
            }
        }
        item {
            Column {
                GlasmioCardTitle("Slider")
                GlasmioGroupedList {
                    GlasmioListRow(
                        title = "Continuous · ${(value * 100).roundToInt()}%",
                        enabled = enabled,
                        showTopSeparator = false,
                        adjustment = {
                            GlasmioSlider(
                                value, { value = it },
                                Modifier.fillMaxWidth().semantics { contentDescription = "Continuous slider" },
                                enabled = enabled,
                            )
                        },
                    )
                    GlasmioListRow(
                        title = "Continuous with icons · ${(continuousWithIcons * 100).roundToInt()}%",
                        enabled = enabled,
                        adjustment = {
                            GlasmioSlider(
                                continuousWithIcons, { continuousWithIcons = it },
                                Modifier.fillMaxWidth().semantics { contentDescription = "Continuous slider with icons" },
                                enabled = enabled,
                                minimumValueContent = { SliderDemoSymbol(showWaves = false) },
                                maximumValueContent = { SliderDemoSymbol(showWaves = true) },
                            )
                        },
                    )
                    GlasmioListRow(
                        title = "Stepped · ${(steppedValue * 100).roundToInt()}%",
                        enabled = enabled,
                        adjustment = {
                            GlasmioSlider(
                                steppedValue, { steppedValue = it },
                                Modifier.fillMaxWidth().semantics { contentDescription = "Stepped slider" },
                                enabled = enabled,
                                trackConfiguration = steppedTrack,
                            )
                        },
                    )
                    GlasmioListRow(
                        title = "Stepped with icons · ${(steppedWithIcons * 100).roundToInt()}%",
                        enabled = enabled,
                        adjustment = {
                            GlasmioSlider(
                                steppedWithIcons, { steppedWithIcons = it },
                                Modifier.fillMaxWidth().semantics { contentDescription = "Stepped slider with icons" },
                                enabled = enabled, trackConfiguration = steppedTrack,
                                minimumValueContent = { SliderDemoSymbol(showWaves = false) },
                                maximumValueContent = { SliderDemoSymbol(showWaves = true) },
                            )
                        },
                    )
                    GlasmioListRow(
                        title = "Continuous with ticks · ${(magneticValue * 100).roundToInt()}%",
                        enabled = enabled,
                        adjustment = {
                            GlasmioSlider(
                                magneticValue, { magneticValue = it },
                                Modifier.fillMaxWidth().semantics { contentDescription = "Continuous slider with ticks" },
                                enabled = enabled,
                                trackConfiguration = magneticTrack,
                                minimumValueContent = { SliderDemoSymbol(showWaves = false) },
                                maximumValueContent = { SliderDemoSymbol(showWaves = true) },
                            )
                        },
                    )
                    GlasmioListRow(
                        title = "Balance · ${(balance * 100).roundToInt()}",
                        enabled = enabled,
                        adjustment = {
                            GlasmioSlider(
                                balance, { balance = it },
                                Modifier.fillMaxWidth().semantics { contentDescription = "Balance slider" },
                                valueRange = -1f..1f,
                                enabled = enabled,
                                trackConfiguration = balanceTrack,
                                sliderStyle = GlasmioSliderStyle.Thumbless,
                            )
                        },
                    )
                }
            }
        }
        item {
            Section("Volume Slider") {
                GlasmioVolumeSlider(value, { value = it }, Modifier.fillMaxWidth(), enabled = enabled)
            }
        }
        item {
            Section("Adaptive Slider") {
                GlasmioAdaptiveSlider(
                    value = adaptivePosition,
                    onValueChange = { adaptivePosition = it },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = enabled,
                    showLabels = true,
                    labels = listOf("More Noise", "Default", "Less Noise"),
                )
            }
        }
        item {
            Section("Segmented Control") {
                GlasmioSegmentedControl(listOf(0 to "Day", 1 to "Week", 2 to "Month"), segment, { segment = it }, Modifier.fillMaxWidth())
            }
        }
        item {
            Section("Icon Segmented Control") {
                GlasmioSegmentedControl(
                    items = listOf(0 to "Muted", 1 to "Low", 2 to "Medium", 3 to "High"),
                    selected = iconSegment,
                    onSelected = { iconSegment = it },
                    modifier = Modifier.fillMaxWidth(),
                    height = 50.dp,
                    enabled = enabled,
                    itemContent = { choice, _ ->
                        SfIcon(when (choice) {
                            0 -> "speaker.slash.fill"
                            1 -> "speaker.wave.1.fill"
                            2 -> "speaker.wave.2.fill"
                            else -> "speaker.wave.3.fill"
                        }, null, size = 25.dp)
                    },
                )
            }
        }
        item {
            Section("Adaptive Segmented Control") {
                GlasmioSegmentedControl(
                    items = listOf(1 to "Off", 3 to "Transparency", 4 to "Adaptive", 2 to "Noise Cancellation"),
                    selected = adaptiveMode,
                    onSelected = { selected ->
                        if (selected == 4 && adaptiveMode != 4) groupedAdaptivePosition = .5f
                        adaptiveMode = selected
                    },
                    adaptiveItem = 4,
                    adaptiveValue = groupedAdaptivePosition,
                    onAdaptiveValueChange = { groupedAdaptivePosition = it },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = enabled,
                    hiddenItems = if (adaptiveMode == 4) setOf(1) else emptySet(),
                    showLabels = true,
                    adaptiveLabels = listOf("More Noise", "Default", "Less Noise"),
                    itemContent = { choice, _ ->
                        val colors = LocalGlassColors.current
                        val resource = when (choice) {
                            1 -> GlasmioIconsR.drawable.glasmio_listening_off
                            3 -> GlasmioIconsR.drawable.glasmio_listening_transparency
                            4 -> GlasmioIconsR.drawable.glasmio_adaptive_audio
                            else -> GlasmioIconsR.drawable.glasmio_listening_anc
                        }
                        val tint = when {
                            choice != 1 -> ColorFilter.tint(colors.content)
                            !colors.isDark -> null
                            else -> ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
                                -1f, 0f, 0f, 0f, 255f,
                                0f, -1f, 0f, 0f, 255f,
                                0f, 0f, -1f, 0f, 255f,
                                0f, 0f, 0f, 1f, 0f,
                            )))
                        }
                        Image(painterResource(resource), null, Modifier.size(30.dp), colorFilter = tint)
                    },
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                GlasmioButton(onClick = { colorPicker = true }, enabled = enabled, size = GlasmioButtonSize.Medium) { Text("Color Picker") }
                GlasmioColorWell(color, { colorPicker = true }, "Choose color", enabled = enabled)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlasmioButton(onClick = { loading = true }, loading = loading, enabled = enabled, emphasis = GlassEmphasis.Prominent, size = GlasmioButtonSize.Large) { Text("Continue") }
                GlasmioButton(onClick = {}, enabled = false, size = GlasmioButtonSize.Large) { Text("Disabled") }
            }
        }
        item {
            Section("Buttons") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    GlasmioButtonSize.entries.forEach { size ->
                        GlasmioButton(onClick = {}, size = size, enabled = enabled) { Text(size.name) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlasmioButton(onClick = {}, size = GlasmioButtonSize.Large, destructive = true, enabled = enabled) { Text("Delete") }
                    GlasmioButton(onClick = {}, size = GlasmioButtonSize.Large, emphasis = GlassEmphasis.Prominent, destructive = true, enabled = enabled) { Text("Delete") }
                }
            }
        }
        item {
            Column {
                GlasmioCardTitle("Preference Rows")
                GlasmioGroupedList {
                    GlasmioSwitchPreference(
                        title = { Text("Switch Preference") },
                        switchContentDescription = "Switch Preference",
                        checked = preferenceChecked,
                        onCheckedChange = { preferenceChecked = it }, isEnabled = enabled, showTopSeparator = false)
                    GlasmioEditTextPreference(title = { Text("Name") }, value = preferenceName,
                        onValueChange = { preferenceName = it }, isEnabled = enabled)
                    GlasmioListPreference(title = { Text("Appearance Choice") }, selectedValue = preferenceChoice,
                        values = listOf("System", "Light", "Dark"), valueText = { it },
                        onValueSelected = { preferenceChoice = it }, isEnabled = enabled)
                    GlasmioSwitchPreference(
                        title = { Text("Disabled Preference") },
                        switchContentDescription = "Disabled Preference",
                        checked = true,
                        onCheckedChange = {}, isEnabled = false)
                }
            }
        }
    }
    val assets = LocalSampleAssets.current
    GlasmioColorPicker(
        colorPicker, color, { color = it }, { colorPicker = false }, "Colors",
        eyedropperSource = if (LocalGlassColors.current.isDark) assets.darkWallpaper else assets.lightWallpaper,
    )
}

@Composable
private fun SliderDemoSymbol(showWaves: Boolean) {
    // Recenter the speaker contour of the same fitted glyph, keeping its scale and weight.
    val modifier = if (showWaves) Modifier else Modifier.drawWithContent {
        translate(left = size.width * .245f) {
            clipRect(right = center.x) { this@drawWithContent.drawContent() }
        }
    }
    SfIcon(
        "speaker.wave.3", null, modifier = modifier, size = 22.dp,
        tint = LocalGlassColors.current.secondaryContent, weight = FontWeight.Medium,
    )
}

@Composable
private fun ToastDemo(layout: SamplePageLayout, host: GlasmioToastHostState) {
    DemoList(layout) {
        item {
            ViewportBody {
                SettingsCardGroup("Show Toast") {
                    GlasmioListRow(
                        title = "Title Only",
                        onClick = { host.show("Link copied") },
                        showDisclosure = false,
                        showTopSeparator = false,
                    )
                    GlasmioListRow(
                        title = "Title and Message",
                        onClick = { host.show("Saved", "Your changes are ready to share.") },
                        showDisclosure = false,
                    )
                    GlasmioListRow(
                        title = "With Icon",
                        onClick = {
                            host.show("Download complete", "Three files are available offline.") {
                                SfIcon("checkmark.circle.fill", null, size = 24.dp, tint = LocalGlassColors.current.accent)
                            }
                        },
                        showDisclosure = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun IndicatorsDemo(layout: SamplePageLayout) {
    val pages = listOf("Photos" to "photo", "Music" to "music.note", "Books" to "book.closed", "Maps" to "map")
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val colors = LocalGlassColors.current
    var progress by rememberSaveable { mutableFloatStateOf(.35f) }
    var running by rememberSaveable { mutableStateOf(false) }
    var loading by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(running) {
        if (running) {
            while (progress < 1f) {
                delay(90)
                progress = (progress + .025f).coerceAtMost(1f)
            }
            running = false
        }
    }
    LaunchedEffect(loading) {
        if (loading) {
            delay(1_200)
            loading = false
        }
    }
    DemoList(layout) {
        item {
            GlasmioCardTitle("Page Control")
            GlasmioGroupedList {
                HorizontalPager(pager, Modifier.fillMaxWidth()) { page ->
                    Column(
                        Modifier.fillMaxWidth().height(118.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                    ) {
                        SfIcon(pages[page].second, null, size = 32.dp, tint = colors.accent)
                        Text(pages[page].first, style = IosTypography.headline)
                    }
                }
                Box(Modifier.fillMaxWidth().padding(bottom = 8.dp), contentAlignment = Alignment.Center) {
                    GlasmioPageControl(
                        numberOfPages = pages.size,
                        currentPage = pager.currentPage,
                        pageOffset = pager.currentPageOffsetFraction,
                        onPageChange = { page -> scope.launch { pager.scrollToPage(page) } },
                        modifier = Modifier.semantics { contentDescription = "Preview pages" },
                        backgroundStyle = GlasmioPageControlBackgroundStyle.Prominent,
                    )
                }
            }
        }
        item {
            GlasmioCardTitle("Progress")
            GlasmioGroupedList {
                GlasmioListRow(
                    title = "Sync · ${(progress * 100).roundToInt()}%",
                    showTopSeparator = false,
                    adjustment = {
                        GlasmioProgressView(
                            progress,
                            Modifier.padding(top = 8.dp).semantics { contentDescription = "Sync progress" },
                        )
                    },
                )
                GlasmioListRow(
                    title = if (progress >= 1f) "Sync Again" else "Sync",
                    enabled = !running,
                    onClick = {
                        if (progress >= 1f) progress = 0f
                        running = true
                    },
                    showDisclosure = false,
                    titleColor = colors.accent,
                )
            }
        }
        item {
            GlasmioCardTitle("Unavailable Content")
            GlasmioGroupedList {
                val empty = GlasmioContentUnavailableConfiguration.empty(
                    "No Downloads",
                    "Downloaded items appear here.",
                    systemName = "tray",
                )
                GlasmioContentUnavailableView(
                    if (loading) GlasmioContentUnavailableConfiguration.loading("Checking Downloads")
                    else empty.copy(button = GlasmioContentUnavailableAction("Refresh") { loading = true }),
                    Modifier.heightIn(min = 208.dp),
                )
            }
        }
    }
}

@Composable
private fun PickersDemo(layout: SamplePageLayout) {
    var hours by rememberSaveable { mutableIntStateOf(1) }
    var minutes by rememberSaveable { mutableIntStateOf(2) }
    val initialDate = remember { LocalDateTime.now().withMinute(0).withSecond(0).withNano(0) }
    var date by rememberSaveable { mutableStateOf(initialDate) }
    var markedDays by remember { mutableStateOf(setOf(date.toLocalDate())) }
    var countdown by rememberSaveable { mutableStateOf(Duration.ofMinutes(30)) }
    DemoList(layout) {
        item {
            GlasmioCardTitle("Picker View")
            GlasmioGroupedList {
                GlasmioPickerView(
                    components = listOf(
                        GlasmioPickerComponent(List(12) { it.toString() }, hours, "Hours", unitLabel = if (hours == 1) "hour" else "hours"),
                        GlasmioPickerComponent(List(12) { (it * 5).toString() }, minutes, "Minutes", unitLabel = "min"),
                    ),
                    onSelectedRowChange = { component, row ->
                        if (component == 0) hours = row else minutes = row
                    },
                    modifier = Modifier.fillMaxWidth().height(216.dp),
                    rowHeight = 32.dp,
                    visibleRowCount = 7,
                )
            }
        }
        item {
            GlasmioCardTitle("Date and Time")
            GlasmioGroupedList {
                GlasmioListRow("Date", showTopSeparator = false, trailing = {
                    GlasmioDatePicker(date, { date = it }, mode = GlasmioDatePickerMode.Date, style = GlasmioDatePickerStyle.Compact)
                })
                GlasmioListRow("Time", trailing = {
                    GlasmioDatePicker(date, { date = it }, mode = GlasmioDatePickerMode.Time, style = GlasmioDatePickerStyle.Compact)
                })
            }
        }
        item {
            GlasmioCardTitle("Calendar")
            GlasmioGroupedList {
                GlasmioDatePicker(
                    date, { date = it },
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    mode = GlasmioDatePickerMode.Date,
                    style = GlasmioDatePickerStyle.Inline,
                )
            }
        }
        item {
            GlasmioCardTitle("Multiple Dates")
            GlasmioGroupedList {
                GlasmioCalendarView(
                    date = date.toLocalDate(),
                    selectedDates = markedDays,
                    onDateChange = { day -> markedDays = if (day in markedDays) markedDays - day else markedDays + day },
                    modifier = Modifier.padding(12.dp),
                    decoration = { day ->
                        if (day == date.toLocalDate()) Box(Modifier.size(4.dp).background(LocalGlassColors.current.accent, Capsule()))
                    },
                )
            }
        }
        item {
            GlasmioCardTitle("Countdown")
            GlasmioGroupedList {
                GlasmioDatePicker(countdown, { countdown = it }, modifier = Modifier.fillMaxWidth(), minuteInterval = 5)
            }
        }
    }
}

@Composable
private fun NavigationDemo(
    layout: SamplePageLayout,
    titleMode: GlasmioTitleMode,
    onTitleModeChange: (GlasmioTitleMode) -> Unit,
) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var compact by rememberSaveable { mutableStateOf(false) }
    val compactProgress = animateFloatAsState(
        targetValue = if (compact) 1f else 0f,
        animationSpec = spring(dampingRatio = .8f, stiffness = 438.64908f, visibilityThreshold = .0001f),
        label = "Navigation compact progress",
    )
    var style by rememberSaveable { mutableIntStateOf(0) }
    var favoriteUpdates by rememberSaveable { mutableIntStateOf(3) }
    DemoList(layout, largeTitle = titleMode == GlasmioTitleMode.Large) {
        item(key = "title-mode") {
            Section("Navigation Title") {
                GlasmioSegmentedControl(
                    listOf(GlasmioTitleMode.Large to "Large", GlasmioTitleMode.OnScroll to "On Scroll", GlasmioTitleMode.Fixed to "Fixed"),
                    titleMode, onTitleModeChange, Modifier.fillMaxWidth(),
                )
            }
        }
        item {
            GlasmioGroupedList {
                GlasmioSwitchPreference(
                    title = { GlasmioListRowText("Compact Tab Bar", modifier = Modifier.fillMaxWidth()) },
                    checked = compact,
                    onCheckedChange = { compact = it },
                    showTopSeparator = false,
                )
            }
        }
        item {
            GlasmioNavigationBarWithTrailingItem(
                items = listOf(
                    GlasmioTabItem(0, "Home", SfSymbol.House),
                    GlasmioTabItem(
                        1, "Favorites", SfSymbol.Heart,
                        badge = favoriteUpdates.takeIf { it > 0 }?.let {
                            GlasmioBarButtonItemBadge.badgeWithCount(it, contentDescription = "$it updates")
                        },
                    ),
                ),
                trailingItem = GlasmioTabItem(2, "Search", SfSymbol.Search),
                selectedKey = selected,
                onSelected = {
                    selected = it
                    if (it == 1) favoriteUpdates = 0
                },
                onExpand = { compact = false },
                compactProgress = compactProgress,
                style = GlasmioNavigationBarStyle.Portrait,
                detachTrailingItem = false,
                compactSize = 48.dp,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            Section("Toolbars") {
                GlasmioPopUpButton(GlasmioTopBarStyle.entries[style], GlasmioTopBarStyle.entries, { style = it.ordinal }, { it.name })
                GlasmioTopBar("Favorites", style = GlasmioTopBarStyle.entries[style], actions = {
                    GlasmioIconButton(onClick = { favoriteUpdates++ }) {
                        GlasmioBadgedBox(GlasmioBarButtonItemBadge.indicatorBadge()) {
                            SfIcon("bell", "Add a favorite update")
                        }
                    }
                })
            }
        }
    }
}

@Composable
private fun ListDemo(bottomPadding: Dp) {
    var reordered by remember { mutableStateOf(listOf("First", "Second", "Third")) }
    var grid by rememberSaveable { mutableStateOf(false) }
    var entries by remember { mutableStateOf((1..24).toList()) }
    var refreshing by remember { mutableStateOf(false) }
    var dateAndTime by rememberSaveable { mutableStateOf(LocalDateTime.now().withSecond(0).withNano(0)) }
    val swipeActionsState = rememberGlasmioSwipeActionsState()
    var messageRead by rememberSaveable { mutableStateOf(false) }
    var messageFlagged by rememberSaveable { mutableStateOf(false) }
    var messageArchived by rememberSaveable { mutableStateOf(false) }
    var receiptVisible by rememberSaveable { mutableStateOf(true) }
    val colors = LocalGlassColors.current
    val scope = rememberCoroutineScope()
    val refresh: () -> Unit = {
        if (!refreshing) {
            refreshing = true
            scope.launch {
                try {
                    delay(1400)
                    entries = entries.drop(1) + entries.first()
                    swipeActionsState.close()
                    messageArchived = false
                    receiptVisible = true
                } finally {
                    refreshing = false
                }
            }
        }
    }
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    BindSamplePageScroll(if (grid) gridState else listState)
    val motion = rememberGlasmioTitleTransitionState(if (grid) gridState else listState)
    val headerEntry = LocalSampleHeaderEntry.current
    val currentRefresh = rememberUpdatedState(refresh)
    val headerActions = remember(grid, refreshing) {
        val layoutSymbol = if (grid) "list.bullet" else "rectangle.grid.2x2"
        listOf(
            GlasmioHeaderAction("list.refresh", "arrow.clockwise", "Refresh", { currentRefresh.value() }, enabled = !refreshing) { SfIcon("arrow.clockwise", null) },
            GlasmioHeaderAction("list.layout", layoutSymbol, if (grid) "Show list" else "Show grid", {
                swipeActionsState.close()
                grid = !grid
            }) {
                SfIcon(layoutSymbol, null)
            },
        )
    }
    SideEffect {
        headerEntry.collapseProgress = motion.title
        headerEntry.actions = headerActions
    }
    val headerPadding = LocalSampleBodyPadding.current
    GlasmioPageBody(
        PaddingValues(start = IosPageHorizontalPadding, top = headerPadding.calculateTopPadding(), end = IosPageHorizontalPadding,
            bottom = bottomPadding),
        scrollBarState = if (grid) gridState else listState,
        topBarBlurProgress = motion,
    ) { padding ->
        GlasmioPullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = refresh,
            modifier = Modifier.fillMaxSize(),
            indicatorPadding = PaddingValues(top = padding.calculateTopPadding()),
        ) {
            if (grid) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(150.dp),
                    state = gridState,
                    flingBehavior = rememberGlasmioFlingBehavior(),
                    modifier = Modifier.fillMaxSize().glasmioHorizontalEdgeToEdge()
                        .testTag("lists-demo-grid")
                        .consumeWindowInsets(padding),
                    contentPadding = glasmioHorizontalContentPadding(padding),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "large-title", span = { GridItemSpan(maxLineSpan) }) { SampleLargeTitle("Lists", motion.title) }
                    items(entries, key = { it }) { index ->
                        GlasmioCard(Modifier.fillMaxWidth().height(120.dp)) {
                            Text("Item $index", style = IosTypography.headline, modifier = Modifier.padding(20.dp))
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    flingBehavior = rememberGlasmioFlingBehavior(),
                    modifier = Modifier.fillMaxSize().glasmioHorizontalEdgeToEdge()
                        .consumeWindowInsets(padding),
                    contentPadding = glasmioHorizontalContentPadding(padding),
                    verticalArrangement = Arrangement.spacedBy(IosCardGroupSpacing),
                ) {
                    item(key = "large-title") { SampleLargeTitle("Lists", motion.title) }
                    if (!messageArchived || receiptVisible) item(key = "swipe-actions") {
                        GlasmioCardTitle("Swipe Actions")
                        GlasmioGroupedList {
                            if (!messageArchived) GlasmioListSwipeActions(
                                state = swipeActionsState,
                                leadingSwipeActions = GlasmioSwipeActionsConfiguration(
                                    listOf(
                                        GlasmioContextualAction(
                                            contentDescription = if (messageRead) "Mark as Unread" else "Mark as Read",
                                            systemName = if (messageRead) "envelope.badge" else "envelope.open",
                                            backgroundColor = colors.accent,
                                        ) { messageRead = !messageRead },
                                    ),
                                ),
                                trailingSwipeActions = GlasmioSwipeActionsConfiguration(
                                    listOf(
                                        GlasmioContextualAction(
                                            title = if (messageFlagged) "Unflag" else "Flag",
                                            systemName = "flag.fill",
                                            backgroundColor = if (colors.isDark) Color(0xFFFFA600) else Color(0xFFFF9500),
                                        ) { messageFlagged = !messageFlagged },
                                        GlasmioContextualAction(title = "Archive", systemName = "archivebox") {
                                            messageArchived = true
                                        },
                                    ),
                                    performsFirstActionWithFullSwipe = false,
                                ),
                            ) {
                                GlasmioListRow(
                                    "Travel Plans",
                                    detail = if (messageRead) "Read" else "Unread",
                                    showTopSeparator = false,
                                    trailing = if (messageFlagged) {
                                        { SfIcon("flag.fill", "Flagged", size = 17.dp, tint = colors.accent) }
                                    } else null,
                                )
                            }
                            if (receiptVisible) {
                                GlasmioListSwipeActions(
                                    state = swipeActionsState,
                                    leadingSwipeActions = GlasmioSwipeActionsConfiguration(
                                        listOf(GlasmioContextualAction(title = "Archive") { receiptVisible = false }),
                                        performsFirstActionWithFullSwipe = false,
                                    ),
                                    trailingSwipeActions = GlasmioSwipeActionsConfiguration(
                                        listOf(
                                            GlasmioContextualAction(
                                                style = GlasmioContextualActionStyle.Destructive,
                                                systemName = "trash",
                                                contentDescription = "Delete",
                                            ) { receiptVisible = false },
                                        ),
                                    ),
                                ) {
                                    GlasmioListRow("Receipt", showTopSeparator = !messageArchived)
                                }
                            }
                        }
                    }
                    item(key = "reorderable") {
                        GlasmioReorderableGroup(reordered, { reordered = it }, "Reorder", "Move up", "Move down") {
                            Text(it, style = IosTypography.body, modifier = Modifier.weight(1f))
                        }
                    }
                    item(key = "grouped") {
                        GlasmioSectionTitle("Grouped")
                        GlasmioGroupedList {
                            GlasmioListRow("Simple row", showTopSeparator = false)
                            GlasmioListRow(
                                "Title",
                                subtitle = "Subtitle",
                                detail = "Detail",
                                leading = {
                                    Box(
                                        Modifier
                                            // The row adds the remaining 8 dp after leading content.
                                            .padding(end = 8.dp)
                                            .size(24.dp)
                                            .clip(ContinuousRoundedRectangle(7.dp))
                                            .background(colors.accent),
                                        contentAlignment = Alignment.Center,
                                    ) { SfIcon("house.fill", null, size = 16.dp, tint = Color.White) }
                                },
                                trailing = {
                                    Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                                        SfIcon(
                                            "star", null, size = 22.dp, fontSize = 17.sp,
                                            weight = FontWeight.Normal, tint = colors.accent,
                                            fontFeatureSettings = "'ss16' 1", fitGlyphToBounds = false,
                                        )
                                    }
                                },
                                showDisclosure = true,
                            )
                            GlasmioListRow("Value", detail = "Detail")
                            GlasmioListRow("Selection", trailing = {
                                Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                                    SfIcon(
                                        "checkmark", null, size = 22.dp, fontSize = 17.sp,
                                        weight = FontWeight(590), tint = colors.accent,
                                        fontFeatureSettings = "", fitGlyphToBounds = false,
                                    )
                                }
                            })
                            GlasmioListRow("Information", trailing = {
                                Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                                    SfIcon(
                                        "info.circle", "Information", size = 22.dp, fontSize = 17.sp,
                                        weight = FontWeight.Normal, tint = colors.accent,
                                        fontFeatureSettings = "'ss16' 1", fitGlyphToBounds = false,
                                    )
                                }
                            })
                            GlasmioListRow("Date", trailing = {
                                GlasmioDatePicker(dateAndTime, { dateAndTime = it }, mode = GlasmioDatePickerMode.Date, style = GlasmioDatePickerStyle.Compact)
                            })
                            GlasmioListRow("Time", trailing = {
                                GlasmioDatePicker(dateAndTime, { dateAndTime = it }, mode = GlasmioDatePickerMode.Time, style = GlasmioDatePickerStyle.Compact)
                            })
                            GlasmioListRow("A long row title stays inside its layout and truncates cleanly", onClick = {})
                        }
                        GlasmioGroupedTableFooter("Footer")
                    }
                    item(key = "flat-actions") {
                        GlasmioGroupedList {
                            GlasmioListRow("Action", onClick = {}, showTopSeparator = false, showDisclosure = false,
                                titleColor = colors.accent, titleAlignment = TextAlign.Center)
                            GlasmioListRow("Delete", onClick = {}, showDisclosure = false,
                                titleColor = colors.destructive, titleAlignment = TextAlign.Center)
                            GlasmioListRow("Unavailable", onClick = {}, enabled = false, showDisclosure = false)
                        }
                    }
                    items(entries, key = { it }) { index ->
                        GlasmioCard(Modifier.fillMaxWidth()) {
                            GlasmioListRow("Item $index", showTopSeparator = false, onClick = {})
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DemoSettings(
    layout: SamplePageLayout,
    dark: Boolean,
    onDark: (Boolean) -> Unit,
    reduceTransparency: Boolean,
    onReduceTransparency: (Boolean) -> Unit,
    glassDiffusion: Float,
    rtl: Boolean,
    onRtl: (Boolean) -> Unit,
    detachTrailingItem: Boolean,
    onDetachTrailingItem: (Boolean) -> Unit,
    alwaysExpandNavigationBar: Boolean,
    onAlwaysExpandNavigationBar: (Boolean) -> Unit,
    hdrEffects: Boolean,
    onHdrEffects: (Boolean) -> Unit,
    fpsCounter: Boolean,
    onFpsCounter: (Boolean) -> Unit,
    onTopAppBarProgressiveBlur: (Boolean) -> Unit,
    onOpen: (String) -> Unit,
) {
    val shaderEffectsSupported = isRuntimeShaderSupported()
    DemoList(layout) {
        item {
            ViewportBody(verticalArrangement = Arrangement.spacedBy(IosCardGroupSpacing)) {
                SettingsCardGroup("Appearance") {
                    GlasmioSwitchPreference(
                        title = { Text("Dark Appearance") },
                        switchContentDescription = "Dark Appearance",
                        checked = dark, onCheckedChange = onDark, showTopSeparator = false,
                    )
                    GlasmioListRow(
                        "Liquid Glass",
                        modifier = Modifier.testTag("settings-liquid-glass"),
                        showTopSeparator = true,
                        showDisclosure = true,
                        trailing = {
                            Text(
                                glassDiffusionLabel(glassDiffusion),
                                style = IosTypography.body,
                                color = LocalGlassColors.current.secondaryContent,
                            )
                        },
                        onClick = { onOpen("Liquid Glass") },
                    )
                    GlasmioSwitchPreference(
                        modifier = Modifier.testTag("settings-top-app-bar-progressive-blur"),
                        title = { Text("TopAppBar Progressive Blur") },
                        switchContentDescription = "TopAppBar Progressive Blur",
                        checked = LocalGlasmioTopBarEffect.current == GlasmioTopBarEffect.ProgressiveBlur,
                        onCheckedChange = onTopAppBarProgressiveBlur,
                    )
                    GlasmioSwitchPreference(
                        title = { Text("Reduce Transparency") },
                        switchContentDescription = "Reduce Transparency",
                        checked = reduceTransparency, onCheckedChange = onReduceTransparency, showTopSeparator = true,
                    )
                    GlasmioSwitchPreference(
                        modifier = Modifier.testTag("settings-hdr-effects"),
                        title = { Text("HDR Effects") },
                        switchContentDescription = "HDR Effects",
                        checked = shaderEffectsSupported && hdrEffects,
                        onCheckedChange = onHdrEffects,
                        isEnabled = shaderEffectsSupported && !reduceTransparency, showTopSeparator = true,
                    )
                }
                SettingsCardGroup("Layout") {
                    GlasmioSwitchPreference(
                        title = { Text("Right to Left") },
                        switchContentDescription = "Right to Left",
                        checked = rtl, onCheckedChange = onRtl, showTopSeparator = false,
                    )
                    GlasmioSwitchPreference(
                        title = { Text("Separate Navigation Item") },
                        switchContentDescription = "Separate Navigation Item",
                        checked = detachTrailingItem, onCheckedChange = onDetachTrailingItem, showTopSeparator = true,
                    )
                    GlasmioSwitchPreference(
                        title = { Text("Always Expand Navigation Bar") },
                        switchContentDescription = "Always Expand Navigation Bar",
                        checked = alwaysExpandNavigationBar,
                        onCheckedChange = onAlwaysExpandNavigationBar,
                    )
                }
                SettingsCardGroup("Diagnostics") {
                    GlasmioSwitchPreference(
                        modifier = Modifier.testTag("settings-fps-counter"),
                        title = { Text("FPS Counter") },
                        switchContentDescription = "FPS Counter",
                        checked = fpsCounter, onCheckedChange = onFpsCounter,
                        showTopSeparator = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchLanding(layout: SamplePageLayout, onOpen: (String) -> Unit) {
    val groups = remember { catalog.filter { it.route != "Search" }.groupBy { it.title.take(1) }.toSortedMap() }
    val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    val topTabs = glasmioNavigationLayout() == GlasmioNavigationLayout.TopTabs
    val bottomPadding = if (imeBottom > 0.dp) {
        val toolbarSpacing = if (topTabs) 0.dp else LocalGlassDimensions.current.iconButtonSize + 16.dp
        maxOf(layout.padding.calculateBottomPadding(), imeBottom + toolbarSpacing)
    } else layout.padding.calculateBottomPadding()
    val direction = LocalLayoutDirection.current
    val browseLayout = layout.copy(padding = PaddingValues(
        start = layout.padding.calculateStartPadding(direction),
        top = layout.padding.calculateTopPadding(),
        end = layout.padding.calculateEndPadding(direction),
        bottom = bottomPadding,
    ))
    Box(Modifier.fillMaxSize()) {
        DemoList(browseLayout) {
            groups.forEach { (letter, entries) ->
                item(key = letter) {
                    Column {
                        GlasmioCardTitle(letter)
                        GlasmioGroupedList {
                            entries.forEachIndexed { index, entry ->
                                GlasmioListRow(entry.title, subtitle = entry.subtitle, systemName = entry.icon,
                                    showTopSeparator = index > 0, onClick = { onOpen(entry.route) })
                            }
                        }
                    }
                }
            }
        }
        GlasmioSectionIndex(
            groups.keys.toList(),
            { layout.listState.requestScrollToItem(it + 1) },
            Modifier.align(Alignment.CenterEnd).padding(
                top = layout.padding.calculateTopPadding(),
                bottom = bottomPadding,
            ),
        )
    }
}

@Composable
private fun SearchResults(query: String, padding: PaddingValues, onOpen: (String) -> Unit) {
    var scope by rememberSaveable { mutableIntStateOf(0) }
    val matches = remember(query, scope) {
        val term = query.trim()
        catalog.filter { entry ->
            entry.route != "Search" && (entry.route.contains(term, ignoreCase = true) ||
                entry.title.contains(term, ignoreCase = true) || (scope == 0 && entry.subtitle.contains(term, ignoreCase = true)))
        }
    }
    LazyColumn(
        flingBehavior = rememberGlasmioFlingBehavior(),
        modifier = Modifier.fillMaxSize().glasmioHorizontalEdgeToEdge()
            .consumeWindowInsets(padding),
        contentPadding = glasmioHorizontalContentPadding(padding),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlasmioSearchScopeBar(listOf(0 to "All", 1 to "Titles"), scope, { scope = it }, Modifier.fillMaxWidth())
                if (scope == 1) GlasmioSearchToken("Titles", { scope = 0 })
            }
        }
        if (matches.isEmpty()) {
            item {
                GlasmioContentUnavailableView(
                    GlasmioContentUnavailableConfiguration.search("No Results", "Try another search."),
                    Modifier.padding(vertical = 32.dp),
                )
            }
        } else {
            item {
                GlasmioGroupedList {
                    matches.forEachIndexed { index, entry ->
                        GlasmioListRow(entry.title, subtitle = entry.subtitle, systemName = entry.icon,
                            showTopSeparator = index > 0, onClick = { onOpen(entry.route) })
                    }
                }
            }
        }
    }
}

@Composable
private fun MenusDemo(bottomPadding: Dp, dark: Boolean, onDark: (Boolean) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    var selection by rememberSaveable { mutableStateOf("Default") }
    var alert by rememberSaveable { mutableStateOf(false) }
    var inputAlert by rememberSaveable { mutableStateOf(false) }
    var nestedMenu by remember { mutableStateOf(false) }
    var appearancePopover by remember { mutableStateOf(false) }
    var popoverText by rememberSaveable { mutableStateOf("") }
    val nestedAnchor = rememberGlasmioMenuAnchorState()
    val toolbarAnchor = rememberGlasmioMenuAnchorState()
    val headerEntry = LocalSampleHeaderEntry.current
    val headerActions = remember(dark, toolbarAnchor) {
        listOf(
            GlasmioHeaderAction("appearance.toggle", if (dark) "sun.max" else "moon", if (dark) "Light appearance" else "Dark appearance", { onDark(!dark) }) {
                SfIcon(if (dark) "sun.max" else "moon", null)
            },
            GlasmioHeaderAction("menu.options", "ellipsis", "Menu", { expanded = true }, menuAnchor = toolbarAnchor) { SfIcon("ellipsis", null) },
        )
    }
    SideEffect { headerEntry.actions = headerActions }
    var name by remember { mutableStateOf(TextFieldValue("")) }
    SamplePinnedPage(
        title = "Menus",
        bottomPadding = bottomPadding,
        wallpaper = null,
    ) { layout ->
        DemoList(layout) {
            item {
                GlasmioGroupedList {
                    GlasmioListRow("Pop-up Button", showTopSeparator = false, trailing = {
                        GlasmioPopUpButton(selection.takeIf { it in listOf("Default", "Recent", "Name") } ?: "Default", listOf("Default", "Recent", "Name"), { selection = it }, { it })
                    })
                    GlasmioListRow("Alert", onClick = { alert = true })
                    GlasmioListRow("Input Alert", onClick = { inputAlert = true })
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlasmioButton(
                        onClick = { nestedMenu = true },
                        modifier = Modifier.glasmioMenuAnchor(nestedAnchor, onOpenMenu = { nestedMenu = true }),
                        size = GlasmioButtonSize.Medium,
                    ) { Text("Cascading Menu") }
                    GlasmioPopover(
                        visible = appearancePopover,
                        onDismissRequest = { appearancePopover = false },
                        adaptToSheet = false,
                        anchor = {
                            GlasmioTooltip(text = "Change appearance") {
                                GlasmioButton(
                                    onClick = { appearancePopover = true },
                                    size = GlasmioButtonSize.Medium,
                                ) { Text("Popover") }
                            }
                        },
                    ) {
                        Text(
                            "Appearance",
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            style = IosTypography.headline,
                        )
                        GlasmioMenuSwitchItem(
                            title = "Dark Mode",
                            checked = dark,
                            onCheckedChange = onDark,
                            modifier = Modifier.testTag("popover-dark-mode"),
                        )
                        GlasmioTextField(popoverText, { popoverText = it }, placeholder = "Note")
                    }
                }
            }
        }
    }
    GlasmioMenu(
        expanded = expanded, onExpandedChange = { expanded = it }, itemCount = 4,
        menuAnchorState = toolbarAnchor,
        expandFromAnchor = Alignment.End,
        anchor = {},
    ) { backdrop, close ->
        GlasmioMenuItem("Favorite", { selection = "Favorite"; close() }, systemName = "heart", backdrop = backdrop)
        GlasmioMenuItem("Duplicate", { selection = "Duplicate"; close() }, systemName = "plus.square.on.square", backdrop = backdrop)
        GlasmioMenuItem("Unavailable", {}, systemName = "nosign", enabled = false, backdrop = backdrop)
        GlasmioMenuItem("Delete", { selection = "Delete"; close() }, destructive = true, systemName = "trash", backdrop = backdrop)
    }
    if (nestedMenu) {
        GlasmioCascadingMenu(
            anchorBounds = nestedAnchor.bounds,
            menuAnchorState = nestedAnchor,
            headerActions = listOf(
                GlasmioCascadingMenuItem("Download", systemName = "arrow.down.circle.fill", onClick = { selection = "Download" }),
                GlasmioCascadingMenuItem("Favorite", systemName = "star.fill", onClick = { selection = "Favorite" }),
                GlasmioCascadingMenuItem("Share", systemName = "arrowshape.turn.up.forward.fill", onClick = { selection = "Share" }),
            ),
            items = listOf(
                GlasmioCascadingMenuItem("Sort By", systemName = "arrow.up.arrow.down", children = listOf(
                    GlasmioCascadingMenuItem("Name", onClick = { selection = "Name" }),
                    GlasmioCascadingMenuItem("Recent", onClick = { selection = "Recent" }),
                    GlasmioCascadingMenuItem("Date Added", children = listOf(
                        GlasmioCascadingMenuItem("Newest First", onClick = { selection = "Newest First" }),
                        GlasmioCascadingMenuItem("Oldest First", onClick = { selection = "Oldest First" }),
                    )),
                )),
                GlasmioCascadingMenuItem("Favorite", systemName = "heart", onClick = { selection = "Favorite" }),
            ),
            title = "Options",
            expandedDescription = "Expanded",
            collapsedDescription = "Collapsed",
            onDismiss = { nestedMenu = false },
        )
    }
    GlasmioAlertDialog(
        visible = alert,
        onDismissRequest = { alert = false },
        title = "Save Changes?",
        message = "Your changes will appear in this sample.",
        buttons = listOf(
            GlasmioAlertButtonSpec("Cancel", { alert = false }, GlasmioAlertButtonRole.Cancel),
            GlasmioAlertButtonSpec("Save", { alert = false }),
        ),
    )
    GlasmioAlertDialog(
        visible = inputAlert,
        onDismissRequest = { inputAlert = false },
        title = "Name",
        buttons = listOf(
            GlasmioAlertButtonSpec("Cancel", { inputAlert = false }, GlasmioAlertButtonRole.Cancel),
            GlasmioAlertButtonSpec("Done", { inputAlert = false }, enabled = name.text.isNotBlank()),
        ),
    ) {
        GlasmioAlertFieldGroup { GlasmioAlertTextField(name, { name = it }, "Name") }
    }
}

@Composable
private fun SheetsDemo(layout: SamplePageLayout) {
    var sheet by rememberSaveable { mutableStateOf(false) }
    var sheetList by remember { mutableStateOf(LazyListState()) }
    var fullSheet by rememberSaveable { mutableStateOf(false) }
    var fullSheetList by remember { mutableStateOf(LazyListState()) }
    var fixedSheet by rememberSaveable { mutableStateOf(false) }
    var fixedSheetList by remember { mutableStateOf(LazyListState()) }
    var actionSheet by rememberSaveable { mutableStateOf(false) }
    DemoList(layout) {
        item {
            GlasmioGroupedList {
                GlasmioListRow("Sheet", showTopSeparator = false, onClick = {
                    sheetList = LazyListState()
                    sheet = true
                })
                GlasmioListRow("Full Sheet", onClick = {
                    fullSheetList = LazyListState()
                    fullSheet = true
                })
                GlasmioListRow("Non-Draggable Sheet", onClick = {
                    fixedSheetList = LazyListState()
                    fixedSheet = true
                })
                GlasmioListRow("Action Sheet", onClick = { actionSheet = true })
            }
        }
    }
    SheetDemoPanel(
        title = "Sheet",
        visible = sheet,
        sheetState = rememberGlasmioSheetState(skipPartiallyExpanded = false, mediumHeight = 360.dp, dragEnabled = true),
        listState = sheetList,
        onDismiss = { sheet = false },
    )
    SheetDemoPanel(
        title = "Full Sheet",
        visible = fullSheet,
        sheetState = rememberGlasmioSheetState(skipPartiallyExpanded = true, dragEnabled = true, showsGrabber = false),
        listState = fullSheetList,
        onDismiss = { fullSheet = false },
    )
    SheetDemoPanel(
        title = "Non-Draggable Sheet",
        visible = fixedSheet,
        sheetState = rememberGlasmioSheetState(skipPartiallyExpanded = false, mediumHeight = 360.dp, dragEnabled = false),
        listState = fixedSheetList,
        showItems = false,
        onDismiss = { fixedSheet = false },
    )
    GlasmioBottomSheet(visible = actionSheet, fitContent = true, onDismissRequest = { actionSheet = false }) {
        GlasmioActionSheetContent("Actions", message = "Choose an action") {
            GlasmioListRow("Share", systemName = "square.and.arrow.up", showTopSeparator = false, onClick = { actionSheet = false })
            GlasmioListRow("Duplicate", systemName = "plus.square.on.square", onClick = { actionSheet = false })
            GlasmioListRow("Cancel", onClick = { actionSheet = false })
        }
    }
}

@Composable
private fun SheetDemoPanel(
    title: String,
    visible: Boolean,
    sheetState: GlasmioSheetState,
    listState: LazyListState,
    showItems: Boolean = true,
    onDismiss: () -> Unit,
) {
    var checked by rememberSaveable { mutableStateOf(true) }
    var sheetText by rememberSaveable { mutableStateOf("") }
    GlasmioBottomSheet(
        visible = visible,
        skipPartiallyExpanded = sheetState.skipPartiallyExpanded,
        sheetState = sheetState,
        onDismissRequest = onDismiss,
        title = title,
        topBarBlurProgress = rememberGlasmioHeaderScrollEdge(listState, distance = 8.dp),
        topBar = {
            GlasmioSheetTopToolbar(title, actions = {
                GlasmioSheetToolbarButton(onClick = onDismiss) { SfIcon("xmark", "Close") }
            })
        },
    ) {
        val sheetPadding = LocalGlasmioSheetContentPadding.current
        val doneHeight = GlasmioButtonDefaults.LargeHeight
        val footerPadding = 16.dp
        val bottomInset = sheetPadding.calculateBottomPadding()
        Box(Modifier.fillMaxWidth().weight(1f)) {
            GlasmioSheetCardList(
                Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(
                    start = 16.dp,
                    top = sheetPadding.calculateTopPadding() + 8.dp,
                    end = 16.dp,
                    bottom = bottomInset + doneHeight + footerPadding * 2,
                ),
            ) {
                item {
                    GlasmioGroupedList {
                        GlasmioTextField(
                            value = sheetText,
                            onValueChange = { sheetText = it },
                            placeholder = "Enter text",
                        )
                    }
                }
                item {
                    SheetDemoOptions(checked) { checked = it }
                }
                if (showItems) item {
                    GlasmioGroupedList {
                        repeat(20) { index ->
                            GlasmioListRow("Item ${index + 1}", subtitle = if (index % 5 == 0) "Subtitle" else null,
                                showTopSeparator = index > 0, onClick = {})
                        }
                    }
                }
            }
            GlasmioButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.BottomCenter)
                    .padding(bottom = bottomInset + footerPadding)
                    .padding(horizontal = footerPadding)
                    .fillMaxWidth(),
                emphasis = GlassEmphasis.Prominent,
                size = GlasmioButtonSize.Large,
            ) {
                Text("Done")
            }
        }
    }
}

@Composable
private fun SheetDemoOptions(notifications: Boolean, onNotificationsChange: (Boolean) -> Unit) {
    GlasmioGroupedList {
        GlasmioSwitchPreference(
            title = { GlasmioListRowText("Notifications", modifier = Modifier.fillMaxWidth()) },
            checked = notifications,
            onCheckedChange = onNotificationsChange,
            showTopSeparator = false,
        )
        GlasmioListRow("Privacy", systemName = "lock", onClick = {})
        GlasmioListRow("Appearance", systemName = "circle.lefthalf.filled", onClick = {})
    }
}

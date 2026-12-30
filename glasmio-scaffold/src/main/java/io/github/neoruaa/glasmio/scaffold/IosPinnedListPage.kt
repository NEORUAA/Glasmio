package io.github.neoruaa.glasmio.scaffold

import io.github.neoruaa.glasmio.core.*
import io.github.neoruaa.glasmio.glass.*
import io.github.neoruaa.glasmio.ui.*

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.Text
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop

/** Automatic title switching follows the measured first item. Explicit breakpoints remain supported. */
object GlasmioHeaderCollapseDefaults {
    val EnterBreakpoint: Dp = Dp.Unspecified
    val ExitBreakpoint: Dp = Dp.Unspecified
    val Crossfade: AnimationSpec<Float> = tween(200, easing = CubicBezierEasing(.42f, 0f, .58f, 1f))

    /**
     * SwiftUI `Spring(duration: 0.416, bounce: 0.25)` expressed as a Compose spring:
     * damping ratio 0.75 and stiffness `(2π / 0.416)²`. It matches HeaderSprings.geometry.
     */
    val Spring: AnimationSpec<Float> = spring(dampingRatio = .75f, stiffness = 228.125f)
}

/** Large replaces the scrolling title. OnScroll and Fixed have no large insert. */
enum class GlasmioTitleMode {
    Large, OnScroll, Fixed;

    internal fun inlineVisible(edge: Boolean) = this == Fixed || edge
}

internal fun headerReached(index: Int, offset: Int, height: Int, raisedPx: Float) =
    index > 0 || (height > 0 && offset + raisedPx >= height)

internal fun titleSpring(velocityDp: Float, showing: Boolean = true): SpringSpec<Float> {
    val speed = (kotlin.math.abs(velocityDp) / 2000f).coerceAtMost(1f)
    val duration = (if (showing) .7f else .45f) * (1f - .5f * speed)
    val frequency = (2 * kotlin.math.PI / duration).toFloat()
    return spring(dampingRatio = 1f - .4f * speed, stiffness = frequency * frequency)
}

/** Pass this provider directly to the page body so rebound participates in the same measurement. */
class GlasmioTitleTransitionState internal constructor(
    val title: State<Float>,
    private val edge: State<Float>,
    internal val overscroll: GlasmioHeaderOverscroll,
) : () -> Float {
    override fun invoke() = edge.value
}

@Composable
fun rememberGlasmioTitleTransitionState(
    state: ScrollableState,
    mode: GlasmioTitleMode = GlasmioTitleMode.Large,
    clearance: Dp = 0.dp,
    enterBreakpoint: Dp = Dp.Unspecified,
    exitBreakpoint: Dp = Dp.Unspecified,
    animationSpec: AnimationSpec<Float>? = null,
): GlasmioTitleTransitionState = key(state) {
    require(state is LazyListState || state is LazyGridState) { "A lazy list or grid must own the header" }
    val density = LocalDensity.current
    val gap = with(density) { clearance.toPx().coerceAtLeast(0f) }
    val bounce = remember { GlasmioHeaderOverscroll() }
    fun index() = if (state is LazyListState) state.firstVisibleItemIndex else (state as LazyGridState).firstVisibleItemIndex
    fun offset() = if (state is LazyListState) state.firstVisibleItemScrollOffset else (state as LazyGridState).firstVisibleItemScrollOffset
    fun height() = if (state is LazyListState) state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == 0 }?.size
        else (state as LazyGridState).layoutInfo.visibleItemsInfo.firstOrNull { it.index == 0 }?.size?.height
    val explicit = mode == GlasmioTitleMode.Large && (enterBreakpoint.isSpecified || exitBreakpoint.isSpecified)
    val reached by remember(gap, mode) {
        derivedStateOf {
            if (mode == GlasmioTitleMode.Large) headerReached(index(), offset(), height() ?: 0, bounce.raisedPx - gap)
            else headerScrolled(index(), offset(), gap - bounce.raisedPx)
        }
    }
    val target = if (explicit) {
        val enter = if (enterBreakpoint.isSpecified) enterBreakpoint else exitBreakpoint
        val exit = if (exitBreakpoint.isSpecified) exitBreakpoint else enter
        val enterPx = with(density) { enter.toPx().coerceAtLeast(1f) }
        val exitPx = with(density) { exit.toPx() }.coerceIn(0f, enterPx)
        var collapsed by remember(enterPx, exitPx) {
            mutableStateOf(nextCollapsed(false, index(), offset() + bounce.raisedPx.toInt(), enterPx, exitPx))
        }
        LaunchedEffect(enterPx, exitPx) {
            snapshotFlow { index() to (offset() + bounce.raisedPx.toInt()) }.collect { (i, y) ->
                collapsed = nextCollapsed(collapsed, i, y, enterPx, exitPx)
            }
        }
        collapsed
    } else reached
    val edge = key(mode) { rememberGlasmioHeaderReveal(target) }
    val inline = if (mode.inlineVisible(target)) 1f else 0f
    val title = if (mode != GlasmioTitleMode.Large) {
        key(mode) { animateFloatAsState(inline, animationSpec ?: GlasmioHeaderCollapseDefaults.Crossfade, label = "GlasmioInlineTitle") }
    } else {
        // Only sample near the first insert. Freeze the spring parameters at the crossing.
        val speed = remember(density) { TitleVelocity() }
        LaunchedEffect(speed) {
            snapshotFlow { if (index() == 0) offset() + bounce.raisedPx else null }.collect { y ->
                if (y != null) speed.record(y / density.density, System.nanoTime())
            }
        }
        val bouncing by remember { derivedStateOf { bounce.visible } }
        val spec = remember(target, animationSpec, speed, explicit) {
            if (!explicit && !state.isScrollInProgress && !bouncing && !speed.rebounding) snap<Float>()
            else animationSpec ?: titleSpring(speed.current(System.nanoTime()), showing = target)
        }
        SideEffect { speed.rebounding = bouncing }
        animateFloatAsState(inline, spec, label = "GlasmioLargeTitle")
    }
    remember(title, edge) { GlasmioTitleTransitionState(title, edge, bounce) }
}

private class TitleVelocity {
    private var last = 0L
    private var position = 0f
    private var velocity = 0f
    var rebounding = false

    fun record(y: Float, now: Long) {
        val elapsed = now - last
        velocity = if (elapsed in 1..100_000_000L) (y - position) * 1e9f / elapsed else 0f
        last = now
        position = y
    }

    fun current(now: Long) = if (now - last <= 100_000_000L) velocity else 0f
}

internal fun nextCollapsed(
    collapsed: Boolean,
    firstVisibleItemIndex: Int,
    firstVisibleItemScrollOffset: Int,
    enterBreakpoint: Float,
    exitBreakpoint: Float,
): Boolean = when {
    firstVisibleItemIndex > 0 -> true
    collapsed -> firstVisibleItemScrollOffset > exitBreakpoint
    else -> firstVisibleItemScrollOffset >= enterBreakpoint
}

/** Reveal the header when content crosses its resting clearance [distance]. */
@Composable
fun rememberGlasmioHeaderScrollEdge(
    state: LazyListState,
    distance: Dp = 0.dp,
): Float = rememberGlasmioHeaderScrollEdgeState(state, distance).value

/** Read scroll-edge progress in draw/graphicsLayer scope to keep the list out of recomposition. */
@Composable
fun rememberGlasmioHeaderScrollEdgeState(
    state: LazyListState,
    distance: Dp = 0.dp,
): State<Float> {
    val distancePx = with(LocalDensity.current) { distance.toPx().coerceAtLeast(0f) }
    val visible by remember(state, distancePx) {
        derivedStateOf { headerScrolled(state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset, distancePx) }
    }
    return key(state) { rememberGlasmioHeaderReveal(visible) }
}

/** Grid counterpart of [rememberGlasmioHeaderScrollEdge]. */
@Composable
fun rememberGlasmioHeaderScrollEdge(
    state: LazyGridState,
    distance: Dp = 0.dp,
): Float = rememberGlasmioHeaderScrollEdgeState(state, distance).value

/** Grid counterpart of [rememberGlasmioHeaderScrollEdgeState]. */
@Composable
fun rememberGlasmioHeaderScrollEdgeState(
    state: LazyGridState,
    distance: Dp = 0.dp,
): State<Float> {
    val distancePx = with(LocalDensity.current) { distance.toPx().coerceAtLeast(0f) }
    val visible by remember(state, distancePx) {
        derivedStateOf { headerScrolled(state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset, distancePx) }
    }
    return key(state) { rememberGlasmioHeaderReveal(visible) }
}

internal fun headerScrolled(index: Int, offset: Int, thresholdPx: Float): Boolean =
    index > 0 || offset > thresholdPx

/**
 * Switch when the measured large-title insert has scrolled out.
 * A caller can override the automatic layout with explicit scroll breakpoints.
 */
@Composable
fun rememberGlasmioHeaderCollapse(
    state: LazyListState,
    enterBreakpoint: Dp = GlasmioHeaderCollapseDefaults.EnterBreakpoint,
    exitBreakpoint: Dp = GlasmioHeaderCollapseDefaults.ExitBreakpoint,
    animationSpec: AnimationSpec<Float>? = null,
): Float = rememberGlasmioHeaderCollapseState(state, enterBreakpoint, exitBreakpoint, animationSpec).value

/** Read the animated progress in the title or its graphics layer to keep the list independent. */
@Composable
fun rememberGlasmioHeaderCollapseState(
    state: LazyListState,
    enterBreakpoint: Dp = GlasmioHeaderCollapseDefaults.EnterBreakpoint,
    exitBreakpoint: Dp = GlasmioHeaderCollapseDefaults.ExitBreakpoint,
    animationSpec: AnimationSpec<Float>? = null,
): State<Float> = rememberGlasmioTitleTransitionState(
    state, enterBreakpoint = enterBreakpoint, exitBreakpoint = exitBreakpoint, animationSpec = animationSpec,
).title

/** Grid counterpart of [rememberGlasmioHeaderCollapse]. */
@Composable
fun rememberGlasmioHeaderCollapse(
    state: LazyGridState,
    enterBreakpoint: Dp = GlasmioHeaderCollapseDefaults.EnterBreakpoint,
    exitBreakpoint: Dp = GlasmioHeaderCollapseDefaults.ExitBreakpoint,
    animationSpec: AnimationSpec<Float>? = null,
): Float = rememberGlasmioTitleTransitionState(
    state, enterBreakpoint = enterBreakpoint, exitBreakpoint = exitBreakpoint, animationSpec = animationSpec,
).title.value

/**
 * Grid collapse progress. This keeps the historical name but now plays a breakpoint animation
 * rather than mapping the scroll offset; [collapseDistance] is the enter breakpoint.
 */
@Composable
fun rememberGlasmioGridCollapseProgress(
    gridState: LazyGridState,
    collapseDistance: Dp = GlasmioHeaderCollapseDefaults.EnterBreakpoint,
    exitBreakpoint: Dp = GlasmioHeaderCollapseDefaults.ExitBreakpoint,
): Float = rememberGlasmioHeaderCollapse(
    state = gridState,
    enterBreakpoint = collapseDistance,
    exitBreakpoint = exitBreakpoint,
)

/**
 * Fixed iOS navigation bar over a progressively blurred scroll source.
 *
 * The scrolling layer exports its rendered result to a dedicated backdrop. The toolbar is kept
 * outside that layer. The scroll bar follows the list between the toolbar and bottom inset.
 */
@Composable
fun GlasmioPinnedListPage(
    title: String,
    bottomPadding: Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
    horizontalContentPadding: Dp = IosPageHorizontalPadding,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    listState: LazyListState = rememberLazyListState(),
    showsLargeTitle: Boolean = true,
    collapseEnterBreakpoint: Dp = GlasmioHeaderCollapseDefaults.EnterBreakpoint,
    collapseExitBreakpoint: Dp = GlasmioHeaderCollapseDefaults.ExitBreakpoint,
    collapseAnimationSpec: AnimationSpec<Float>? = null,
    largeTitleHorizontalPadding: Dp = 4.dp,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(10.dp),
    onNavigateBack: (() -> Unit)? = null,
    navigateBackContentDescription: String = "Back",
    actions: @Composable RowScope.() -> Unit = {},
    actionsStyle: GlasmioToolbarActionStyle = GlasmioToolbarActionStyle.Merged,
    actionsSeparationProgress: Float? = null,
    backgroundColor: Color? = null,
    backgroundBrush: Brush? = null,
    bottomPaddingValues: PaddingValues? = null,
    showTitleAtScrollEdge: Boolean = true,
    content: LazyListScope.() -> Unit,
) = GlasmioPinnedListPage(
    title = title,
    bottomPadding = bottomPadding,
    horizontalContentPadding = horizontalContentPadding,
    modifier = modifier,
    subtitle = subtitle,
    listState = listState,
    showsLargeTitle = showsLargeTitle,
    showTitleAtScrollEdge = showTitleAtScrollEdge,
    collapseEnterBreakpoint = collapseEnterBreakpoint,
    collapseExitBreakpoint = collapseExitBreakpoint,
    collapseAnimationSpec = collapseAnimationSpec,
    largeTitleHorizontalPadding = largeTitleHorizontalPadding,
    verticalArrangement = verticalArrangement,
    onNavigateBack = onNavigateBack,
    navigateBackContentDescription = navigateBackContentDescription,
    actions = actions,
    actionsStyle = actionsStyle,
    actionsSeparationProgress = actionsSeparationProgress,
    backgroundColor = backgroundColor,
    backgroundBrush = backgroundBrush,
    bottomPaddingValues = bottomPaddingValues,
    showScrollBar = true,
    content = content,
)

/** Set [showScrollBar] to false to hide the draggable indicator while keeping list scrolling and title collapse. */
@Composable
fun GlasmioPinnedListPage(
    title: String,
    bottomPadding: Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
    horizontalContentPadding: Dp = IosPageHorizontalPadding,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    listState: LazyListState = rememberLazyListState(),
    showsLargeTitle: Boolean = true,
    collapseEnterBreakpoint: Dp = GlasmioHeaderCollapseDefaults.EnterBreakpoint,
    collapseExitBreakpoint: Dp = GlasmioHeaderCollapseDefaults.ExitBreakpoint,
    collapseAnimationSpec: AnimationSpec<Float>? = null,
    largeTitleHorizontalPadding: Dp = 4.dp,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(10.dp),
    onNavigateBack: (() -> Unit)? = null,
    navigateBackContentDescription: String = "Back",
    actions: @Composable RowScope.() -> Unit = {},
    actionsStyle: GlasmioToolbarActionStyle = GlasmioToolbarActionStyle.Merged,
    actionsSeparationProgress: Float? = null,
    backgroundColor: Color? = null,
    backgroundBrush: Brush? = null,
    bottomPaddingValues: PaddingValues? = null,
    showScrollBar: Boolean,
    showTitleAtScrollEdge: Boolean = true,
    content: LazyListScope.() -> Unit,
) {
    val mode = when {
        showsLargeTitle -> GlasmioTitleMode.Large
        showTitleAtScrollEdge -> GlasmioTitleMode.Fixed
        else -> GlasmioTitleMode.OnScroll
    }
    val motion = rememberGlasmioTitleTransitionState(
        listState, mode, if (showsLargeTitle) 0.dp else 10.dp,
        collapseEnterBreakpoint, collapseExitBreakpoint, collapseAnimationSpec,
    )
    val animatedCollapseState = motion.title
    GlasmioPinnedPage(
        title = title,
        scrollBarState = listState,
        subtitle = subtitle,
        bottomPadding = bottomPadding,
        bottomPaddingValues = bottomPaddingValues,
        modifier = modifier,
        onNavigateBack = onNavigateBack,
        navigateBackContentDescription = navigateBackContentDescription,
        actions = actions,
        actionsStyle = actionsStyle,
        actionsSeparationProgress = actionsSeparationProgress,
        collapseProgressProvider = { animatedCollapseState.value },
        topBarBlurProgressProvider = motion,
        backgroundColor = backgroundColor,
        backgroundBrush = backgroundBrush,
        showScrollBar = showScrollBar,
    ) { contentPadding ->
        val listContentPadding = remember(contentPadding, horizontalContentPadding) {
            object : PaddingValues by contentPadding {
                override fun calculateLeftPadding(layoutDirection: LayoutDirection): Dp = horizontalContentPadding

                override fun calculateRightPadding(layoutDirection: LayoutDirection): Dp = horizontalContentPadding
            }
        }
        // A different scroll state owns a different measurement node and item provider.
        key(listState) {
            LazyColumn(
                state = listState,
                flingBehavior = rememberGlasmioFlingBehavior(),
                modifier = Modifier.fillMaxSize(),
                contentPadding = listContentPadding,
                verticalArrangement = verticalArrangement,
            ) {
                if (showsLargeTitle) {
                    item(key = "ios-large-title:$title") {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .glasmioTitleTransition(large = true) { animatedCollapseState.value }
                                .offset(y = (-10).dp)
                                .padding(horizontal = largeTitleHorizontalPadding, vertical = 6.dp),
                        ) {
                            Text(
                                text = title,
                                style = IosTypography.largeTitle,
                                fontWeight = FontWeight.Bold,
                                color = LocalGlassColors.current.content,
                            )
                            subtitle?.let {
                                Text(
                                    text = it,
                                    style = IosTypography.subheadline,
                                    color = LocalGlassColors.current.secondaryContent,
                                    modifier = Modifier.padding(top = 3.dp),
                                )
                            }
                        }
                    }
                }
                content()
            }
        }
    }
}

/**
 * Fixed iOS navigation bar for pages whose body is not a single [LazyColumn].
 *
 * [content] is the only exported sample layer. All glass controls inside it continue to read
 * [LocalGlassBackdrop], while the toolbar reads this dedicated page layer, preventing feedback.
 */
@Composable
fun GlasmioPinnedPage(
    title: String,
    bottomPadding: Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onNavigateBack: (() -> Unit)? = null,
    navigateBackContentDescription: String = "Back",
    actions: @Composable RowScope.() -> Unit = {},
    actionsStyle: GlasmioToolbarActionStyle = GlasmioToolbarActionStyle.Merged,
    actionsSeparationProgress: Float? = null,
    collapseProgress: Float = 1f,
    collapseProgressProvider: (() -> Float)? = null,
    backgroundColor: Color? = null,
    topBarBlurProgress: Float = 0f,
    topBarBlurProgressProvider: (() -> Float)? = null,
    backgroundBrush: Brush? = null,
    background: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable BoxScope.(PaddingValues) -> Unit,
) = GlasmioPinnedPage(
    title = title,
    scrollBarState = null,
    bottomPadding = bottomPadding,
    modifier = modifier,
    subtitle = subtitle,
    onNavigateBack = onNavigateBack,
    navigateBackContentDescription = navigateBackContentDescription,
    actions = actions,
    actionsStyle = actionsStyle,
    actionsSeparationProgress = actionsSeparationProgress,
    collapseProgress = collapseProgress,
    collapseProgressProvider = collapseProgressProvider,
    backgroundColor = backgroundColor,
    topBarBlurProgress = topBarBlurProgress,
    topBarBlurProgressProvider = topBarBlurProgressProvider,
    backgroundBrush = backgroundBrush,
    background = background,
    content = content,
)

/** A pinned page with a scroll bar bound to the supplied body and its current bottom inset. */
@Composable
fun GlasmioPinnedPage(
    title: String,
    scrollBarState: ScrollableState?,
    bottomPadding: Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onNavigateBack: (() -> Unit)? = null,
    navigateBackContentDescription: String = "Back",
    actions: @Composable RowScope.() -> Unit = {},
    actionsStyle: GlasmioToolbarActionStyle = GlasmioToolbarActionStyle.Merged,
    actionsSeparationProgress: Float? = null,
    collapseProgress: Float = 1f,
    collapseProgressProvider: (() -> Float)? = null,
    backgroundColor: Color? = null,
    topBarBlurProgress: Float = 0f,
    topBarBlurProgressProvider: (() -> Float)? = null,
    backgroundBrush: Brush? = null,
    background: (@Composable BoxScope.() -> Unit)? = null,
    bottomPaddingValues: PaddingValues? = null,
    reverseScrolling: Boolean = false,
    content: @Composable BoxScope.(PaddingValues) -> Unit,
) = GlasmioPinnedPage(
    title = title,
    scrollBarState = scrollBarState,
    bottomPadding = bottomPadding,
    modifier = modifier,
    subtitle = subtitle,
    onNavigateBack = onNavigateBack,
    navigateBackContentDescription = navigateBackContentDescription,
    actions = actions,
    actionsStyle = actionsStyle,
    actionsSeparationProgress = actionsSeparationProgress,
    collapseProgress = collapseProgress,
    collapseProgressProvider = collapseProgressProvider,
    backgroundColor = backgroundColor,
    topBarBlurProgress = topBarBlurProgress,
    topBarBlurProgressProvider = topBarBlurProgressProvider,
    backgroundBrush = backgroundBrush,
    background = background,
    bottomPaddingValues = bottomPaddingValues,
    reverseScrolling = reverseScrolling,
    showScrollBar = true,
    content = content,
)

/** Set [showScrollBar] to false to hide the indicator for [scrollBarState], including a nested list using the same state. */
@Composable
fun GlasmioPinnedPage(
    title: String,
    scrollBarState: ScrollableState?,
    bottomPadding: Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onNavigateBack: (() -> Unit)? = null,
    navigateBackContentDescription: String = "Back",
    actions: @Composable RowScope.() -> Unit = {},
    actionsStyle: GlasmioToolbarActionStyle = GlasmioToolbarActionStyle.Merged,
    actionsSeparationProgress: Float? = null,
    collapseProgress: Float = 1f,
    collapseProgressProvider: (() -> Float)? = null,
    backgroundColor: Color? = null,
    topBarBlurProgress: Float = 0f,
    topBarBlurProgressProvider: (() -> Float)? = null,
    backgroundBrush: Brush? = null,
    background: (@Composable BoxScope.() -> Unit)? = null,
    bottomPaddingValues: PaddingValues? = null,
    reverseScrolling: Boolean = false,
    showScrollBar: Boolean,
    content: @Composable BoxScope.(PaddingValues) -> Unit,
) {
    val pageBackdrop = rememberLayerBackdrop()
    val colors = LocalGlassColors.current
    val pageBackground = backgroundColor ?: colors.groupedBackground
    val headerInsets = WindowInsets.glasmioPageHeaderInsets
    val toolbarHeight = headerInsets.asPaddingValues().calculateTopPadding() + 62.dp
    val contentPadding = remember(toolbarHeight, bottomPadding, bottomPaddingValues) {
        val fixed = PaddingValues(
            start = IosPageHorizontalPadding, top = toolbarHeight + 10.dp,
            end = IosPageHorizontalPadding, bottom = bottomPadding + 24.dp,
        )
        if (bottomPaddingValues == null) fixed else object : PaddingValues by fixed {
            // Read the same animated inset in both list and scroll bar measurement.
            override fun calculateBottomPadding(): Dp =
                fixed.calculateBottomPadding() + bottomPaddingValues.calculateBottomPadding()
        }
    }
    val resolvedEdgeProvider = topBarBlurProgressProvider ?: { topBarBlurProgress }

    CompositionLocalProvider(LocalContentColor provides colors.content) {
        Box(modifier.fillMaxSize()) {
            GlasmioPageBody(
                contentPadding = contentPadding,
                scrollBarState = scrollBarState,
                reverseScrolling = reverseScrolling,
                topBarBlurProgress = resolvedEdgeProvider,
                modifier = Modifier.fillMaxSize(),
                backgroundColor = pageBackground,
                backgroundBrush = backgroundBrush,
                background = background,
                backdrop = pageBackdrop,
                showScrollBar = showScrollBar,
                content = content,
            )
            CompositionLocalProvider(LocalGlassBackdrop provides pageBackdrop) {
                GlasmioTopBar(
                    title = title,
                    subtitle = subtitle,
                    modifier = Modifier.fillMaxWidth()
                        .windowInsetsPadding(headerInsets).align(Alignment.TopCenter),
                    collapseProgress = collapseProgress,
                    collapseProgressProvider = collapseProgressProvider,
                    navigation = onNavigateBack?.let { navigateBack ->
                        {
                            GlasmioIconButton(navigateBack) {
                                GlasmioBackIcon(navigateBackContentDescription)
                            }
                        }
                    },
                    actions = actions,
                    actionsStyle = actionsStyle,
                    actionsSeparationProgress = actionsSeparationProgress,
                )
            }
        }
    }
}

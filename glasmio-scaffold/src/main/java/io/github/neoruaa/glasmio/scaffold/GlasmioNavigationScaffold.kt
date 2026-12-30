package io.github.neoruaa.glasmio.scaffold

import android.graphics.RenderEffect
import android.graphics.Shader
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.conditionalLayerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.core.*
import io.github.neoruaa.glasmio.glass.*
import io.github.neoruaa.glasmio.ui.*
import io.github.neoruaa.glasmio.icons.LocalSfToolbarSymbols
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.icons.SfSymbol
import kotlin.math.roundToInt
import kotlinx.coroutines.currentCoroutineContext

/** Navigation adapters publish their actual clock, keeping time separate from gesture progress. */
interface GlasmioHeaderMotion { val frame: State<GlasmioNavigationFrame> }
enum class GlasmioNavigationOperation { Push, Pop, Tab }
enum class GlasmioNavigationPhase { Idle, Tracking, Settling, Canceling }
data class GlasmioNavigationFrame(
    val transitionId: Long,
    val fromEntryKey: Any,
    val toEntryKey: Any,
    val operation: GlasmioNavigationOperation = GlasmioNavigationOperation.Push,
    val phase: GlasmioNavigationPhase = GlasmioNavigationPhase.Idle,
    val playTimeNanos: Long = 0L,
    val gestureProgress: Float = 0f,
    /** Gesture velocity in progress per second. */
    val gestureVelocity: Float = 0f,
)

/** The getter reads the entry's own list/grid state, including when it is off screen. */
class GlasmioHeaderScrollState(
    val collapseProgress: () -> Float,
    val scrollEdgeProgress: () -> Float = { 0f },
)
data class GlasmioHeaderSpec(
    val title: String,
    val subtitle: String? = null,
    val style: GlasmioTopBarStyle = GlasmioTopBarStyle.Default,
    val leading: List<GlasmioHeaderGroup> = emptyList(),
    val trailing: List<GlasmioHeaderGroup> = emptyList(),
    val scrollState: GlasmioHeaderScrollState? = null,
    /** Page appearance for shared button surfaces; page content keeps its own theme. */
    val colors: GlassColors? = null,
)
data class GlasmioHeaderGroup(
    val key: Any,
    val actions: List<GlasmioHeaderAction>,
    val style: GlasmioToolbarActionStyle = GlasmioToolbarActionStyle.Merged,
    val search: GlasmioHeaderSearchState? = null,
) {
    init { require(actions.map { it.key }.distinct().size == actions.size) { "Duplicate header action keys" } }
}
@ExposedCopyVisibility
data class GlasmioHeaderAction private constructor(
    val key: Any,
    val visualKey: Any,
    val contentDescription: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    val menuAnchor: GlasmioMenuAnchorState? = null,
    /** Optional symbol fallback for consumers that represent this action without its content. */
    val overflowSystemName: String? = null,
    /** Separate hold action. Menu anchors default to [onClick] for holds. */
    val onLongClick: (() -> Unit)? = null,
    val content: @Composable () -> Unit,
    val badge: GlasmioBarButtonItemBadge?,
) {
    constructor(
        key: Any,
        visualKey: Any,
        contentDescription: String,
        onClick: () -> Unit,
        enabled: Boolean = true,
        menuAnchor: GlasmioMenuAnchorState? = null,
        overflowSystemName: String? = null,
        onLongClick: (() -> Unit)? = null,
        content: @Composable () -> Unit,
    ) : this(key, visualKey, contentDescription, onClick, enabled, menuAnchor, overflowSystemName, onLongClick, content, null)

    constructor(
        key: Any,
        visualKey: Any,
        contentDescription: String,
        onClick: () -> Unit,
        enabled: Boolean = true,
        menuAnchor: GlasmioMenuAnchorState? = null,
        overflowSystemName: String? = null,
        onLongClick: (() -> Unit)? = null,
        badge: GlasmioBarButtonItemBadge?,
        content: @Composable () -> Unit,
    ) : this(key, visualKey, contentDescription, onClick, enabled, menuAnchor, overflowSystemName, onLongClick, content, badge)

    // Preserve the published member order and default-argument copy entry point.
    fun copy(
        key: Any = this.key,
        visualKey: Any = this.visualKey,
        contentDescription: String = this.contentDescription,
        onClick: () -> Unit = this.onClick,
        enabled: Boolean = this.enabled,
        menuAnchor: GlasmioMenuAnchorState? = this.menuAnchor,
        overflowSystemName: String? = this.overflowSystemName,
        onLongClick: (() -> Unit)? = this.onLongClick,
        content: @Composable () -> Unit = this.content,
    ): GlasmioHeaderAction =
        GlasmioHeaderAction(key, visualKey, contentDescription, onClick, enabled, menuAnchor, overflowSystemName, onLongClick, content, badge)
}

private class HeaderOverflowState {
    val anchor = GlasmioMenuAnchorState()
    var expanded by mutableStateOf(false)
}

private fun overflowSourceGroups(
    groups: List<GlasmioHeaderGroup>,
    side: String,
    state: HeaderOverflowState,
    enabled: Boolean,
): List<GlasmioHeaderGroup> {
    val actionCount = groups.sumOf { it.actions.size }
    val merged = groups.filter { it.style == GlasmioToolbarActionStyle.Merged && it.actions.isNotEmpty() }
    if (!enabled || actionCount <= 3 || merged.isEmpty()) return groups
    val overflow = GlasmioHeaderAction(
        key = "__glasmio-overflow-$side",
        visualKey = "__glasmio-overflow-$side",
        contentDescription = "More Actions",
        onClick = { state.expanded = true },
        menuAnchor = state.anchor,
    ) { SfIcon(SfSymbol.Ellipsis, null) }
    return groups.filter { it.style != GlasmioToolbarActionStyle.Merged || it.actions.isEmpty() } + GlasmioHeaderGroup(
        key = "__glasmio-overflow-$side",
        actions = listOf(overflow),
        style = GlasmioToolbarActionStyle.Separated,
    )
}

private fun overflowItems(
    groups: List<GlasmioHeaderGroup>,
    dismiss: () -> Unit,
): List<GlasmioCascadingMenuItem> =
    groups.filter { it.style == GlasmioToolbarActionStyle.Merged }
        .flatMap { group -> group.actions.map { action ->
            GlasmioCascadingMenuItem(
                title = action.contentDescription,
                systemName = action.overflowSystemName,
                icon = {
                    CompositionLocalProvider(LocalSfToolbarSymbols provides true) {
                        GlasmioBadgedBox(action.badge, content = action.content)
                    }
                },
                enabled = action.enabled,
                onClick = {
                    dismiss()
                    action.onClick()
                },
            )
        } }

private data class HeaderEndpointKey(val group: Any, val actions: List<LayerKey>)
private fun endpointKeys(groups: List<GlasmioHeaderGroup>): List<HeaderEndpointKey> =
    groups.mapNotNull { group ->
        if (group.actions.isEmpty()) null else HeaderEndpointKey(group.key, group.actions.map { LayerKey(it.key, it.visualKey) })
    }

private data class PageTitleSpec(
    val title: String,
    val subtitle: String?,
    val style: GlasmioTopBarStyle,
    val scrollState: GlasmioHeaderScrollState?,
    val leading: List<HeaderEndpointKey>,
    val trailing: List<HeaderEndpointKey>,
    val colors: GlassColors?,
)
private fun GlasmioHeaderSpec.pageTitleSpec() = PageTitleSpec(
    title, subtitle, style, scrollState, endpointKeys(leading), endpointKeys(trailing), colors,
)

private data class HeaderEndpointWidth(
    val keys: List<HeaderEndpointKey>,
    val overflow: Boolean,
    val width: Int,
    val density: Float,
    val fontScale: Float,
)
private class PageTitleEntry {
    var spec by mutableStateOf<PageTitleSpec?>(null)
    var leading by mutableStateOf<HeaderEndpointWidth?>(null)
    var trailing by mutableStateOf<HeaderEndpointWidth?>(null)
}

/** Stores title data only; action callbacks and composed button content stay in the shared bar. */
private class PageTitleRegistry {
    var hasTopTabs by mutableStateOf(false)
    private val entries = mutableMapOf<Any, PageTitleEntry>()
    private val mounted = mutableMapOf<Any, Int>()
    private var active = emptySet<Any>()
    fun entry(key: Any): PageTitleEntry = entries.getOrPut(key) { PageTitleEntry() }
    fun mount(key: Any) { mounted[key] = (mounted[key] ?: 0) + 1 }
    fun unmount(key: Any) {
        val count = (mounted[key] ?: 1) - 1
        if (count == 0) mounted.remove(key) else mounted[key] = count
        prune()
    }
    fun update(frame: GlasmioNavigationFrame, source: GlasmioHeaderSpec, target: GlasmioHeaderSpec) {
        active = setOf(frame.fromEntryKey, frame.toEntryKey)
        entry(frame.fromEntryKey).spec = source.pageTitleSpec()
        entry(frame.toEntryKey).spec = target.pageTitleSpec()
        prune()
    }
    fun publish(key: Any, leading: Boolean, groups: List<GlasmioHeaderGroup>, overflow: Boolean, width: Int?, density: Density) {
        if (width == null || key !in active && key !in mounted) return
        val value = HeaderEndpointWidth(endpointKeys(groups), overflow, width, density.density, density.fontScale)
        val entry = entry(key)
        if (leading) entry.leading = value else entry.trailing = value
    }
    private fun prune() { entries.keys.retainAll(active + mounted.keys) }
}

private val LocalPageTitles = staticCompositionLocalOf<PageTitleRegistry?> { null }

/**
 * Place after a page's body inside its navigation entry. The title follows that page's transform,
 * while its space is reserved from that entry's measured button endpoints, not the shared morph.
 */
@Composable
fun GlasmioPageTitle(entryKey: Any, modifier: Modifier = Modifier) {
    val registry = requireNotNull(LocalPageTitles.current) { "GlasmioPageTitle requires GlasmioNavigationScaffold" }
    if (registry.hasTopTabs) return
    val entry = remember(registry, entryKey) { registry.entry(entryKey) }
    DisposableEffect(registry, entryKey) {
        registry.mount(entryKey)
        onDispose { registry.unmount(entryKey) }
    }
    val spec = entry.spec ?: return
    val density = LocalDensity.current
    fun width(keys: List<HeaderEndpointKey>, measured: HeaderEndpointWidth?): Int? = when {
        keys.isEmpty() -> 0
        measured?.keys == keys && measured.density == density.density && measured.fontScale == density.fontScale -> measured.width
        else -> null
    }
    val leading = width(spec.leading, entry.leading) ?: return
    val trailing = width(spec.trailing, entry.trailing) ?: return
    // Root pages without a back/leading action keep the large-title leading layout;
    // pages with navigation actions use the centered title treatment.
    val startsAtLeading = leading == 0 ||
        spec.style == GlasmioTopBarStyle.TwoLineLeading ||
        spec.style == GlasmioTopBarStyle.CompactLargeTitle
    val titleStyle = if (spec.style == GlasmioTopBarStyle.CompactLargeTitle) IosTypography.largeTitle else IosTypography.headline
    val subtitleStyle = IosTypography.caption
    val textMeasurer = rememberTextMeasurer()
    val titleWidthPx = remember(spec.title, titleStyle, textMeasurer) {
        textMeasurer.measure(AnnotatedString(spec.title), titleStyle, maxLines = 1, softWrap = false).size.width
    }
    val subtitleWidthPx = spec.subtitle?.let { subtitle ->
        remember(subtitle, subtitleStyle, textMeasurer) {
            textMeasurer.measure(AnnotatedString(subtitle), subtitleStyle, maxLines = 1, softWrap = false).size.width
        }
    }
    val colors = spec.colors ?: LocalGlassColors.current
    val horizontalMargin = LocalGlasmioToolbarHorizontalPadding.current
    CompositionLocalProvider(LocalGlassColors provides colors, LocalContentColor provides colors.content) {
        BoxWithConstraints(modifier.fillMaxWidth().glasmioAdaptiveContent()
            .windowInsetsPadding(WindowInsets.glasmioPageHeaderInsets)
            .height(GlasmioToolbarDefaults.Height).padding(horizontal = horizontalMargin)) {
            val availableWidthPx = with(density) { maxWidth.toPx() }
            val safeStartPx = with(density) { (leading.toDp() + if (leading > 0) 8.dp else 0.dp).toPx() }
            val safeEndPx = with(density) { (trailing.toDp() + if (trailing > 0) 8.dp else 0.dp).toPx() }
            val safeRightPx = availableWidthPx - safeEndPx
            fun fitsCentered(width: Int?): Boolean {
                if (width == null) return true
                val centeredLeft = (availableWidthPx - width) / 2f
                return centeredLeft >= safeStartPx && centeredLeft + width <= safeRightPx
            }
            val titleSqueezed = !startsAtLeading && !fitsCentered(titleWidthPx)
            val subtitleSqueezed = !startsAtLeading && !fitsCentered(subtitleWidthPx)
            val safeModifier = Modifier.fillMaxWidth().padding(
                start = with(density) { safeStartPx.toDp() },
                end = with(density) { safeEndPx.toDp() },
            )
            Column(
                Modifier.align(if (startsAtLeading) Alignment.CenterStart else Alignment.Center)
                    .fillMaxWidth()
                    .glasmioTitleTransition(large = false) { spec.scrollState?.collapseProgress?.invoke() ?: 1f },
                horizontalAlignment = if (startsAtLeading) Alignment.Start else Alignment.CenterHorizontally,
            ) {
                GlasmioToolbarTitle(
                    text = spec.title,
                    style = titleStyle,
                    modifier = if (startsAtLeading || titleSqueezed) safeModifier else Modifier.fillMaxWidth(),
                    textAlign = when {
                        startsAtLeading -> TextAlign.Start
                        titleSqueezed -> TextAlign.End
                        else -> TextAlign.Center
                    },
                )
                spec.subtitle?.let {
                    GlasmioToolbarTitle(
                        text = it,
                        style = subtitleStyle,
                        modifier = if (startsAtLeading || subtitleSqueezed) safeModifier else Modifier.fillMaxWidth(),
                        color = LocalGlassColors.current.secondaryContent,
                        textAlign = when {
                            startsAtLeading -> TextAlign.Start
                            subtitleSqueezed -> TextAlign.End
                            else -> TextAlign.Center
                        },
                    )
                }
            }
        }
    }
}

/** Shared controls remain outside NavDisplay transforms; each page owns its scroll-edge blur. */
@Composable
fun GlasmioNavigationScaffold(
    motion: GlasmioHeaderMotion,
    header: @Composable (entryKey: Any) -> GlasmioHeaderSpec,
    modifier: Modifier = Modifier,
    bottomBar: @Composable BoxScope.() -> Unit = {},
    /** Centered regular-width navigation, bounded by the measured shared button groups. */
    topBar: (@Composable (availableWidth: Dp) -> Unit)? = null,
    /** Natural width of the top navigation surface, used to decide when actions must fold. */
    topBarPreferredWidth: Dp? = null,
    contentBackdrop: LayerBackdrop = rememberLayerBackdrop(),
    content: @Composable (PaddingValues) -> Unit,
) {
    val backdrop = contentBackdrop
    val titles = remember { PageTitleRegistry() }
    val headerTop = WindowInsets.glasmioPageHeaderInsets.asPaddingValues().calculateTopPadding()
    val padding = remember(headerTop) {
        PaddingValues(start = IosPageHorizontalPadding, top = headerTop + 72.dp, end = IosPageHorizontalPadding)
    }
    CompositionLocalProvider(LocalPageTitles provides titles) {
        Box(modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().layerBackdrop(backdrop, reuseContent = true).trackBackdropPosition(backdrop)
                .background(LocalGlassColors.current.groupedBackground)) { content(padding) }
            GlasmioNavigationHeaderOverlay(
                motion = motion,
                header = header,
                backdrop = backdrop,
                titles = titles,
                headerTop = headerTop,
                topBar = topBar,
                topBarPreferredWidth = topBarPreferredWidth,
                bottomBar = bottomBar,
            )
        }
    }
}

/** Isolates header spec and transition frame reads so page content never recomposes on header updates. */
@Composable
private fun BoxScope.GlasmioNavigationHeaderOverlay(
    motion: GlasmioHeaderMotion,
    header: @Composable (entryKey: Any) -> GlasmioHeaderSpec,
    backdrop: LayerBackdrop,
    titles: PageTitleRegistry,
    headerTop: Dp,
    topBar: (@Composable (availableWidth: Dp) -> Unit)?,
    topBarPreferredWidth: Dp?,
    bottomBar: @Composable BoxScope.() -> Unit,
) {
    val rawFrame = motion.frame
    val frameSource = remember { mutableStateOf(rawFrame, referentialEqualityPolicy()) }
    frameSource.value = rawFrame
    val frame by remember {
        derivedStateOf(structuralEqualityPolicy()) {
            // Header geometry uses its physical frame clock; public readers keep the full motion.
            frameSource.value.value.copy(playTimeNanos = 0L, gestureVelocity = 0f)
        }
    }
    val source = key(frame.fromEntryKey) { header(frame.fromEntryKey) }
    val target = key(frame.toEntryKey) { header(frame.toEntryKey) }
    var forceTopBarOverflow by remember { mutableStateOf(false) }
    // A reset must not erase a fresh fold requested by this layout's SideEffect.
    val overflowWasForced = forceTopBarOverflow
    LaunchedEffect(frame.fromEntryKey, frame.toEntryKey, topBarPreferredWidth) {
        if (overflowWasForced) forceTopBarOverflow = false
    }
    val adaptive = LocalAdaptiveSidebarCoordinator.current
    DisposableEffect(adaptive, topBar != null) {
        if (adaptive != null && topBar != null) adaptive.tabHosts++
        onDispose { if (adaptive != null && topBar != null) adaptive.tabHosts-- }
    }
    titles.hasTopTabs = topBar != null && !(adaptive?.usesTabMorph == true && adaptive.presentingSidebar)
    SideEffect { titles.update(frame, source, target) }
    GlasmioBackdropProvider(backdrop) {
        val owner = if (frame.phase == GlasmioNavigationPhase.Tracking || frame.phase == GlasmioNavigationPhase.Canceling) source else target
        CompositionLocalProvider(LocalGlassColors provides (owner.colors ?: LocalGlassColors.current)) {
            GlasmioNavigationHeader(
                source,
                target,
                frame,
                titles,
                topBar != null,
                forceTopBarOverflow,
                Modifier.fillMaxWidth().glasmioAdaptiveContent().padding(top = headerTop),
            )
            if (topBar != null) {
                GlasmioTopNavigationSlot(
                    frame, source, target, titles, headerTop, topBar, topBarPreferredWidth,
                    forceTopBarOverflow,
                    onOverflowNeeded = { if (!forceTopBarOverflow) forceTopBarOverflow = true },
                    onLayoutWidthChanged = { forceTopBarOverflow = false },
                )
            }
        }
        bottomBar()
    }
}

@Composable
private fun GlasmioTopNavigationSlot(
    frame: GlasmioNavigationFrame,
    source: GlasmioHeaderSpec,
    target: GlasmioHeaderSpec,
    titles: PageTitleRegistry,
    headerTop: Dp,
    content: @Composable (Dp) -> Unit,
    preferredWidth: Dp?,
    forceOverflow: Boolean,
    onOverflowNeeded: () -> Unit,
    onLayoutWidthChanged: () -> Unit,
) {
    val density = LocalDensity.current
    val adaptive = LocalAdaptiveSidebarCoordinator.current
    fun width(key: Any, spec: GlasmioHeaderSpec, leading: Boolean): Int? {
        val groups = if (leading) spec.leading else spec.trailing
        if (groups.all { it.actions.isEmpty() }) return 0
        val entry = titles.entry(key)
        val measured = (if (leading) entry.leading else entry.trailing) ?: return null
        return measured.width.takeIf {
            measured.density == density.density && measured.fontScale == density.fontScale &&
                measured.keys == endpointKeys(groups) && measured.overflow == forceOverflow
        }
    }
    val sides = listOf(
        width(frame.fromEntryKey, source, true), width(frame.fromEntryKey, source, false),
        width(frame.toEntryKey, target, true), width(frame.toEntryKey, target, false),
    )
    val ready = sides.all { it != null }
    var lastLeadingSide by remember { mutableStateOf(0.dp) }
    var lastTrailingSide by remember { mutableStateOf(0.dp) }
    val leadingSide = if (ready) with(density) { maxOf(sides[0] ?: 0, sides[2] ?: 0).toDp() } else lastLeadingSide
    val trailingSide = if (ready) with(density) { maxOf(sides[1] ?: 0, sides[3] ?: 0).toDp() } else lastTrailingSide
    val side = maxOf(leadingSide, trailingSide)
    SideEffect {
        if (ready) {
            lastLeadingSide = leadingSide
            lastTrailingSide = trailingSide
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = headerTop).height(GlasmioToolbarDefaults.Height)
        .graphicsLayer { alpha = if (ready || lastLeadingSide > 0.dp || lastTrailingSide > 0.dp) 1f else 0f },
        contentAlignment = Alignment.TopStart,
    ) {
        // Folded widths cannot decide whether the natural actions fit after a resize.
        // Remeasure the unfolded endpoints once against the new safe viewport.
        LaunchedEffect(maxWidth) { if (forceOverflow) onLayoutWidthChanged() }
        val centeredInset = IosPageHorizontalPadding + side + if (side > 0.dp) 8.dp else 0.dp
        val centeredWidth = (maxWidth - centeredInset * 2).coerceAtLeast(0.dp)
        val asymmetricStart = IosPageHorizontalPadding + leadingSide + if (leadingSide > 0.dp) 8.dp else 0.dp
        val asymmetricEnd = IosPageHorizontalPadding + trailingSide + if (trailingSide > 0.dp) 8.dp else 0.dp
        val asymmetricWidth = (maxWidth - asymmetricStart - asymmetricEnd).coerceAtLeast(0.dp)
        val preferredPx = preferredWidth?.let { with(density) { it.toPx() } }
        val centeredPx = with(density) { centeredWidth.toPx() }
        val asymmetricPx = with(density) { asymmetricWidth.toPx() }
        val squeezeToRemainingSpace = preferredPx != null &&
            preferredPx > centeredPx && preferredPx <= asymmetricPx
        // Do not decide overflow from an in-flight endpoint measurement. During a
        // navigation transition the retained action host briefly reports its old
        // or zero-width geometry; folding from that transient value leaves the
        // target page stuck with an unnecessary ellipsis after it settles.
        if (ready && frame.phase == GlasmioNavigationPhase.Idle &&
            !forceOverflow && preferredPx != null && preferredPx > asymmetricPx) {
            SideEffect { onOverflowNeeded() }
        }
        val startBound = if (squeezeToRemainingSpace) with(density) { asymmetricStart.toPx() } else with(density) { centeredInset.toPx() }
        val endBound = if (squeezeToRemainingSpace) with(density) { asymmetricEnd.toPx() } else with(density) { centeredInset.toPx() }
        val maxAvailablePx = if (squeezeToRemainingSpace) asymmetricPx else centeredPx
        val renderedWidthPx = preferredPx?.coerceAtMost(maxAvailablePx) ?: maxAvailablePx
        // Keep the tab bar centered in the full toolbar whenever possible. If the
        // side actions make that unsafe, clamp only the centered origin to the
        // remaining safe interval; do not center it inside the whole asymmetric
        // interval, which would push it much farther than the actions require.
        val viewportWidthPx = with(density) { maxWidth.toPx() }
        val centeredOriginPx = (viewportWidthPx - renderedWidthPx) / 2f
        val maxOriginPx = (viewportWidthPx - endBound - renderedWidthPx).coerceAtLeast(startBound)
        val originPx = centeredOriginPx.coerceIn(startBound, maxOriginPx)
        val presentedCenter = animateFloatAsState(
            targetValue = originPx + renderedWidthPx / 2f,
            animationSpec = GlasmioHeaderCollapseDefaults.Spring,
            label = "TopTabsCenter",
        )
        val presentedWidth by animateFloatAsState(
            targetValue = renderedWidthPx,
            animationSpec = GlasmioHeaderCollapseDefaults.Spring,
            label = "TopTabsWidth",
        )
        val widthPx = presentedWidth.coerceIn(0f, viewportWidthPx)
        val availableWidth = with(density) { widthPx.toDp() }
        if (availableWidth >= 44.dp) {
            CompositionLocalProvider(LocalGlasmioTabBarPresentation provides
                (adaptive?.tabPresentation ?: LocalGlasmioTabBarPresentation.current)) {
                Box(
                    Modifier.fillMaxHeight()
                        .width(availableWidth)
                        // Keep width changes centered on the presented position.
                        .offset { IntOffset((presentedCenter.value - widthPx / 2f).roundToInt(), 0) },
                    contentAlignment = Alignment.Center,
                ) {
                    content(availableWidth)
                }
            }
        }
    }
}

/**
 * Page-owned body and scroll-edge blur. Horizontal page safe-area insets apply only to the foreground.
 * The background and foreground feed [backdrop] before the selected top-bar effect is overlaid.
 * Only progressive blur fades the recorded foreground.
 * Descendant glass controls keep their existing backdrop provider.
 */
@Composable
fun GlasmioPageBody(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    backgroundColor: androidx.compose.ui.graphics.Color = LocalGlassColors.current.groupedBackground,
    backgroundBrush: androidx.compose.ui.graphics.Brush? = null,
    topBarBlurProgress: Float = 0f,
    backdrop: LayerBackdrop? = null,
    background: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable BoxScope.(PaddingValues) -> Unit,
) {
    val currentProgress = rememberUpdatedState(topBarBlurProgress)
    val progressProvider = remember { { currentProgress.value } }
    GlasmioPageBody(
        contentPadding = contentPadding,
        topBarBlurProgress = progressProvider,
        modifier = modifier,
        backgroundColor = backgroundColor,
        backgroundBrush = backgroundBrush,
        backdrop = backdrop,
        background = background,
        content = content,
    )
}

/** Draw-phase overload keeping continuous scroll-edge progress out of page recomposition. */
@Composable
fun GlasmioPageBody(
    contentPadding: PaddingValues,
    topBarBlurProgress: () -> Float,
    modifier: Modifier = Modifier,
    backgroundColor: androidx.compose.ui.graphics.Color = LocalGlassColors.current.groupedBackground,
    backgroundBrush: androidx.compose.ui.graphics.Brush? = null,
    backdrop: LayerBackdrop? = null,
    background: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable BoxScope.(PaddingValues) -> Unit,
) = GlasmioPageBody(
    contentPadding = contentPadding,
    scrollBarState = null,
    topBarBlurProgress = topBarBlurProgress,
    modifier = modifier,
    backgroundColor = backgroundColor,
    backgroundBrush = backgroundBrush,
    backdrop = backdrop,
    background = background,
    content = content,
)

/**
 * Bind [scrollBarState] to the body's actual vertical list, grid or scrollable column. The track
 * follows this page through navigation and uses the vertical [contentPadding] to clear its bars.
 * Pass [reverseScrolling] for a column using `verticalScroll(reverseScrolling = true)`.
 */
@Composable
fun GlasmioPageBody(
    contentPadding: PaddingValues,
    scrollBarState: ScrollableState?,
    topBarBlurProgress: () -> Float = { 0f },
    modifier: Modifier = Modifier,
    backgroundColor: Color = LocalGlassColors.current.groupedBackground,
    backgroundBrush: Brush? = null,
    backdrop: LayerBackdrop? = null,
    background: (@Composable BoxScope.() -> Unit)? = null,
    reverseScrolling: Boolean = false,
    content: @Composable BoxScope.(PaddingValues) -> Unit,
) = GlasmioPageBody(
    contentPadding = contentPadding,
    scrollBarState = scrollBarState,
    topBarBlurProgress = topBarBlurProgress,
    modifier = modifier,
    backgroundColor = backgroundColor,
    backgroundBrush = backgroundBrush,
    backdrop = backdrop,
    background = background,
    reverseScrolling = reverseScrolling,
    showScrollBar = true,
    content = content,
)

/** The page owns the indicator for [scrollBarState]. Set [showScrollBar] to false to hide it even in a nested [GlasmioListPage] using the same state. */
@Composable
fun GlasmioPageBody(
    contentPadding: PaddingValues,
    scrollBarState: ScrollableState?,
    topBarBlurProgress: () -> Float = { 0f },
    modifier: Modifier = Modifier,
    backgroundColor: Color = LocalGlassColors.current.groupedBackground,
    backgroundBrush: Brush? = null,
    backdrop: LayerBackdrop? = null,
    background: (@Composable BoxScope.() -> Unit)? = null,
    reverseScrolling: Boolean = false,
    showScrollBar: Boolean,
    content: @Composable BoxScope.(PaddingValues) -> Unit,
) {
    val enclosingScrollBar = LocalPageScrollBarState.current
    val appearance = LocalGlassAppearance.current
    val headerTop = WindowInsets.glasmioPageHeaderInsets.asPaddingValues().calculateTopPadding()
    val headerHeight = headerTop + 62.dp
    val fadeContent = LocalGlasmioTopBarEffect.current == GlasmioTopBarEffect.ProgressiveBlur
    val motion = topBarBlurProgress as? GlasmioTitleTransitionState
    val overscroll = motion?.overscroll ?: remember { GlasmioHeaderOverscroll() }
    val edgeProgress: () -> Float = motion ?: run {
        val bounceReveal = rememberGlasmioHeaderReveal(overscroll.visible)
        val suppliedProgress = rememberUpdatedState(topBarBlurProgress)
        remember(bounceReveal) { { maxOf(suppliedProgress.value(), bounceReveal.value) } }
    }
    val blurActive by remember(edgeProgress) { derivedStateOf { edgeProgress() > 0f } }
    val pageBackdrop = backdrop ?: rememberLayerBackdrop()
    // Only the page-owned capture is private to the scroll-edge blur; cap its height to the blur band + support.
    val captureEnabled = backdrop != null || (appearance.usesBackdrop && blurActive)
    val maxCaptureHeight = if (backdrop == null) headerHeight + GlasmioProgressiveBlurExtension + 32.dp else Dp.Unspecified
    val solidFadeBackground = if (backgroundBrush == null && background == null && backgroundColor.alpha == 1f) {
        backgroundColor
    } else androidx.compose.ui.graphics.Color.Unspecified
    Box(modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize()
                .conditionalLayerBackdrop(pageBackdrop, captureEnabled, maxCaptureHeight, reuseContent = backdrop == null)
                .trackBackdropPosition(pageBackdrop),
        ) {
            Box(
                Modifier.matchParentSize()
                    .then(if (backgroundBrush != null) Modifier.background(backgroundBrush) else Modifier.background(backgroundColor)),
            ) { background?.invoke(this) }
            Box(
                Modifier.fillMaxSize().then(if (fadeContent) {
                    Modifier.scrollEdgeContentFade(edgeProgress, headerHeight, headerTop, solidFadeBackground)
                } else Modifier),
            ) {
                CompositionLocalProvider(LocalGlasmioHeaderOverscroll provides overscroll) {
                    GlasmioOverscrollHost {
                        Box(Modifier.fillMaxSize()
                            .windowInsetsPadding(glasmioPageHorizontalInsets(includeSidebar = true))) {
                            CompositionLocalProvider(LocalPageScrollBarState provides (scrollBarState ?: enclosingScrollBar)) {
                                content(contentPadding)
                            }
                        }
                    }
                }
            }
        }
        GlasmioTopBarBackground(
            backdrop = pageBackdrop,
            modifier = Modifier.fillMaxWidth().glasmioAdaptiveContent(),
            active = blurActive,
            progress = edgeProgress,
            headerHeight = headerHeight,
            headerTop = headerTop,
            backgroundColor = backgroundColor,
        )
        if (showScrollBar && scrollBarState != null && scrollBarState !== enclosingScrollBar) {
            PageScrollBar(scrollBarState, contentPadding, reverseScrolling)
        }
    }
}

private data class LayerKey(val action: Any, val visual: Any)
private data class SeparatedSlotKey(val group: Any, val action: Any)
private data class HeaderSlotSpec(
    val id: Any,
    val groupKey: Any,
    val actions: List<GlasmioHeaderAction>,
    val search: GlasmioHeaderSearchState?,
    val group: GlasmioHeaderGroup,
    val isFirstInGroup: Boolean,
)

private fun expandHeaderSlots(groups: List<GlasmioHeaderGroup>): List<HeaderSlotSpec> = buildList {
    groups.forEach { group ->
        if (group.actions.isEmpty()) return@forEach
        if (group.style == GlasmioToolbarActionStyle.Separated && group.actions.size > 1) {
            group.actions.forEachIndexed { index, action ->
                add(HeaderSlotSpec(
                    id = SeparatedSlotKey(group.key, action.key),
                    groupKey = group.key,
                    actions = listOf(action),
                    search = group.search,
                    group = group,
                    isFirstInGroup = index == 0,
                ))
            }
        } else {
            add(HeaderSlotSpec(
                id = group.key,
                groupKey = group.key,
                actions = group.actions,
                search = group.search,
                group = group,
                isFirstInGroup = true,
            ))
        }
    }
}

private class HeaderLayer(var action: GlasmioHeaderAction, visible: Float) {
    var content = action.content
    var badge by mutableStateOf(action.badge)
    val visibility = HeaderTrack(visible)
    val x = HeaderTrack(0f, positionTolerance = .1f, velocityTolerance = 1f)
    var width = 0
    var positioned = false
}

private class HeaderGroupPresentation {
    val width = HeaderTrack(0f, positionTolerance = .1f, velocityTolerance = 1f)
    val cx = HeaderTrack(0f, positionTolerance = .1f, velocityTolerance = 1f)
    val droplet = HeaderTrack(1f)
    val presence = HeaderTrack(0f)
    val pulse = HeaderPulse()
    val kick = HeaderTrack(0f, positionTolerance = .1f, velocityTolerance = 1f)
    var kickRequested = false
    var returnIn = 0f
    var cxInitialized = false
    var isDropletExit = false
    var isMaterializing = false
    var pendingCxDepartDelay = false
    var dropletAnchorId: Any? = null
    var lastCx = 0f
    var lastWidth = 0f
    val layers = linkedMapOf<LayerKey, HeaderLayer>()
    val measuredWidths = mutableMapOf<LayerKey, Int>()
    var initialized = false
    var signature: List<LayerKey>? = null
    var lastTick = 0L
    var durationScale = 1f
    fun tick(now: Long, reduced: Boolean): Boolean {
        // The shared Compose frame clock is monotonic. Navigation playTimeNanos is a seek
        // coordinate (and may ease or reverse), so it must never be integrated as elapsed time.
        val dt = (if (lastTick == 0L) 0f else (now - lastTick) / 1e9f / durationScale.coerceAtLeast(.01f)).coerceIn(0f, 1f)
        lastTick = now
        if (durationScale == 0f) {
            (listOf(width, cx, droplet, presence, kick) + layers.values.flatMap { listOf(it.visibility, it.x) }).forEach { it.snap(it.target) }
            pulse.snap()
            returnIn = 0f
        }
        width.advance(dt, reduced); cx.advance(dt, reduced); droplet.advance(dt, reduced)
        presence.advance(dt, reduced); pulse.advance(dt, reduced)
        kick.advance(dt, reduced)
        if (returnIn > 0f) {
            returnIn -= dt
            if (returnIn <= 0f) { kick.target = 0f; kick.spring = HeaderSprings.returning; kick.delay = 0f }
        }
        layers.values.forEach { it.visibility.advance(dt, reduced); it.x.advance(dt, reduced) }
        return layers.entries.removeAll { it.value.visibility.target == 0f && it.value.visibility.settled }
    }
    val settled get() = width.settled && cx.settled && droplet.settled && presence.settled &&
        pulse.settled && kick.settled && returnIn <= 0f && layers.values.all { it.visibility.settled && it.x.settled }
    val exitSettled get() =
        (isDropletExit && droplet.target == 0f && droplet.settled && cx.settled) ||
            (!isDropletExit && presence.target == 0f && presence.settled)
}

@Composable
private fun GlasmioNavigationHeader(
    source: GlasmioHeaderSpec,
    target: GlasmioHeaderSpec,
    frame: GlasmioNavigationFrame,
    titles: PageTitleRegistry,
    hasTopBar: Boolean,
    forceOverflow: Boolean,
    modifier: Modifier,
) {
    val tracking = frame.phase == GlasmioNavigationPhase.Tracking
    val canceling = frame.phase == GlasmioNavigationPhase.Canceling
    val owner = if (tracking || canceling) source else target
    val progress = when { tracking -> frame.gestureProgress.coerceIn(0f, 1f); canceling -> 0f; else -> 1f }
    val retainedLeading = remember { linkedMapOf<Any, HeaderSlotSpec>() }
    val retainedTrailing = remember { linkedMapOf<Any, HeaderSlotSpec>() }
    val leadingOverflow = remember { HeaderOverflowState() }
    val trailingOverflow = remember { HeaderOverflowState() }
    val overflowEnabled = hasTopBar && forceOverflow
    val displaySourceLeading = overflowSourceGroups(source.leading, "leading", leadingOverflow, overflowEnabled)
    val displayTargetLeading = overflowSourceGroups(target.leading, "leading", leadingOverflow, overflowEnabled)
    val displaySourceTrailing = overflowSourceGroups(source.trailing, "trailing", trailingOverflow, overflowEnabled)
    val displayTargetTrailing = overflowSourceGroups(target.trailing, "trailing", trailingOverflow, overflowEnabled)
    val density = LocalDensity.current
    val searchGroups = (owner.leading + owner.trailing).filter { it.search != null }
    val searchStates = searchGroups.mapNotNull { it.search }
    var searchOrigin by remember { mutableStateOf<Offset?>(null) }
    val searchVisible by remember(searchStates) {
        derivedStateOf { searchStates.any { it.configuration.value.active || it.progress.value > 0f } }
    }
    val horizontalMargin = if (hasTopBar) IosPageHorizontalPadding else LocalGlasmioToolbarHorizontalPadding.current
    val searchHeight = LocalGlassDimensions.current.iconButtonSize
    // Retained groups are disposed only after their own tracks settle, not when the body ends.
    CompositionLocalProvider(LocalContentColor provides LocalGlassColors.current.content) {
        Box(modifier.height(if (searchVisible) GlasmioAdaptiveNavigationDefaults.SearchTopPadding + searchHeight else GlasmioToolbarDefaults.Height)
            .padding(horizontal = horizontalMargin)
            .onGloballyPositioned { searchOrigin = it.positionInWindow() }) {
            Box(Modifier.fillMaxWidth().height(GlasmioToolbarDefaults.Height)) {
                CompositionLocalProvider(LocalGlasmioTopBarAnchorSide provides Alignment.Start) {
                    HeaderSide(displaySourceLeading, displayTargetLeading,
                        if (owner === source) displaySourceLeading else displayTargetLeading,
                        retainedLeading, progress, tracking,
                        Modifier.align(Alignment.CenterStart), leading = true) { old, new ->
                        titles.publish(frame.fromEntryKey, true, source.leading, overflowEnabled, old, density)
                        titles.publish(frame.toEntryKey, true, target.leading, overflowEnabled, new, density)
                    }
                }
                CompositionLocalProvider(LocalGlasmioTopBarAnchorSide provides Alignment.End) {
                    HeaderSide(displaySourceTrailing, displayTargetTrailing,
                        if (owner === source) displaySourceTrailing else displayTargetTrailing,
                        retainedTrailing, progress, tracking,
                        Modifier.align(Alignment.CenterEnd), leading = false) { old, new ->
                        titles.publish(frame.fromEntryKey, false, source.trailing, overflowEnabled, old, density)
                        titles.publish(frame.toEntryKey, false, target.trailing, overflowEnabled, new, density)
                    }
                }
            }
            searchGroups.forEach { group ->
                key(group.search) { GlasmioHeaderSearchLayer(group, searchOrigin) }
            }
            if (leadingOverflow.expanded) {
                GlasmioCascadingMenu(
                    anchorBounds = leadingOverflow.anchor.bounds,
                    menuAnchorState = leadingOverflow.anchor,
                    items = overflowItems(if (owner === source) source.leading else target.leading) {
                        leadingOverflow.expanded = false
                    },
                    title = "More Actions",
                    expandedDescription = "Expanded",
                    collapsedDescription = "Collapsed",
                    onDismiss = { leadingOverflow.expanded = false },
                )
            }
            if (trailingOverflow.expanded) {
                GlasmioCascadingMenu(
                    anchorBounds = trailingOverflow.anchor.bounds,
                    menuAnchorState = trailingOverflow.anchor,
                    items = overflowItems(if (owner === source) source.trailing else target.trailing) {
                        trailingOverflow.expanded = false
                    },
                    title = "More Actions",
                    expandedDescription = "Expanded",
                    collapsedDescription = "Collapsed",
                    onDismiss = { trailingOverflow.expanded = false },
                )
            }
        }
    }
}

private data class DisambiguatedSlotKey(val id: Any, val salt: Int)

@Composable
private fun HeaderSide(
    from: List<GlasmioHeaderGroup>, to: List<GlasmioHeaderGroup>, owner: List<GlasmioHeaderGroup>,
    retained: MutableMap<Any, HeaderSlotSpec>, progress: Float, tracking: Boolean,
    modifier: Modifier, leading: Boolean, onEndpointWidths: (Int?, Int?) -> Unit,
) {
    require(from.map { it.key }.distinct().size == from.size && to.map { it.key }.distinct().size == to.size) { "Duplicate header group keys" }
    val fromSlots = expandHeaderSlots(from)
    val toSlots = expandHeaderSlots(to)
    val ownerSlots = expandHeaderSlots(owner)
    var retainedRevision by remember { mutableIntStateOf(0) }
    val sideMotionRevision = remember { mutableIntStateOf(0) }
    val lastSideTickNanos = remember { longArrayOf(0L) }
    val notifySideMotion = remember(sideMotionRevision, lastSideTickNanos) {
        { frameNanos: Long ->
            if (lastSideTickNanos[0] != frameNanos) {
                lastSideTickNanos[0] = frameNanos
                sideMotionRevision.intValue++
            }
        }
    }
    val states = remember { linkedMapOf<Any, HeaderGroupPresentation>() }
    val idToSlotKey = remember { mutableMapOf<Any, Any>() }
    val measured = remember { mutableMapOf<Any, GroupEndpointWidths>() }
    val measuredSlotWidth = remember { mutableMapOf<Any, Float>() }
    val lastSideWidth = remember { floatArrayOf(0f) }
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val heightPx = with(density) { 44.dp.toPx() }
    val pointLimitPx = with(density) { 16.dp.toPx() }
    val smoothnessPx = with(density) { HeaderMotionDefaults.SmoothnessDp.dp.toPx() }
    val separatedGapPx = with(density) { HeaderMotionDefaults.SeparatedGapDp.dp.toPx() }
    val reduced = remember { mutableStateOf(false) }

    // Resolve stable live slot keys across endpoints using action-key overlap first,
    // then outermost-edge pairing (matching iOS 27.2 CASDFLayer navigation transitions).
    val morphPlan = remember(fromSlots.map { it.id to it.actions.map { a -> a.key } },
        toSlots.map { it.id to it.actions.map { a -> a.key } }, leading) {
        planHeaderSideMorph(
            fromSlots.map { HeaderSlotPlanInput(it.id, it.actions.map { a -> a.key }) },
            toSlots.map { HeaderSlotPlanInput(it.id, it.actions.map { a -> a.key }) },
            leading,
        )
    }
    val fromSlotKeys = ArrayList<Any>(fromSlots.size)
    val assignedFrom = mutableSetOf<Any>()
    fromSlots.forEach { slot ->
        var key = idToSlotKey[slot.id]?.takeIf { it in states } ?: slot.id
        if (key in assignedFrom) {
            var salt = 1
            while (DisambiguatedSlotKey(slot.id, salt) in assignedFrom) salt++
            key = DisambiguatedSlotKey(slot.id, salt)
        }
        assignedFrom += key
        fromSlotKeys += key
    }
    val toSlotKeys = ArrayList<Any>(toSlots.size)
    val assignedTo = mutableSetOf<Any>()
    toSlots.forEachIndexed { toIndex, slot ->
        val matchedFromIndex = morphPlan.targetToSource[toIndex]
        val preferred = if (matchedFromIndex != null) {
            fromSlotKeys[matchedFromIndex]
        } else {
            val existing = idToSlotKey[slot.id]?.takeIf { it in states && it !in assignedTo }
            existing ?: slot.id
        }
        var key = preferred
        if (matchedFromIndex == null && (key in assignedTo || key in assignedFrom)) {
            var salt = 1
            while (DisambiguatedSlotKey(slot.id, salt).let { it in assignedTo || it in assignedFrom }) salt++
            key = DisambiguatedSlotKey(slot.id, salt)
        }
        assignedTo += key
        toSlotKeys += key
    }
    val fromByKey = linkedMapOf<Any, HeaderSlotSpec>()
    fromSlots.forEachIndexed { i, slot -> fromByKey[fromSlotKeys[i]] = slot }
    val toByKey = linkedMapOf<Any, HeaderSlotSpec>()
    toSlots.forEachIndexed { i, slot -> toByKey[toSlotKeys[i]] = slot }
    val ownerByKey = linkedMapOf<Any, HeaderSlotSpec>()
    if (owner === from) {
        fromByKey.forEach { (k, v) -> ownerByKey[k] = v }
    } else if (owner === to) {
        toByKey.forEach { (k, v) -> ownerByKey[k] = v }
    } else {
        ownerSlots.forEach { slot ->
            val key = toByKey.entries.firstOrNull { it.value.id == slot.id }?.key
                ?: fromByKey.entries.firstOrNull { it.value.id == slot.id }?.key
                ?: idToSlotKey[slot.id] ?: slot.id
            ownerByKey[key] = slot
        }
    }
    val departingAnchorByKey = mutableMapOf<Any, Any>()
    morphPlan.departingAnchors.forEach { (fi, ti) ->
        departingAnchorByKey[fromSlotKeys[fi]] = toSlotKeys[ti]
    }
    val incomingAnchorByKey = mutableMapOf<Any, Any>()
    morphPlan.incomingAnchors.forEach { (ti, anchorTi) ->
        incomingAnchorByKey[toSlotKeys[ti]] = toSlotKeys[anchorTi]
    }
    SideEffect {
        idToSlotKey.clear()
        fromSlots.forEachIndexed { i, slot -> idToSlotKey[slot.id] = fromSlotKeys[i] }
        toSlots.forEachIndexed { i, slot -> idToSlotKey[slot.id] = toSlotKeys[i] }
    }

    fun total(slots: List<HeaderSlotSpec>, slotKeys: List<Any>, old: Boolean): Int? {
        var width = 0
        var count = 0
        for (i in slots.indices) {
            val slot = slots[i]
            val slotKey = slotKeys[i]
            if (slot.actions.isEmpty()) continue
            val endpoint = measured[slotKey] ?: return null
            if (endpoint.density != density.density || endpoint.fontScale != density.fontScale) return null
            val keys = if (old) endpoint.oldKeys else endpoint.newKeys
            if (keys.size != slot.actions.size) return null
            slot.actions.forEachIndexed { index, action ->
                if (keys[index].action != action.key || keys[index].visual != action.visualKey) return null
            }
            width += if (old) endpoint.oldWidth else endpoint.newWidth
            count++
        }
        return if (count == 0) 0 else width + separatedGapPx.roundToInt() * (count - 1)
    }
    fun publish() { onEndpointWidths(total(fromSlots, fromSlotKeys, true), total(toSlots, toSlotKeys, false)) }
    SideEffect { publish() }
    retainedRevision
    fromByKey.forEach { (k, v) -> retained[k] = v }
    toByKey.forEach { (k, v) -> retained[k] = v }
    val orderedKeys = buildSet {
        addAll(ownerByKey.keys)
        addAll(toByKey.keys)
        addAll(fromByKey.keys)
        addAll(retained.keys)
    }.toList()
    // Maintain a unique testTag per GlasmioHeaderGroup key.
    val taggedSlotForGroup = mutableMapOf<Any, Any>()
    orderedKeys.forEach { slotKey ->
        val spec = ownerByKey[slotKey] ?: toByKey[slotKey] ?: fromByKey[slotKey] ?: retained.getValue(slotKey)
        if (spec.isFirstInGroup || spec.groupKey !in taggedSlotForGroup) {
            taggedSlotForGroup.putIfAbsent(spec.groupKey, slotKey)
        }
    }
    val usesSideUnion = orderedKeys.size > 1
    val colors = LocalGlassColors.current
    val appearance = LocalGlassAppearance.current
    val backdrop = LocalGlassBackdrop.current
    val innerShadows = rememberNavigationInnerShadows(appearance.usesBackdrop)
    val slotStatesSnapshot = orderedKeys.map { key -> key to states.getOrPut(key) { HeaderGroupPresentation() } }

    Box(modifier = modifier.fillMaxWidth()) {
        if (usesSideUnion) {
            val unionShapeProvider = remember(slotStatesSnapshot, heightPx, pointLimitPx, smoothnessPx, direction, reduced) {
                {
                    sideMotionRevision.intValue
                    val sideW = lastSideWidth[0]
                    val capsules = ArrayList<LiquidContactCapsule>(slotStatesSnapshot.size)
                    slotStatesSnapshot.forEach { (_, state) ->
                        if (!state.initialized || !state.cxInitialized) return@forEach
                        val presence = state.presence.value.coerceIn(0f, 1f)
                        if (presence <= .001f) return@forEach
                        val baseW = state.width.value.coerceAtLeast(1f)
                        val pulseX = if (reduced.value) 1f else state.pulse.scale(baseW, pointLimitPx, true)
                        val pulseY = if (reduced.value) 1f else state.pulse.scale(heightPx, pointLimitPx, false)
                        val appearScale = if (reduced.value) 1f else HeaderMotionDefaults.MaterializeScale -
                            (HeaderMotionDefaults.MaterializeScale - 1f) * presence
                        val d = if (reduced.value) (if (state.droplet.target > 0f) 1f else 0f) else state.droplet.value
                        val dropletScale = HeaderMotionDefaults.DropletScale +
                            (1f - HeaderMotionDefaults.DropletScale) * d
                        val w = (baseW * pulseX * appearScale * dropletScale).coerceAtLeast(1f)
                        val h = (heightPx * pulseY * appearScale * dropletScale).coerceAtLeast(1f)
                        val rtlSign = if (direction == LayoutDirection.Rtl) -1f else 1f
                        val logicalCx = state.cx.value + (if (reduced.value) 0f else state.kick.value * rtlSign)
                        val physicalCx = if (direction == LayoutDirection.Rtl) sideW - logicalCx else logicalCx
                        capsules += LiquidContactCapsule(
                            Size(w, h),
                            Rect(physicalCx - w / 2f, heightPx / 2f - h / 2f, physicalCx + w / 2f, heightPx / 2f + h / 2f),
                        )
                    }
                    if (capsules.isEmpty()) {
                        CircleShape
                    } else {
                        val minLeft = floor(capsules.minOf { it.bounds.left })
                        val local = capsules.map { c -> c.copy(bounds = c.bounds.translate(-minLeft, 0f)) }
                        navigationGlassUnionShape(local, smoothnessPx, minimumDimension = heightPx) ?: CircleShape
                    }
                }
            }
            Box(
                Modifier.fillMaxWidth().height(44.dp).layout { measurable, constraints ->
                    sideMotionRevision.intValue
                    val sideW = constraints.maxWidth.toFloat()
                    lastSideWidth[0] = sideW
                    var minLeft = Float.POSITIVE_INFINITY
                    var maxRight = Float.NEGATIVE_INFINITY
                    slotStatesSnapshot.forEach { (_, state) ->
                        if (!state.initialized || !state.cxInitialized) return@forEach
                        val presence = state.presence.value.coerceIn(0f, 1f)
                        if (presence <= .001f) return@forEach
                        val baseW = state.width.value.coerceAtLeast(1f)
                        val pulseX = if (reduced.value) 1f else state.pulse.scale(baseW, pointLimitPx, true)
                        val appearScale = if (reduced.value) 1f else HeaderMotionDefaults.MaterializeScale -
                            (HeaderMotionDefaults.MaterializeScale - 1f) * presence
                        val d = if (reduced.value) (if (state.droplet.target > 0f) 1f else 0f) else state.droplet.value
                        val dropletScale = HeaderMotionDefaults.DropletScale +
                            (1f - HeaderMotionDefaults.DropletScale) * d
                        val w = (baseW * pulseX * appearScale * dropletScale).coerceAtLeast(1f)
                        val rtlSign = if (direction == LayoutDirection.Rtl) -1f else 1f
                        val logicalCx = state.cx.value + (if (reduced.value) 0f else state.kick.value * rtlSign)
                        val physicalCx = if (direction == LayoutDirection.Rtl) sideW - logicalCx else logicalCx
                        minLeft = minOf(minLeft, physicalCx - w / 2f)
                        maxRight = maxOf(maxRight, physicalCx + w / 2f)
                    }
                    if (!minLeft.isFinite() || maxRight <= minLeft) {
                        val placeable = measurable.measure(Constraints.fixed(0, 0))
                        layout(constraints.maxWidth, heightPx.roundToInt()) { placeable.place(0, 0) }
                    } else {
                        val leftPx = floor(minLeft)
                        val rightPx = ceil(maxRight)
                        val widthPx = (rightPx - leftPx).roundToInt().coerceAtLeast(1)
                        val placeable = measurable.measure(Constraints.fixed(widthPx, heightPx.roundToInt()))
                        layout(constraints.maxWidth, heightPx.roundToInt()) {
                            placeable.place(leftPx.roundToInt(), 0)
                        }
                    }
                }.navigationGlassBackground(
                    backdrop = backdrop,
                    shape = unionShapeProvider,
                    containerColor = colors.container,
                    navigationMaterial = appearance.usesBackdrop,
                    innerShadows = innerShadows,
                    isDark = colors.isDark,
                    appearance = appearance,
                    layerBlock = {
                        sideMotionRevision.intValue
                        var anyMaterializing = false
                        var maxMaterializePresence = 0f
                        slotStatesSnapshot.forEach { (_, state) ->
                            if (!state.initialized || !state.isMaterializing) return@forEach
                            anyMaterializing = true
                            val p = state.presence.value.coerceIn(0f, 1f)
                            if (p > maxMaterializePresence) maxMaterializePresence = p
                        }
                        if (anyMaterializing) {
                            alpha = maxMaterializePresence
                            val shellBlur = if (!reduced.value) {
                                HeaderMotionDefaults.BlurRadiusDp.dp.toPx() * (1f - maxMaterializePresence).coerceIn(0f, 1f)
                            } else 0f
                            renderEffect = if (shellBlur > .01f) {
                                createAnimatedBlurComposeRenderEffect(shellBlur, Shader.TileMode.DECAL)
                            } else null
                        } else {
                            alpha = 1f
                            renderEffect = null
                        }
                        outsets = LayerOutsets(64.dp, 64.dp, 64.dp, 64.dp)
                    },
                ),
            )
        }
        Layout(modifier = Modifier.fillMaxWidth(), content = {
            orderedKeys.forEach { slotKey ->
                val fallback = retained.getValue(slotKey)
                val state = states.getOrPut(slotKey) { HeaderGroupPresentation() }
                key(slotKey) {
                    val old = fromByKey[slotKey]
                    val new = toByKey[slotKey]
                    val ownerSpec = ownerByKey[slotKey]
                    val departingAnchor = departingAnchorByKey[slotKey]
                    val incomingAnchor = incomingAnchorByKey[slotKey]
                    val hasAnyAnchor = morphPlan.hasAnyAnchor
                    val testTagKey = if (taggedSlotForGroup[fallback.groupKey] == slotKey) fallback.groupKey else null
                    HeaderGroup(
                        state = state,
                        from = old,
                        to = new,
                        owner = ownerSpec,
                        fallback = fallback,
                        progress = progress,
                        tracking = tracking,
                        departingAnchorKey = departingAnchor,
                        incomingAnchorKey = incomingAnchor,
                        materializeSide = !hasAnyAnchor && (old == null || new == null),
                        usesSideUnion = usesSideUnion,
                        notifySideMotion = notifySideMotion,
                        testTagKey = testTagKey,
                        reduced = reduced,
                        onEndpoints = { oldWidth, newWidth ->
                            measured[slotKey] = GroupEndpointWidths(
                                old?.actions.orEmpty().map { LayerKey(it.key, it.visualKey) },
                                new?.actions.orEmpty().map { LayerKey(it.key, it.visualKey) },
                                oldWidth, newWidth, density.density, density.fontScale,
                            )
                            measuredSlotWidth[slotKey] = (newWidth.takeIf { new != null } ?: oldWidth).toFloat()
                            publish()
                        },
                        onGone = {
                            retained.remove(slotKey)
                            states.remove(slotKey)
                            measured.remove(slotKey)
                            measuredSlotWidth.remove(slotKey)
                            idToSlotKey.entries.removeAll { it.value == slotKey }
                            retainedRevision++
                        },
                    )
                }
            }
        }) { measurables, constraints ->
            sideMotionRevision.intValue
            val childConstraints = constraints.copy(minWidth = 0, minHeight = 0)
            val children = Array(measurables.size) { measurables[it].measure(childConstraints) }
            val widths = HashMap<Any, Int>(orderedKeys.size)
            orderedKeys.forEachIndexed { index, key -> widths[key] = children[index].width }
            val gap = separatedGapPx
            val width = constraints.maxWidth.toFloat()
            val widthChanged = abs(lastSideWidth[0] - width) > 1f && lastSideWidth[0] > 0f
            lastSideWidth[0] = width
            fun centers(slotKeys: List<Any>, byKey: Map<Any, HeaderSlotSpec>, old: Boolean): Map<Any, Float> {
                if (slotKeys.isEmpty()) return emptyMap()
                val result = HashMap<Any, Float>(slotKeys.size)
                var cursor = if (leading) 0f else width
                if (!leading) {
                    for (key in slotKeys) {
                        val spec = byKey[key] ?: continue
                        if (spec.actions.isNotEmpty()) {
                            val w = endpointWidth(key, old, measured, widths)
                            cursor -= w + gap
                        }
                    }
                    cursor += gap
                }
                for (key in slotKeys) {
                    val spec = byKey[key] ?: continue
                    if (spec.actions.isEmpty()) continue
                    val w = endpointWidth(key, old, measured, widths)
                    result[key] = cursor + w / 2f
                    cursor += w + gap
                }
                return result
            }
            val oldCenters = centers(fromSlotKeys, fromByKey, old = true)
            val newCenters = centers(toSlotKeys, toByKey, old = false)
            val destinationCenters = if (tracking || owner !== from) newCenters else oldCenters
            val height = children.maxOfOrNull { it.height } ?: constraints.minHeight
            layout(constraints.maxWidth, height.coerceIn(constraints.minHeight, constraints.maxHeight)) {
                orderedKeys.forEachIndexed { index, slotKey ->
                    val state = states[slotKey]
                    val childW = children[index].width.toFloat()
                    val restCx = when {
                        tracking -> {
                            val oldCx = oldCenters[slotKey] ?: destinationCenters[slotKey] ?: state?.lastCx ?: (childW / 2f)
                            val newCx = destinationCenters[slotKey] ?: oldCx
                            oldCx + (newCx - oldCx) * progress
                        }
                        else -> destinationCenters[slotKey] ?: state?.lastCx ?: oldCenters[slotKey] ?: (childW / 2f)
                    }
                    if (state != null) {
                        val departAnchor = departingAnchorByKey[slotKey]
                        val incomingAnchor = incomingAnchorByKey[slotKey]
                        val anchorTargetCx = when {
                            departAnchor != null -> destinationCenters[departAnchor] ?: states[departAnchor]?.lastCx ?: restCx
                            incomingAnchor != null -> destinationCenters[incomingAnchor] ?: states[incomingAnchor]?.lastCx ?: restCx
                            else -> restCx
                        }
                        val targetCx = if (departAnchor != null && !tracking) anchorTargetCx else if (departAnchor != null && tracking) {
                            restCx + (anchorTargetCx - restCx) * progress
                        } else restCx
                        if (!state.cxInitialized || (widthChanged && state.cx.settled && !leading)) {
                            val startCx = if (incomingAnchor != null && !state.cxInitialized) {
                                states[incomingAnchor]?.cx?.value ?: anchorTargetCx
                            } else targetCx
                            state.cx.snap(startCx)
                            state.cxInitialized = true
                        }
                        state.cx.target = targetCx
                        state.cx.spring = if (tracking) HeaderSprings.interactive else HeaderSprings.geometry
                        if (state.pendingCxDepartDelay) {
                            state.cx.delay = HeaderMotionDefaults.DepartDelaySeconds
                            state.pendingCxDepartDelay = false
                        } else if (departAnchor == null || tracking) {
                            state.cx.delay = 0f
                        }
                        state.lastCx = state.cx.value
                        state.lastWidth = childW
                        val placeLeft = (state.cx.value - childW / 2f).roundToInt()
                        children[index].placeRelative(placeLeft, 0)
                    } else {
                        children[index].placeRelative((restCx - childW / 2f).roundToInt(), 0)
                    }
                }
            }
        }
    }
}

private fun endpointWidth(
    slotKey: Any,
    old: Boolean,
    measured: Map<Any, GroupEndpointWidths>,
    layoutWidths: Map<Any, Int>,
): Float {
    val ep = measured[slotKey]
    if (ep != null) {
        val w = if (old) ep.oldWidth else ep.newWidth
        if (w > 0) return w.toFloat()
    }
    return (layoutWidths[slotKey] ?: 0).toFloat()
}

private data class GroupEndpointWidths(
    val oldKeys: List<LayerKey>, val newKeys: List<LayerKey>,
    val oldWidth: Int, val newWidth: Int,
    val density: Float, val fontScale: Float,
)

@Composable
private fun HeaderGroup(
    state: HeaderGroupPresentation,
    from: HeaderSlotSpec?,
    to: HeaderSlotSpec?,
    owner: HeaderSlotSpec?,
    fallback: HeaderSlotSpec,
    progress: Float,
    tracking: Boolean,
    departingAnchorKey: Any?,
    incomingAnchorKey: Any?,
    materializeSide: Boolean,
    usesSideUnion: Boolean,
    notifySideMotion: (Long) -> Unit,
    testTagKey: Any?,
    reduced: MutableState<Boolean>,
    onEndpoints: (Int, Int) -> Unit,
    onGone: () -> Unit,
) {
    var structureRevision by remember { mutableIntStateOf(0) }
    var motionRevision by remember { mutableIntStateOf(0) }
    var widthRevision by remember { mutableIntStateOf(0) }
    var placementRevision by remember { mutableIntStateOf(0) }
    var layoutRevision by remember { mutableIntStateOf(0) }
    val targetActions = to?.actions.orEmpty()
    val fromKeys = from?.actions.orEmpty().map { LayerKey(it.key, it.visualKey) }
    val toKeys = if (from === to) fromKeys else to?.actions.orEmpty().map { LayerKey(it.key, it.visualKey) }
    val signature = if (progress == 0f && !tracking) fromKeys else toKeys
    val isDepartingDroplet = departingAnchorKey != null && to == null
    val isIncomingDroplet = incomingAnchorKey != null && from == null
    val wasDropletExit = state.isDropletExit
    state.isDropletExit = isDepartingDroplet
    state.dropletAnchorId = departingAnchorKey ?: incomingAnchorKey
    state.isMaterializing = materializeSide
    val departDelay = if (isDepartingDroplet && !tracking && !wasDropletExit) HeaderMotionDefaults.DepartDelaySeconds else 0f
    if (departDelay > 0f) {
        state.pendingCxDepartDelay = true
    } else if (!isDepartingDroplet) {
        state.pendingCxDepartDelay = false
    }
    val changed = state.signature != signature
    if (changed) {
        if (state.signature != null && !isDepartingDroplet && !isIncomingDroplet && !materializeSide) {
            state.pulse.trigger()
            state.kickRequested = true
        }
        state.signature = signature
    }
    (from?.actions.orEmpty() + targetActions).forEach { action ->
        val identity = LayerKey(action.key, action.visualKey)
        val desiredVisibility = (if (identity in fromKeys) 1f - progress else 0f) +
            (if (identity in toKeys) progress else 0f)
        val existing = state.layers[identity]
        if (existing != null) existing.action = action
        else if (desiredVisibility > 0f || identity !in state.measuredWidths) {
            val initialVis = when {
                materializeSide -> 1f
                !state.initialized && identity in fromKeys -> 1f
                else -> 0f
            }
            state.layers[identity] = HeaderLayer(action, initialVis)
        }
    }
    state.measuredWidths.keys.retainAll((fromKeys + toKeys + state.layers.keys).toSet())
    state.layers.forEach { (identity, layer) ->
        val start = if (identity in fromKeys) 1f else 0f
        val end = if (identity in toKeys) 1f else 0f
        val targetVisibility = when {
            materializeSide && from == null && identity in toKeys -> 1f
            materializeSide && to == null && identity in fromKeys -> 1f
            else -> start + (end - start) * progress
        }
        if (targetVisibility > 0f) {
            // Stable visual identities still need the current owner's label, theme and state.
            // Only an exiting layer freezes its foreground while its recorded pixels fade.
            val liveAction = owner?.actions?.firstOrNull {
                LayerKey(it.key, it.visualKey) == identity
            } ?: layer.action
            layer.content = liveAction.content
            layer.badge = liveAction.badge
        }
        if (departDelay > 0f && layer.visibility.target > 0f && targetVisibility == 0f) {
            layer.visibility.delay = departDelay
        } else if (targetVisibility > 0f) {
            layer.visibility.delay = 0f
        }
        layer.visibility.target = targetVisibility
        layer.visibility.spring = if (tracking) HeaderSprings.interactive else HeaderSprings.geometry
    }
    val targetDroplet = when {
        isDepartingDroplet -> 1f - progress
        isIncomingDroplet -> progress
        else -> 1f
    }
    if (!state.initialized && isIncomingDroplet) {
        state.droplet.snap(0f)
    }
    if (departDelay > 0f && state.droplet.target > 0f && targetDroplet < state.droplet.target) {
        state.droplet.delay = departDelay
    } else if (targetDroplet > state.droplet.target) {
        state.droplet.delay = 0f
    }
    state.droplet.target = targetDroplet
    state.droplet.spring = if (tracking) HeaderSprings.interactive else HeaderSprings.geometry

    val targetPresence = when {
        isDepartingDroplet || isIncomingDroplet -> 1f
        else -> (if (from != null) 1f else 0f) * (1f - progress) + (if (to != null) 1f else 0f) * progress
    }
    state.presence.target = targetPresence
    // A closing menu can still draw this group's captured graphics layer after its page pops.
    val menuOwnsSource = fallback.actions.any { it.menuAnchor?.isAcquired == true }
    SideEffect {
        if (!menuOwnsSource && state.initialized && state.settled && from == null && to == null && state.exitSettled) onGone()
    }
    LaunchedEffect(state, signature, progress, layoutRevision, isDepartingDroplet, isIncomingDroplet, materializeSide) {
        val scale = currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f
        state.durationScale = scale
        reduced.value = scale == 0f
        do {
            withFrameNanos { now ->
                val prevWidth = state.width.value.roundToInt()
                var prevXHash = 1
                state.layers.values.forEach { prevXHash = prevXHash * 31 + it.x.value.roundToInt() }
                val removed = state.tick(now, reduced.value)
                motionRevision++
                notifySideMotion(now)
                if (state.width.value.roundToInt() != prevWidth) widthRevision++
                var nextXHash = 1
                state.layers.values.forEach { nextXHash = nextXHash * 31 + it.x.value.roundToInt() }
                if (removed || nextXHash != prevXHash) placementRevision++
                if (removed || (state.initialized && state.settled && from == null && to == null && state.exitSettled)) {
                    structureRevision++
                }
            }
        } while (!state.settled)
        state.lastTick = 0L
    }
    structureRevision // Recompose only on layer membership or exit completion; continuous motion stays in draw/placement.
    val layerEntries = state.layers.toList()
    val hitActions = owner?.actions ?: (to ?: from ?: fallback).actions
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val pointLimit = with(density) { 16.dp.toPx() }
    val height = with(density) { 44.dp.toPx() }
    val search = owner?.search
    val searchOwnsSurface by remember(search) {
        derivedStateOf { search != null && (search.configuration.value.active || search.progress.value > 0f) }
    }
    val presentationBoundsProvider = remember(state, height) {
        {
            motionRevision
            Rect(0f, 0f, state.width.value.coerceAtLeast(0f), height)
        }
    }
    val presentationTransformProvider = remember(state, height, pointLimit, direction, reduced) {
        {
            motionRevision
            val presence = state.presence.value.coerceIn(0f, 1f)
            val sx = if (reduced.value) 1f else state.pulse.scale(state.width.value, pointLimit, true)
            val sy = if (reduced.value) 1f else state.pulse.scale(height, pointLimit, false)
            val appearScale = if (reduced.value) 1f else HeaderMotionDefaults.MaterializeScale -
                (HeaderMotionDefaults.MaterializeScale - 1f) * presence
            val xScale = sx * appearScale
            val yScale = sy * appearScale
            ToolbarActionTransform(
                xScale,
                yScale,
                state.width.value * (1f - xScale) / 2f + (if (reduced.value) 0f else state.kick.value * if (direction == LayoutDirection.Rtl) -1f else 1f),
                height * (1f - yScale) / 2f,
            )
        }
    }
    val blurPadPx = with(density) { 32.dp.roundToPx() }
    GlasmioToolbarActionHost(
        modifier = Modifier
            .then(if (testTagKey != null) Modifier.testTag("GlasmioHeaderGroup:$testTagKey") else Modifier)
            .onGloballyPositioned { coordinates -> search?.sourceBounds = coordinates.boundsInWindow() }
            .then(if (searchOwnsSurface) Modifier.clearAndSetSemantics {} else Modifier)
            .graphicsLayer {
                motionRevision
                val presence = state.presence.value.coerceIn(0f, 1f)
                alpha = if (searchOwnsSurface) 0f else presence
                val shellBlur = if (!reduced.value && state.isMaterializing) {
                    HeaderMotionDefaults.BlurRadiusDp.dp.toPx() * (1f - presence).coerceIn(0f, 1f)
                } else 0f
                renderEffect = if (shellBlur > .01f) {
                    createAnimatedBlurComposeRenderEffect(shellBlur, Shader.TileMode.DECAL)
                } else null
                // Group opacity allocates an offscreen layer. Preserve the enlarged shell and
                // its shadow outside the layout slot throughout appearance and disappearance.
                outsets = LayerOutsets(64.dp, 64.dp, 64.dp, 64.dp)
            },
        style = GlasmioToolbarActionStyle.Merged,
        presentationBounds = presentationBoundsProvider,
        presentationTransform = presentationTransformProvider,
        renderBackground = !usesSideUnion,
    ) {
    val toolbarGroup = LocalIosToolbarActionGroup.current
    val visualCount = layerEntries.size
    Layout(
        content = {
            layerEntries.forEach { (identity, layer) ->
                key("vis", identity) {
                    val foreground = rememberGraphicsLayer()
                    val recorded = remember { booleanArrayOf(false) }
                    Box(Modifier
                        .defaultMinSize(minWidth = 44.dp).height(44.dp)
                        .graphicsLayer {
                            motionRevision
                            val member = toolbarGroup?.members?.firstOrNull()
                            if (member != null) {
                                val x = if (direction == LayoutDirection.Rtl) state.width.value - layer.x.value - layer.width else layer.x.value
                                toolbarGroup.applyTransform(this, Rect(x, 0f, x + layer.width, height), toolbarGroup.pressTransform(member))
                            }
                        }
                        .graphicsLayer {
                            motionRevision
                            val p = layer.visibility.value
                            val iconScale = if (reduced.value || state.isMaterializing) 1f else .2f + .8f * p
                            scaleX = iconScale
                            scaleY = iconScale
                        }.drawWithContent {
                            motionRevision
                            val p = layer.visibility.value
                            val alpha = if (state.isMaterializing) 1f else p.coerceIn(0f, 1f)
                            val blur = if (reduced.value || state.isMaterializing) 0f else HeaderMotionDefaults.BlurRadiusDp.dp.toPx() * (1f - p).coerceIn(0f, 1f)
                            val pad = if (blur > .01f) blurPadPx else 0
                            val targetSize = IntSize(
                                size.width.roundToInt().coerceAtLeast(1) + pad * 2,
                                size.height.roundToInt().coerceAtLeast(1) + pad * 2,
                            )
                            if (!recorded[0] || layer.visibility.target > 0f || foreground.size != targetSize) {
                                // Clip the padded icon buffer so the RuntimeShader blur stays bounded
                                // to ~350x350 instead of expanding to the full screen.
                                foreground.clip = pad > 0
                                foreground.record(size = targetSize) {
                                    if (pad > 0) {
                                        drawContext.transform.translate(pad.toFloat(), pad.toFloat())
                                        try {
                                            this@drawWithContent.drawContent()
                                        } finally {
                                            drawContext.transform.translate(-pad.toFloat(), -pad.toFloat())
                                        }
                                    } else {
                                        this@drawWithContent.drawContent()
                                    }
                                }
                                recorded[0] = true
                            }
                            // Apply visibility opacity on the padded foreground layer directly so the
                            // outer scale graphicsLayer never allocates an unpadded offscreen layer
                            // that clips overflowing avatars or blur halos.
                            foreground.alpha = alpha
                            foreground.renderEffect = if (blur > .01f) {
                                createAnimatedBlurComposeRenderEffect(blur, Shader.TileMode.DECAL)
                            } else null
                            if (pad > 0) {
                                drawContext.transform.translate(-pad.toFloat(), -pad.toFloat())
                                try {
                                    drawLayer(foreground)
                                } finally {
                                    drawContext.transform.translate(pad.toFloat(), pad.toFloat())
                                }
                            } else {
                                drawLayer(foreground)
                            }
                        }.padding(horizontal = 10.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
                        CompositionLocalProvider(LocalSfToolbarSymbols provides true, LocalGlassContentColor provides LocalGlassColors.current.content) {
                            GlasmioBadgedBox(layer.badge, announceBadge = false, content = layer.content)
                        }
                    }
                }
            }
            hitActions.forEach { action ->
                key("hit", action.key) {
                    val ownsInteraction = owner?.actions?.any { it.key == action.key } == true &&
                        !searchOwnsSurface
                    val enabled = ownsInteraction && action.enabled
                    val anchor = action.menuAnchor.takeIf { ownsInteraction }
                    val longClick = action.onLongClick.takeIf { enabled }
                    GlassSurface(
                        modifier = Modifier.fillMaxSize()
                            .then(
                                if (anchor != null) {
                                    Modifier.glasmioMenuAnchor(anchor, (longClick ?: action.onClick).takeIf { enabled })
                                } else Modifier,
                            )
                            .then(if (ownsInteraction) Modifier else Modifier.clearAndSetSemantics {}),
                        style = GlassSurfaceStyle.Navigation,
                        enabled = enabled,
                        onClick = if (ownsInteraction) action.onClick else null,
                        onLongClick = longClick.takeIf { anchor == null },
                    ) {
                        if (ownsInteraction) Box(Modifier.matchParentSize().glasmioBadgeSemantics(action.badge).semantics {
                            contentDescription = action.contentDescription
                            if (anchor != null && longClick != null) onLongClick {
                                longClick()
                                true
                            }
                        })
                    }
                }
            }
        },
    ) { measurables, constraints ->
        widthRevision // Re-measure only when the rounded pill width actually changes or structure recomposes.
        val visualPlaceables = Array(layerEntries.size) { index ->
            val (identity, layer) = layerEntries[index]
            measurables[index].measure(if (layer.visibility.target == 0f && layer.width > 0) {
                Constraints.fixed(layer.width, height.roundToInt())
            } else Constraints(maxWidth = constraints.maxWidth, maxHeight = height.roundToInt()))
                .also { layer.width = it.width; state.measuredWidths[identity] = it.width }
        }
        fun endpoint(keys: List<LayerKey>): Pair<Float, Map<Any, Float>> {
            var x = 0f
            val positions = linkedMapOf<Any, Float>()
            keys.forEachIndexed { index, identity ->
                positions[identity.action] = x
                x += state.measuredWidths[identity] ?: 0
                if (index < keys.lastIndex) x += HeaderMotionDefaults.MergedGapDp.dp.toPx()
            }
            return x to positions
        }
        val oldEndpoint = endpoint(fromKeys)
        val (oldWidth, oldX) = oldEndpoint
        val (newWidth, newX) = if (fromKeys == toKeys) oldEndpoint else endpoint(toKeys)
        onEndpoints(oldWidth.roundToInt(), newWidth.roundToInt())
        if (state.kickRequested) {
            // Compatibility policy: only semantic matches contribute local member offsets.
            // UIKit's complete offset-vector membership rules remain unverified.
            val offsets = oldX.keys.intersect(newX.keys).map { newX.getValue(it) - oldX.getValue(it) }
            state.kick.target = if (offsets.isEmpty()) 0f else offsets.average().toFloat() / 6f
            state.kick.spring = HeaderSprings.kick
            state.kick.delay = .05f
            state.returnIn = .15f
            state.kickRequested = false
        }
        val width = when {
            from == null && to == null -> state.width.target
            from == null -> newWidth
            to == null -> oldWidth
            else -> oldWidth + (newWidth - oldWidth) * progress
        }
        var layoutChanged = state.width.target != width
        state.width.target = width
        state.width.spring = if (tracking) HeaderSprings.interactive else HeaderSprings.geometry
        layerEntries.forEach { (identity, layer) ->
            val start = oldX[identity.action] ?: newX[identity.action] ?: layer.x.target
            val end = newX[identity.action] ?: oldX[identity.action] ?: layer.x.target
            val targetX = start + (end - start) * progress
            layoutChanged = layoutChanged || layer.x.target != targetX
            layer.x.target = targetX
            if (!layer.positioned) { layer.x.snap(layer.x.target); layer.positioned = true }
        }
        if (!state.initialized) {
            state.width.snap(width)
            if (isIncomingDroplet) {
                state.presence.snap(1f)
                state.droplet.snap(0f)
                state.droplet.target = progress
            } else {
                val desiredPresence = state.presence.target
                state.presence.snap(if (from == null) 0f else 1f)
                state.presence.target = desiredPresence
            }
            state.initialized = true
        }
        if (layoutChanged) layoutRevision++
        val hitPlaceables = Array(hitActions.size) { index ->
            val action = hitActions[index]
            val layer = state.layers[LayerKey(action.key, action.visualKey)]
            val placeable = measurables[visualCount + index].measure(
                Constraints.fixed(layer?.width ?: 44.dp.roundToPx(), height.roundToInt()),
            )
            layer to placeable
        }
        layout(state.width.value.roundToInt().coerceIn(0, constraints.maxWidth), height.roundToInt()) {
            placementRevision
            visualPlaceables.forEachIndexed { index, placeable ->
                val layer = layerEntries[index].second
                placeable.placeRelative(layer.x.value.roundToInt(), 0)
            }
            hitPlaceables.forEach { (layer, placeable) ->
                placeable.placeRelative((layer?.x?.value ?: 0f).roundToInt(), 0)
            }
        }
    }
    }
}

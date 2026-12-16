package io.github.neoruaa.glasmio.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toIntSize
import com.kyant.shapes.Capsule
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.core.LocalGlassAppearance
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.swipeBackExcluded
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.NativeControlLensStyle
import io.github.neoruaa.glasmio.glass.InteractiveHighlight
import io.github.neoruaa.glasmio.glass.NavigationGlassMaterial
import io.github.neoruaa.glasmio.glass.navigationGlassBackground
import io.github.neoruaa.glasmio.glass.rememberNavigationInnerShadows
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.rememberGlassMaterialContext
import io.github.neoruaa.glasmio.glass.nativeControlLens
import io.github.neoruaa.glasmio.glass.render.backdrops.emptyBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCombinedBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.glass.render.drawPlainBackdrop
import io.github.neoruaa.glasmio.glass.render.isRuntimeShaderSupported
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.icons.SfSymbol
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/** Keeps top tabs composed while the adaptive host morphs their backplate into a sidebar. */
@Stable
interface GlasmioTabBarPresentation {
    val backgroundVisible: () -> Boolean
    val contentAlpha: () -> Float
    val interactive: Boolean
    val capturesPreview: Boolean get() = false
    val drawsContentInPlace: Boolean get() = true
    /** Exact material silhouette, excluding the containing toolbar's vertical padding. */
    fun onSurfaceBounds(windowBounds: Rect) {}
    fun onPreviewLayer(layer: GraphicsLayer, size: IntSize) {}
    fun onMaterialEndpoint(colors: io.github.neoruaa.glasmio.core.GlassColors, appearance: io.github.neoruaa.glasmio.core.GlassAppearance) {}
}

private object DefaultTabBarPresentation : GlasmioTabBarPresentation {
    override val backgroundVisible: () -> Boolean = { true }
    override val contentAlpha: () -> Float = { 1f }
    override val interactive: Boolean = true
}

val LocalGlasmioTabBarPresentation = staticCompositionLocalOf<GlasmioTabBarPresentation> {
    DefaultTabBarPresentation
}

/** iPad-style top tab geometry, excluding the enclosing toolbar's safe-area insets. */
object GlasmioTabBarDefaults {
    val Height = 44.dp
    val ContentPadding = 4.dp
    val IndicatorHeight = 36.dp
    val ActionWidth = 54.dp

    /** The bar hugs this width; a caller's smaller maximum width compresses its cells. */
    @Composable
    fun <T> preferredWidth(items: List<GlasmioTabItem<T>>, showsSidebar: Boolean = false): Dp =
        tabBarNaturalWidths(items).fold(ContentPadding * 2) { total, width -> total + width } +
            if (showsSidebar) ActionWidth else 0.dp
}

@Composable
private fun <T> tabBarNaturalWidths(items: List<GlasmioTabItem<T>>): List<Dp> {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = IosTypography.body
    val badgeWidths = if (items.any { it.badge != null }) {
        items.map { item -> item.badge?.let { it.badgeWidth(textMeasurer) + TabBadgeGap } ?: 0.dp }
    } else emptyList()
    return remember(items, density, textMeasurer, labelStyle, badgeWidths) {
        val regular = labelStyle.copy(fontWeight = FontWeight.SemiBold)
        val selected = labelStyle.copy(fontWeight = FontWeight.Bold)
        items.mapIndexed { index, item ->
            val label = AnnotatedString(item.label)
            val width = maxOf(
                textMeasurer.measure(label, regular, maxLines = 1).size.width,
                textMeasurer.measure(label, selected, maxLines = 1).size.width,
            )
            with(density) { width.toDp() } + 32.dp + (badgeWidths.getOrNull(index) ?: 0.dp)
        } + GlasmioTabBarDefaults.ActionWidth
    }
}

/**
 * Content-sized top tabs with navigation glass, native press optics and a draggable indicator.
 * The optional leading sidebar action is independent of selection and indicator dragging.
 * Keep [searchKey] distinct from every item key; search is the trailing selectable action.
 */
@Composable
fun <T> GlasmioTabBar(
    items: List<GlasmioTabItem<T>>,
    selectedKey: T,
    onSelected: (T) -> Unit,
    onSearchClick: () -> Unit,
    searchKey: T,
    modifier: Modifier = Modifier,
    searchLabel: String = "Search",
    onSidebarToggle: (() -> Unit)? = null,
    sidebarToggleLabel: String = "Show Sidebar",
    backdrop: Backdrop = LocalGlassBackdrop.current,
    onSearchBoundsChanged: ((Rect) -> Unit)? = null,
) = GlasmioTabBar(
    items, selectedKey, onSelected, onReselect = null, onSearchClick, searchKey, modifier,
    searchLabel, onSidebarToggle, sidebarToggleLabel, backdrop, onSearchBoundsChanged,
)

/** [onReselect] handles a tap or accessibility click on the already selected tab. */
@Composable
fun <T> GlasmioTabBar(
    items: List<GlasmioTabItem<T>>,
    selectedKey: T,
    onSelected: (T) -> Unit,
    onReselect: ((T) -> Unit)?,
    onSearchClick: () -> Unit,
    searchKey: T,
    modifier: Modifier = Modifier,
    searchLabel: String = "Search",
    onSidebarToggle: (() -> Unit)? = null,
    sidebarToggleLabel: String = "Show Sidebar",
    backdrop: Backdrop = LocalGlassBackdrop.current,
    onSearchBoundsChanged: ((Rect) -> Unit)? = null,
) {
    require(items.none { it.key == searchKey }) { "The search key must not duplicate a tab key" }
    require(items.map { it.key }.distinct().size == items.size) { "Duplicate tab keys" }
    val colors = LocalGlassColors.current
    val appearance = LocalGlassAppearance.current
    val presentation = LocalGlasmioTabBarPresentation.current
    val isInteractive = presentation.interactive
    SideEffect { presentation.onMaterialEndpoint(colors, appearance) }
    val previewLayer = rememberGraphicsLayer()
    val previewDisplayLayer = rememberGraphicsLayer()
    val labelsBackdrop = rememberLayerBackdrop()
    val trackBackdrop = rememberLayerBackdrop()
    val indicatorBackdrop = rememberCombinedBackdrop(backdrop, trackBackdrop)
    val materialContext = rememberGlassMaterialContext()
    val innerShadows = rememberNavigationInnerShadows(appearance.usesBackdrop, renderScale = .5f)
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val tabs = items + GlasmioTabItem(searchKey, searchLabel, SfSymbol.Search)
    val selectedIndex = tabs.indexOfFirst { it.key == selectedKey }
    val currentItems by rememberUpdatedState(tabs)
    val currentSelection by rememberUpdatedState(selectedIndex)
    val reselect by rememberUpdatedState(onReselect)
    val select by rememberUpdatedState<(T) -> Unit> { key ->
        if (key == searchKey) onSearchClick() else onSelected(key)
    }
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val labelStyle = IosTypography.body.copy(fontWeight = FontWeight.SemiBold)
    val naturalWidths = tabBarNaturalWidths(items)
    val sidebarWidth = if (onSidebarToggle != null) GlasmioTabBarDefaults.ActionWidth else 0.dp
    val naturalWidth = naturalWidths.fold(GlasmioTabBarDefaults.ContentPadding * 2 + sidebarWidth) { total, width -> total + width }

    BoxWithConstraints(
        modifier.width(naturalWidth).swipeBackExcluded().height(GlasmioTabBarDefaults.Height)
            .graphicsLayer {
                // The hidden source must still draw while exporting its unattenuated preview.
                alpha = if (presentation.capturesPreview) 1f else presentation.contentAlpha().coerceIn(0f, 1f)
            }
            .drawWithContent {
                if (presentation.capturesPreview) {
                    clipRect(0f, 0f, 0f, 0f) { this@drawWithContent.drawContent() }
                    presentation.onPreviewLayer(previewLayer, size.toIntSize())
                    if (presentation.drawsContentInPlace) {
                        val opacity = presentation.contentAlpha().coerceIn(0f, 1f)
                        if (opacity >= 1f) drawLayer(previewLayer)
                        else if (opacity > 0f) {
                            // Apply opacity to a display wrapper, never to the exported layer.
                            previewDisplayLayer.record { drawLayer(previewLayer) }
                            previewDisplayLayer.alpha = opacity
                            drawLayer(previewDisplayLayer)
                        }
                    }
                } else if (presentation.drawsContentInPlace) drawContent()
            }
            .then(if (isInteractive) Modifier.selectableGroup() else Modifier.clearAndSetSemantics { })
            .layout { measurable, constraints ->
                val child = measurable.measure(constraints)
                layout(child.width, child.height) {
                    // Keep the hidden endpoint placed so its exact capsule bounds remain
                    // available after actions or insets change with the sidebar expanded.
                    // The outer zero-alpha layer suppresses its rendering at rest.
                    child.placeWithLayer(0, 0, previewLayer)
                }
            }
            .onGloballyPositioned {
                coordinates = it
                presentation.onSurfaceBounds(it.boundsInWindow())
            },
    ) {
        val surfaceWidthPx = constraints.maxWidth.toFloat()
        val paddingPx = with(density) { GlasmioTabBarDefaults.ContentPadding.toPx() }
        val totalWidthPx = (surfaceWidthPx - paddingPx * 2f).coerceAtLeast(1f)
        val actionCount = if (onSidebarToggle != null) 2 else 1
        val actionWidthPx = minOf(with(density) { GlasmioTabBarDefaults.ActionWidth.toPx() }, totalWidthPx / actionCount)
        val sidebarWidthPx = if (onSidebarToggle != null) actionWidthPx else 0f
        val labelSpace = (totalWidthPx - actionWidthPx * actionCount).coerceAtLeast(.001f)
        val (widthsPx, lefts, centers) = remember(naturalWidths, density, labelSpace, actionWidthPx, sidebarWidthPx) {
            val labels = FloatArray(naturalWidths.lastIndex) { with(density) { naturalWidths[it].toPx() } }
            val ratio = labelSpace / labels.sum().coerceAtLeast(1f)
            val widths = List(naturalWidths.size) { index ->
                if (index == labels.size) actionWidthPx else (labels[index] * ratio).coerceAtLeast(.001f)
            }
            var start = sidebarWidthPx
            val offsets = List(widths.size) { index -> start.also { start += widths[index] } }
            Triple(widths, offsets, List(widths.size) { offsets[it] + widths[it] / 2f })
        }
        val currentWidths by rememberUpdatedState(widthsPx)
        val currentCenters by rememberUpdatedState(centers)
        val currentLefts by rememberUpdatedState(lefts)
        val currentLogicalX by rememberUpdatedState<(Offset) -> Float> { position ->
            if (isLtr) position.x - paddingPx else surfaceWidthPx - paddingPx - position.x
        }
        fun indexAt(x: Float): Int = currentLefts.indexOfLast { it <= x }.coerceAtLeast(0)
        val dragOffset = remember { Animatable(0f) }
        val animation = remember(scope, tabs.size, isLtr, density.density) {
            var touchAnchor = .5f
            var pressedIndex = -1
            NavigationTabMotion(
                animationScope = scope,
                isTopBar = true,
                density = density.density,
                initialCenterPx = centers[selectedIndex.coerceAtLeast(0)],
                initialWidthPx = widthsPx[selectedIndex.coerceAtLeast(0)],
                heightPx = with(density) { GlasmioTabBarDefaults.IndicatorHeight.toPx() },
                dragCoordinateSpace = { coordinates },
                onDragStarted = { position ->
                    val x = currentLogicalX(position)
                    val index = indexAt(x)
                    pressedIndex = index
                    val width = currentWidths[index]
                    touchAnchor = ((x - currentLefts[index]) / width).coerceIn(0f, 1f)
                    moveTo(currentCenters[index], width, tracking = true)
                },
                onDragStopped = { position, isTap ->
                    val index = indexAt(currentLogicalX(position))
                    moveTo(currentCenters[index], currentWidths[index])
                    if (index != currentSelection) select(currentItems[index].key)
                    else if (isTap && index == pressedIndex) reselect?.invoke(currentItems[index].key)
                    scope.launch { dragOffset.animateTo(0f, spring(1f, 300f, .5f)) }
                },
                onDragCancelled = {
                    val index = currentSelection.coerceAtLeast(0)
                    moveTo(currentCenters[index], currentWidths[index])
                    scope.launch { dragOffset.animateTo(0f, spring(1f, 300f, .5f)) }
                },
                onDrag = { position, amount ->
                    val x = currentLogicalX(position)
                    val width = currentWidths[indexAt(x)]
                    val center = (x + (.5f - touchAnchor) * width)
                        .coerceIn(currentCenters.first(), currentCenters.last())
                    moveTo(center, width, tracking = true)
                    scope.launch { dragOffset.snapTo(amount.x) }
                },
            )
        }
        val indicatorWidthPx by remember(animation) {
            derivedStateOf { animation.widthPx.roundToInt().coerceAtLeast(1) }
        }
        var previousSelection by remember(animation) { mutableIntStateOf(selectedIndex) }
        LaunchedEffect(animation, isInteractive, selectedIndex, centers, widthsPx) {
            val selectionChanged = previousSelection != selectedIndex
            previousSelection = selectedIndex
            val index = selectedIndex.coerceAtLeast(0)
            if (!isInteractive) {
                // Keep the sidebar transition's hidden tab preview at its current endpoint.
                animation.cancelPress()
                animation.snapTo(centers[index], widthsPx[index])
                dragOffset.snapTo(0f)
            } else if (selectionChanged || !animation.isDragging) {
                if (selectionChanged || animation.isMoving) {
                    animation.moveTo(centers[index], widthsPx[index])
                } else {
                    animation.snapTo(centers[index], widthsPx[index])
                }
            }
        }
        val onUserSelected: (T) -> Unit = remember(animation) {
            { key ->
                animation.press()
                val onReselect = reselect
                if (onReselect != null && currentItems.getOrNull(currentSelection)?.key == key) onReselect(key)
                else select(key)
                animation.release()
            }
        }

        fun panelOffset(): Float {
            val fraction = (dragOffset.value / surfaceWidthPx).coerceIn(-1f, 1f)
            return paddingPx * fraction.sign * EaseOut.transform(abs(fraction))
        }
        val highlightCenterX by rememberUpdatedState<() -> Float> {
            val center = animation.centerPx
            (if (isLtr) paddingPx + center else surfaceWidthPx - paddingPx - center) + panelOffset()
        }
        val highlight = remember(scope, animation) {
            InteractiveHighlight(scope) { size, _ -> Offset(highlightCenterX(), size.height / 2f) }
        }
        LaunchedEffect(highlight, isInteractive) { if (!isInteractive) highlight.cancelPress() }
        val longDimension = with(density) { surfaceWidthPx.toDp().value }.coerceAtLeast(44f)
        val springProgress = if (longDimension < 120f) 0f else ((longDimension - 44f) / 116f).coerceIn(0f, 1f)
        val pressed = highlight.isPressed
        val puffSpring = remember(pressed, springProgress) {
            val response = if (pressed) .262 + (.314 - .262) * springProgress
                else .4 + (.36 - .4) * springProgress
            val damping = if (pressed) .625f else .375f + .225f * springProgress
            spring<Float>(damping, (4.0 * PI * PI / (response * response)).toFloat(), .001f)
        }
        val puff = animateFloatAsState(if (pressed) 1f else 0f, puffSpring, .001f, "Top tabs press")
        fun panelScale() = 1f + 16f * puff.value / longDimension
        val panelTransform = Modifier.graphicsLayer {
            translationX = panelOffset()
            scaleX = panelScale()
            scaleY = panelScale()
        }
        Box(Modifier.fillMaxSize().graphicsLayer {
            translationX = panelOffset()
            alpha = if (presentation.backgroundVisible()) 1f else 0f
        }
            .then(if (appearance.usesBackdrop) Modifier.layerBackdrop(trackBackdrop) else Modifier)
            .navigationGlassBackground(
                backdrop = backdrop, shape = { Capsule() }, containerColor = colors.container,
                navigationMaterial = appearance.usesBackdrop, innerShadows = innerShadows,
                isDark = colors.isDark, appearance = appearance, materialContext = materialContext,
                material = NavigationGlassMaterial.RegularLarge,
                shadowMaterial = NavigationGlassMaterial.RegularSmall,
                pressProgressState = animation.pressProgressState,
                layerBlock = { scaleX = panelScale(); scaleY = panelScale() },
            ).then(highlight.modifier))

        @Composable
        fun RowScope.Labels(interactive: Boolean) {
            if (onSidebarToggle != null) Box(
                Modifier.weight(sidebarWidthPx).fillMaxHeight().clip(ConvexCapsule)
                    .then(if (interactive && isInteractive) Modifier
                        .semantics { contentDescription = sidebarToggleLabel }
                        .clickable(interactionSource = null, indication = null, role = Role.Button,
                            onClick = onSidebarToggle) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                SfIcon("sidebar.left", null, modifier = Modifier.width(21.dp), size = 16.dp,
                    inkHeight = 16.dp, weight = FontWeight.SemiBold, fitGlyphToBounds = false,
                    tint = colors.content, mirrored = true)
            }
            tabs.forEachIndexed { index, item ->
                val selected = index == selectedIndex
                Box(
                    Modifier.weight(widthsPx[index]).fillMaxHeight().clip(ConvexCapsule)
                        .then(if (interactive) Modifier else Modifier.graphicsLayer {
                            val scale = 1f + .16f * animation.pressProgress
                            scaleX = scale
                            scaleY = scale
                        })
                        .then(if (interactive && item.key == searchKey && onSearchBoundsChanged != null) Modifier
                            .onGloballyPositioned { onSearchBoundsChanged(it.boundsInWindow()) } else Modifier)
                        .then(if (interactive && isInteractive) Modifier
                            .semantics { contentDescription = item.contentDescription }
                            .glasmioBadgeSemantics(item.badge)
                            .selectable(selected, interactionSource = null, indication = null, role = Role.Tab,
                                onClick = { onUserSelected(item.key) }) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    if (item.key == searchKey) {
                        SfIcon(SfSymbol.Search, null, size = 17.dp,
                            inkHeight = 17.dp, weight = FontWeight.SemiBold, fitGlyphToBounds = false,
                            tint = if (!interactive) colors.accent else if (selected)
                                androidx.compose.ui.graphics.lerp(colors.accent, colors.content, animation.pressProgress)
                                else colors.content)
                    } else {
                        TabLabel(item.badge) { labelModifier ->
                            BasicText(item.label,
                                style = if (interactive) labelStyle else labelStyle.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = labelModifier,
                                color = {
                                    if (!interactive) colors.accent else if (selected)
                                        androidx.compose.ui.graphics.lerp(colors.accent, colors.content, animation.pressProgress)
                                    else colors.content
                                })
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxSize()
            .padding(GlasmioTabBarDefaults.ContentPadding).clip(ConvexCapsule)
            .then(panelTransform)) { Labels(interactive = true) }

        if (selectedIndex >= 0 && appearance.usesRefraction) Row(
            Modifier.fillMaxSize().clearAndSetSemantics { }.alpha(0f)
                .layerBackdrop(labelsBackdrop).drawWithContent {
                    if (drawContext.graphicsLayer === labelsBackdrop.graphicsLayer) drawContent()
                }.then(panelTransform).padding(GlasmioTabBarDefaults.ContentPadding),
        ) { Labels(interactive = false) }

        if (selectedIndex >= 0) {
            Box(
                Modifier.align(AbsoluteAlignment.TopLeft).graphicsLayer {
                    val center = if (isLtr) paddingPx + animation.centerPx else surfaceWidthPx - paddingPx - animation.centerPx
                    val panelCenter = surfaceWidthPx / 2f
                    translationX = panelCenter + (center - panelCenter) * panelScale() + panelOffset() - size.width / 2f
                    translationY = GlasmioTabBarDefaults.ContentPadding.toPx()
                }.height(GlasmioTabBarDefaults.IndicatorHeight).clearAndSetSemantics { }
                    .layout { measurable, constraints ->
                        val width = indicatorWidthPx
                        val child = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                        layout(child.width, child.height) { child.place(0, 0) }
                    }.testTag("LandscapeNavigationIndicator"),
            ) {
                Box(Modifier.fillMaxSize().layout { measurable, constraints ->
                    val progress = if (appearance.usesRefraction) animation.pressProgress else 0f
                    val width = (constraints.maxWidth + 16.dp.toPx() * progress).roundToInt().coerceAtLeast(1)
                    val height = (constraints.maxHeight + 16.dp.toPx() * progress).roundToInt().coerceAtLeast(1)
                    val child = measurable.measure(Constraints.fixed(width, height))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        child.place((constraints.maxWidth - width) / 2, (constraints.maxHeight - height) / 2)
                    }
                }.testTag("LandscapeNavigationLiftedLens")
                    .drawPlainBackdrop(
                        backdrop = if (appearance.usesRefraction) indicatorBackdrop else emptyBackdrop(),
                        shape = { Capsule() }, effects = {
                            if (appearance.usesRefraction) nativeControlLens(
                                style = NativeControlLensStyle.TabBarIndicator,
                                liftProgress = animation.pressProgress,
                                isDark = colors.isDark, liftedContent = labelsBackdrop,
                            )
                        }, layerBlock = {
                            scaleX = panelScale() * animation.scaleX
                            scaleY = panelScale() * animation.scaleY
                            translationX = animation.flexOffsetPx * if (isLtr) 1f else -1f
                        }, onDrawSurface = {
                            if (!appearance.usesRefraction) drawRect(colors.content.copy(alpha = .1f))
                        },
                    ))
            }
        }
        if (isInteractive) Box(
            Modifier.fillMaxSize()
                .padding(
                    start = with(density) { (paddingPx + sidebarWidthPx).toDp() },
                    end = GlasmioTabBarDefaults.ContentPadding,
                )
                .then(animation.gestureModifier(highlight)),
        )
        if (selectedIndex >= 0 && appearance.usesRefraction && isRuntimeShaderSupported()) {
            NavigationIndicatorLensWarmup(isDark = colors.isDark)
        }
    }
}

private val TabBadgeGap = 4.dp

/** Keep the badge in the capsule's straight middle band and give both strings an ellipsis budget. */
@Composable
private fun TabLabel(badge: GlasmioBarButtonItemBadge?, label: @Composable (Modifier) -> Unit) {
    if (badge == null) {
        label(Modifier.padding(horizontal = 8.dp))
        return
    }
    Layout(
        content = {
            label(Modifier)
            GlasmioBadge(badge, Modifier.clearAndSetSemantics { })
        },
    ) { children, constraints ->
        val inset = minOf(8.dp.roundToPx(), constraints.maxWidth / 8)
        val availableWidth = constraints.maxWidth - 2 * inset
        val gap = minOf(TabBadgeGap.roundToPx(), availableWidth / 8)
        val naturalLabelWidth = children[0].maxIntrinsicWidth(constraints.maxHeight)
        val badgeWidth = minOf(
            availableWidth - gap,
            maxOf(17.dp.roundToPx(), availableWidth / 2, availableWidth - gap - naturalLabelWidth),
        )
        val indicator = children[1].measure(Constraints(maxWidth = badgeWidth, maxHeight = constraints.maxHeight))
        val text = children[0].measure(
            Constraints(maxWidth = availableWidth - indicator.width - gap, maxHeight = constraints.maxHeight),
        )
        val width = constraints.constrainWidth(text.width + gap + indicator.width + 2 * inset)
        val height = constraints.constrainHeight(maxOf(text.height, indicator.height))
        layout(width, height) {
            text.placeRelative(inset, (height - text.height) / 2)
            indicator.placeRelative(inset + text.width + gap, (height - indicator.height) / 2)
        }
    }
}

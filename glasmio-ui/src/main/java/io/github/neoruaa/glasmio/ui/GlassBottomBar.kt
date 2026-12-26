package io.github.neoruaa.glasmio.ui


import io.github.neoruaa.glasmio.core.*
import io.github.neoruaa.glasmio.glass.*
import io.github.neoruaa.glasmio.icons.*

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.ProvideGlassMaterialContext
import io.github.neoruaa.glasmio.glass.render.rememberGlassMaterialContext
import io.github.neoruaa.glasmio.glass.render.backdrops.emptyBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCombinedBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.glass.render.drawPlainBackdrop
import io.github.neoruaa.glasmio.glass.render.isRuntimeShaderSupported
import io.github.neoruaa.glasmio.glass.render.sampleBackdropLuminance
import com.kyant.shapes.Capsule
import io.github.neoruaa.glasmio.glass.InteractiveHighlight
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

@androidx.compose.runtime.Immutable
data class GlasmioTabItem<T>(
    val key: T,
    val label: String,
    val symbol: SfSymbol,
    val contentDescription: String = label,
    val badge: GlasmioBarButtonItemBadge?,
) {
    constructor(key: T, label: String, symbol: SfSymbol, contentDescription: String = label) :
        this(key, label, symbol, contentDescription, badge = null)

    // Preserve the published default-argument copy entry point.
    fun copy(
        key: T = this.key,
        label: String = this.label,
        symbol: SfSymbol = this.symbol,
        contentDescription: String = this.contentDescription,
    ): GlasmioTabItem<T> = copy(key, label, symbol, contentDescription, badge)
}

/**
 * Visual content for a bottom bar icon. Apply the supplied [Modifier] to its root, honor the size,
 * and apply the tint to monochrome artwork. The bar supplies accessibility and click behavior.
 * The renderer may also be composed in the glass lens's sampling layer.
 */
typealias GlasmioNavigationIcon = @Composable (modifier: Modifier, size: Dp, tint: Color) -> Unit

@androidx.compose.runtime.Immutable
private data class StableGlassTabItems<T>(
    val values: List<GlasmioTabItem<T>>,
)

@androidx.compose.runtime.Immutable
private data class StableNavigationIconOverrides<T>(
    val values: Map<T, GlasmioNavigationIcon>,
)

private data class NavigationSurfaceGeometry(
    val layoutSize: Size,
    val visualSize: Size,
    val compactInset: Float,
)

internal val LocalLiquidTabScale = staticCompositionLocalOf { { 1f } }

/** Shared compact icon endpoint for the bottom navigation and its adjacent search control. */
val CompactBottomControlIconSize = 28.dp

/** Compact touch surface shared by the navigation material and the search control. */
val CompactBottomControlSize = 44.dp

/** Resting height of the navigation material, excluding system insets. */
val NavigationBarSurfaceHeight = 58.dp

/** Geometry and content layout for the bottom navigation surface. */
enum class GlasmioNavigationBarStyle {
    Portrait,

    /** Places the icon and label side by side. */
    Horizontal;

    val surfaceHeight: Dp
        get() = if (this == Horizontal) GlasmioTabBarDefaults.Height else NavigationBarSurfaceHeight

    val iconSize: Dp
        get() = if (this == Horizontal) MenuItemIconSize else CompactBottomControlIconSize
}

private val NavigationBarContentInset = 4.dp
private val HorizontalNavigationLabelGap = 6.dp
private val HorizontalNavigationStartPadding = 8.dp
private val HorizontalNavigationEndPadding = 12.dp
private val HorizontalNavigationLabelWeight = FontWeight.Normal
private val ExpandedNavigationItemMinWidth = 75.dp
private val NavigationItemIconClearance = 4.dp

@Composable
private fun <T> horizontalTabWidths(items: List<GlasmioTabItem<T>>): List<Dp> {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val labelStyle = IosTypography.footnote.copy(fontWeight = HorizontalNavigationLabelWeight)
    return remember(items, density, measurer, labelStyle) {
        items.map { item ->
            val labelWidth = measurer.measure(item.label, style = labelStyle, softWrap = false, maxLines = 1).size.width
            with(density) { labelWidth.toDp() } + MenuItemIconSize +
                HorizontalNavigationLabelGap + HorizontalNavigationStartPadding + HorizontalNavigationEndPadding
        }
    }
}

private data class NavigationTabGeometry(
    val widthPx: Float,
    val stepPx: Float,
    val contentEdges: List<Float>? = null,
) {
    fun width(index: Int): Float = contentEdges?.let { it[index + 1] - it[index] } ?: widthPx

    fun center(index: Int): Float = (contentEdges?.get(index) ?: index * stepPx) + width(index) / 2f

    fun indexAt(x: Float, lastIndex: Int): Int = contentEdges?.let { edges ->
        edges.indexOfLast { it <= x }.fastCoerceIn(0, lastIndex)
    } ?: ((x - widthPx / 2f) / stepPx.coerceAtLeast(1f)).fastRoundToInt().fastCoerceIn(0, lastIndex)

    fun labelMaxWidth(index: Int, itemCount: Int, density: Density): Dp = with(density) {
        // Glass slots may overlap; captions must fit between neighboring centers.
        val available = if (contentEdges == null && itemCount > 1) minOf(widthPx, stepPx) else width(index)
        (available.toDp() - 4.dp).coerceAtLeast(1.dp)
    }
}

/** UIKit's vertical phone allocation when every intrinsic item width is at most 42 pt. */
internal fun nativeShortTabWidth(platterWidth: Float, itemCount: Int): Float {
    require(itemCount in 4..5)
    val inset = if (itemCount == 4) 24f else 15f
    val available = platterWidth - 2f * inset
    val gapCount = itemCount - 1
    if ((available - itemCount * 54f) / gapCount < 14f) {
        // The crowded allocation changes the content inset to 14, then outsets buttons
        // by 14 - 4. Keep this native branch instead of interpolating across its threshold.
        return (platterWidth - 28f) / itemCount + 20f
    }
    val contentOutset = inset - 4f
    val allocation = maxOf(
        minOf(54f, (available - 2f * gapCount) / itemCount),
        available / itemCount - contentOutset,
    )
    return allocation + 2f * contentOutset
}

internal fun nativeFourShortTabWidth(platterWidth: Float): Float = nativeShortTabWidth(platterWidth, 4)

private fun navigationTabGeometry(
    contentWidthPx: Float,
    itemCount: Int,
    minimumWidthPx: Float,
    protectedIconRadiusPx: Float,
    nativeShortItemWidthPx: Float? = null,
): NavigationTabGeometry {
    val availableWidth = contentWidthPx.coerceAtLeast(1f)
    // The fallback keeps width / 2 + protectedIconRadius inside the center-to-center step.
    val maximumWidth = if (itemCount > 1) {
        (2f * (availableWidth - (itemCount - 1) * protectedIconRadiusPx) / (itemCount + 1))
            .coerceIn(1f, availableWidth)
    } else availableWidth
    val width = if (nativeShortItemWidthPx != null) {
        nativeShortItemWidthPx.coerceIn(1f, availableWidth)
    } else {
        (availableWidth / itemCount)
            .coerceAtLeast(minimumWidthPx)
            .coerceAtMost(maximumWidth)
    }
    // Keep the outer edges inside the capsule; narrow bars overlap adjacent items.
    val step = if (itemCount > 1) (availableWidth - width) / (itemCount - 1) else 0f
    return NavigationTabGeometry(width, step)
}

private val NavigationLabelStyle: TextStyle
    @Composable
    @ReadOnlyComposable
    get() = IosTypography.caption.copy(
        fontSize = 10.sp,
        lineHeight = 12.sp,
    )

@Composable
private fun <T> hasNativeShortTabs(
    items: List<GlasmioTabItem<T>>,
    customKeys: Set<T> = emptySet(),
): Boolean {
    val symbolTypeface = LocalGlasmioSymbolTypeface.current
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = NavigationLabelStyle.copy(fontWeight = FontWeight.Medium)
    return remember(items, customKeys, symbolTypeface, density, textMeasurer, labelStyle) {
        if (items.size !in 4..5 || symbolTypeface == null) return@remember false
        val maximumIntrinsicWidth = with(density) { 42.dp.toPx() }
        val customIconWidth = with(density) { CompactBottomControlIconSize.toPx() }
        val symbolPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            typeface = android.graphics.Typeface.create(symbolTypeface, FontWeight.Medium.weight, false)
            textSize = with(density) { 16.sp.toPx() }
            fontFeatureSettings = "'ss16' 1"
        }
        items.all { item ->
            val titleWidth = textMeasurer.measure(
                text = AnnotatedString(item.label),
                style = labelStyle,
                softWrap = false,
                maxLines = 1,
            ).multiParagraph.intrinsics.maxIntrinsicWidth
            val iconWidth = if (item.key in customKeys) customIconWidth else {
                val glyph = String(Character.toChars(item.symbol.codePoint))
                // The advance retains the symbol's side bearings, unlike its visible ink bounds.
                symbolPaint.measureText(glyph)
            }
            maxOf(titleWidth, iconWidth) <= maximumIntrinsicWidth
        }
    }
}

private fun Modifier.navigationContentPadding(vertical: () -> Dp): Modifier = layout { measurable, constraints ->
    val inset = vertical().roundToPx().coerceIn(0, constraints.maxHeight / 2)
    val placeable = measurable.measure(constraints.offset(vertical = -2 * inset))
    layout(placeable.width, constraints.maxHeight) { placeable.placeRelative(0, inset) }
}

private fun morphSurfaceWidthPx(
    fullWidthPx: Float,
    compactWidthPx: Float,
    compactProgress: Float,
): Float = lerp(fullWidthPx, compactWidthPx, compactProgress.coerceIn(0f, 1f))

private fun compactIndicatorVisibility(compactProgress: Float): Float {
    return (1f - compactProgress).coerceIn(0f, 1f)
}

internal fun navigationPlatterPressScale(
    expandedWidth: Float,
    expandedHeight: Float,
    compactSize: Float,
    compactProgress: Float,
    pressProgress: Float,
): Float {
    fun liftPoints(shortDimension: Float, longDimension: Float): Float =
        if (longDimension < 120f) 16f else 16f - 12f * ((shortDimension - 44f) / 116f).coerceIn(0f, 1f)

    val expandedLength = maxOf(expandedWidth, expandedHeight)
    val expandedLift = liftPoints(minOf(expandedWidth, expandedHeight), expandedLength)
    val compactLift = liftPoints(compactSize, compactSize)
    val progress = compactProgress.coerceIn(0f, 1f)
    val liftProgress = progress * progress * (3f - 2f * progress)
    // Normalize against the moving contour, including its overshoot, so the press
    // displacement follows the same geometry on both sides of the endpoint.
    val length = lerp(expandedLength, compactSize, compactProgress)
    return navigationPressScale(length, lerp(expandedLift, compactLift, liftProgress), pressProgress)
}

internal fun compactIconLateProgress(compactProgress: Float): Float {
    return compactProgress.coerceIn(0f, 1f)
}

/** An opaque parent accent tint already supplies the selected source's RGB. */
internal fun navigationLensSourceColorFilter(
    colors: GlassColors,
    selectedFilter: State<ColorFilter>,
): State<ColorFilter>? =
    if (colors.accent.alpha == 1f && colors.content.alpha == 1f) null else selectedFilter

/**
 * iOS split-search tab bar with a separate native selected-content portal.
 *
 * The outer glass keeps the capsule-to-circle navigation morph. The indicator samples the
 * actual material separately from the raw selected row, preserving each symbol's native metrics.
 * [onItemBoundsChanged] reports each visible item's interactive bounds in window coordinates.
 */
@Composable
fun <T> GlasmioNavigationBar(
    items: List<GlasmioTabItem<T>>,
    selectedKey: T,
    onSelected: (T) -> Unit,
    onExpand: () -> Unit,
    compactProgress: State<Float>,
    compactSize: Dp,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    onItemBoundsChanged: ((T, Rect) -> Unit)? = null,
    compactItem: GlasmioTabItem<T>? = null,
    onItemIconBoundsChanged: ((T, Rect) -> Unit)? = null,
) = GlasmioNavigationBar(
    items, selectedKey, onSelected, onReselect = null, onExpand, compactProgress, compactSize,
    modifier, backdrop, onItemBoundsChanged, compactItem, onItemIconBoundsChanged,
)

/** [onReselect] handles taps and accessibility clicks on the already selected item. */
@Composable
fun <T> GlasmioNavigationBar(
    items: List<GlasmioTabItem<T>>,
    selectedKey: T,
    onSelected: (T) -> Unit,
    onReselect: ((T) -> Unit)?,
    onExpand: () -> Unit,
    compactProgress: State<Float>,
    compactSize: Dp,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    onItemBoundsChanged: ((T, Rect) -> Unit)? = null,
    compactItem: GlasmioTabItem<T>? = null,
    onItemIconBoundsChanged: ((T, Rect) -> Unit)? = null,
) = GlasmioNavigationBar(
    items, selectedKey, onSelected, onReselect, onExpand, compactProgress, compactSize,
    modifier, backdrop, onItemBoundsChanged, compactItem, onItemIconBoundsChanged,
    style = GlasmioNavigationBarStyle.Portrait,
)

/**
 * [style] selects the stacked portrait tabs or the centered horizontal tabs.
 * When [equalHorizontalTabs] is true in [GlasmioNavigationBarStyle.Horizontal], the bar fills
 * its available width and allocates equal slots to every tab instead of sizing by natural label width.
 */
@Composable
fun <T> GlasmioNavigationBar(
    items: List<GlasmioTabItem<T>>,
    selectedKey: T,
    onSelected: (T) -> Unit,
    onReselect: ((T) -> Unit)? = null,
    onExpand: () -> Unit,
    compactProgress: State<Float>,
    compactSize: Dp,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    onItemBoundsChanged: ((T, Rect) -> Unit)? = null,
    compactItem: GlasmioTabItem<T>? = null,
    onItemIconBoundsChanged: ((T, Rect) -> Unit)? = null,
    style: GlasmioNavigationBarStyle,
    equalHorizontalTabs: Boolean = false,
) = GlasmioNavigationBar(
    items, selectedKey, onSelected, onReselect, onExpand, compactProgress, compactSize,
    modifier, backdrop, onItemBoundsChanged, compactItem, onItemIconBoundsChanged, style,
    equalHorizontalTabs = equalHorizontalTabs, iconOverrides = emptyMap(),
)

/**
 * Renders [iconOverrides] by item key. Items without an override still render their SF Symbol.
 * [style] defaults to [GlasmioNavigationBarStyle.Portrait].
 */
@Composable
fun <T> GlasmioNavigationBar(
    items: List<GlasmioTabItem<T>>,
    selectedKey: T,
    onSelected: (T) -> Unit,
    onReselect: ((T) -> Unit)? = null,
    onExpand: () -> Unit,
    compactProgress: State<Float>,
    compactSize: Dp,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    onItemBoundsChanged: ((T, Rect) -> Unit)? = null,
    compactItem: GlasmioTabItem<T>? = null,
    onItemIconBoundsChanged: ((T, Rect) -> Unit)? = null,
    style: GlasmioNavigationBarStyle = GlasmioNavigationBarStyle.Portrait,
    equalHorizontalTabs: Boolean = false,
    iconOverrides: Map<T, GlasmioNavigationIcon>,
) {
    require(items.isNotEmpty())
    val isHorizontal = style == GlasmioNavigationBarStyle.Horizontal
    val surfaceHeight = style.surfaceHeight
    val itemHeight = surfaceHeight - NavigationBarContentInset * 2
    val equalTabs = isHorizontal && equalHorizontalTabs
    val naturalTabWidths = if (isHorizontal && !equalTabs) horizontalTabWidths(items) else null
    val widthModifier = if (naturalTabWidths != null) {
        Modifier.wrapContentWidth().width(naturalTabWidths.fold(NavigationBarContentInset * 2, Dp::plus))
    } else if (equalTabs) Modifier.fillMaxWidth() else Modifier
    val compactState = remember(compactProgress) {
        derivedStateOf { compactProgress.value.coerceIn(0f, 1f) }
    }
    val morphing by remember(compactProgress) {
        derivedStateOf { compactProgress.value != 0f && compactProgress.value != 1f }
    }
    val compactMode by remember(compactState) {
        derivedStateOf { compactState.value > 0f }
    }
    val onSelectedState = rememberUpdatedState(onSelected)
    val onReselectState = rememberUpdatedState(onReselect)
    val currentSelectedKey = rememberUpdatedState(selectedKey)
    val stableOnSelected: (T) -> Unit = remember {
        { key -> onSelectedState.value(key) }
    }
    val stableItems = remember(items) { StableGlassTabItems(items) }
    val stableIconOverrides = remember(iconOverrides) { StableNavigationIconOverrides(iconOverrides) }
    val tabItems = stableItems.values
    val hasCustomTabs = iconOverrides.isNotEmpty() && tabItems.any { it.key in iconOverrides }
    val hasBadgedTabs = tabItems.any { it.badge != null }
    val directLensSourceAccent = hasCustomTabs || hasBadgedTabs
    val nativeShortItems = !isHorizontal && hasNativeShortTabs(tabItems, iconOverrides.keys)
    val selectedItemIndex = tabItems.indexOfFirst { it.key == selectedKey }
    val hasSelection = selectedItemIndex >= 0
    val selectedIndex = selectedItemIndex.coerceAtLeast(0)
    val selectedItem = tabItems[selectedIndex]
    val selectedIcon = iconOverrides[selectedItem.key]
    val materialContext = rememberGlassMaterialContext()
    val colors = materialContext.colors
    val appearance = LocalGlassAppearance.current
    val isLight = !materialContext.isDark
    val navigationInnerShadows = rememberNavigationInnerShadows(appearance.usesBackdrop, renderScale = 0.5f)
    val containerColor = colors.container
    val tabsBackdrop = rememberLayerBackdrop()
    val ownBarBackdrop = rememberLayerBackdrop()
    val bottomContact = LocalBottomControlContact.current
    val sourceBackdrop = rememberCombinedBackdrop(
        backdrop,
        bottomContact?.materialBackdrop ?: ownBarBackdrop,
    )
    // Background and selected-content portals retain separate, unfiltered source planes.
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val viewConfiguration = LocalViewConfiguration.current
    val navigationViewConfiguration = remember(viewConfiguration) {
        object : ViewConfiguration by viewConfiguration {
            // Horizontal auto-expansion would defeat the neighbor icon clearance.
            override val minimumTouchTargetSize = DpSize(
                0.dp,
                viewConfiguration.minimumTouchTargetSize.height,
            )
        }
    }
    val animationScope = rememberCoroutineScope()
    val onExpandState = rememberUpdatedState(onExpand)
    val selectedIndexState = rememberUpdatedState(selectedIndex)
    val selectedItemIndexState = rememberUpdatedState(selectedItemIndex)
    val tabItemsState = rememberUpdatedState(tabItems)

    val dragCoordinateSpace = remember { mutableStateOf<LayoutCoordinates?>(null) }
    ProvideGlassMaterialContext(materialContext) {
    BoxWithConstraints(
        modifier.then(widthModifier).height(surfaceHeight)
            .onGloballyPositioned { dragCoordinateSpace.value = it },
        contentAlignment = Alignment.CenterStart,
    ) {
        val density = LocalDensity.current
        val fullWidthPx = constraints.maxWidth.toFloat()
        val compactWidthPx = with(density) { compactSize.toPx() }
        val compactInsetPx = with(density) { (surfaceHeight - compactSize).toPx() / 2f }
        val expandedHeightPx = with(density) { surfaceHeight.toPx() }
        val surfaceGeometry = remember(
            compactProgress, fullWidthPx, compactWidthPx, expandedHeightPx, compactInsetPx, density, compactSize,
        ) {
            derivedStateOf {
                val progress = compactProgress.value
                val layoutProgress = progress.coerceIn(0f, 1f)
                NavigationSurfaceGeometry(
                    layoutSize = Size(
                        lerp(fullWidthPx, compactWidthPx, layoutProgress),
                        with(density) {
                            androidx.compose.ui.unit.lerp(surfaceHeight, compactSize, layoutProgress).toPx()
                        },
                    ),
                    visualSize = Size(
                        lerp(fullWidthPx, compactWidthPx, progress).coerceAtLeast(1f),
                        lerp(expandedHeightPx, compactWidthPx, progress).coerceAtLeast(1f),
                    ),
                    compactInset = compactInsetPx * progress,
                )
            }
        }
        val indicatorSettled by remember(compactState) {
            derivedStateOf { compactState.value >= 1f }
        }
        // Geometry changes belong to measurement. Do not rebuild the tab/source/effect
        // compositions on every spring frame just to update their width and height.
        val surfaceSizeModifier = remember(surfaceGeometry) {
            Modifier.layout { measurable, constraints ->
                val size = surfaceGeometry.value.layoutSize
                val width = constraints.constrainWidth(
                    size.width.roundToInt(),
                )
                val height = constraints.constrainHeight(
                    size.height.roundToInt(),
                )
                val placeable = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(width, height))
                layout(width, height) { placeable.placeRelative(0, 0) }
            }
        }
        val paddingPx = with(density) { NavigationBarContentInset.toPx() }
        val expandedTabs = remember(fullWidthPx, paddingPx, density, tabItems.size, nativeShortItems, style, naturalTabWidths, equalTabs) {
            val contentWidthPx = fullWidthPx - paddingPx * 2f
            if (equalTabs) {
                val slot = contentWidthPx.coerceAtLeast(1f) / tabItems.size
                NavigationTabGeometry(widthPx = slot, stepPx = slot)
            } else if (naturalTabWidths != null) {
                val widthsPx = naturalTabWidths.map { with(density) { it.toPx() } }
                val ratio = contentWidthPx.coerceAtLeast(1f) / widthsPx.sum()
                val edges = widthsPx.runningFold(0f) { start, width -> start + width * ratio }
                NavigationTabGeometry(widthPx = widthsPx.first() * ratio, stepPx = 0f, contentEdges = edges)
            } else navigationTabGeometry(
                contentWidthPx = contentWidthPx,
                itemCount = tabItems.size,
                minimumWidthPx = with(density) { ExpandedNavigationItemMinWidth.toPx() },
                protectedIconRadiusPx = with(density) {
                    style.iconSize.toPx() / 2f + NavigationItemIconClearance.toPx()
                },
                nativeShortItemWidthPx = if (nativeShortItems) {
                    nativeShortTabWidth(fullWidthPx / density.density, tabItems.size) * density.density
                } else null,
            )
        }
        val compactInnerWidthPx = (compactWidthPx - paddingPx * 2f).coerceAtLeast(1f)
        val indicatorHeightPx = with(density) { itemHeight.toPx() }
        val currentExpandedTabs = rememberUpdatedState(expandedTabs)
        val currentFullWidthPx = rememberUpdatedState(fullWidthPx)
        val currentPaddingPx = rememberUpdatedState(paddingPx)
        val offsetAnimation = remember { Animatable(0f) }
        val selectionPressOrigin = remember { mutableStateOf(true) }

        fun logicalTouchX(position: Offset): Float =
            (if (isLtr) position.x else currentFullWidthPx.value - position.x) - currentPaddingPx.value

        fun touchedIndex(logicalX: Float): Int = currentExpandedTabs.value.indexAt(logicalX, tabItemsState.value.lastIndex)

        val selectionMotion = remember(animationScope, tabItems.size, isLtr, density.density, indicatorHeightPx) {
            var touchAnchor = 0f
            var pressedIndex = -1
            fun settlePlatter() {
                animationScope.launch { offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f)) }
            }
            NavigationTabMotion(
                animationScope = animationScope,
                isTopBar = false,
                density = density.density,
                initialCenterPx = expandedTabs.center(selectedIndex),
                initialWidthPx = expandedTabs.width(selectedIndex),
                heightPx = indicatorHeightPx,
                dragCoordinateSpace = { dragCoordinateSpace.value },
                onDragStarted = { position ->
                    selectionPressOrigin.value = compactState.value < 0.05f
                    val geometry = currentExpandedTabs.value
                    val logicalX = logicalTouchX(position)
                    pressedIndex = touchedIndex(logicalX)
                    val center = geometry.center(pressedIndex)
                    val width = geometry.width(pressedIndex)
                    touchAnchor = ((logicalX - center) / width).coerceIn(-0.5f, 0.5f)
                    moveTo(center, width)
                },
                onDragStopped = { position, isTap ->
                    val compact = compactState.value >= 0.74f
                    val target = if (compact) selectedIndexState.value else touchedIndex(logicalTouchX(position))
                    val geometry = currentExpandedTabs.value
                    moveTo(geometry.center(target), geometry.width(target))
                    if (compact) {
                        onExpandState.value()
                    } else if (target != selectedItemIndexState.value) {
                        stableOnSelected(tabItemsState.value[target].key)
                    } else if (isTap && pressedIndex == target) {
                        onReselectState.value?.invoke(tabItemsState.value[target].key)
                    }
                    settlePlatter()
                },
                onDragCancelled = {
                    val geometry = currentExpandedTabs.value
                    val index = selectedIndexState.value
                    moveTo(geometry.center(index), geometry.width(index))
                    settlePlatter()
                },
                onDrag = { position, displacement ->
                    if (compactState.value < 0.74f) {
                        val geometry = currentExpandedTabs.value
                        val logicalX = logicalTouchX(position)
                        val width = geometry.width(touchedIndex(logicalX))
                        val center = (logicalX - touchAnchor * width)
                            .coerceIn(geometry.center(0), geometry.center(tabItemsState.value.lastIndex))
                        moveTo(center, width, tracking = true)
                        animationScope.launch { offsetAnimation.snapTo(displacement.x) }
                    }
                },
            )
        }
        val onUserSelected: (T) -> Unit = remember(selectionMotion, compactState, stableOnSelected) {
            { key ->
                selectionPressOrigin.value = compactState.value < 0.05f
                selectionMotion.press()
                val reselect = onReselectState.value
                if (key == currentSelectedKey.value && reselect != null) reselect(key)
                else stableOnSelected(key)
                selectionMotion.release()
            }
        }
        val previousExpandedTabs = remember(selectionMotion) { mutableStateOf(expandedTabs) }
        LaunchedEffect(selectedIndex, expandedTabs, selectionMotion) {
            val center = expandedTabs.center(selectedIndex)
            val width = expandedTabs.width(selectedIndex)
            // Route and preference updates only move the indicator. Navigation callbacks
            // belong to user input, including while the bar is fading out on a detail page.
            if (previousExpandedTabs.value != expandedTabs) {
                previousExpandedTabs.value = expandedTabs
                selectionMotion.snapTo(center, width)
            } else if (!selectionMotion.isDragging) {
                selectionPressOrigin.value = compactState.value < 0.05f
                selectionMotion.moveTo(center, width)
            }
        }
        val innerGlassVisibilityState = remember(compactState) {
            derivedStateOf { compactIndicatorVisibility(compactState.value) }
        }
        val indicatorSizeModifier = remember(
            compactState, selectionMotion, compactInnerWidthPx, compactWidthPx, compactSize, itemHeight,
        ) {
            Modifier.layout { measurable, constraints ->
                val progress = compactState.value
                val settled = progress >= 1f
                val width = constraints.constrainWidth((if (settled) compactWidthPx else
                    lerp(selectionMotion.widthPx, compactInnerWidthPx, progress)).roundToInt())
                val height = constraints.constrainHeight((if (settled) compactSize else
                    androidx.compose.ui.unit.lerp(itemHeight, compactSize - NavigationBarContentInset * 2, progress)).roundToPx())
                val placeable = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(width, height))
                layout(width, height) { placeable.placeRelative(0, 0) }
            }
        }
        // Compact input keeps panel feedback without pressing the emerging selection.
        val selectionFeedbackEnabled = remember(compactState, selectionPressOrigin) {
            derivedStateOf { selectionPressOrigin.value && compactState.value < 0.05f }
        }
        val selectionPressProgressState = remember(selectionMotion, selectionFeedbackEnabled) {
            derivedStateOf { if (selectionFeedbackEnabled.value) selectionMotion.pressProgress else 0f }
        }
        val interactiveHighlight = remember(
            animationScope,
            isLtr,
            fullWidthPx,
            compactWidthPx,
            paddingPx,
            selectionMotion,
        ) {
            InteractiveHighlight(
                animationScope = animationScope,
                position = { size, _ ->
                    val progress = compactState.value
                    val expandedTabCenter = selectionMotion.centerPx
                    val tabCenter = if (isLtr) {
                        paddingPx + expandedTabCenter
                    } else {
                        fullWidthPx - paddingPx - expandedTabCenter
                    }
                    val morphCenter = lerp(tabCenter, compactWidthPx / 2f, progress)
                    val fraction = (offsetAnimation.value / fullWidthPx).fastCoerceIn(-1f, 1f)
                    val currentPanelOffset =
                        paddingPx * fraction.sign * EaseOut.transform(abs(fraction))
                    Offset(
                        x = morphCenter + currentPanelOffset,
                        y = size.height / 2f,
                    )
                },
            )
        }
        val commonTransform = remember(surfaceGeometry, fullWidthPx, isLtr) {
            Modifier.graphicsLayer {
                val geometry = surfaceGeometry.value
                val fraction = (offsetAnimation.value / fullWidthPx).fastCoerceIn(-1f, 1f)
                translationX = geometry.compactInset * if (isLtr) 1f else -1f
                translationX += paddingPx * fraction.sign * EaseOut.transform(abs(fraction))
                scaleX = geometry.visualSize.width / size.width.coerceAtLeast(1f)
                scaleY = geometry.visualSize.height / size.height.coerceAtLeast(1f)
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(
                    if (isLtr) 0f else 1f,
                    0.5f,
                )
            }
        }
        val tabContentAlpha = remember {
            { (1f - compactState.value).coerceIn(0f, 1f) }
        }
        val pressProgressState = selectionMotion.pressProgressState
        val expandedWidth = fullWidthPx / density.density
        val platterLength = if (compactMode) compactSize.value else maxOf(expandedWidth, surfaceHeight.value)
        val flexSpringProgress = if (platterLength < 120f) 0f else ((platterLength - 44f) / 116f).coerceIn(0f, 1f)
        val puffPressSpring = remember(flexSpringProgress) {
            val response = .262 + (.314 - .262) * flexSpringProgress
            spring<Float>(.625f, (4.0 * PI * PI / (response * response)).toFloat(), .001f)
        }
        val puffReleaseSpring = remember(flexSpringProgress) {
            val response = .4 + (.36 - .4) * flexSpringProgress
            spring<Float>(lerp(.375f, .6f, flexSpringProgress),
                (4.0 * PI * PI / (response * response)).toFloat(), .001f)
        }
        // Keep the in-flight spring running when only the platter's layout changes.
        val pressed = interactiveHighlight.isPressed
        val platterPuff = animateFloatAsState(
            targetValue = if (pressed) 1f else 0f,
            animationSpec = if (pressed) puffPressSpring else puffReleaseSpring,
            visibilityThreshold = .001f,
            label = "Navigation platter press",
        )
        val selectedIconTintState = if (hasSelection && selectedIcon != null) {
            remember(selectionPressProgressState, colors.accent, colors.content) {
                derivedStateOf {
                    androidx.compose.ui.graphics.lerp(
                        colors.accent,
                        colors.content,
                        selectionPressProgressState.value,
                    )
                }
            }
        } else null
        val selectedIconColorFilterState: State<ColorFilter> = if (selectedIconTintState != null) {
            remember(selectedIconTintState) {
                derivedStateOf { ColorFilter.tint(selectedIconTintState.value) }
            }
        } else {
            remember(selectionPressProgressState, colors.accent, colors.content) {
                derivedStateOf {
                    ColorFilter.tint(
                        androidx.compose.ui.graphics.lerp(
                            colors.accent,
                            colors.content,
                            selectionPressProgressState.value,
                        ),
                    )
                }
            }
        }
        val hiddenSelectedIconColorFilterState = navigationLensSourceColorFilter(
            colors, selectedIconColorFilterState,
        )
        val lensSourceAccentModifier = remember(colors.accent) {
            val filter = ColorFilter.tint(colors.accent)
            Modifier.graphicsLayer(colorFilter = filter)
        }
        val visibleTabContentScale = remember {
            { 1f }
        }
        val lensSourceTabContentScale = remember(selectionPressProgressState, compactState) {
            {
                lerp(1f, 1.16f, selectionPressProgressState.value)
            }
        }
        val selectedContentLateScaleProvider: () -> Float = remember {
            { 1f }
        }
        val panelPressScale = remember(platterPuff, compactProgress, expandedWidth, compactSize, surfaceHeight) {
            derivedStateOf {
                navigationPlatterPressScale(
                    expandedWidth = expandedWidth,
                    expandedHeight = surfaceHeight.value,
                    compactSize = compactSize.value,
                    compactProgress = compactProgress.value,
                    pressProgress = platterPuff.value,
                )
            }
        }
        val pressLayerBlock: GraphicsLayerScope.() -> Unit = remember(panelPressScale) {
            {
                scaleX = panelPressScale.value
                scaleY = panelPressScale.value
            }
        }
        val navigationSurfaceSize = remember { mutableStateOf(Size.Zero) }
        val navigationVisualBounds: (Size) -> Rect = remember(
            panelPressScale, surfaceGeometry, fullWidthPx, isLtr, offsetAnimation, paddingPx,
        ) {
            { size ->
                val scale = panelPressScale.value
                val geometry = surfaceGeometry.value
                val physicalWidth = geometry.visualSize.width
                val physicalHeight = geometry.visualSize.height
                val fraction = (offsetAnimation.value / fullWidthPx).fastCoerceIn(-1f, 1f)
                val inset = geometry.compactInset
                val left = if (isLtr) inset else size.width - physicalWidth - inset
                val offset = paddingPx * fraction.sign * EaseOut.transform(abs(fraction))
                val centerX = left + physicalWidth / 2f + offset
                Rect(
                    centerX - physicalWidth * scale / 2f,
                    (size.height - physicalHeight * scale) / 2f,
                    centerX + physicalWidth * scale / 2f,
                    (size.height + physicalHeight * scale) / 2f,
                )
            }
        }
        val contactMember = rememberBottomControlContactMember(
            materialPressProgress = { pressProgressState.value },
            visualBounds = navigationVisualBounds,
            sourceSize = { surfaceGeometry.value.visualSize },
            highlight = { size ->
                val position = interactiveHighlight.highlightPosition(size)
                GlassPressHighlight(
                    interactiveHighlight.pressProgress,
                    Offset(position.x / size.width.coerceAtLeast(1f), position.y / size.height.coerceAtLeast(1f)),
                )
            },
        )
        val sharesContactSurface = contactMember?.sharesSurface == true
        val morphLuminanceModifier = remember(
            backdrop, materialContext.luminanceState, morphing, sharesContactSurface, navigationVisualBounds,
            navigationSurfaceSize,
        ) {
            val luminance = materialContext.luminanceState
            if (morphing && !sharesContactSurface && luminance != null) Modifier.sampleBackdropLuminance(
                backdrop = backdrop, luminanceState = luminance,
                sampleBounds = {
                    val size = navigationSurfaceSize.value
                    if (size.isEmpty()) Rect.Zero else navigationVisualBounds(size)
                },
            ) else Modifier
        }
        val indicatorPanelScale = panelPressScale
        val selectedTabPanelScale: () -> Float = remember(panelPressScale) {
            { panelPressScale.value }
        }
        val morphingNavigationGlass = rememberMorphingNavigationGlass(
            backdrop = backdrop,
            active = morphing && !sharesContactSurface,
            shape = Capsule(),
            tint = containerColor,
            navigationMaterial = appearance.usesBackdrop,
            isDark = materialContext.isDark,
            darkFraction = materialContext.darkFraction,
            pressProgress = { pressProgressState.value },
            layerBlock = pressLayerBlock,
        )
        val navigationGlassModifier = if (sharesContactSurface) Modifier.graphicsLayer(pressLayerBlock)
        else if (morphing) morphingNavigationGlass else remember(
            backdrop,
            containerColor,
            isLight,
            navigationInnerShadows,
            pressProgressState,
            pressLayerBlock,
            appearance,
            materialContext,
        ) {
            Modifier.navigationGlassBackground(
                backdrop = backdrop,
                shape = { Capsule() },
                containerColor = containerColor,
                navigationMaterial = appearance.usesBackdrop,
                innerShadows = navigationInnerShadows,
                isDark = materialContext.isDark,
                materialContext = materialContext,
                pressProgressState = pressProgressState,
                layerBlock = pressLayerBlock,
                appearance = appearance,
            )
        }
        val hiddenLayerBackdropModifier = remember(tabsBackdrop) {
            Modifier.layerBackdrop(tabsBackdrop).drawWithContent {
                // LayerBackdrop draws once normally and once into its recording. This
                // hidden source only needs the latter, with the same content and optics.
                if (drawContext.graphicsLayer === tabsBackdrop.graphicsLayer) drawContent()
            }
        }
        val hiddenSourceSizeModifier = remember(compactState, fullWidthPx, compactWidthPx, compactSize, density, surfaceHeight) {
            Modifier.layout { measurable, constraints ->
                val progress = compactState.value
                val width = constraints.constrainWidth(
                    morphSurfaceWidthPx(fullWidthPx, compactWidthPx, progress).roundToInt(),
                )
                val height = constraints.constrainHeight(lerp(
                    surfaceHeight.toPx(),
                    compactSize.toPx(),
                    progress,
                ).roundToInt())
                val placeable = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(width, height))
                layout(width, height) { placeable.placeRelative(0, 0) }
            }
        }
        val indicatorPositionLayerBlock: GraphicsLayerScope.() -> Unit = remember(
            compactState,
            offsetAnimation,
            selectionMotion,
            indicatorPanelScale,
            isLtr,
            fullWidthPx,
            compactWidthPx,
            paddingPx,
            compactInnerWidthPx,
            compactInsetPx,
            compactProgress,
        ) {
            {
                // Follow the current tab center while the capsule shrinks, then converge to
                // the compact center. This keeps the first, middle and last tabs symmetric.
                val progress = compactState.value
                val currentWidth = morphSurfaceWidthPx(fullWidthPx, compactWidthPx, progress)
                val expandedTabCenter = selectionMotion.centerPx
                val tabCenter = if (isLtr) {
                    paddingPx + expandedTabCenter
                } else {
                    fullWidthPx - paddingPx - expandedTabCenter
                }
                val indicatorWidth = if (progress >= 1f) {
                    compactWidthPx
                } else {
                    lerp(selectionMotion.widthPx, compactInnerWidthPx, progress)
                }
                if (progress >= 1f) {
                    // The transparent compact interaction target follows the material center.
                    val compactOffset = (currentWidth - compactWidthPx).coerceAtLeast(0f) / 2f
                    translationX = compactOffset * if (isLtr) 1f else -1f
                } else {
                    val targetIndicatorLeft = lerp(
                        tabCenter - indicatorWidth / 2f,
                        compactWidthPx / 2f - indicatorWidth / 2f,
                        progress,
                    )
                    val indicatorLeft = if (progress == 0f) {
                        targetIndicatorLeft
                    } else {
                        targetIndicatorLeft.coerceIn(
                            paddingPx,
                            (currentWidth - paddingPx - indicatorWidth).coerceAtLeast(paddingPx),
                        )
                    }
                    val surfaceBaseLeft = if (isLtr) 0f else fullWidthPx - currentWidth
                    val directionalBase = if (isLtr) 0f else fullWidthPx - indicatorWidth
                    val fraction = (offsetAnimation.value / fullWidthPx).fastCoerceIn(-1f, 1f)
                    translationX = surfaceBaseLeft + indicatorLeft - directionalBase +
                        paddingPx * fraction.sign * EaseOut.transform(abs(fraction))
                    translationX += navigationPanelCenterOffset(
                        indicatorLeft + indicatorWidth / 2f, currentWidth / 2f, indicatorPanelScale.value,
                    )
                }
                translationX += compactInsetPx * compactProgress.value * if (isLtr) 1f else -1f
            }
        }
        val indicatorBackdropLayerBlock: GraphicsLayerScope.() -> Unit = remember(
            selectionMotion,
            innerGlassVisibilityState,
            selectionFeedbackEnabled,
            panelPressScale,
            isLtr,
        ) {
            {
                val flex = selectionFeedbackEnabled.value
                scaleX = panelPressScale.value * if (flex) selectionMotion.scaleX else 1f
                scaleY = panelPressScale.value * if (flex) selectionMotion.scaleY else 1f
                translationX = if (flex && isLtr) selectionMotion.flexOffsetPx
                    else if (flex) -selectionMotion.flexOffsetPx else 0f
                // drawBackdrop installs this block on the backdrop layer itself. Keep the
                // complete refractive surface, highlight and shadows on the same alpha curve.
                alpha = innerGlassVisibilityState.value
            }
        }
        val indicatorBackdropModifier = if (hasSelection && !indicatorSettled) {
            remember(
                sourceBackdrop,
                tabsBackdrop,
                compactState,
                containerColor,
                isLight,
                indicatorBackdropLayerBlock,
                selectionPressProgressState,
                appearance,
                isLtr,
                tabItems.size,
            ) {
                Modifier
                    .drawPlainBackdrop(
                        backdrop = if (appearance.usesRefraction) sourceBackdrop else emptyBackdrop(),
                        shape = { Capsule() },
                        effects = {
                            if (appearance.usesRefraction) {
                                nativeControlLens(
                                    style = NativeControlLensStyle.TabBarIndicator,
                                    liftProgress = selectionPressProgressState.value,
                                    isDark = !isLight,
                                    liftedContent = tabsBackdrop,
                                )
                            }
                        },
                        layerBlock = indicatorBackdropLayerBlock,
                        onDrawSurface = {
                            if (!appearance.usesRefraction) {
                                val indicatorBaseColor = if (isLight) {
                                    Color.Black.copy(alpha = 0.10f)
                                } else {
                                    Color.White.copy(alpha = 0.10f)
                                }
                                drawRect(
                                    androidx.compose.ui.graphics.lerp(
                                        indicatorBaseColor, containerColor, compactState.value,
                                    ),
                                    alpha = 1f - compactState.value,
                                )
                            }
                        },
                    )
            }
        } else {
            Modifier
        }

        // The platter's outermost-layer puff carries both ordinary content and the lens.
        // The lifted source retains its additional per-item 1.16 transform.
        CompositionLocalProvider(
            LocalLiquidTabScale provides visibleTabContentScale,
            LocalViewConfiguration provides navigationViewConfiguration,
        ) {
            // Glass and unselected tabs follow the panel; the selected item has its own center.
            Box(
                modifier = Modifier
                    .then(surfaceSizeModifier)
                    .then(morphLuminanceModifier)
                    .onGloballyPositioned {
                        navigationSurfaceSize.value = it.size.toSize()
                        contactMember?.updateCoordinates(it)
                    },
            ) {
                // Keep registration outside both transforms so contact geometry cannot feed
                // its own press magnification back into layout bounds.
                // A renderer change needs a fresh layout owner for its retained display list.
                // Animation state and contact registration stay outside this endpoint handoff.
                key(morphing && !sharesContactSurface) {
                    Box(Modifier.matchParentSize()
                        .then(commonTransform)
                        .then(if (appearance.usesBackdrop && !sharesContactSurface) Modifier.layerBackdrop(ownBarBackdrop, reuseContent = true) else Modifier)
                        .then(navigationGlassModifier)
                        .then(if (sharesContactSurface) Modifier else interactiveHighlight.modifier))
                }
            }
            Row(
                modifier = Modifier
                    .then(surfaceSizeModifier)
                    .then(commonTransform)
                    .then(if (compactMode) Modifier.clearAndSetSemantics {} else Modifier)
                    .padding(horizontal = NavigationBarContentInset)
                    .navigationContentPadding { NavigationBarContentInset }
                    .clip(ConvexCapsule),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    Box(Modifier.fillMaxSize().graphicsLayer(pressLayerBlock)) {
                        FullTabContent(
                            items = stableItems,
                            selectedKey = selectedKey,
                            onSelected = onUserSelected,
                            enabled = !compactMode,
                            alpha = tabContentAlpha,
                            selectedColorFilter = selectedIconColorFilterState,
                            hideSelectedItem = true,
                            expandedTabs = expandedTabs,
                            compactTabWidthPx = compactInnerWidthPx / tabItems.size,
                            compactProgress = compactState,
                            onItemBoundsChanged = onItemBoundsChanged,
                            onItemIconBoundsChanged = onItemIconBoundsChanged,
                            style = style,
                            equalHorizontalTabs = equalTabs,
                            iconOverrides = stableIconOverrides,
                        )
                    }
                    if (hasSelection || compactMode) MorphingSelectedNavigationItem(
                        item = selectedItem,
                        iconContent = selectedIcon,
                        compactProgress = compactState,
                        fullWidthPx = fullWidthPx,
                        compactWidthPx = compactWidthPx,
                        itemCount = tabItems.size,
                        selectedIndex = selectedIndex,
                        isLtr = isLtr,
                        horizontalInsetPx = paddingPx,
                        expandedTabWidthPx = expandedTabs.width(selectedIndex),
                        expandedTabCenterPx = expandedTabs.center(selectedIndex),
                        selectedContentLateScale = selectedContentLateScaleProvider,
                        labelAlpha = tabContentAlpha,
                        selectedIconColorFilter = selectedIconColorFilterState.takeIf { hasSelection },
                        contentColor = colors.content,
                        selectedIconTintState = selectedIconTintState,
                        panelScale = selectedTabPanelScale,
                        iconAlpha = if (compactItem != null) tabContentAlpha else null,
                        onIconBoundsChanged = onItemIconBoundsChanged?.let { callback ->
                            { bounds -> callback(selectedItem.key, bounds) }
                        },
                        style = style,
                        equalHorizontalTabs = equalTabs,
                    )
                    if (compactItem != null) MorphingSelectedNavigationItem(
                        item = compactItem,
                        iconContent = iconOverrides[compactItem.key],
                        compactProgress = compactState,
                        fullWidthPx = fullWidthPx,
                        compactWidthPx = compactWidthPx,
                        itemCount = tabItems.size,
                        selectedIndex = 0,
                        isLtr = isLtr,
                        horizontalInsetPx = paddingPx,
                        expandedTabWidthPx = expandedTabs.width(0),
                        expandedTabCenterPx = expandedTabs.center(0),
                        selectedContentLateScale = selectedContentLateScaleProvider,
                        labelAlpha = { 0f },
                        iconAlpha = { compactState.value },
                        selectedIconColorFilter = null,
                        contentColor = colors.content,
                        panelScale = selectedTabPanelScale,
                        style = style,
                        equalHorizontalTabs = equalTabs,
                    )
                }
            }
        }

        if (hasSelection && !indicatorSettled && appearance.usesRefraction) {
            CompositionLocalProvider(
                LocalLiquidTabScale provides lensSourceTabContentScale,
                LocalViewConfiguration provides navigationViewConfiguration,
            ) {
                Row(
                    modifier = Modifier
                        .clearAndSetSemantics {}
                        .alpha(0f)
                        .then(hiddenLayerBackdropModifier)
                        .then(hiddenSourceSizeModifier)
                        .then(commonTransform)
                        .graphicsLayer(pressLayerBlock)
                        .padding(horizontal = NavigationBarContentInset)
                        .navigationContentPadding { NavigationBarContentInset },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .then(if (directLensSourceAccent) Modifier else lensSourceAccentModifier),
                    ) {
                        FullTabContent(
                            items = stableItems,
                            selectedKey = selectedKey,
                            onSelected = onUserSelected,
                            enabled = false,
                            alpha = tabContentAlpha,
                            selectedColorFilter = selectedIconColorFilterState,
                            hideSelectedItem = true,
                            expandedTabs = expandedTabs,
                            compactTabWidthPx = compactInnerWidthPx / tabItems.size,
                            compactProgress = compactState,
                            selectedContentSource = true,
                            style = style,
                            equalHorizontalTabs = equalTabs,
                            iconOverrides = stableIconOverrides,
                            directSourceAccent = directLensSourceAccent,
                        )
                        MorphingSelectedNavigationItem(
                            item = selectedItem,
                            iconContent = selectedIcon,
                            directSourceAccent = directLensSourceAccent,
                            compactProgress = compactState,
                            fullWidthPx = fullWidthPx,
                            compactWidthPx = compactWidthPx,
                            itemCount = tabItems.size,
                            selectedIndex = selectedIndex,
                            isLtr = isLtr,
                            horizontalInsetPx = paddingPx,
                            expandedTabWidthPx = expandedTabs.width(selectedIndex),
                            expandedTabCenterPx = expandedTabs.center(selectedIndex),
                            selectedContentLateScale = selectedContentLateScaleProvider,
                            labelAlpha = tabContentAlpha,
                            selectedIconColorFilter = if (directLensSourceAccent) null else hiddenSelectedIconColorFilterState,
                            contentColor = colors.content,
                            selectedContentSource = true,
                            style = style,
                            equalHorizontalTabs = equalTabs,
                        )
                    }
                }
            }
        }

        if (hasSelection || compactMode) {
            CompositionLocalProvider(LocalViewConfiguration provides navigationViewConfiguration) {
                Box(
                    modifier = Modifier
                        .graphicsLayer(indicatorPositionLayerBlock)
                        .then(indicatorSizeModifier)
                        .then(if (isHorizontal) Modifier.testTag("HorizontalNavigationIndicator") else Modifier),
                ) {
                    Box(
                        Modifier.fillMaxSize()
                            .nativeControlLensGeometry(
                                NativeControlLensStyle.TabBarIndicator,
                                horizontalProgress = {
                                    if (appearance.usesRefraction) selectionPressProgressState.value else 0f
                                },
                            )
                            .then(indicatorBackdropModifier),
                    )
                }
            }
        }
        if (!compactMode) CompositionLocalProvider(LocalViewConfiguration provides navigationViewConfiguration) {
            // Keep input stationary and full-width while the lens moves to the pressed tab.
            // Per-item click semantics and keyboard activation remain in the content row.
            Box(
                Modifier.then(surfaceSizeModifier)
                    .then(commonTransform)
                    .then(selectionMotion.gestureModifier(interactiveHighlight)),
            )
        }
        if (compactMode) CompositionLocalProvider(LocalViewConfiguration provides navigationViewConfiguration) {
            // Once compacting, the entire main platter expands navigation. Keeping this
            // target on the selected indicator would overlap the emerging auxiliary.
            Box(
                Modifier.then(surfaceSizeModifier)
                    .then(commonTransform)
                    .then(interactiveHighlight.gestureModifier)
                    .clickable(
                        interactionSource = null,
                        indication = null,
                        role = Role.Tab,
                        onClick = { onExpandState.value() },
                    )
                    .glasmioBadgeSemantics((compactItem ?: selectedItem).badge)
                    .semantics(mergeDescendants = true) {
                        contentDescription = (compactItem ?: selectedItem).contentDescription
                        selected = hasSelection && compactItem == null
                    },
            )
        }
        if (hasSelection && appearance.usesRefraction && isRuntimeShaderSupported()) {
            NavigationIndicatorLensWarmup(isDark = !isLight)
        }

    }
    }
}

@Composable
internal fun NavigationIndicatorLensWarmup(isDark: Boolean) {
    var warmed by remember { mutableStateOf(false) }
    if (warmed) return
    LaunchedEffect(Unit) {
        withFrameNanos { }
        withFrameNanos { warmed = true }
    }
    // Compile the lifted TabBarIndicator Vulkan pipelines during initial mount so the
    // first cold tap or drag does not stall on shader compilation.
    Box(
        Modifier
            .size(8.dp, 8.dp)
            .clearAndSetSemantics { }
            .graphicsLayer { alpha = 0.004f }
            .drawPlainBackdrop(
                backdrop = emptyBackdrop(),
                shape = { Capsule() },
                effects = {
                    nativeControlLens(
                        style = NativeControlLensStyle.TabBarIndicator,
                        liftProgress = 0.5f,
                        isDark = isDark,
                        liftedContent = emptyBackdrop(),
                    )
                },
            ),
    )
}

@Composable
private fun <T> FullTabContent(
    items: StableGlassTabItems<T>,
    selectedKey: T,
    onSelected: (T) -> Unit,
    enabled: Boolean,
    alpha: () -> Float,
    selectedColorFilter: State<ColorFilter>,
    expandedTabs: NavigationTabGeometry,
    compactTabWidthPx: Float,
    compactProgress: State<Float>,
    hideSelectedItem: Boolean = false,
    selectedContentSource: Boolean = false,
    onItemBoundsChanged: ((T, Rect) -> Unit)? = null,
    onItemIconBoundsChanged: ((T, Rect) -> Unit)? = null,
    style: GlasmioNavigationBarStyle,
    equalHorizontalTabs: Boolean = false,
    iconOverrides: StableNavigationIconOverrides<T>,
    directSourceAccent: Boolean = false,
) {
    val scale = LocalLiquidTabScale.current
    val density = LocalDensity.current
    Layout(
        modifier = Modifier.fillMaxSize(),
        content = {
            items.values.forEachIndexed { index, item ->
                val selected = item.key == selectedKey
                val iconContent = iconOverrides.values[item.key]
                Layout(
                    modifier = Modifier
                        .fillMaxHeight()
                        .then(
                            // A disabled clickable still participates in pointer hit testing.
                            // The invisible source plane must never cover the real tab targets.
                            if (selectedContentSource || !enabled) Modifier else Modifier
                                .clickable(
                                    interactionSource = null,
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = { onSelected(item.key) },
                                )
                                .semantics {
                                    this.selected = selected
                                    if (iconContent != null) contentDescription = item.contentDescription
                                }
                                .glasmioBadgeSemantics(item.badge),
                        )
                        .then(
                            if (onItemBoundsChanged != null) Modifier.onGloballyPositioned { coordinates ->
                                onItemBoundsChanged(item.key, coordinates.boundsInWindow())
                            } else Modifier,
                        ),
                    content = {
                        NavigationTabLayout(
                            style = style,
                            compactProgress = compactProgress,
                            equalHorizontalTabs = equalHorizontalTabs,
                            modifier = Modifier
                                .fillMaxHeight()
                                .clip(ConvexCapsule)
                                .graphicsLayer {
                                    this.alpha = if (selected && hideSelectedItem) 0f else alpha()
                                    val contentScale = scale()
                                    scaleX = contentScale
                                    scaleY = contentScale
                                },
                        ) {
                            NavigationTabContent(
                                item = item,
                                iconContent = iconContent,
                                directSourceAccent = directSourceAccent,
                                selected = selected,
                                labelMaxWidth = expandedTabs.labelMaxWidth(index, items.values.size, density),
                                // The selected placeholder stays transparent while the separate
                                // morphing item owns its pixels. Keep its layout and semantics
                                // without two unused tint layers observing every press frame.
                                selectedColorFilter = if (selected && hideSelectedItem) null else selectedColorFilter,
                                selectedContentSource = selectedContentSource,
                                onIconBoundsChanged = if (!selectedContentSource && !(selected && hideSelectedItem)) {
                                    onItemIconBoundsChanged?.let { callback -> { bounds -> callback(item.key, bounds) } }
                                } else null,
                                style = style,
                            )
                        }
                    },
                ) { measurables, constraints ->
                    val visualWidth = if (expandedTabs.contentEdges != null) constraints.maxWidth else
                        lerp(expandedTabs.widthPx, compactTabWidthPx, compactProgress.value).roundToInt().coerceAtLeast(1)
                    val placeable = measurables.single().measure(
                        androidx.compose.ui.unit.Constraints.fixed(visualWidth, constraints.maxHeight),
                    )
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        val offset = when (index) {
                            0 -> 0
                            items.values.lastIndex -> constraints.maxWidth - visualWidth
                            else -> (constraints.maxWidth - visualWidth) / 2
                        }
                        placeable.placeRelative(offset, 0)
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val edges = expandedTabs.contentEdges
        if (edges != null) {
            val progress = compactProgress.value
            val boundaries = IntArray(edges.size) { index ->
                lerp(edges[index], index * compactTabWidthPx, progress).roundToInt().coerceIn(0, constraints.maxWidth)
            }
            val placeables = Array(measurables.size) { index ->
                val right = if (index == measurables.lastIndex) constraints.maxWidth else boundaries[index + 1]
                measurables[index].measure(androidx.compose.ui.unit.Constraints.fixed(right - boundaries[index], constraints.maxHeight))
            }
            return@Layout layout(constraints.maxWidth, constraints.maxHeight) {
                placeables.forEachIndexed { index, placeable -> placeable.placeRelative(boundaries[index], 0) }
            }
        }
        val itemWidth = lerp(expandedTabs.widthPx, compactTabWidthPx, compactProgress.value)
            .roundToInt().coerceIn(1, constraints.maxWidth.coerceAtLeast(1))
        val step = if (measurables.size > 1) {
            (constraints.maxWidth - itemWidth).toFloat() / (measurables.size - 1)
        } else 0f
        // Keep targets inside both the visual item and the neighboring center midpoints.
        val starts = IntArray(measurables.size)
        val placeables = Array(measurables.size) { index ->
            val visualStart = (index * step).roundToInt()
            val slotStart = if (index == 0) 0 else {
                (itemWidth / 2f + (index - 0.5f) * step).roundToInt()
            }
            val slotEnd = if (index == measurables.lastIndex) constraints.maxWidth else {
                (itemWidth / 2f + (index + 0.5f) * step).roundToInt()
            }
            val hitStart = maxOf(slotStart, visualStart)
            val hitEnd = minOf(slotEnd, visualStart + itemWidth)
            starts[index] = hitStart
            measurables[index].measure(
                androidx.compose.ui.unit.Constraints.fixed(
                    (hitEnd - hitStart).coerceAtLeast(0), constraints.maxHeight,
                ),
            )
        }
        layout(constraints.maxWidth, constraints.maxHeight) {
            placeables.forEachIndexed { index, placeable ->
                placeable.placeRelative(starts[index], 0)
            }
        }
    }
}

@Composable
private fun NavigationTabLayout(
    style: GlasmioNavigationBarStyle,
    compactProgress: State<Float>,
    modifier: Modifier,
    equalHorizontalTabs: Boolean = false,
    content: @Composable () -> Unit,
) {
    if (style == GlasmioNavigationBarStyle.Horizontal) Row(
        if (equalHorizontalTabs) modifier else modifier.layout { measurable, constraints ->
            val fraction = 1f - compactProgress.value.coerceIn(0f, 1f)
            // Release the padding as the compact capsule becomes an icon-only control.
            val available = (constraints.maxWidth - MenuItemIconSize.roundToPx()).coerceAtLeast(0)
            val start = (HorizontalNavigationStartPadding * fraction).roundToPx().coerceAtMost(available)
            val end = (HorizontalNavigationEndPadding * fraction).roundToPx().coerceAtMost(available - start)
            val child = measurable.measure(constraints.offset(horizontal = -start - end))
            layout(child.width + start + end, child.height) { child.placeRelative(start, 0) }
        },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
    else Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) { content() }
}

@Composable
private fun <T> NavigationTabContent(
    item: GlasmioTabItem<T>,
    selected: Boolean,
    labelMaxWidth: Dp,
    selectedColorFilter: State<ColorFilter>? = null,
    selectedIconTint: Color? = null,
    labelAlpha: (() -> Float)? = null,
    rasterizeBeforeScale: Boolean = false,
    selectedContentSource: Boolean = false,
    iconAlpha: (() -> Float)? = null,
    onIconBoundsChanged: ((Rect) -> Unit)? = null,
    style: GlasmioNavigationBarStyle,
    selectedIconTintState: State<Color>? = null,
    iconContent: GlasmioNavigationIcon?,
    directSourceAccent: Boolean = false,
) {
    val colors = LocalGlassColors.current
    val isHorizontal = style == GlasmioNavigationBarStyle.Horizontal
    val iconFade = if (iconAlpha != null) Modifier.graphicsLayer { alpha = iconAlpha() } else Modifier
    val iconPadding = when {
        isHorizontal -> Modifier
        labelAlpha != null -> Modifier.navigationTabIconPadding(labelAlpha)
        else -> Modifier.padding(top = 3.dp)
    }
    GlasmioBadgedBox(
        item.badge,
        // The portrait inset belongs to the icon and its badge so both clear the rail's clip.
        modifier = iconFade.then(iconPadding),
        announceBadge = false,
    ) {
        val iconBounds = if (onIconBoundsChanged != null) Modifier.onGloballyPositioned {
            onIconBoundsChanged(it.boundsInWindow())
        } else Modifier
        if (iconContent != null) {
            val iconTint = when {
                selectedContentSource -> colors.accent
                selected -> selectedIconTintState?.value ?: selectedIconTint ?: colors.accent
                else -> colors.content
            }
            // Own the bounds measurement around custom icons so trailing morphs stay anchored
            // even if a custom renderer omits or wraps the supplied modifier.
            if (onIconBoundsChanged != null) {
                Box(iconBounds, contentAlignment = Alignment.Center) {
                    iconContent(Modifier, style.iconSize, iconTint)
                }
            } else {
                iconContent(Modifier, style.iconSize, iconTint)
            }
        } else {
            // In the lens source layer, directSourceAccent tints built-in glyphs directly instead of
            // wrapping GlasmioBadgedBox in an offscreen colorFilter layer that would clip overflowing badges.
            val sfTint = when {
                directSourceAccent -> colors.accent
                selected -> selectedIconTint ?: colors.accent
                else -> colors.content
            }
            SfIcon(
                symbol = item.symbol,
                contentDescription = item.contentDescription,
                tint = sfTint,
                size = style.iconSize,
                fontSize = if (isHorizontal) TextUnit.Unspecified else 16.sp,
                weight = if (isHorizontal) null else FontWeight.Medium,
                fontFeatureSettings = "'ss16' 1",
                fitGlyphToBounds = isHorizontal,
                modifier = iconBounds.then(
                    if (selected && (selectedColorFilter != null || rasterizeBeforeScale)) {
                        Modifier.graphicsLayer {
                            colorFilter = selectedColorFilter?.value
                            if (rasterizeBeforeScale) compositingStrategy = CompositingStrategy.Offscreen
                        }
                    } else {
                        Modifier
                    },
                ),
            )
        }
    }
    Text(
        text = item.label,
        color = if (directSourceAccent) colors.accent else colors.content,
        style = if (isHorizontal) IosTypography.footnote else NavigationLabelStyle,
        fontWeight = when {
            isHorizontal -> HorizontalNavigationLabelWeight
            selectedContentSource -> FontWeight.SemiBold
            else -> FontWeight.Medium
        },
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .widthIn(max = labelMaxWidth)
            .then(
                if (isHorizontal) {
                    val collapse = if (labelAlpha != null) Modifier.collapseHorizontally(labelAlpha) else Modifier
                    collapse.padding(start = HorizontalNavigationLabelGap)
                } else if (labelAlpha != null) {
                    Modifier.collapseVertically(labelAlpha)
                } else {
                    Modifier
                },
            )
            .then(if (isHorizontal) Modifier else Modifier.padding(top = 1.dp, bottom = 4.dp))
            .then(
                if (labelAlpha != null || (selected && selectedColorFilter != null) || rasterizeBeforeScale) {
                    Modifier.graphicsLayer {
                        if (labelAlpha != null) {
                            alpha = labelAlpha().coerceIn(0f, 1f)
                        }
                        if (selected) {
                            selectedColorFilter?.let { colorFilter = it.value }
                        }
                        if (rasterizeBeforeScale) compositingStrategy = CompositingStrategy.Offscreen
                    }
                } else {
                    Modifier
                },
            ),
    )
}

private fun Modifier.navigationTabIconPadding(labelAlpha: () -> Float): Modifier = layout { measurable, constraints ->
    // Keep PaddingModifier's Dp multiplication and pixel rounding, but observe the spring
    // in measurement instead of recomposing the icon and label on every morph frame.
    val topPadding = (3.dp * labelAlpha().coerceIn(0f, 1f)).roundToPx()
    val placeable = measurable.measure(constraints.offset(vertical = -topPadding))
    layout(
        constraints.constrainWidth(placeable.width),
        constraints.constrainHeight(placeable.height + topPadding),
    ) {
        placeable.placeRelative(0, topPadding)
    }
}

private fun Modifier.collapseVertically(fraction: () -> Float): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val height = (placeable.height * fraction().coerceIn(0f, 1f))
        .roundToInt()
        .coerceIn(constraints.minHeight, constraints.maxHeight)
    layout(placeable.width, height) {
        placeable.placeRelative(0, 0)
    }
}

private fun Modifier.collapseHorizontally(fraction: () -> Float): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val width = constraints.constrainWidth((placeable.width * fraction().coerceIn(0f, 1f)).roundToInt())
    layout(width, placeable.height) {
        placeable.placeRelative(0, 0)
    }
}

@Composable
internal fun <T> BoxScope.MorphingSelectedNavigationItem(
    item: GlasmioTabItem<T>,
    compactProgress: State<Float>,
    fullWidthPx: Float,
    compactWidthPx: Float,
    itemCount: Int,
    selectedIndex: Int,
    isLtr: Boolean,
    horizontalInsetPx: Float,
    expandedTabWidthPx: Float,
    selectedContentLateScale: () -> Float,
    labelAlpha: () -> Float,
    selectedIconColorFilter: State<ColorFilter>?,
    contentColor: Color,
    panelScale: () -> Float = { 1f },
    selectedContentSource: Boolean = false,
    iconAlpha: (() -> Float)? = null,
    onIconBoundsChanged: ((Rect) -> Unit)? = null,
    style: GlasmioNavigationBarStyle = GlasmioNavigationBarStyle.Portrait,
    expandedTabCenterPx: Float? = null,
    equalHorizontalTabs: Boolean = false,
    selectedIconTintState: State<Color>? = null,
    iconContent: GlasmioNavigationIcon? = null,
    directSourceAccent: Boolean = false,
) {
    val sharedTabScale = LocalLiquidTabScale.current
    val density = LocalDensity.current
    val expandedTabs = remember(fullWidthPx, horizontalInsetPx, expandedTabWidthPx, itemCount, style) {
        val contentWidth = fullWidthPx - 2f * horizontalInsetPx
        val step = if (itemCount > 1) (contentWidth - expandedTabWidthPx) / (itemCount - 1) else 0f
        NavigationTabGeometry(
            widthPx = expandedTabWidthPx,
            stepPx = if (style == GlasmioNavigationBarStyle.Horizontal) expandedTabWidthPx else step,
        )
    }
    val selectedTabWidthModifier = remember(
        density, expandedTabs, compactWidthPx, horizontalInsetPx, itemCount, compactProgress, style,
    ) {
        Modifier.layout { measurable, constraints ->
            // Preserve width(Dp)'s px -> Dp -> rounded-px path at fractional densities.
            val width = with(density) {
                lerp(
                    expandedTabs.widthPx,
                    (compactWidthPx - 2f * horizontalInsetPx) / itemCount,
                    compactProgress.value.coerceIn(0f, 1f),
                )
                    .coerceAtLeast(style.iconSize.toPx())
                    .toDp()
                    .roundToPx()
            }
            val constrainedWidth = constraints.constrainWidth(width)
            val placeable = measurable.measure(
                constraints.copy(minWidth = constrainedWidth, maxWidth = constrainedWidth),
            )
            layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
        }
    }
    Box(
        modifier = Modifier
            // The actual interactive row (or compact hit surface) owns accessibility.
            .clearAndSetSemantics {}
            .align(Alignment.Center)
            .fillMaxSize()
            .graphicsLayer {
                val progress = compactProgress.value.coerceIn(0f, 1f)
                val expandedContentWidth = fullWidthPx - 2f * horizontalInsetPx
                val compactContentWidth = compactWidthPx - 2f * horizontalInsetPx
                val currentSurfaceWidth = morphSurfaceWidthPx(
                    fullWidthPx,
                    compactWidthPx,
                    progress,
                )
                val currentContentWidth = currentSurfaceWidth - 2f * horizontalInsetPx
                val expandedTabCenter = expandedTabCenterPx ?: expandedTabs.center(selectedIndex)
                val expandedCenter = if (isLtr) {
                    expandedTabCenter
                } else {
                    expandedContentWidth - expandedTabCenter
                }
                val compactCenter = compactContentWidth / 2f
                val targetCenter = lerp(expandedCenter, compactCenter, progress)
                val tabScale = panelScale()
                translationX = targetCenter - currentContentWidth / 2f +
                    navigationPanelCenterOffset(targetCenter, currentContentWidth / 2f, tabScale)
                // The icon keeps its native metrics while its center and title move to the
                // compact target. Only the platter and active lens supply press scaling.
                val scale = sharedTabScale() * selectedContentLateScale() * tabScale
                scaleX = scale
                scaleY = scale
            },
        contentAlignment = Alignment.Center,
    ) {
        NavigationTabLayout(
            style = style,
            compactProgress = compactProgress,
            equalHorizontalTabs = equalHorizontalTabs,
            modifier = Modifier
                .then(selectedTabWidthModifier)
                .fillMaxHeight(),
        ) {
            NavigationTabContent(
                item = item,
                iconContent = iconContent,
                directSourceAccent = directSourceAccent,
                selected = true,
                labelMaxWidth = expandedTabs.labelMaxWidth(0, itemCount, density),
                selectedColorFilter = selectedIconColorFilter,
                selectedIconTint = contentColor,
                selectedIconTintState = selectedIconTintState,
                labelAlpha = labelAlpha,
                // Match the filtered path's individual raster bounds before the tab
                // scales, even when the opaque parent makes both inner tints redundant.
                rasterizeBeforeScale = true,
                selectedContentSource = selectedContentSource,
                iconAlpha = iconAlpha,
                onIconBoundsChanged = onIconBoundsChanged,
                style = style,
            )
        }
    }
}

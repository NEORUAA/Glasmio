package io.github.neoruaa.glasmio.ui

import io.github.neoruaa.glasmio.core.*
import io.github.neoruaa.glasmio.glass.*
import io.github.neoruaa.glasmio.icons.*

import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.fonts.FontVariationAxis
import android.graphics.text.PositionedGlyphs
import android.graphics.text.TextRunShaper
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Alignment
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.semantics.Role
import com.kyant.capsule.ContinuousRoundedRectangle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isFinite
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.AndroidFont
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.lerp
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop
import kotlinx.coroutines.flow.first
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

private fun submenuSpring(dampingRatio: Float, responseSeconds: Float) = spring<Float>(
    dampingRatio = dampingRatio,
    stiffness = (2f * PI.toFloat() / responseSeconds).let { it * it },
    visibilityThreshold = 0.001f,
)

// UIKit's stacked hierarchy uses distinct spring behaviors for these properties.
private val SubmenuOpenGeometry = submenuSpring(dampingRatio = 0.85f, responseSeconds = 0.40f)
private val SubmenuCloseGeometry = submenuSpring(dampingRatio = 1f, responseSeconds = 0.40f)
private val SubmenuOpenAppearance = submenuSpring(dampingRatio = 1f, responseSeconds = 0.20f)
private val SubmenuCloseAppearance = submenuSpring(dampingRatio = 1f, responseSeconds = 0.50f)
private const val SubmenuNavigationDelayMillis = 500L
private val HeaderActionIconSpacing = 6.dp
private val HeaderActionLabelPadding = 8.dp
private val HeaderActionVerticalPadding = 8.dp
private const val SubmenuExpandedLabelWeight = 600f

/** The selected row is local to its unscaled parent list. */
internal data class SubmenuLevel(val source: Rect, val height: Float)
internal data class SubmenuFrame(val bounds: Rect, val scale: Float)

/** Interpolate the two complete list stacks, including the moving container anchor. */
internal fun submenuLayout(
    root: Rect,
    levels: List<SubmenuLevel>,
    anchor: Offset,
    above: Boolean,
    availableHeight: Float,
    density: Float,
    progress: Float,
    entering: Boolean,
): List<SubmenuFrame> {
    if (levels.isEmpty() || root.isEmpty) return listOf(SubmenuFrame(root, 1f))
    val step = 12f * density
    fun stack(depth: Int): List<SubmenuFrame> = buildList {
        var panel = root
        val limit = maxOf(availableHeight, root.height * .97f.pow(depth).coerceAtLeast(.5f), 1f)
        for (i in 0..depth) {
            val scale = .97f.pow(depth - i).coerceIn(.5f, 1f)
            add(SubmenuFrame(panel, scale))
            if (i == depth) break
            val level = levels[i]
            val inset = minOf((i + 1) * step, (limit - 1f).coerceAtLeast(0f))
            val height = level.height.coerceAtMost(limit - inset)
            val minY = if (above) root.bottom - limit else root.top + inset
            val maxY = (if (above) root.bottom - inset else root.top + limit) - height
            val row = if (above) panel.bottom - (panel.height - level.source.top) * scale
                else panel.top + level.source.top * scale
            val y = (row - step).coerceIn(minY, maxOf(minY, maxY))
            panel = Rect(root.left, y, root.right, y + height)
        }
    }
    val from = stack(levels.lastIndex)
    val to = stack(levels.size)
    val start = levels.last().source.translate(from.last().bounds.topLeft)
    fun encompassingHeight(layers: List<SubmenuFrame>) = layers.maxOf { layer ->
        val inset = if (above) root.bottom - layer.bounds.bottom else layer.bounds.top - root.top
        inset + layer.bounds.height * layer.scale
    }
    val fromHeight = encompassingHeight(from)
    val toHeight = encompassingHeight(to)
    fun pivotY(height: Float): Float {
        val top = if (above) root.bottom - height else root.top
        return ((anchor.y - top) / height).coerceIn(0f, 1f)
    }
    val pivot = Offset(
        ((anchor.x - root.left) / root.width).coerceIn(0f, 1f),
        pivotY(fromHeight),
    )
    // Position and anchorPoint animate independently. Expanding their product
    // leaves this cross term in the screen-space origin of the list.
    val cross = progress * (1f - progress)
    val hostShift = (toHeight - fromHeight) * (pivotY(toHeight) - pivot.y) * cross
    val targetX = submenuPivotX(pivot.x)
    val targetY = if (above) 1f else 0f
    return to.mapIndexed { i, target ->
        val initial = from.getOrNull(i) ?: SubmenuFrame(start, 1f)
        val a = initial.bounds
        val b = target.bounds
        val drift = if (entering && i == levels.size) cross else 0f
        val x = lerp(a.left, b.left, progress) + (b.width - a.width) * (targetX - pivot.x) * drift
        val y = lerp(a.top, b.top, progress) + (b.height - a.height) * (targetY - pivot.y) * drift + hostShift
        SubmenuFrame(Rect(Offset(x, y), Size(
            lerp(a.width, b.width, progress).coerceAtLeast(1f),
            lerp(a.height, b.height, progress).coerceAtLeast(1f),
        )), lerp(initial.scale, target.scale, progress))
    }
}

internal fun submenuPivotX(fraction: Float) = (fraction.coerceIn(0f, 1f) * 2f).roundToInt() * .5f

/** Data adapter for the shared popup components; it does not own another menu style. */
data class GlasmioCascadingMenuItem(
    val title: String,
    val systemName: String? = null,
    val destructive: Boolean = false,
    val separatorBefore: Boolean = false,
    val children: List<GlasmioCascadingMenuItem> = emptyList(),
    val enabled: Boolean = true,
    val onClick: () -> Unit = {},
    val subtitle: String? = null,
    val icon: (@Composable () -> Unit)? = null,
    val checked: Boolean?,
) {
    // Keep the published constructor, copy and their default-argument JVM entry points.
    constructor(
        title: String,
        systemName: String? = null,
        destructive: Boolean = false,
        separatorBefore: Boolean = false,
        children: List<GlasmioCascadingMenuItem> = emptyList(),
        enabled: Boolean = true,
        onClick: () -> Unit = {},
        subtitle: String? = null,
        icon: (@Composable () -> Unit)? = null,
    ) : this(title, systemName, destructive, separatorBefore, children, enabled, onClick, subtitle, icon, null)

    fun copy(
        title: String = this.title,
        systemName: String? = this.systemName,
        destructive: Boolean = this.destructive,
        separatorBefore: Boolean = this.separatorBefore,
        children: List<GlasmioCascadingMenuItem> = this.children,
        enabled: Boolean = this.enabled,
        onClick: () -> Unit = this.onClick,
        subtitle: String? = this.subtitle,
        icon: (@Composable () -> Unit)? = this.icon,
    ) = GlasmioCascadingMenuItem(title, systemName, destructive, separatorBefore, children, enabled, onClick, subtitle, icon, checked)
}

internal data class MenuItemColumns(val checks: Boolean, val icons: Boolean)

internal fun menuItemColumns(items: List<GlasmioCascadingMenuItem>, header: GlasmioCascadingMenuItem? = null): MenuItemColumns {
    val checks = header?.checked != null || items.any { it.checked != null }
    val icons = !checks || header?.icon != null || header?.systemName != null || items.any { it.icon != null || it.systemName != null }
    return MenuItemColumns(checks, icons)
}

/** Prefer the original row. A unique title also survives callers rebuilding their entry objects. */
private class OpenSubmenu(
    val item: GlasmioCascadingMenuItem,
    val uniqueTitle: Boolean,
    val source: Rect? = null,
) {
    var expanded by mutableStateOf(true)
    val geometry = Animatable(0f)
    val appearance = Animatable(0f)

    fun indexIn(items: List<GlasmioCascadingMenuItem>): Int? {
        var index = items.indexOfFirst { it === item }
        if (index < 0 && uniqueTitle) {
            index = items.indexOfFirst { it.title == item.title }
            if (index != items.indexOfLast { it.title == item.title }) return null
        }
        return index.takeIf { it >= 0 && items[it].enabled && items[it].children.isNotEmpty() }
    }
}

private data class CascadingRow(
    val item: GlasmioCascadingMenuItem,
    val titleStyle: MenuLabelStyle,
    val height: Dp,
    val backdrop: LayerBackdrop,
    val iconTint: Color,
    val onClick: () -> Unit,
    val modifier: Modifier = Modifier,
    val disclosureDescription: String? = null,
    val progress: Float = 0f,
)

/**
 * A dropdown menu sharing the popup lifecycle, glass surface, and interactive rows.
 * Submenu triggers can show a leading icon alongside their title and trailing chevron.
 * Rows without an icon start at the icon inset.
 * Transfers a toolbar or standalone anchor into the menu by default.
 * Disable [morphFromAnchor] for a host that does not use source-preview morphing.
 */
@Composable
fun GlasmioCascadingMenu(
    anchorBounds: Rect?,
    items: List<GlasmioCascadingMenuItem>,
    title: String,
    expandedDescription: String,
    collapsedDescription: String,
    onDismiss: () -> Unit,
    backdrop: Backdrop = LocalBlurBackdrop.current,
    headerActions: List<GlasmioCascadingMenuItem> = emptyList(),
    onTriggerAlphaChanged: ((Float) -> Unit)? = null,
    menuAnchorState: GlasmioMenuAnchorState? = null,
    useAccentIcons: Boolean = true,
    centerHorizontally: Boolean = false,
    expandFromAnchor: Alignment.Horizontal? = null,
    forceBelowAnchor: Boolean = false,
    morphFromAnchor: Boolean = true,
    headerContentHeight: Dp = 0.dp,
    headerContent: (@Composable (execute: (() -> Unit) -> Unit) -> Unit)? = null,
    viewportBounds: Rect? = null,
    itemHeight: Dp = DefaultMenuItemHeight,
    separatorHeight: Dp = MenuSeparatorHeight,
    popoverMotion: Boolean = false,
) {
    var open by remember { mutableStateOf(true) }
    var submenu by remember { mutableStateOf<OpenSubmenu?>(null) }
    val previous = submenu
    val selectedIndex = previous?.indexIn(items)
    val selectedItem = selectedIndex?.let { items[it] }
    var descendantPath by remember { mutableStateOf(emptyList<OpenSubmenu>()) }
    val panels = buildList {
        var item = selectedItem ?: return@buildList
        add(item)
        for (level in descendantPath) {
            val index = level.indexIn(item.children) ?: break
            item = item.children[index]
            add(item)
        }
    }
    if (panels.isNotEmpty() && panels.lastIndex < descendantPath.size) {
        SideEffect { descendantPath = descendantPath.take(panels.lastIndex) }
    }
    var childExpanded by remember { mutableStateOf(false) }
    var childHeadingPlaced by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    if (previous != null) {
        if (selectedItem == null) {
            SideEffect {
                submenu = null
                descendantPath = emptyList()
                childExpanded = false
                childHeadingPlaced = false
            }
        } else {
            val uniqueTitle = items.count { it.title == selectedItem.title } == 1
            if (selectedItem !== previous.item || uniqueTitle != previous.uniqueTitle) {
                SideEffect { submenu = OpenSubmenu(selectedItem, uniqueTitle) }
            }
        }
    }
    // Put the regular title into the popup before the disclosure starts moving.
    val childTarget = if (childExpanded && childHeadingPlaced) 1f else 0f
    val geometry by animateFloatAsState(
        childTarget,
        if (childExpanded) SubmenuOpenGeometry else SubmenuCloseGeometry,
        visibilityThreshold = 0.001f,
        label = "Submenu geometry",
    )
    val appearance by animateFloatAsState(
        childTarget,
        if (childExpanded) SubmenuOpenAppearance else SubmenuCloseAppearance,
        visibilityThreshold = 0.001f,
        label = "Submenu appearance",
    )
    val menuScale = remember {
        MenuScaleMotion {
            val target = if (childExpanded) 1f else 0f
            geometry == target && appearance == target &&
                descendantPath.none { it.geometry.isRunning || it.appearance.isRunning }
        }
    }
    fun parentContentAlpha() = if (open) 1f - 0.5f * geometry.coerceIn(0f, 1f) else 1f
    var hostWindowScreenOrigin by remember { mutableStateOf(Offset.Zero) }
    var menuBounds by remember { mutableStateOf<Rect?>(null) }
    var popupScreenOrigin by remember { mutableStateOf<Offset?>(null) }
    val density = LocalDensity.current
    val hostView = LocalView.current
    val safeViewport = menuSafeViewport(viewportBounds)
    val menuScroll = rememberScrollState()
    val colors = LocalGlassColors.current
    val itemTitleStyle = IosTypography.body.copy(textMotion = TextMotion.Animated)
    val triggerTitleStyle = itemTitleStyle.copy(fontWeight = FontWeight.Normal)
    val selectedTitleWeight = selectedItem?.let { rememberMenuLabelWeight(it.title, triggerTitleStyle) }
    val textMeasurer = rememberTextMeasurer()
    val headerLabelStyle = MenuLabelStyle(IosTypography.footnote)
    val headerLabelSizes = headerActions.map { action ->
        textMeasurer.measure(action.title, style = headerLabelStyle.textStyle, maxLines = 1).size
    }
    val headerRows = if (headerActions.isEmpty()) 0 else 2
    val headerActionHeightPx = with(density) {
        headerActions.indices.maxOfOrNull { index ->
            val action = headerActions[index]
            val label = maxOf(headerLabelSizes[index].height, if (action.checked == true) MenuActionCheckSize.roundToPx() else 0)
            val icon = if (action.icon != null || action.systemName != null) {
                MenuItemIconSize.roundToPx() + HeaderActionIconSpacing.roundToPx()
            } else 0
            maxOf(48.dp.roundToPx(), label + icon + 2 * HeaderActionVerticalPadding.roundToPx())
        } ?: 0
    }
    val headerHeightPx = with(density) {
        if (headerContent != null) headerContentHeight.roundToPx()
        else if (headerActions.isEmpty()) 0 else headerActionHeightPx + separatorHeight.roundToPx()
    }
    val itemHeights by remember(items, itemHeight) {
        derivedStateOf { items.map { menuItemHeight(itemHeight, it.title, it.subtitle) } }
    }
    val titleCounts = items.groupingBy { it.title }.eachCount()
    val submenuTriggers = items.map { item ->
        if (item.children.isEmpty()) null else key(item.title, item.takeIf { titleCounts[item.title] != 1 }) {
            remember { movableContentOf<CascadingRow> { row -> CascadingMenuRow(row) } }
        }
    }
    val menuHeight = with(density) {
        val requested = paddedMenuHeight(headerHeightPx + itemHeights.sumOf { it.roundToPx() } +
            items.count { it.separatorBefore } * separatorHeight.roundToPx())
        if (popoverMotion) requested else limitedMenuHeight(requested)
    }
    val visibleParentHeightPx = with(density) { minOf(menuHeight, safeViewport.height.toDp()).roundToPx() }
    val selectedBounds = selectedIndex?.let { index ->
        menuBounds?.let { parent ->
            with(density) {
                // Match the existing layout's separately rounded rows and separators.
                val inset = 10.dp.roundToPx()
                val previousRows = (0 until index).sumOf { itemHeights[it].roundToPx() }
                val separators = (0..index).count { items[it].separatorBefore }
                val top = parent.top + inset + headerHeightPx +
                    previousRows + separators * separatorHeight.roundToPx() - menuScroll.value
                Rect(parent.left + inset, top, parent.right - inset, top + itemHeights[index].roundToPx())
            }
        }
    }
    val visibleSource = selectedBounds?.let { bounds ->
        val parent = requireNotNull(menuBounds)
        val inset = with(density) { 10.dp.roundToPx().toFloat() }
        val visibleParent = Rect(parent.left, parent.top, parent.right, parent.top + visibleParentHeightPx)
        bounds.intersect(visibleParent.deflate(inset))
    }
    val movedIndex = selectedIndex.takeIf { visibleSource?.isEmpty == false && popupScreenOrigin?.isFinite == true }
    if (visibleSource?.isEmpty == true) LaunchedEffect(Unit) { childExpanded = false }
    // Use row coordinates in their own lists. Screen coordinates move as the rear
    // lists shrink, including when a third or fourth level is being presented.
    val root = menuBounds
    val anchorPoint = (menuAnchorState?.layoutBounds ?: anchorBounds)?.center?.plus(hostWindowScreenOrigin)
    val stack = if (root != null && movedIndex != null && visibleSource != null && panels.isNotEmpty()) with(density) {
        val levels = panels.mapIndexed { depth, item ->
            val row = if (depth == 0) visibleSource.translate(-root.topLeft)
                else requireNotNull(descendantPath[depth - 1].source)
            val heading = if (depth == 0) itemHeights[movedIndex] else menuItemHeight(itemHeight, item.title, item.subtitle)
            val rows = item.children.sumOf { menuItemHeight(itemHeight, it.title, it.subtitle).roundToPx() }
            val separators = 1 + item.children.count { it.separatorBefore }
            val height = paddedMenuHeight(heading.roundToPx() + rows + separators * separatorHeight.roundToPx())
            SubmenuLevel(row, limitedMenuHeight(height).toPx())
        }
        val front = descendantPath.getOrNull(panels.lastIndex - 1)
        val available = if (menuScale.opensAbove) root.bottom - safeViewport.top - hostWindowScreenOrigin.y
            else safeViewport.bottom + hostWindowScreenOrigin.y - root.top
        submenuLayout(root, levels, anchorPoint ?: root.topCenter, menuScale.opensAbove,
            minOf(available, MenuMaximumHeight.toPx()), this.density, front?.geometry?.value ?: geometry,
            childExpanded && front?.expanded != false)
    } else emptyList()
    SideEffect {
        menuScale.scale = stack.firstOrNull()?.scale ?: 1f
        menuScale.shift = if (root != null && stack.isNotEmpty()) stack.first().bounds.top - root.top else 0f
        menuScale.pivotX = if (root != null && !root.isEmpty && anchorPoint != null)
            submenuPivotX((anchorPoint.x - root.left) / root.width) else .5f
    }
    val windowWidth = with(density) { LocalWindowInfo.current.containerSize.width.toDp() }
    val columns = menuItemColumns(items)
    val extraCheckWidth = if (columns.checks && columns.icons) MenuItemCheckWidth + MenuItemCheckSpacing else 0.dp
    val menuWidth = if (headerActions.isEmpty()) {
        val longestRowWidth = items.maxOfOrNull {
            textMeasurer.measure(it.title, style = IosTypography.body, maxLines = if ('\n' in it.title) 2 else 1).size.width
        } ?: 0
        maxOf(if (headerContent != null) 250.dp else PopupMenuWidth, with(density) { longestRowWidth.toDp() } + 104.dp + extraCheckWidth)
            .coerceAtMost((windowWidth - 24.dp).coerceAtLeast(1.dp))
    } else {
        val longestActionWidth = headerActions.indices.maxOf { index ->
            with(density) { headerLabelSizes[index].width.toDp() } +
                if (headerActions[index].checked == true) MenuActionCheckWidth else 0.dp
        }
        val menuContentPadding = 20.dp
        val minimumCellWidth = (PopupMenuWidth - menuContentPadding) / 3
        val minimumRowWidth = minimumCellWidth * headerActions.size + menuContentPadding
        val requiredLabelWidth = (longestActionWidth + HeaderActionLabelPadding * 2) * headerActions.size + menuContentPadding
        maxOf(PopupMenuWidth, minimumRowWidth, requiredLabelWidth + 4.dp)
            .coerceAtMost((windowWidth - 24.dp).coerceAtLeast(1.dp))
    }

    LaunchedEffect(childExpanded) {
        if (!childExpanded) {
            snapshotFlow { geometry == 0f && appearance == 0f }.first { it }
            if (!childExpanded) {
                submenu = null
                descendantPath = emptyList()
                childHeadingPlaced = false
            }
        }
    }

    fun close(action: (() -> Unit)? = null) {
        if (!open) return
        pendingAction = action
        // Dismissing the presentation hands off the rear list as it is, without
        // first navigating up through every visible child.
        open = false
    }

    fun navigateUp() {
        if (descendantPath.isNotEmpty()) descendantPath.last().expanded = false
        else childExpanded = false
    }

    GlasmioMenu(
        expanded = open,
        onExpandedChange = {
            if (!it) {
                if (childExpanded) navigateUp() else close()
            }
        },
        itemCount = items.size + headerRows,
        heightOverride = menuHeight,
        menuWidth = menuWidth,
        backdrop = backdrop,
        exportChildBackdrop = false,
        externalAnchorBounds = anchorBounds,
        keepAnchorVisible = true,
        fullScreen = true,
        centerHorizontally = centerHorizontally,
        expandFromAnchor = expandFromAnchor,
        forceBelowAnchor = forceBelowAnchor,
        menuScale = menuScale,
        onMenuBoundsChanged = { menuBounds = it },
        onMenuAlphaChanged = { onTriggerAlphaChanged?.invoke(1f - it) },
        menuAnchorState = menuAnchorState,
        morphFromAnchor = morphFromAnchor,
        popoverMotion = popoverMotion,
        viewportBounds = viewportBounds,
        onClosed = {
            if (!open) {
                val action = pendingAction
                pendingAction = null
                onDismiss()
                action?.invoke()
            }
        },
        // Both placements of the trigger live in the same Popup composition.
        overlayContent = { menuAlpha ->
            val hostScreenLocation = remember { IntArray(2) }
            val hostWindowLocation = remember { IntArray(2) }
            Box(
                Modifier.fillMaxSize().onGloballyPositioned {
                    hostView.getLocationOnScreen(hostScreenLocation)
                    hostView.getLocationInWindow(hostWindowLocation)
                    hostWindowScreenOrigin = Offset(
                        (hostScreenLocation[0] - hostWindowLocation[0]).toFloat(),
                        (hostScreenLocation[1] - hostWindowLocation[1]).toFloat(),
                    )
                    popupScreenOrigin = it.localToScreen(Offset.Zero)
                }.semantics { paneTitle = title },
                contentAlignment = AbsoluteAlignment.TopLeft,
            ) {
                if (!open || stack.isEmpty()) return@Box
                val index = movedIndex ?: return@Box
                val selected = selectedItem ?: return@Box
                val parent = menuBounds ?: return@Box
                val origin = popupScreenOrigin?.takeIf { it.isFinite } ?: return@Box
                Box(Modifier.fillMaxSize().clickable(interactionSource = null, indication = null) { close() })
                panels.forEachIndexed { panelDepth, activePanel ->
                    val entry = descendantPath.getOrNull(panelDepth - 1)
                    key(entry) {
                        val bounds = entry?.source ?: requireNotNull(selectedBounds)
                        val source = entry?.source ?: requireNotNull(visibleSource)
                        val opened = childExpanded && entry?.expanded != false
                        if (entry != null) {
                            LaunchedEffect(opened) {
                                entry.geometry.animateTo(if (opened) 1f else 0f, if (opened) SubmenuOpenGeometry else SubmenuCloseGeometry)
                            }
                            LaunchedEffect(opened) {
                                entry.appearance.animateTo(if (opened) 1f else 0f, if (opened) SubmenuOpenAppearance else SubmenuCloseAppearance)
                            }
                            if (!opened) {
                                LaunchedEffect(entry) {
                                    snapshotFlow { entry.geometry.value == 0f && entry.appearance.value == 0f }.first { it }
                                    if (descendantPath.lastOrNull() === entry) descendantPath = descendantPath.dropLast(1)
                                }
                            }
                        }
                        val p = entry?.geometry?.value ?: geometry
                        val revealProgress = p.coerceIn(0f, 1f)
                        val reachedFront = panelDepth == panels.lastIndex
                        val childItemsInteractive = reachedFront && opened && p > 0.95f
                        val nextEntry = descendantPath.getOrNull(panelDepth)
                        val selectedRowHeight = itemHeights[index]
                        val headingHeight = if (panelDepth == 0) selectedRowHeight else
                            menuItemHeight(itemHeight, activePanel.title, activePanel.subtitle)
                        val appearanceProgress = (entry?.appearance?.value ?: appearance).coerceIn(0f, 1f)
                        val onePixel = with(density) { 1.toDp() }
                        val childRows = activePanel.children
                        val childColumns = menuItemColumns(childRows, activePanel)
                        val separatorInset = if (childColumns.checks) MenuItemHorizontalInset else 12.dp
                        val layer = stack[panelDepth + 1]
                        val top = with(density) { (layer.bounds.top - origin.y).toDp() }
                        val left = with(density) { (layer.bounds.left - origin.x).toDp() }
                        val targetWidth = with(density) { parent.width.toDp() }
                        val surfaceOutset = 10.dp * (1f - maxOf(revealProgress, appearanceProgress))
                        val headerOffset = with(density) { (bounds.top - source.top).toDp() } * (1f - revealProgress)
                        CompositionLocalProvider(
                            LocalMenuItemColumns provides childColumns,
                            LocalMenuSurfaceReveal provides MenuSurfaceReveal(
                                progress = revealProgress,
                                cornerRadius = 32.dp,
                                contentWidth = (targetWidth - 20.dp).coerceAtLeast(onePixel),
                                surfaceOutset = surfaceOutset,
                                headingHeight = headingHeight,
                                headingOffset = headerOffset,
                            ),
                        ) {
                            GlasmioContextMenu(
                                visible = true,
                                modifier = Modifier.absoluteOffset(left, top).graphicsLayer {
                                    alpha = menuAlpha()
                                    transformOrigin = menuScale.origin
                                    // Compose lays out whole pixels. Keep the animated frame and
                                    // its fixed edge at their subpixel positions.
                                    val x = layer.bounds.left - origin.x
                                    val y = layer.bounds.top - origin.y
                                    translationX = x - x.roundToInt() +
                                        (layer.bounds.width - size.width) * transformOrigin.pivotFractionX
                                    translationY = y - y.roundToInt() +
                                        (layer.bounds.height - size.height) * transformOrigin.pivotFractionY
                                    scaleX = layer.scale * layer.bounds.width / size.width.coerceAtLeast(1f)
                                    scaleY = layer.scale * layer.bounds.height / size.height.coerceAtLeast(1f)
                                }
                                    .then(if (reachedFront) Modifier else Modifier.semantics { hideFromAccessibility() }),
                                backdrop = backdrop,
                                exportChildBackdrop = false,
                                compact = true,
                                menuWidth = with(density) { layer.bounds.width.toDp() },
                                heightOverride = with(density) { layer.bounds.height.toDp() },
                                shadowAlpha = appearanceProgress,
                                highlightAlpha = appearanceProgress,
                                itemCount = childRows.size + 1,
                            ) { childBackdrop ->
                                CompositionLocalProvider(
                                    LocalIosPopupMenuInteractive provides (
                                        LocalIosPopupMenuInteractive.current && childItemsInteractive
                                    ),
                                    LocalMenuItemDragSelectionEnabled provides childItemsInteractive,
                                    LocalMenuItemAutoNavigationDelayMillis provides SubmenuNavigationDelayMillis,
                                ) {
                                    if (panelDepth == 0) {
                                        val row = CascadingRow(
                                            item = selected,
                                            titleStyle = menuLabelStyle(triggerTitleStyle, selectedTitleWeight, appearanceProgress),
                                            height = selectedRowHeight,
                                            backdrop = childBackdrop,
                                            iconTint = if (selected.destructive) colors.destructive else if (useAccentIcons) colors.accent else colors.content,
                                            disclosureDescription = if (childExpanded) expandedDescription else collapsedDescription,
                                            onClick = ::navigateUp,
                                            modifier = Modifier
                                                .wrapContentHeight(align = Alignment.Top, unbounded = true)
                                                .offset(y = headerOffset)
                                                .onPlaced { childHeadingPlaced = true },
                                            progress = appearanceProgress,
                                        )
                                        requireNotNull(submenuTriggers[index])(row)
                                    } else {
                                        val headingWeight = rememberMenuLabelWeight(activePanel.title, triggerTitleStyle)
                                        val row = CascadingRow(
                                            item = activePanel,
                                            titleStyle = menuLabelStyle(triggerTitleStyle, headingWeight, appearanceProgress),
                                            height = headingHeight,
                                            backdrop = childBackdrop,
                                            iconTint = if (activePanel.destructive) colors.destructive else if (useAccentIcons) colors.accent else colors.content,
                                            disclosureDescription = if (opened) expandedDescription else collapsedDescription,
                                            onClick = ::navigateUp,
                                            progress = appearanceProgress,
                                        )
                                        CascadingMenuRow(row)
                                    }
                                }
                                val childScroll = rememberScrollState()
                                Column(
                                    Modifier.weight(1f)
                                        .graphicsLayer {
                                            val childAppearance = nextEntry?.appearance?.value?.coerceIn(0f, 1f) ?: 0f
                                            alpha = appearanceProgress * (1f - childAppearance * 0.5f)
                                        }
                                        .verticalScroll(childScroll, enabled = childItemsInteractive && childScroll.maxValue > 0),
                                ) {
                                    GlasmioMenuSeparator(height = separatorHeight, horizontalInset = separatorInset)
                                    CompositionLocalProvider(
                                        LocalIosPopupMenuInteractive provides (
                                            LocalIosPopupMenuInteractive.current && childItemsInteractive
                                        ),
                                        LocalMenuItemDragSelectionEnabled provides childItemsInteractive,
                                    ) {
                                        childRows.forEachIndexed row@{ childIndex, item ->
                                            if (item.separatorBefore) {
                                                GlasmioMenuSeparator(height = separatorHeight, horizontalInset = separatorInset)
                                            }
                                            val rowHeight = menuItemHeight(itemHeight, item.title, item.subtitle)
                                            if (nextEntry?.indexIn(childRows) == childIndex) {
                                                Spacer(Modifier.height(rowHeight))
                                                return@row
                                            }
                                            val opensSubmenu = item.children.isNotEmpty()
                                            val rowCoordinates = remember(item) { arrayOfNulls<LayoutCoordinates>(1) }
                                            CompositionLocalProvider(
                                                LocalMenuItemAutoNavigationDelayMillis provides
                                                    SubmenuNavigationDelayMillis.takeIf { opensSubmenu },
                                            ) {
                                                val row = CascadingRow(
                                                    item = item,
                                                    titleStyle = MenuLabelStyle(itemTitleStyle),
                                                    height = rowHeight,
                                                    backdrop = childBackdrop,
                                                    iconTint = if (item.destructive) colors.destructive else if (useAccentIcons) colors.accent else colors.content,
                                                    disclosureDescription = collapsedDescription.takeIf { opensSubmenu },
                                                    modifier = if (opensSubmenu) Modifier.onGloballyPositioned { rowCoordinates[0] = it } else Modifier,
                                                    onClick = {
                                                        if (opensSubmenu) {
                                                            if (descendantPath.size != panelDepth || !childExpanded) return@CascadingRow
                                                            val coordinates = rowCoordinates[0]?.takeIf { it.isAttached }
                                                            if (coordinates != null) {
                                                                val start = coordinates.localToScreen(Offset.Zero)
                                                                val size = coordinates.size
                                                                if (start.isFinite && size.width > 0 && size.height > 0) {
                                                                    descendantPath += OpenSubmenu(
                                                                        item,
                                                                        childRows.count { it.title == item.title } == 1,
                                                                        Rect(start - layer.bounds.topLeft, Size(size.width.toFloat(), size.height.toFloat())),
                                                                    )
                                                                }
                                                            }
                                                        } else close(item.onClick)
                                                    },
                                                )
                                                CascadingMenuRow(row)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        anchor = { Spacer(Modifier.size(1.dp)) },
    ) { childBackdrop, _ ->
        val parentInteractive = LocalIosPopupMenuInteractive.current && selectedIndex == null
        Column(Modifier.fillMaxSize().verticalScroll(menuScroll, enabled = parentInteractive && menuScroll.maxValue > 0)) {
            if (headerContent != null) {
                Column(Modifier.graphicsLayer {
                    alpha = parentContentAlpha()
                }.then(if (selectedIndex != null) Modifier.semantics { hideFromAccessibility() } else Modifier)) {
                    headerContent { action -> if (parentInteractive) close(action) }
                }
            } else if (headerActions.isNotEmpty()) {
                Column(Modifier.graphicsLayer {
                    alpha = parentContentAlpha()
                }.then(if (selectedIndex != null) Modifier.semantics { hideFromAccessibility() } else Modifier)) {
                    Row(Modifier.fillMaxWidth().height(with(density) { headerActionHeightPx.toDp() })) {
                        headerActions.forEach { action ->
                            MenuHeaderAction(
                                action = action,
                                labelStyle = headerLabelStyle,
                                iconTint = if (action.destructive) colors.destructive else if (useAccentIcons) colors.accent else colors.content,
                                enabled = action.enabled && parentInteractive,
                                modifier = Modifier.weight(1f),
                                onClick = { close(action.onClick) },
                            )
                        }
                    }
                    GlasmioMenuSeparator(height = separatorHeight)
                }
            }
            items.forEachIndexed { index, item ->
                if (item.separatorBefore) {
                    GlasmioMenuSeparator(Modifier.graphicsLayer {
                        alpha = parentContentAlpha()
                    }, height = separatorHeight)
                }
                val trigger = submenuTriggers[index]
                val rowHeight = itemHeights[index]
                val iconTint = if (item.destructive) colors.destructive else if (useAccentIcons) colors.accent else colors.content
                val rowModifier = Modifier.graphicsLayer { alpha = parentContentAlpha() }
                    .then(if (selectedIndex != null) Modifier.semantics { hideFromAccessibility() } else Modifier)
                if (open && movedIndex == index) {
                    // Keep the original list geometry while the only copy of this row moves to the overlay.
                    Spacer(Modifier.height(rowHeight))
                } else CompositionLocalProvider(
                    LocalMenuItemColumns provides columns,
                    LocalIosPopupMenuInteractive provides parentInteractive,
                    LocalMenuItemAutoNavigationDelayMillis provides SubmenuNavigationDelayMillis.takeIf { trigger != null },
                ) {
                    val row = CascadingRow(
                        item = item,
                        titleStyle = MenuLabelStyle(if (trigger == null) itemTitleStyle else triggerTitleStyle),
                        height = rowHeight,
                        backdrop = childBackdrop,
                        iconTint = iconTint,
                        disclosureDescription = collapsedDescription.takeIf { trigger != null },
                        modifier = rowModifier,
                        onClick = {
                            if (trigger == null) close(item.onClick)
                            else if (menuBounds != null) {
                                submenu = OpenSubmenu(item, titleCounts[item.title] == 1)
                                descendantPath = emptyList()
                                childExpanded = true
                            }
                        },
                    )
                    if (trigger == null) CascadingMenuRow(row) else trigger(row)
                }
            }
        }
    }

}

@Composable
private fun CascadingMenuRow(row: CascadingRow) {
    CompositionLocalProvider(
        LocalMenuItemTitleStyle provides row.titleStyle,
        LocalMenuItemLongPressEnabled provides (row.disclosureDescription != null),
        LocalSfIconVariableWeight provides row.disclosureDescription?.let { submenuWeight(row.progress) },
    ) {
        GlasmioMenuItem(
            title = row.item.title,
            onClick = row.onClick,
            checked = row.item.checked,
            modifier = row.modifier,
            systemName = row.item.systemName,
            destructive = row.item.destructive,
            backdrop = row.backdrop,
            enabled = row.item.enabled,
            iconTint = row.iconTint,
            subtitle = row.item.subtitle,
            rowHeight = row.height,
            icon = row.item.icon,
            trailing = row.disclosureDescription?.let { description -> { MenuChevron(90f * row.progress, description) } },
        )
    }
}

private fun submenuWeight(progress: Float): Float =
    lerp(FontWeight.Normal.weight.toFloat(), SubmenuExpandedLabelWeight, progress)

@Composable
private fun rememberMenuLabelWeight(title: String, style: TextStyle): MenuVariableWeight? {
    val resolver = LocalFontFamilyResolver.current
    val fontStyle = style.fontStyle ?: FontStyle.Normal
    val synthesis = style.fontSynthesis ?: FontSynthesis.All
    val density = LocalDensity.current
    val regular = resolver.resolve(style.fontFamily, FontWeight.Normal, fontStyle, synthesis).value as Typeface
    val hostFont = (style.fontFamily as? FontListFontFamily)?.firstOrNull {
        it.weight == FontWeight.Normal && it.style == fontStyle
    } as? AndroidFont
    return remember(title, regular, hostFont, density) {
        // Shaping can omit the axes that were already baked into a host font.
        val declaredAxes = hostFont?.variationSettings?.settings.orEmpty().map {
            FontVariationAxis(it.axisName, it.toVariationValue(density))
        }
        regular.menuWeightVariation(title, declaredAxes)
    }
}

@Composable
private fun menuLabelStyle(style: TextStyle, variation: MenuVariableWeight?, progress: Float): MenuLabelStyle {
    val family = remember(variation, progress) { if (progress == 0f) null else variation?.familyAt(progress) }
    return if (family != null) {
        // The loaded face carries the exact weight, independently of Compose's font matching.
        MenuLabelStyle(style.copy(fontFamily = family))
    } else {
        // Keep the regular glyphs and their layout on devices with discrete font weights.
        val weightChange = submenuWeight(progress) - FontWeight.Normal.weight
        MenuLabelStyle(style, strokeEm = 0.014f * (weightChange / 100f))
    }
}

private class MenuVariableWeight(
    private val expandedFamily: FontFamily,
    private val typefaceAt: (Float) -> Typeface?,
) {
    fun familyAt(progress: Float): FontFamily? = if (progress == 1f) expandedFamily else {
        typefaceAt(submenuWeight(progress))?.let { FontFamily(it) }
    }
}

private fun Typeface.menuWeightVariation(title: String, declaredAxes: List<FontVariationAxis>): MenuVariableWeight? {
    if (title.isBlank()) return null
    val glyphs = shapeMenuTitle(title)
    if (glyphs.glyphCount() == 0) return null

    val appliedAxes = glyphs.getFont(0).axes.orEmpty().asList()
    val axes = (declaredAxes + appliedAxes).associateBy { it.tag }.values.filter { it.tag != "wght" }
    val start = FontWeight.Normal.weight.toFloat()
    val end = SubmenuExpandedLabelWeight
    val typefaceAt: (Float) -> Typeface? = { weight -> withMenuAxes(axes + FontVariationAxis("wght", weight)) }
    val initial = typefaceAt(start)?.shapeMenuTitle(title) ?: return null
    // A variation can reset an unreported optical or width axis even when it requests 400.
    if (!glyphs.matchesLayout(initial)) return null
    val midpoint = lerp(start, end, 0.5f)
    val expanded = typefaceAt(end) ?: return null
    if (!expanded.shapesAtWeight(title, axes, end) || typefaceAt(midpoint)?.shapesAtWeight(title, axes, midpoint) != true) {
        return null
    }
    return MenuVariableWeight(FontFamily(expanded), typefaceAt)
}

private fun PositionedGlyphs.matchesLayout(other: PositionedGlyphs): Boolean {
    if (glyphCount() != other.glyphCount() || abs(advance - other.advance) >= 0.01f) return false
    return (0 until glyphCount()).all { index ->
        getGlyphId(index) == other.getGlyphId(index) &&
            abs(getGlyphX(index) - other.getGlyphX(index)) < 0.01f &&
            abs(getGlyphY(index) - other.getGlyphY(index)) < 0.01f
    }
}

private fun Typeface.withMenuAxes(axes: List<FontVariationAxis>): Typeface? {
    val paint = Paint().apply { typeface = this@withMenuAxes }
    return if (paint.setFontVariationSettings(axes.joinToString(","))) paint.typeface else null
}

private fun Typeface.shapesAtWeight(title: String, axes: List<FontVariationAxis>, weight: Float): Boolean {
    val glyphs = shapeMenuTitle(title)
    if (glyphs.glyphCount() == 0) return false
    val actual = glyphs.getFont(0).axes.orEmpty().associate { it.tag to it.styleValue }
    return abs((actual["wght"] ?: return false) - weight) < 0.01f && axes.all { axis ->
        actual[axis.tag]?.let { abs(it - axis.styleValue) < 0.01f } == true
    }
}

private fun Typeface.shapeMenuTitle(title: String): PositionedGlyphs {
    val paint = Paint(Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).apply {
        typeface = this@shapeMenuTitle
        textSize = 64f
    }
    return TextRunShaper.shapeTextRun(title, 0, title.length, 0, title.length, 0f, 0f, false, paint)
}

internal val MenuSeparatorHeight = 20.dp

/** Separates groups of rows within a glass menu. */
@Composable
fun GlasmioMenuSeparator(
    modifier: Modifier = Modifier,
    height: Dp = MenuSeparatorHeight,
    horizontalInset: Dp = MenuItemHorizontalInset,
) {
    val color = LocalGlassColors.current.content.copy(alpha = 0.16f)
    Box(modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) {
        HorizontalDivider(
            Modifier.padding(horizontal = horizontalInset).graphicsLayer {
                blendMode = BlendMode.Luminosity
                compositingStrategy = CompositingStrategy.Offscreen
            },
            thickness = 0.5.dp,
            color = color,
        )
    }
}

@Composable
private fun MenuChevron(rotation: Float, state: String) {
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    Box(
        Modifier.size(width = 14.dp, height = 22.dp)
            .semantics { stateDescription = state }
            .graphicsLayer { rotationZ = rotation * direction },
        contentAlignment = Alignment.Center,
    ) {
        ListDisclosureChevron(LocalGlassColors.current.content, fontSize = 15.sp)
    }
}

/** The active shape is inset from the 34dp menu radius by its 10dp content padding. */
@Composable
private fun MenuHeaderAction(
    action: GlasmioCascadingMenuItem,
    labelStyle: MenuLabelStyle,
    iconTint: Color,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = LocalGlassColors.current
    val highlight = rememberMenuItemHighlight()
    val shape = ContinuousRoundedRectangle(34.dp - 10.dp)
    Column(
        modifier.fillMaxHeight().clip(SkiaConvexShape(shape)).menuSelection(action.checked)
            .menuDragTarget(enabled && LocalIosPopupMenuInteractive.current, onClick, shape) {
                highlight.pressProgress
            }
            .then(if (enabled) Modifier.clickable(
                interactionSource = null, indication = null, role = Role.Button, onClick = onClick,
            ).then(highlight.gestureModifier) else Modifier)
            .padding(vertical = HeaderActionVerticalPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        if (action.icon != null) {
            Box(
                Modifier.size(MenuItemIconSize).clearAndSetSemantics {},
                contentAlignment = Alignment.Center,
            ) {
                action.icon.invoke()
            }
        } else {
            action.systemName?.let { SfIcon(it, null, size = MenuItemIconSize, tint = iconTint) }
        }
        if (action.icon != null || action.systemName != null) Spacer(Modifier.height(HeaderActionIconSpacing))
        Box(Modifier.padding(horizontal = HeaderActionLabelPadding)) {
            MenuActionLabel(action.checked) {
                MenuLabel(action.title, style = labelStyle, color = colors.content)
            }
        }
    }
}

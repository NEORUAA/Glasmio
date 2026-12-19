package io.github.neoruaa.glasmio.ui

import io.github.neoruaa.glasmio.core.*
import io.github.neoruaa.glasmio.glass.*
import io.github.neoruaa.glasmio.icons.*

import androidx.annotation.RestrictTo
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onClick
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import com.kyant.shapes.Capsule
import com.kyant.capsule.ContinuousRoundedRectangle
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp

@Composable
fun GlasmioSectionIndex(
    sections: List<String>,
    onSectionSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (sections.isEmpty()) return
    val currentSelect by rememberUpdatedState(onSectionSelected)
    val accent = LocalGlassColors.current.accent
    BoxWithConstraints(modifier.width(15.dp)) {
        // The compact phone branch adds 6 pt to the roughly 8 pt capital height.
        val pitch = 14.dp
        val capacity = (maxHeight / pitch).toInt().coerceIn(1, sections.size)
        val compressed = capacity < sections.size
        val visibleCount = if (compressed && capacity > 2 && capacity % 2 == 0) capacity - 1 else capacity
        Box(
            Modifier.fillMaxWidth().height(minOf(maxHeight, pitch * visibleCount))
                .pointerInput(sections) {
                    awaitEachGesture {
                        var previous = -1
                        fun select(change: androidx.compose.ui.input.pointer.PointerInputChange) {
                            val index = (change.position.y * sections.size / size.height.coerceAtLeast(1))
                                .toInt().coerceIn(sections.indices)
                            if (index != previous) {
                                previous = index
                                currentSelect(index)
                            }
                            change.consume()
                        }
                        val down = awaitFirstDown()
                        select(down)
                        drag(down.id) { select(it) }
                    }
                },
        ) {
            Column(Modifier.matchParentSize().clearAndSetSemantics {}) {
                repeat(visibleCount) { i ->
                    val section = (i * sections.lastIndex.toFloat() / (visibleCount - 1).coerceAtLeast(1)).roundToInt()
                    val label = if (compressed && visibleCount > 2 && i % 2 == 1) "•" else sections[section]
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(label, color = accent, fontSize = 11.sp, lineHeight = 12.sp,
                            fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
            Column(Modifier.matchParentSize()) {
                sections.forEachIndexed { index, label ->
                    Box(Modifier.weight(1f).fillMaxWidth().semantics {
                        contentDescription = label
                        onClick {
                            currentSelect(index)
                            true
                        }
                    })
                }
            }
        }
    }
}

private val GroupedListRadius = 26.dp
private val RegularListRowHeight = 52.dp
private val GroupedListShape = ContinuousRoundedRectangle(GroupedListRadius)
internal val LocalGroupedListCoordinates = staticCompositionLocalOf<State<LayoutCoordinates?>?> { null }

private val OptionRowIconSize = 24.dp
internal val LocalOptionTrailing = staticCompositionLocalOf { false }
internal val LocalOptionRowContentAlpha = staticCompositionLocalOf { 1f }

/** Shared leading, label and trailing layout for list and preference rows. */
@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
@Composable
fun GlasmioOptionRow(
    modifier: Modifier,
    bodySizing: Modifier,
    contentAlpha: Float,
    showTopSeparator: Boolean,
    leading: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    bodyVerticalPadding: Dp = 0.dp,
    labelVerticalPadding: Dp = 0.dp,
    labels: @Composable () -> Unit,
    trailing: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier.padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            Box(Modifier.alpha(contentAlpha)) { leading() }
            Spacer(Modifier.width(8.dp))
        }
        if (icon != null) {
            Box(
                Modifier.alpha(contentAlpha)
                    .width(OptionRowIconSize),
                contentAlignment = Alignment.Center,
            ) { icon() }
            Spacer(Modifier.width(16.dp))
        }
        Row(
            Modifier.weight(1f)
                .then(bodySizing)
                .glasmioGroupedListSeparator(LocalGlassColors.current.separator, visible = showTopSeparator)
                .graphicsLayer { alpha = contentAlpha; compositingStrategy = CompositingStrategy.ModulateAlpha }
                .padding(vertical = bodyVerticalPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                Modifier.weight(1f).padding(vertical = labelVerticalPadding),
                verticalArrangement = Arrangement.Center,
            ) {
                labels()
            }
            CompositionLocalProvider(
                LocalOptionTrailing provides true,
                LocalOptionRowContentAlpha provides contentAlpha,
                LocalOptionTrailingIconInset provides 2.dp,
            ) { trailing() }
        }
    }
}

/** Clips the group's measured bounds once. Paint its children with the no-argument row background. */
fun Modifier.glasmioGroupedListClip(): Modifier = clip(SkiaConvexShape(GroupedListShape))

/** Paints a row inside a parent that owns the grouped clip. */
@Composable
fun Modifier.glasmioGroupedListRowBackground(): Modifier = groupedListMaterial(RectangleShape)

/**
 * Paints a single row or a virtual group of regular rows (at least 52dp each).
 * Use the measured slice overload for compact or variable-height layouts.
 */
@Composable
fun Modifier.glasmioGroupedListRowBackground(first: Boolean, last: Boolean): Modifier =
    glasmioGroupedListBackground(
        when {
            first && last -> GroupedListShape
            first -> FirstRegularGroupRow
            last -> LastRegularGroupRow
            else -> RectangleShape
        }
    )

/**
 * Paints a full-width virtual row from its actual group outline. [groupHeight] is the laid-out
 * height of the entire group, and [rowTop] is the row's origin relative to the group, before scrolling.
 */
@Composable
fun Modifier.glasmioGroupedListRowBackground(groupHeight: Dp, rowTop: Dp): Modifier {
    require(groupHeight.value.isFinite() && rowTop.value.isFinite() && rowTop >= 0.dp && rowTop <= groupHeight)
    return glasmioGroupedListBackground(remember(groupHeight, rowTop) { GroupedListSlice(groupHeight, rowTop) })
}

// Keep the edge profile fully extended in the synthetic outline for virtual rows.
private val FirstRegularGroupRow = GroupedListSlice(height = null, top = 0.dp)
private val LastRegularGroupRow = GroupedListSlice(height = null, top = null)

private class GroupedListSlice(private val height: Dp?, private val top: Dp?) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        val groupHeight = height?.roundToPx()?.toFloat() ?: maxOf(
            (GroupedListRadius * 4).toPx(), size.height + RegularListRowHeight.toPx(),
        )
        val rowTop = top?.roundToPx()?.toFloat() ?: (groupHeight - size.height)
        if (size.width <= 0f || size.height <= 0f || rowTop >= groupHeight) return@with Outline.Rectangle(Rect.Zero)
        val rowBounds = Rect(0f, 0f, size.width, size.height)
        val cornerExtent = GroupedListRadius.toPx() * 2f
        if (rowTop >= cornerExtent && groupHeight - rowTop - size.height >= cornerExtent) {
            return@with Outline.Rectangle(rowBounds)
        }
        val outline = GroupedListShape.createOutline(Size(size.width, groupHeight), layoutDirection, density)
        if (rowTop == 0f && size.height == groupHeight) return@with outline
        val group = Path().apply {
            addOutline(outline)
            translate(Offset(0f, -rowTop))
        }
        // Keep the original curve segments for HWUI. Intersecting the path with each row
        // creates different segments and changes edge coverage on compact groups.
        Outline.Generic(group)
    }
}

/** Suppress only a separator placed on the framed group's actual top edge. */
@Composable
fun Modifier.glasmioGroupedListSeparator(
    color: Color,
    visible: Boolean = true,
    horizontalInset: Dp = 0.dp,
): Modifier {
    if (!visible) return this
    val group = LocalGroupedListCoordinates.current
    val inSheet = LocalIosSheetMaterialContext.current != null
    var coordinates by remember(group) { mutableStateOf<LayoutCoordinates?>(null) }
    var atTopEdgeState by remember(group) { mutableStateOf<Boolean?>(null) }
    return this
        .then(if (group != null) Modifier.onGloballyPositioned {
            coordinates = it
            val owner = group.value
            atTopEdgeState = if (owner != null && owner.isAttached && it.isAttached &&
                owner.findRootCoordinates() === it.findRootCoordinates()
            ) {
                kotlin.math.abs(owner.localPositionOf(it, Offset.Zero).y) < 0.5f
            } else {
                null
            }
        } else Modifier)
        .drawBehind {
            val atTopEdge = atTopEdgeState ?: run {
                val owner = group?.value
                val row = coordinates
                owner != null && row != null && owner.isAttached && row.isAttached &&
                    owner.findRootCoordinates() === row.findRootCoordinates() &&
                    kotlin.math.abs(owner.localPositionOf(row, Offset.Zero).y) < 0.5f
            }
            if (!atTopEdge) {
                val inset = horizontalInset.toPx()
                // Framed groups own the shared row boundary. A virtual row clips its own
                // surface, so its entire separator must stay inside that row's bounds.
                val y = if (inSheet) (if (group == null) 0.5 else -0.5).dp.toPx() else 0f
                drawLine(color, Offset(inset, y), Offset(size.width - inset, y), 1.dp.toPx())
            }
        }
}

/** The same grouped-cell material for virtualized rows that own their first/last corner shape. */
@Composable
fun Modifier.glasmioGroupedListBackground(
    shape: Shape = GroupedListShape,
): Modifier {
    val row = if (shape is GroupedListSlice) drawWithContent {
        clipRect { this@drawWithContent.drawContent() }
    } else this
    // Virtual slices and plain rows are short-lived per-row clips; only whole groups get a retained layer.
    // A sheet cell samples the moving sheet, so its layer would re-render every frame: clip directly.
    val retained = shape === GroupedListShape && LocalIosSheetMaterialContext.current == null
    val clipped = if (retained) row.clipShapeInLayer(shape) else row.clip(shape)
    return clipped.groupedListMaterial(shape)
}

@Composable
private fun Modifier.groupedListMaterial(shape: Shape): Modifier {
    val colors = LocalGlassColors.current
    val sheetMaterial = LocalIosSheetMaterialContext.current
    val sheetBackdrop = LocalIosSheetBackdrop.current
    if (sheetMaterial != null) return sheetCellBackground(sheetMaterial, sheetBackdrop, shape)
    val fill = colors.elevatedBackground.copy(alpha = LocalGroupedListBackgroundAlpha.current.coerceIn(0f, 1f))
    return background(fill).controlLensCardBackground(shape, fill)
}

/** Figma node 781:15374 grouped-list container. Use ordinary rows inside for GPU efficiency. */
@Composable
fun GlasmioGroupedList(
    modifier: Modifier = Modifier,
    // Disable the frame when the parent or rows provide the grouped-cell background.
    framed: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalGlassColors.current
    val shape = GroupedListShape
    val groupCoordinates = remember { mutableStateOf<LayoutCoordinates?>(null) }
    val swipeActionsState = rememberGlasmioSwipeActionsState()
    val sheetGroup = framed && LocalIosSheetMaterialContext.current != null && !LocalMergedGlassCards.current
    Column(
        (if (sheetGroup) modifier.sheetCardGroup() else modifier)
            .fillMaxWidth()
            .then(
                if (framed) {
                    Modifier
                        .glasmioGroupedListBackground(shape)
                        .onGloballyPositioned { groupCoordinates.value = it }
                } else {
                    Modifier
                },
            )
            // Rows own their horizontal insets. This avoids the accidental double inset
            // produced by secondary-page cards while preserving the Settings geometry.
            .padding(horizontal = 0.dp),
    ) {
        CompositionLocalProvider(
            LocalGroupedListCoordinates provides if (framed) groupCoordinates else null,
            LocalGroupedListSwipeActions provides swipeActionsState,
            LocalMergedGlassCards provides true,
            LocalGroupedListIconColor provides colors.accent,
            LocalContentColor provides colors.content,
        ) { content() }
    }
}

/** Renders a grouped-row label with native sheet text vibrancy when hosted inside a sheet. */
@Composable
fun GlasmioListRowText(
    text: String,
    modifier: Modifier = Modifier,
    secondary: Boolean = false,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
    maxLines: Int = 1,
) {
    val colors = LocalGlassColors.current
    val resolvedColor = when {
        color != Color.Unspecified -> color
        secondary -> colors.secondaryContent
        else -> colors.content
    }
    IosSheetText(
        text = text,
        modifier = modifier,
        style = if (secondary) IosTypography.subheadline else IosTypography.body,
        color = resolvedColor,
        role = if (secondary) IosSheetTextRole.Secondary else IosSheetTextRole.Primary,
        useMaterial = color == Color.Unspecified,
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** A 52dp regular row or a 68dp minimum subtitle row that grows with its description. */
@Composable
fun GlasmioListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    detail: String? = null,
    systemName: String? = null,
    leading: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    showTopSeparator: Boolean = true,
    enabled: Boolean = true,
    showDisclosure: Boolean = onClick != null && trailing == null,
    titleColor: Color = Color.Unspecified,
    titleAlignment: TextAlign = TextAlign.Start,
) {
    val colors = LocalGlassColors.current
    val subtitleContent: (@Composable () -> Unit)? = subtitle?.let { text ->
        @Composable {
            IosSheetText(
                text,
                modifier = if (showDisclosure || detail != null || trailing != null) Modifier.padding(end = 8.dp) else Modifier,
                style = IosTypography.subheadline,
                color = colors.secondaryContent,
                role = IosSheetTextRole.Secondary,
            )
        }
    }
    GlasmioListRow(
        titleContent = {
            IosSheetText(
                title,
                modifier = Modifier.fillMaxWidth(),
                style = IosTypography.body,
                color = if (titleColor == Color.Unspecified) colors.content else titleColor,
                useMaterial = titleColor == Color.Unspecified,
                textAlign = titleAlignment,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        modifier = modifier,
        subtitleContent = subtitleContent,
        detail = detail,
        systemName = systemName,
        leading = leading,
        onClick = onClick,
        trailing = trailing,
        showTopSeparator = showTopSeparator,
        enabled = enabled,
        showDisclosure = showDisclosure,
    )
}

/** A standard option label followed by a full-width adjustment inside the row. */
@Composable
fun GlasmioListRow(
    title: String,
    adjustment: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    systemName: String? = null,
    enabled: Boolean = true,
    showTopSeparator: Boolean = true,
    detail: String? = null,
) {
    val colors = LocalGlassColors.current
    Box(modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth()) {
            GlasmioOptionRow(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                bodySizing = Modifier,
                contentAlpha = if (enabled) 1f else 0.4f,
                showTopSeparator = false,
                icon = systemName?.let { name ->
                    { SfIcon(name, contentDescription = null, size = OptionRowIconSize, tint = colors.accent) }
                },
                labels = {
                    GlasmioListRowText(title)
                    subtitle?.let {
                        IosSheetText(it, style = IosTypography.subheadline, color = colors.secondaryContent,
                            role = IosSheetTextRole.Secondary)
                    }
                },
                trailing = {
                    detail?.let {
                        IosSheetText(
                            it,
                            modifier = Modifier.padding(start = 12.dp),
                            style = IosTypography.subheadline,
                            color = colors.secondaryContent,
                            role = IosSheetTextRole.Secondary,
                            maxLines = 1,
                        )
                    }
                },
            )
            Box(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 12.dp)) {
                adjustment()
            }
        }
        if (showTopSeparator) {
            Box(Modifier.matchParentSize()
                .padding(start = if (systemName == null) 20.dp else 60.dp, end = 20.dp)
                .glasmioGroupedListSeparator(colors.separator))
        }
    }
}

/** Uses custom labels within the regular grouped list row layout. */
@Composable
fun GlasmioListRow(
    titleContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    subtitleContent: (@Composable () -> Unit)? = null,
    detail: String? = null,
    systemName: String? = null,
    leading: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    showTopSeparator: Boolean = true,
    enabled: Boolean = true,
    showDisclosure: Boolean = onClick != null && trailing == null,
) {
    val colors = LocalGlassColors.current
    val icon: (@Composable () -> Unit)? = systemName?.let { name ->
        { SfIcon(name, contentDescription = null, size = OptionRowIconSize, tint = colors.accent) }
    }
    GlasmioOptionRow(
        modifier = modifier
            .fillMaxWidth()
            .then(if (subtitleContent == null) Modifier.height(RegularListRowHeight) else Modifier)
            .then(if (onClick != null) Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick) else Modifier),
        bodySizing = if (subtitleContent == null) Modifier.fillMaxHeight() else Modifier.heightIn(min = 68.dp),
        contentAlpha = if (enabled) 1f else 0.4f,
        showTopSeparator = showTopSeparator,
        leading = leading,
        icon = icon,
        labelVerticalPadding = if (subtitleContent == null) 0.dp else 12.dp,
        labels = {
            titleContent()
            subtitleContent?.invoke()
        },
        trailing = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                detail?.let {
                    IosSheetText(it, style = IosTypography.body, color = colors.secondaryContent,
                        role = IosSheetTextRole.Secondary, maxLines = 1)
                }
                trailing?.let { trailingContent ->
                    CompositionLocalProvider(
                        LocalGroupedListIconColor provides colors.content,
                        LocalContentColor provides colors.content,
                        LocalOptionTrailingIconInset provides if (showDisclosure) 0.dp else LocalOptionTrailingIconInset.current,
                        LocalOptionTrailing provides if (showDisclosure) false else LocalOptionTrailing.current,
                    ) { trailingContent() }
                }
                if (showDisclosure) {
                    Box(Modifier.padding(end = 2.dp).size(width = 8.dp, height = 22.dp),
                        contentAlignment = Alignment.Center) {
                        CompositionLocalProvider(LocalOptionTrailingIconInset provides 0.dp) {
                            ListDisclosureChevron(colors.tertiaryContent)
                        }
                    }
                }
            }
        },
    )
}

@Composable
internal fun ListDisclosureChevron(tint: Color, fontSize: TextUnit = 17.sp) {
    SfIcon(
        "chevron.forward",
        null,
        modifier = Modifier.requiredSize(22.dp),
        size = 22.dp,
        fontSize = fontSize,
        weight = FontWeight(590),
        mirrored = true,
        tint = tint,
        fontFeatureSettings = "'ss15' 1",
        fitGlyphToBounds = false,
    )
}

/** A card group label aligned with an iconless option row. */
@Composable
fun GlasmioCardTitle(title: String, modifier: Modifier = Modifier) {
    IosSheetText(
        title,
        modifier = modifier.fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp, bottom = 6.dp),
        style = IosTypography.body.copy(fontWeight = FontWeight(590)),
        color = LocalGlassColors.current.secondaryContent,
        role = IosSheetTextRole.Secondary,
    )
}

/** A section label using the standard card group title style. */
@Composable
fun GlasmioSectionTitle(title: String, modifier: Modifier = Modifier) {
    GlasmioCardTitle(title, modifier)
}

/** Explanatory text below a grouped card. */
@Composable
fun GlasmioGroupedTableFooter(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp),
        style = MaterialTheme.typography.bodySmall.copy(
            letterSpacing = GlasmioTheme.letterSpacing(0.4.sp),
            lineHeightStyle = LineHeightStyle.Default,
        ),
        color = if (LocalGlassColors.current.isDark) Color(0xB2EBEBF5) else Color(0x993C3C43),
    )
}

/** Figma 30:53802: the collapsed date/time accessory uses a flat 34dp capsule. */
@Composable
fun GlasmioListValuePill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = LocalGlassColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        Modifier.offset(x = if (LocalOptionTrailing.current) 2.dp else 0.dp).then(modifier)
            .height(34.dp)
            .background(if (pressed) colors.systemGray4 else colors.segmentedControlBackground, ConvexCapsule)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = IosTypography.body, color = colors.content.copy(alpha = if (enabled) 1f else 0.4f))
    }
}

/** Reveals independent actions beside an elevated row, over the surrounding surface. */
@Composable
fun GlasmioListSwipeActions(
    revealed: Boolean,
    onRevealedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    actionsAtStart: Boolean = false,
    actions: @Composable RowScope.() -> Unit,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    var actionWidth by remember { mutableIntStateOf(0) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val towardRight = actionsAtStart == (layoutDirection == LayoutDirection.Ltr)
    val sign = if (towardRight) 1f else -1f
    val distance = actionWidth + with(density) { 10.dp.toPx() }
    val target = if (revealed) sign * distance else 0f
    val offset by animateFloatAsState(
        targetValue = if (dragging) dragOffset else target,
        animationSpec = if (dragging) snap() else spring(stiffness = Spring.StiffnessMediumLow),
        label = "ListSwipeActions",
    )
    val hasVisibleOffset by remember { derivedStateOf { abs(offset) > 0.5f } }
    val visible = revealed || dragging || hasVisibleOffset
    val dragState = rememberDraggableState { delta ->
        dragOffset = (dragOffset + delta).coerceIn(
            if (towardRight) 0f else -distance,
            if (towardRight) distance else 0f,
        )
    }
    val rowBackground = LocalGlassColors.current.elevatedBackground
    val cardClip = if (LocalGroupedListCoordinates.current == null) Modifier.glasmioGroupedListClip()
    else Modifier.clipToBounds()
    Layout(
        modifier = modifier
            .swipeBackExcluded()
            .fillMaxWidth()
            .then(cardClip),
        content = {
            Row(
                modifier = Modifier
                    .onSizeChanged { actionWidth = it.width }
                    .padding(
                        start = if (actionsAtStart) 16.dp else 0.dp,
                        end = if (actionsAtStart) 0.dp else 16.dp,
                    )
                    .alpha(if (visible) 1f else 0f)
                    .then(if (visible) Modifier else Modifier.clearAndSetSemantics {}),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .absoluteOffset { IntOffset(offset.roundToInt(), 0) }
                    .clip(ConvexCapsule)
                    .background(rowBackground)
                    .controlLensBackground(Capsule()) { drawRect(rowBackground) }
                    .draggable(
                        state = dragState,
                        orientation = Orientation.Horizontal,
                        onDragStarted = {
                            dragOffset = offset
                            dragging = true
                        },
                        onDragStopped = {
                            onRevealedChange(abs(dragOffset) >= distance / 2f)
                            dragging = false
                        },
                    ),
                propagateMinConstraints = true,
            ) {
                content()
            }
        },
    ) { measurables, constraints ->
        val actionPlaceable = measurables[0].measure(constraints.copy(minWidth = 0, minHeight = 0))
        val rowPlaceable = measurables[1].measure(
            constraints.copy(minHeight = maxOf(constraints.minHeight, actionPlaceable.height)),
        )
        val width = constraints.constrainWidth(maxOf(actionPlaceable.width, rowPlaceable.width))
        val height = constraints.constrainHeight(maxOf(actionPlaceable.height, rowPlaceable.height))
        layout(width, height) {
            actionPlaceable.placeRelative(
                if (actionsAtStart) 0 else width - actionPlaceable.width,
                (height - actionPlaceable.height) / 2,
            )
            rowPlaceable.placeRelative(0, 0)
        }
    }
}

/** Apple's symbol-only, inline-label and tall external-caption variants. */
enum class GlasmioSwipeActionStyle { SymbolOnly, SymbolAndLabel, SymbolAndLabelTall }

/** Figma 550:50318: a 60×38 symbol capsule with its label outside, in a 60×68 slot. */
@Composable
fun GlasmioListSwipeAction(
    systemName: String,
    onClick: () -> Unit,
    containerColor: Color,
    modifier: Modifier = Modifier,
    label: String? = null,
    contentDescription: String? = label,
    style: GlasmioSwipeActionStyle = if (label == null) GlasmioSwipeActionStyle.SymbolOnly
        else GlasmioSwipeActionStyle.SymbolAndLabelTall,
) {
    val colors = LocalGlassColors.current
    val captionStyle = IosTypography.body.copy(
        fontSize = 13.sp,
        lineHeight = 15.sp,
        letterSpacing = GlasmioTheme.letterSpacing(0.sp),
        fontWeight = if (style == GlasmioSwipeActionStyle.SymbolAndLabelTall) FontWeight(510) else FontWeight.Normal,
    )
    val captionColor = if (colors.isDark) Color(0xFFEBEBF5).copy(alpha = 0.7f)
        else Color(0xFF3C3C43).copy(alpha = 0.6f)
    val descriptionModifier = if (contentDescription != null) Modifier.semantics {
        this.contentDescription = contentDescription
    } else Modifier
    val symbol: @Composable () -> Unit = {
        CompositionLocalProvider(LocalSfToolbarSymbols provides true) {
            SfIcon(
                systemName,
                contentDescription = null,
                modifier = Modifier.size(
                    width = if (style == GlasmioSwipeActionStyle.SymbolAndLabel) 15.dp else 44.dp,
                    height = 20.dp,
                ),
                size = 20.dp,
                fontSize = if (style == GlasmioSwipeActionStyle.SymbolAndLabel) 16.sp else 17.sp,
                weight = FontWeight.Normal,
                fontFeatureSettings = if (style == GlasmioSwipeActionStyle.SymbolAndLabel) "'ss15' 1" else "'ss16' 1",
                tint = Color.White,
            )
        }
    }
    if (style == GlasmioSwipeActionStyle.SymbolAndLabelTall) {
        Column(
            modifier.width(60.dp).height(68.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .then(descriptionModifier)
                .padding(top = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                Modifier.fillMaxWidth().height(38.dp).clip(ConvexCapsule).background(containerColor),
                contentAlignment = Alignment.Center,
            ) { symbol() }
            Text(
                text = label.orEmpty(),
                modifier = Modifier.fillMaxWidth(),
                style = captionStyle,
                color = captionColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    } else {
        Row(
            modifier.height(44.dp).width(if (style == GlasmioSwipeActionStyle.SymbolOnly) 60.dp else 84.dp)
                .clip(ConvexCapsule).background(containerColor)
                .clickable(role = Role.Button, onClick = onClick)
                .then(descriptionModifier)
                .padding(horizontal = if (style == GlasmioSwipeActionStyle.SymbolOnly) 8.dp else 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            symbol()
            if (style == GlasmioSwipeActionStyle.SymbolAndLabel) {
                Text(label.orEmpty(), style = captionStyle, color = Color.White, maxLines = 1)
            }
        }
    }
}

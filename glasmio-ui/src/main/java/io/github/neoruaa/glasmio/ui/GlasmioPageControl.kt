package io.github.neoruaa.glasmio.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.render.Backdrop
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.swipeBackExcluded
import kotlin.math.abs
import kotlin.math.roundToInt

enum class GlasmioPageControlBackgroundStyle { Automatic, Prominent, Minimal }

enum class GlasmioPageControlDirection { Natural, LeftToRight, RightToLeft, TopToBottom, BottomToTop }

private val PageControlTouchSize = 44.dp
private val PageControlPlateSize = 25.667.dp
private val PageControlIndicatorSize = 9.667.dp
private val PageControlIndicatorPitch = 17.667.dp
private val PageControlPlatePadding = 14.dp
private const val PageControlMaxVisibleIndicators = 10

private fun pageControlCapacity(axisLength: Dp, platePadding: Dp): Int {
    if (axisLength == Dp.Infinity) return PageControlMaxVisibleIndicators
    // Rounded layout pixels may be slightly smaller than the slot's dp dimensions.
    val available = axisLength + .5.dp - platePadding * 2 - PageControlIndicatorSize
    return ((available / PageControlIndicatorPitch).toInt() + 1).coerceIn(1, PageControlMaxVisibleIndicators)
}

private fun pageControlWindowStart(page: Int, numberOfPages: Int, visibleCount: Int): Int {
    val lastRegularSlot = maxOf(visibleCount / 2, visibleCount - 4)
    return (page - lastRegularSlot).coerceIn(0, numberOfPages - visibleCount)
}

/**
 * An adjustable indicator for a caller-owned [currentPage]. Page indices start at zero.
 * A tap moves one page toward the tapped side. Dragging scrubs through the pages when
 * [allowsContinuousInteraction] is true. Large collections display a window around the selection.
 * [pageDescription] receives a one-based page number and the total for localized accessibility.
 * Override [pageIndicatorTintColor] and [currentPageIndicatorTintColor] when placing the
 * indicators over imagery.
 */
@Composable
fun GlasmioPageControl(
    numberOfPages: Int,
    currentPage: Int,
    onPageChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    hidesForSinglePage: Boolean = false,
    allowsContinuousInteraction: Boolean = true,
    backgroundStyle: GlasmioPageControlBackgroundStyle = GlasmioPageControlBackgroundStyle.Automatic,
    direction: GlasmioPageControlDirection = GlasmioPageControlDirection.Natural,
    enabled: Boolean = true,
    pageIndicatorTintColor: Color = Color.Unspecified,
    currentPageIndicatorTintColor: Color = Color.Unspecified,
    preferredIndicatorImage: Painter? = null,
    preferredCurrentPageIndicatorImage: Painter? = null,
    indicatorImageForPage: ((Int) -> Painter?)? = null,
    currentPageIndicatorImageForPage: ((Int) -> Painter?)? = null,
    pageDescription: ((pageNumber: Int, numberOfPages: Int) -> String)? = null,
    pageOffset: Float = 0f,
    backdrop: Backdrop = LocalGlassBackdrop.current,
) {
    if (numberOfPages <= 0 || (numberOfPages == 1 && hidesForSinglePage)) return

    val colors = GlasmioTheme.colors
    val lastPage = numberOfPages - 1
    val current by rememberUpdatedState(currentPage.coerceIn(0, lastPage))
    val changePage by rememberUpdatedState(onPageChange)
    val adjustable = enabled && numberOfPages > 1
    val vertical = direction == GlasmioPageControlDirection.TopToBottom ||
        direction == GlasmioPageControlDirection.BottomToTop
    val forward = when (direction) {
        GlasmioPageControlDirection.Natural -> LocalLayoutDirection.current == LayoutDirection.Ltr
        GlasmioPageControlDirection.RightToLeft, GlasmioPageControlDirection.BottomToTop -> false
        else -> true
    }
    val logicalSign = if (forward) 1 else -1
    var dragPage by remember(numberOfPages, adjustable, direction, forward) { mutableStateOf<Int?>(null) }
    val selectedPage = dragPage ?: current
    val showsPlate = when (backgroundStyle) {
        GlasmioPageControlBackgroundStyle.Automatic -> dragPage != null
        GlasmioPageControlBackgroundStyle.Prominent -> true
        GlasmioPageControlBackgroundStyle.Minimal -> false
    }
    val platePadding = if (backgroundStyle == GlasmioPageControlBackgroundStyle.Minimal) 0.dp else PageControlPlatePadding
    val glass = GlasmioTheme.appearance.usesRefraction && backgroundStyle != GlasmioPageControlBackgroundStyle.Minimal
    val contentScale = animateFloatAsState(if (glass && dragPage != null && backgroundStyle == GlasmioPageControlBackgroundStyle.Prominent) 1.05f else 1f, label = "Page content")
    val reveal = animateFloatAsState(if (showsPlate) 1f else 0f, label = "Page glass")
    val plateFill = if (colors.isDark) Color.White.copy(alpha = .12f) else Color.Black.copy(alpha = .055f)
    val plateColor by animateColorAsState(
        targetValue = if (showsPlate) plateFill else plateFill.copy(alpha = 0f),
        label = "Page control plate",
    )
    val defaultIndicatorTint = if (colors.isDark) Color.White else colors.content
    val selectedTint = if (currentPageIndicatorTintColor.isSpecified) currentPageIndicatorTintColor else defaultIndicatorTint
    val unselectedTint by animateColorAsState(
        targetValue = when {
            pageIndicatorTintColor.isSpecified -> pageIndicatorTintColor
            !colors.isDark -> defaultIndicatorTint.copy(alpha = .48f)
            showsPlate -> defaultIndicatorTint.copy(alpha = .25f)
            else -> defaultIndicatorTint.copy(alpha = .45f)
        },
        label = "Page control indicators",
    )

    fun select(page: Int): Boolean {
        val next = page.coerceIn(0, lastPage)
        if (!adjustable || next == current) return false
        changePage(next)
        return true
    }

    fun Offset.along() = if (vertical) y else x
    fun Offset.across() = if (vertical) x else y

    BoxWithConstraints(
        modifier
            .defaultMinSize(PageControlTouchSize, PageControlTouchSize)
            .swipeBackExcluded(adjustable && allowsContinuousInteraction && !vertical)
            .then(
                if (numberOfPages > 1) {
                    Modifier.progressSemantics(selectedPage.toFloat(), 0f..lastPage.toFloat(), lastPage - 1)
                } else Modifier,
            )
            .semantics {
                if (!enabled) disabled()
                stateDescription = pageDescription?.invoke(selectedPage + 1, numberOfPages)
                    ?: "${selectedPage + 1} / $numberOfPages"
                if (adjustable) setProgress { requested -> requested.isFinite() && select(requested.roundToInt()) }
            }
            .onKeyEvent { event ->
                if (!adjustable || event.type != KeyEventType.KeyDown) return@onKeyEvent false
                val target = when (event.key) {
                    Key.DirectionLeft -> if (!vertical) current - logicalSign else return@onKeyEvent false
                    Key.DirectionRight -> if (!vertical) current + logicalSign else return@onKeyEvent false
                    Key.DirectionUp -> if (vertical) current - logicalSign else return@onKeyEvent false
                    Key.DirectionDown -> if (vertical) current + logicalSign else return@onKeyEvent false
                    Key.MoveHome -> 0
                    Key.MoveEnd -> lastPage
                    else -> return@onKeyEvent false
                }
                select(target)
                true
            }
            .focusable(adjustable)
            .pointerInput(adjustable, allowsContinuousInteraction, numberOfPages, vertical, forward, platePadding) {
                if (!adjustable) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val startPage = current
                    val axisLength = if (vertical) size.height else size.width
                    val visibleCount = minOf(numberOfPages, pageControlCapacity(axisLength.toDp(), platePadding))
                    val indicatorTravel = (axisLength - PageControlIndicatorSize.toPx()).coerceAtLeast(0f)
                    val pitch = minOf(PageControlIndicatorPitch.toPx(), indicatorTravel / (visibleCount - 1).coerceAtLeast(1))
                        .coerceAtLeast(1f)
                    val startSlot = startPage - pageControlWindowStart(startPage, numberOfPages, visibleCount)
                    val selectedCenter = (if (forward) startSlot else visibleCount - 1 - startSlot)
                        .let { axisLength / 2f + (it - (visibleCount - 1) / 2f) * pitch }
                    val touchSlop = if (down.type == PointerType.Mouse) viewConfiguration.touchSlop / 144f
                    else viewConfiguration.touchSlop
                    var dragged = false
                    var tapEligible = true
                    var requestedPage = startPage
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.isConsumed) break
                            if (event.changes.size > 1) tapEligible = false
                            val moved = change.position - down.position
                            if (!dragged && moved.getDistance() >= touchSlop) {
                                if (!allowsContinuousInteraction || abs(moved.along()) <= abs(moved.across())) break
                                dragged = true
                                dragPage = startPage
                            }
                            if (dragged) {
                                val delta = (moved.along() * logicalSign / pitch).roundToInt()
                                val target = (startPage.toLong() + delta).coerceIn(0L, lastPage.toLong()).toInt()
                                if (target != requestedPage) {
                                    requestedPage = target
                                    dragPage = target
                                    changePage(target)
                                }
                                change.consume()
                            }
                            if (!change.pressed) {
                                val distance = (change.position.along() - selectedCenter) * logicalSign
                                if (!dragged && tapEligible && abs(distance) >= pitch * .5f) {
                                    select(startPage + if (distance > 0f) 1 else -1)
                                    change.consume()
                                }
                                break
                            }
                            if (!dragged && awaitPointerEvent(PointerEventPass.Final).changes.any {
                                    it.id == down.id && it.isConsumed
                                }
                            ) break
                        }
                    } finally {
                        dragPage = null
                    }
                }
            }
            .alpha(if (enabled) 1f else .45f),
        contentAlignment = Alignment.Center,
    ) {
        val maxAxis = if (vertical) maxHeight else maxWidth
        val visibleCount = minOf(numberOfPages, pageControlCapacity(maxAxis, platePadding))
        val firstPage = pageControlWindowStart(selectedPage, numberOfPages, visibleCount)
        val plateAxis = (PageControlIndicatorPitch * (visibleCount - 1) + PageControlIndicatorSize + platePadding * 2)
            .coerceAtMost(maxAxis)
        Box(
            Modifier.size(
                width = if (vertical) PageControlTouchSize else plateAxis,
                height = if (vertical) plateAxis else PageControlTouchSize,
            ),
            contentAlignment = Alignment.Center,
        ) {
            if (backgroundStyle != GlasmioPageControlBackgroundStyle.Minimal) {
                val plate = Modifier.size(
                    width = if (vertical) PageControlPlateSize else plateAxis,
                    height = if (vertical) plateAxis else PageControlPlateSize,
                )
                if (glass && (showsPlate || reveal.value > 0f)) {
                    GlassSurface(
                        modifier = plate.graphicsLayer {
                            alpha = reveal.value
                        },
                        shape = ConvexCapsule,
                        backdrop = backdrop,
                    ) {}
                } else if (!glass) Box(plate.background(plateColor, ConvexCapsule))
            }
            Layout(
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    scaleX = contentScale.value
                    scaleY = contentScale.value
                },
                content = {
                    repeat(visibleCount) { slot ->
                        val page = firstPage + slot
                        val selected = page == selectedPage
                        val lastSlot = visibleCount - 1
                        val hasEarlierPages = firstPage > 0
                        val hasLaterPages = firstPage + lastSlot < lastPage
                        val earlierEdgeDistance = if (hasEarlierPages) slot else visibleCount
                        val laterEdgeDistance = if (hasLaterPages) lastSlot - slot else visibleCount
                        val edgeDistance = minOf(earlierEdgeDistance, laterEdgeDistance)
                        val scale = when {
                            selected -> 1f
                            edgeDistance == 0 -> .446f
                            visibleCount >= 4 && edgeDistance == 1 -> .759f
                            else -> 1f
                        }
                        val ordinaryImage = indicatorImageForPage?.invoke(page) ?: preferredIndicatorImage
                        val image = if (selected) {
                            currentPageIndicatorImageForPage?.invoke(page) ?: preferredCurrentPageIndicatorImage ?: ordinaryImage
                        } else ordinaryImage
                        val offset = if (dragPage != null || !pageOffset.isFinite()) 0f else pageOffset.coerceIn(-1f, 1f)
                        val emphasis = (1f - abs((page - selectedPage) - offset)).coerceIn(0f, 1f)
                        val tint = lerp(unselectedTint, selectedTint, emphasis)
                        if (image != null) {
                            Image(image, null, Modifier.size(PageControlIndicatorSize * scale),
                                colorFilter = ColorFilter.tint(tint))
                        } else {
                            Box(Modifier.size(8.dp * scale).background(tint, CircleShape))
                        }
                    }
                },
            ) { measurables, constraints ->
                val width = constraints.maxWidth
                val height = constraints.maxHeight
                val axisLength = if (vertical) height else width
                val indicatorTravel = (axisLength - PageControlIndicatorSize.toPx()).coerceAtLeast(0f)
                val pitch = minOf(PageControlIndicatorPitch.toPx(), indicatorTravel / (visibleCount - 1).coerceAtLeast(1))
                val indicators = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
                layout(width, height) {
                    indicators.forEachIndexed { slot, indicator ->
                        val physicalSlot = if (forward) slot else visibleCount - 1 - slot
                        val center = axisLength / 2f + (physicalSlot - (visibleCount - 1) / 2f) * pitch
                        indicator.place(
                            x = ((if (vertical) width / 2f else center) - indicator.width / 2f).roundToInt(),
                            y = ((if (vertical) center else height / 2f) - indicator.height / 2f).roundToInt(),
                        )
                    }
                }
            }
        }
    }
}

package io.github.neoruaa.glasmio.ui

import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Test

class AnchoredPlacementTest {
    @Test fun menuViewportIntersectsAsymmetricSafeInsetsWithExplicitBounds() {
        assertEquals(
            IntRect(45, 24, 306, 183),
            menuSafeViewport(IntSize(320, 240), IntRect(45, 24, 14, 31), Rect(2f, 5f, 316f, 183f)),
        )
    }

    @Test fun menuClampsItsBodyInsideSafeEdgesWhileItsShellExtendsBeyondThem() {
        val window = IntSize(400, 360)
        val viewport = IntRect(45, 36, 392, 290)
        val menuSize = IntSize(210, 134)
        val shellLeft = 95
        val shellTopBelow = 32
        val shellTopAbove = 52
        fun provider(
            forceBelow: Boolean,
            alignToAnchorStart: Boolean = false,
            anchorAlignment: Alignment.Horizontal = Alignment.Start,
            topBarSide: Alignment.Horizontal? = null,
            alignToToolbarEdge: Boolean = false,
            navigationBack: Boolean = false,
            onAnchorOriginResolved: (Float) -> Unit = {},
        ) = IosPopupPositionProvider(
            targetMenuHeightPx = menuSize.height,
            targetMenuWidthPx = menuSize.width,
            horizontalInsetPx = 12,
            viewport = viewport,
            forceBelowAnchor = forceBelow,
            centerHorizontally = false,
            viewportCenterXPx = null,
            alignToAnchorStart = alignToAnchorStart,
            anchorAlignment = anchorAlignment,
            horizontalOvershootMarginPx = 64,
            visualHostWidthPx = menuSize.width + shellLeft,
            visualHostHeightPx = menuSize.height + shellTopAbove,
            anchorOvershootVerticalPx = shellTopBelow,
            topBarSide = topBarSide,
            topBarExtraInsetPx = if (navigationBack) 8 else 0,
            alignToToolbarEdge = alignToToolbarEdge,
            onAnchorOriginResolved = onAnchorOriginResolved,
            onDirectionResolved = {},
        )

        val nearTopLeft = IntRect(0, 0, 24, 16)
        assertEquals(
            IntOffset(viewport.left + 12, viewport.top),
            provider(true).calculatePosition(nearTopLeft, window, LayoutDirection.Ltr, IntSize.Zero) +
                IntOffset(shellLeft, shellTopBelow),
        )
        val mirrored = IntRect(236, 72, 280, 116)
        val startPosition = provider(false, topBarSide = Alignment.Start)
            .calculatePosition(IntRect(157, 72, 201, 116), window, LayoutDirection.Ltr, IntSize.Zero).x + shellLeft
        val endPosition = provider(false, topBarSide = Alignment.End)
            .calculatePosition(mirrored, window, LayoutDirection.Ltr, IntSize.Zero).x + shellLeft
        assertEquals(viewport.left + viewport.right, startPosition + endPosition + menuSize.width)

        val nearBottomRight = IntRect(370, 288, 400, 321)
        assertEquals(
            IntOffset(viewport.right - 12 - menuSize.width, viewport.bottom - menuSize.height),
            provider(false).calculatePosition(nearBottomRight, window, LayoutDirection.Rtl, IntSize.Zero) +
                IntOffset(64, shellTopAbove),
        )

        val leftButton = IntRect(61, 72, 105, 116)
        var backOrigin = Float.NaN
        var moreOrigin = Float.NaN
        val backMenu = provider(false, topBarSide = Alignment.Start, navigationBack = true) { backOrigin = it }
        val moreMenu = provider(false, anchorAlignment = Alignment.End, topBarSide = Alignment.End) { moreOrigin = it }
        val backPosition = backMenu.calculatePosition(leftButton, window, LayoutDirection.Ltr, IntSize.Zero) +
            IntOffset(shellLeft, shellTopBelow)
        val morePosition = moreMenu.calculatePosition(leftButton, window, LayoutDirection.Rtl, IntSize.Zero) +
            IntOffset(64, shellTopBelow)
        assertEquals(IntOffset(leftButton.left + 8, leftButton.top), backPosition)
        assertEquals(IntOffset(leftButton.left, leftButton.top), morePosition)
        assertEquals((leftButton.left + leftButton.width / 2f - backPosition.x) / menuSize.width, backOrigin, 0.001f)
        assertEquals(backOrigin + 8f / menuSize.width, moreOrigin, 0.001f)

        val insetBackButton = IntRect(157, 72, 201, 116)
        assertEquals(
            IntOffset(insetBackButton.left + 8, insetBackButton.top),
            provider(false, alignToAnchorStart = true, topBarSide = Alignment.Start, navigationBack = true)
                .calculatePosition(insetBackButton, window, LayoutDirection.Ltr, IntSize.Zero) +
                IntOffset(shellLeft, shellTopBelow),
        )
        val rightButton = IntRect(332, 72, 376, 116)
        val expectedRightPosition = IntOffset(rightButton.right - menuSize.width, rightButton.top)
        assertEquals(
            expectedRightPosition,
            moreMenu.calculatePosition(rightButton, window, LayoutDirection.Ltr, IntSize.Zero) +
                IntOffset(shellLeft, shellTopBelow),
        )
        assertEquals(1f - 8f / menuSize.width, backOrigin + moreOrigin, 0.001f)
        assertEquals(
            expectedRightPosition - IntOffset(8, 0),
            backMenu.calculatePosition(rightButton, window, LayoutDirection.Rtl, IntSize.Zero) +
                IntOffset(64, shellTopBelow),
        )

        val alignedStart = provider(false, topBarSide = Alignment.Start, alignToToolbarEdge = true)
        val alignedEnd = provider(false, topBarSide = Alignment.End, alignToToolbarEdge = true)
        assertEquals(
            IntOffset(leftButton.left, leftButton.top),
            alignedStart.calculatePosition(leftButton, window, LayoutDirection.Ltr, IntSize.Zero) +
                IntOffset(shellLeft, shellTopBelow),
        )
        assertEquals(
            IntOffset(leftButton.left, leftButton.top),
            alignedEnd.calculatePosition(leftButton, window, LayoutDirection.Rtl, IntSize.Zero) +
                IntOffset(64, shellTopBelow),
        )
        assertEquals(
            IntOffset(viewport.left + 12, nearTopLeft.top.coerceAtLeast(viewport.top)),
            alignedStart.calculatePosition(nearTopLeft, window, LayoutDirection.Ltr, IntSize.Zero) +
                IntOffset(shellLeft, shellTopBelow),
        )
        assertEquals(
            IntOffset(viewport.left + 12, viewport.top),
            backMenu.calculatePosition(nearTopLeft, window, LayoutDirection.Ltr, IntSize.Zero) +
                IntOffset(shellLeft, shellTopBelow),
        )
    }

    @Test fun popoverPrefersTheCandidateWithTheLargestVisibleBody() {
        val placement = placeAnchoredSurface(
            anchor = IntRect(280, 30, 306, 54),
            viewport = IntRect(10, 20, 310, 220),
            body = IntSize(120, 80),
            sides = listOf(AnchoredSide.Above, AnchoredSide.Right, AnchoredSide.Below, AnchoredSide.Left),
            separation = 13,
            pointerInset = 16,
            preferMaximumVisibleArea = true,
        )
        assertEquals(AnchoredSide.Left, placement.side)
        assertEquals(IntOffset(280, 42), placement.tip)
    }

    @Test fun flipsAtTopAndKeepsTipClearOfTheWindowCorner() {
        val placement = placeAnchoredSurface(
            anchor = IntRect(280, 30, 306, 54),
            viewport = IntRect(10, 20, 310, 220),
            body = IntSize(120, 80),
            sides = listOf(AnchoredSide.Above, AnchoredSide.Below),
            separation = 8,
            pointerInset = 20,
        )
        assertEquals(AnchoredSide.Below, placement.side)
        assertEquals(IntRect(190, 62, 310, 142), placement.body)
        assertEquals(IntOffset(290, 54), placement.tip)
    }

    @Test fun usesHorizontalDirectionWhenBothVerticalDirectionsAreBlocked() {
        val placement = placeAnchoredSurface(
            anchor = IntRect(35, 64, 65, 112),
            viewport = IntRect(10, 20, 310, 160),
            body = IntSize(100, 80),
            sides = listOf(AnchoredSide.Below, AnchoredSide.Above, AnchoredSide.Right),
            separation = 8,
            pointerInset = 20,
        )
        assertEquals(AnchoredSide.Right, placement.side)
        assertEquals(IntRect(73, 48, 173, 128), placement.body)
        assertEquals(IntOffset(65, 88), placement.tip)
    }

    @Test fun oversizedBodyClampsToViewportAndUsesDirectionWithMostRoom() {
        val viewport = IntRect(10, 20, 210, 120)
        val placement = placeAnchoredSurface(
            anchor = IntRect(94, 80, 110, 100),
            viewport = viewport,
            body = IntSize(500, 250),
            sides = listOf(AnchoredSide.Below, AnchoredSide.Above),
            separation = 8,
            pointerInset = 120,
        )
        assertEquals(AnchoredSide.Above, placement.side)
        assertEquals(viewport, placement.body)
        assertEquals(IntOffset(110, 128), placement.tip)
    }
}

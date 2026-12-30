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
    @Test fun aStaleTimeoutCannotDismissANewerToastEvenWithIdenticalText() {
        val host = GlasmioToastHostState()
        host.show("Saved")
        val first = checkNotNull(host.current)
        host.show("Saved")
        host.dismiss(first)
        assertEquals("Saved", host.current?.title)
        host.show("Copied", "Two items")
        assertEquals("Two items", host.current?.body)
        host.dismiss()
        assertEquals(null, host.current)
    }

    @Test fun controlPreviewChoosesItsAttachmentBeforeClampingTheMenu() {
        val window = IntSize(402, 874)
        fun position(anchor: IntRect, control: Boolean = true, forced: Boolean = false): IntOffset {
            var above = false
            val provider = IosPopupPositionProvider(
                targetMenuHeightPx = 146,
                targetMenuWidthPx = 250,
                horizontalInsetPx = 0,
                viewport = IntRect(1, 1, 401, 873),
                forceBelowAnchor = forced,
                centerHorizontally = false,
                viewportCenterXPx = null,
                alignToAnchorStart = false,
                anchorAlignment = Alignment.Start,
                horizontalOvershootMarginPx = 0,
                visualHostWidthPx = 250,
                visualHostHeightPx = 146,
                anchorOvershootVerticalPx = 0,
                controlWindow = window.takeIf { control },
                onAnchorOriginResolved = {},
                onDirectionResolved = { above = it },
            )
            val result = provider.calculatePosition(anchor, window, LayoutDirection.Ltr, IntSize.Zero)
            // Once chosen, the attachment survives anchor movement in the same popup.
            val initial = above
            provider.calculatePosition(IntRect(40, 20, 84, 64), window, LayoutDirection.Ltr, IntSize.Zero)
            assertEquals(initial, above)
            return result
        }
        // 24B156 UIControl attachment, replayed with the 26C62 layout arbiter.
        val lower = IntRect(311, 576, 364, 612)
        assertEquals(IntOffset(114, 157), position(IntRect(311, 157, 364, 193)))
        assertEquals(IntOffset(114, 466), position(lower))
        assertEquals(IntOffset(114, 576), position(lower, control = false))
        assertEquals(IntOffset(114, 612), position(lower, forced = true))
        assertEquals(IntOffset(16, 419), position(IntRect(16, 419, 60, 455)))
        assertEquals(IntOffset(16, 310), position(IntRect(16, 420, 60, 456)))
        assertEquals(IntOffset(76, 300), position(IntRect(181, 300, 221, 336)))
        assertEquals(IntOffset(1, 1), position(IntRect(-6, -5, 38, 31)))
    }

    @Test fun toolbarButtonsOnOnePlateSharePlacementAndKeepTheirOwnOrigins() {
        for (direction in listOf(LayoutDirection.Ltr, LayoutDirection.Rtl)) {
            val viewport = IntRect(0, 58, 402, 350)
            val plate = if (direction == LayoutDirection.Ltr) IntRect(290, 62, 386, 106)
                else IntRect(16, 62, 112, 106)
            val first = IntRect(plate.left, 62, plate.left + 44, 106)
            val second = IntRect(plate.right - 44, 62, plate.right, 106)
            val origins = mutableListOf<Float>()
            val provider = IosPopupPositionProvider(
                targetMenuHeightPx = 167,
                targetMenuWidthPx = 238,
                horizontalInsetPx = 12,
                viewport = viewport,
                forceBelowAnchor = false,
                centerHorizontally = false,
                viewportCenterXPx = null,
                alignToAnchorStart = false,
                anchorAlignment = Alignment.End,
                horizontalOvershootMarginPx = 64,
                visualHostWidthPx = 302,
                visualHostHeightPx = 219,
                anchorOvershootVerticalPx = 32,
                topBarSide = Alignment.End,
                topBarExtraInsetPx = 8,
                sharedPlacementBounds = plate,
                onAnchorOriginResolved = { origins += it },
                onDirectionResolved = {},
            )
            val window = IntSize(402, 402)
            val expected = if (direction == LayoutDirection.Ltr) 140 else 24
            for (trigger in listOf(first, second)) {
                val offset = provider.calculatePosition(trigger, window, direction, IntSize.Zero)
                assertEquals(IntOffset(expected, 62), offset + IntOffset(64, 32))
            }
            assertEquals(52f / 238f, origins[1] - origins[0], .0001f)
        }
    }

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
            topBarExtraInsetPx = 8,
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

        // Inline value menus overlap the trigger. The panel fits below its top edge
        // even though there is less than one panel of free space below the row.
        val value = IntRect(271, 150, 360, 194)
        val mirroredValue = IntRect(77, 150, 166, 194)
        val ltrValue = provider(false).calculatePosition(value, window, LayoutDirection.Ltr, IntSize.Zero) +
            IntOffset(shellLeft, shellTopBelow)
        val rtlValue = provider(false).calculatePosition(mirroredValue, window, LayoutDirection.Rtl, IntSize.Zero) +
            IntOffset(64, shellTopBelow)
        assertEquals(IntOffset(value.right - menuSize.width, value.top), ltrValue)
        assertEquals(IntOffset(mirroredValue.left, mirroredValue.top), rtlValue)

        val nearBottomRight = IntRect(370, 288, 400, 321)
        assertEquals(
            IntOffset(viewport.right - 12 - menuSize.width, viewport.bottom - menuSize.height),
            provider(false).calculatePosition(nearBottomRight, window, LayoutDirection.Rtl, IntSize.Zero) +
                IntOffset(64, shellTopAbove),
        )

        val leftButton = IntRect(61, 72, 105, 116)
        var backOrigin = Float.NaN
        var moreOrigin = Float.NaN
        val backMenu = provider(false, topBarSide = Alignment.Start) { backOrigin = it }
        val moreMenu = provider(false, anchorAlignment = Alignment.End, topBarSide = Alignment.End) { moreOrigin = it }
        val backPosition = backMenu.calculatePosition(leftButton, window, LayoutDirection.Ltr, IntSize.Zero) +
            IntOffset(shellLeft, shellTopBelow)
        val morePosition = moreMenu.calculatePosition(leftButton, window, LayoutDirection.Rtl, IntSize.Zero) +
            IntOffset(64, shellTopBelow)
        assertEquals(IntOffset(leftButton.left + 8, leftButton.top), backPosition)
        assertEquals(backPosition, morePosition)
        assertEquals((leftButton.left + leftButton.width / 2f - backPosition.x) / menuSize.width, backOrigin, 0.001f)
        assertEquals(backOrigin, moreOrigin, 0.001f)

        val insetBackButton = IntRect(157, 72, 201, 116)
        assertEquals(
            IntOffset(insetBackButton.left + 8, insetBackButton.top),
            provider(false, alignToAnchorStart = true, topBarSide = Alignment.Start)
                .calculatePosition(insetBackButton, window, LayoutDirection.Ltr, IntSize.Zero) +
                IntOffset(shellLeft, shellTopBelow),
        )
        val rightButton = IntRect(332, 72, 376, 116)
        val expectedRightPosition = IntOffset(rightButton.right - menuSize.width - 8, rightButton.top)
        assertEquals(
            expectedRightPosition,
            moreMenu.calculatePosition(rightButton, window, LayoutDirection.Ltr, IntSize.Zero) +
                IntOffset(shellLeft, shellTopBelow),
        )
        assertEquals(1f, backOrigin + moreOrigin, 0.001f)
        assertEquals(
            expectedRightPosition,
            backMenu.calculatePosition(rightButton, window, LayoutDirection.Rtl, IntSize.Zero) +
                IntOffset(64, shellTopBelow),
        )

        val alignedStart = provider(false, topBarSide = Alignment.Start, alignToToolbarEdge = true)
        val alignedEnd = provider(false, topBarSide = Alignment.End, alignToToolbarEdge = true)
        assertEquals(
            IntOffset(leftButton.left + 8, leftButton.top),
            alignedStart.calculatePosition(leftButton, window, LayoutDirection.Ltr, IntSize.Zero) +
                IntOffset(shellLeft, shellTopBelow),
        )
        assertEquals(
            IntOffset(leftButton.left + 8, leftButton.top),
            alignedEnd.calculatePosition(leftButton, window, LayoutDirection.Rtl, IntSize.Zero) +
                IntOffset(64, shellTopBelow),
        )
        assertEquals(
            IntOffset(viewport.left + 12 + 8, nearTopLeft.top.coerceAtLeast(viewport.top)),
            alignedStart.calculatePosition(nearTopLeft, window, LayoutDirection.Ltr, IntSize.Zero) +
                IntOffset(shellLeft, shellTopBelow),
        )
        assertEquals(
            IntOffset(viewport.left + 12 + 8, viewport.top),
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

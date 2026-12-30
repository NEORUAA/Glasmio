package io.github.neoruaa.glasmio.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class MenuPanelMotionTest {
    private val bounds = Rect(63f, 109f, 313f, 297f)

    @Test
    fun managedMenuListsKeepTheNativeHeightTolerance() {
        assertEquals(520.dp, limitedMenuHeight(520.dp))
        assertEquals(544.dp, limitedMenuHeight(544.dp))
        assertEquals(520.dp, limitedMenuHeight(545.dp))
    }

    @Test
    fun submenuPositionsFollowTheScaledRowsThroughFourLevels() {
        val root = Rect(105.5f, 8f, 329.5f, 214f)
        val first = SubmenuLevel(Rect(8f, 46f, 216f, 84f), 184f)
        val next = SubmenuLevel(Rect(8f, 100f, 216f, 138f), 184f)
        val last = next.copy(height = 146f)
        fun layout(vararg levels: SubmenuLevel) =
            submenuLayout(root, levels.toList(), Offset(298.5f, 42f), false, 520f, 1f, 1f, true)
        // Individual UIKit list frames in the 402 x 874 presentation container.
        val one = layout(first)
        assertEquals(217.28f, root.width * one[0].scale, .001f)
        assertEquals(40.62f, one[1].bounds.top, .001f)
        val two = layout(first, next)
        assertEquals(210.7616f, root.width * two[0].scale, .001f)
        assertEquals(39.2814f, two[1].bounds.top, .001f)
        assertEquals(124.2814f, two[2].bounds.top, .001f)
        val three = layout(first, next, last)
        assertEquals(204.4388f, root.width * three[0].scale, .001f)
        assertEquals(210.7616f, three[1].bounds.width * three[1].scale, .001f)
        assertEquals(217.28f, three[2].bounds.width * three[2].scale, .001f)
        assertEquals(205.073f, three[3].bounds.top, .001f)
        assertEquals(1f, three[3].scale, .001f)
    }

    @Test
    fun submenuInterpolatesItsBoundsAndPivotTogetherAndReturnsToTheRow() {
        val root = Rect(105.5f, 8f, 329.5f, 214f)
        val first = SubmenuLevel(Rect(8f, 46f, 216f, 84f), 184f)
        fun frame(p: Float, opening: Boolean) =
            submenuLayout(root, listOf(first), Offset(298.5f, 42f), false, 520f, 1f, p, opening).last().bounds
        val moving = frame(.58514875f, true)
        assertEquals(109.3563f, moving.left, .01f)
        assertEquals(40.3003f, moving.top, .01f)
        assertEquals(217.36238f, moving.width, .01f)
        assertEquals(123.43172f, moving.height, .01f)
        assertEquals(113.5f, frame(0f, false).left, .001f)
        assertEquals(54f, frame(0f, false).top, .001f)
        assertEquals(111.8402f, frame(.2074775f, false).left, .01f)
    }

    @Test
    fun submenuUsesTheScaledEnclosingHeightAndHonorsAConstrainedSecondPass() {
        val root = Rect(8f, 8f, 232f, 214f)
        val first = SubmenuLevel(Rect(8f, 8f, 216f, 46f), 184f)
        val next = SubmenuLevel(Rect(8f, 100f, 216f, 138f), 146f)
        val origin = Offset(43f, 30f)
        val moving = submenuLayout(root, listOf(first), origin, false, 520f, 1f, .49304375f, true)
        assertEquals(7.9949f, moving.first().bounds.top, .0005f)
        assertEquals(14.0698f, moving.last().bounds.top, .002f)
        val preferred = submenuLayout(root, listOf(first, next), origin, false, 520f, 1f, 1f, true)
        assertEquals(105f, preferred.last().bounds.top, .001f)
        val limited = submenuLayout(root, listOf(first, next), origin, false, 199.82f, 1f, 1f, true)
        assertEquals(61.82f, limited.last().bounds.top, .001f)
    }

    @Test
    fun submenuKeepsTheOpeningEdgeAndFitsTheAvailableHeight() {
        val root = Rect(168f, 8f, 392f, 480f)
        val row = SubmenuLevel(Rect(8f, 426f, 216f, 464f), 184f)
        val down = submenuLayout(root, listOf(row), Offset(361f, 40f), false, 520f, 1f, 1f, true)
        assertEquals(344f, down.last().bounds.top, .001f)
        val up = submenuLayout(root, listOf(row), Offset(185f, 457f), true, 472f, 1f, 1f, true)
        assertEquals(468f, up.last().bounds.bottom, .001f)
        val first = row.copy(source = Rect(8f, 8f, 216f, 46f))
        val top = submenuLayout(root, listOf(first), Offset(185f, 16f), false, 520f, 1f, 1f, true)
        assertEquals(20f, top.last().bounds.top, .001f)
    }

    @Test
    fun horizontalDragKeepsGrowingOutsideThePanelAtAnyDensity() {
        val input = MenuPanelInput(Offset(188f, 140f), Offset(353f, 140f), bounds)
        assertEquals(Offset(125f, 0f), input.internalTranslation)
        val unit = menuPanelTarget(input.translation, input.internalTranslation, bounds.size, 0f, 0f, 1f)
        assertEquals(1.01f, unit.scale.x, 0.0001f)
        assertEquals(0.99f, unit.scale.y, 0.0001f)
        assertEquals(2.525f, unit.translation.x * unit.scale.x, 0.0001f)
        val dense = menuPanelTarget(input.translation * 3f, input.internalTranslation * 3f, bounds.size * 3f, 0f, 0f, 3f)
        assertEquals(unit.scale, dense.scale)
        assertEquals(unit.translation.x * 3f, dense.translation.x, 0.0001f)
    }

    @Test
    fun verticalPulseMirrorsTheAttachmentEdgeAndRetainsDriftDirection() {
        val size = Size(250f, 188f)
        val below = menuPanelTarget(Offset.Zero, Offset.Zero, size, 800f, 0f, 1f)
        val above = menuPanelTarget(Offset.Zero, Offset.Zero, size, 800f, 1f, 1f)
        assertEquals(0.98f, below.scale.x, 0.0001f)
        assertEquals(1.02f, above.scale.x, 0.0001f)
        assertEquals(2.24f, below.translation.y, 0.0001f)
        assertEquals(below.translation.y, above.translation.y, 0.0001f)
    }

    @Test
    fun movingAwayFromAnExternalTriggerDoesNotInvertThePanelFlex() {
        val input = MenuPanelInput(Offset(188f, 80f), Offset(188f, 60f), bounds)
        assertEquals(Offset.Zero, input.internalTranslation)
        val target = menuPanelTarget(input.translation, input.internalTranslation, bounds.size, 0f, 0f, 1f)
        assertEquals(-188f * 20f / 6000f, target.translation.y, 0.0001f)
    }
}

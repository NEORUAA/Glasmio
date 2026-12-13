package io.github.neoruaa.glasmio.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.Measured
import androidx.compose.ui.layout.ParentDataModifier
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.VerticalAlignmentLine
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import io.github.neoruaa.glasmio.core.IosCardGroupSpacing
import kotlin.math.roundToInt
import kotlin.math.sign

@Composable
internal fun SheetBodyColumn(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Layout(
        modifier = modifier,
        content = { SheetColumnScope.content() },
        measurePolicy = SheetColumnMeasurePolicy,
    )
}

internal fun Modifier.sheetCardGroup(): Modifier = then(CardGroupParentData)

private data class SheetColumnData(
    val cardGroup: Boolean = false,
    val weight: Float = 0f,
    val fill: Boolean = true,
    val alignment: Alignment.Horizontal = Alignment.Start,
    val alignmentLine: ((Measured) -> Int)? = null,
)

private val DefaultSheetColumnData = SheetColumnData()

private class SheetColumnDataModifier(
    private val update: (SheetColumnData) -> SheetColumnData,
) : ParentDataModifier {
    override fun Density.modifyParentData(parentData: Any?): Any =
        update(parentData as? SheetColumnData ?: DefaultSheetColumnData)
}

private val CardGroupParentData = SheetColumnDataModifier { it.copy(cardGroup = true) }

private object SheetColumnScope : ColumnScope {
    override fun Modifier.weight(weight: Float, fill: Boolean): Modifier {
        require(weight > 0f) { "Weight must be greater than zero." }
        return then(SheetColumnDataModifier { it.copy(weight = weight.coerceAtMost(Float.MAX_VALUE), fill = fill) })
    }

    override fun Modifier.align(alignment: Alignment.Horizontal): Modifier =
        then(SheetColumnDataModifier { it.copy(alignment = alignment, alignmentLine = null) })

    override fun Modifier.alignBy(alignmentLine: VerticalAlignmentLine): Modifier =
        alignBy { it[alignmentLine] }

    override fun Modifier.alignBy(alignmentLineBlock: (Measured) -> Int): Modifier =
        then(SheetColumnDataModifier { it.copy(alignment = Alignment.Start, alignmentLine = alignmentLineBlock) })
}

private val SheetColumnMeasurePolicy = MeasurePolicy { measurables, constraints ->
    val children = Array(measurables.size) { measurables[it].parentData as? SheetColumnData ?: DefaultSheetColumnData }
    val configuredGap = IosCardGroupSpacing.roundToPx()
    var reservedGap = 0
    var gapsBefore: IntArray? = null
    for (index in 1 until children.size) {
        if (children[index - 1].cardGroup && children[index].cardGroup) {
            if (gapsBefore == null) gapsBefore = IntArray(children.size)
            val gap = minOf(configuredGap, constraints.maxHeight - reservedGap)
            gapsBefore[index] = gap
            reservedGap += gap
        }
    }

    val placeables = arrayOfNulls<Placeable>(children.size)
    var usedHeight = reservedGap
    var totalWeight = 0.0
    children.forEachIndexed { index, child ->
        if (child.weight > 0f) {
            totalWeight += child.weight
        } else {
            val available = if (constraints.hasBoundedHeight) constraints.maxHeight - usedHeight else Constraints.Infinity
            val placeable = measurables[index].measure(Constraints(maxWidth = constraints.maxWidth, maxHeight = available))
            placeables[index] = placeable
            usedHeight += placeable.height
        }
    }

    if (totalWeight > 0.0) {
        val targetHeight = if (constraints.hasBoundedHeight) constraints.maxHeight else constraints.minHeight
        val available = (targetHeight - usedHeight).coerceAtLeast(0)
        val weightedHeights = IntArray(children.size) { (available * (children[it].weight / totalWeight)).roundToInt() }
        var remainder = available - weightedHeights.sum()
        children.forEachIndexed { index, child ->
            if (child.weight > 0f) {
                val rounding = remainder.sign
                remainder -= rounding
                val height = (weightedHeights[index] + rounding).coerceAtLeast(0)
                val placeable = measurables[index].measure(Constraints.fitPrioritizingHeight(
                    minWidth = 0,
                    minHeight = if (child.fill) height else 0,
                    maxHeight = height,
                    maxWidth = constraints.maxWidth,
                ))
                placeables[index] = placeable
                usedHeight += placeable.height
            }
        }
    }

    var widestChild = 0
    var beforeLine = 0
    var afterLine = 0
    var lines: IntArray? = null
    for (index in placeables.indices) {
        val placeable = requireNotNull(placeables[index])
        widestChild = maxOf(widestChild, placeable.width)
        val alignmentLine = children[index].alignmentLine ?: continue
        if (lines == null) lines = IntArray(children.size)
        val line = alignmentLine(placeable)
        lines[index] = line
        if (line != AlignmentLine.Unspecified) {
            beforeLine = maxOf(beforeLine, line)
            afterLine = maxOf(afterLine, placeable.width - line)
        } else {
            afterLine = maxOf(afterLine, placeable.width)
        }
    }
    val width = constraints.constrainWidth(maxOf(widestChild, beforeLine + afterLine))
    val height = constraints.constrainHeight(usedHeight)
    layout(width, height) {
        var top = 0
        placeables.forEachIndexed { index, child ->
            val placeable = requireNotNull(child)
            val line = lines?.get(index) ?: AlignmentLine.Unspecified
            val left = when {
                children[index].alignmentLine == null ->
                    children[index].alignment.align(placeable.width, width, layoutDirection)
                line == AlignmentLine.Unspecified -> 0
                layoutDirection == LayoutDirection.Rtl -> width - placeable.width - (beforeLine - line)
                else -> beforeLine - line
            }
            top += gapsBefore?.get(index) ?: 0
            placeable.place(left, top)
            top += placeable.height
        }
    }
}

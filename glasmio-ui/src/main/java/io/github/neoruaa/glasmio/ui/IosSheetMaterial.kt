package io.github.neoruaa.glasmio.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.IntSize
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop
import io.github.neoruaa.glasmio.core.SheetGroupedListBackgroundAlpha

/** Native cells by default; ToolbarTint matches sheet controls while the sheet is translucent. */
enum class GlasmioSheetGroupedListStyle { Native, ToolbarTint }

/** Scope an explicit sheet treatment without changing other presentations or their large palette. */
val LocalGlasmioSheetGroupedListStyle = staticCompositionLocalOf { GlasmioSheetGroupedListStyle.Native }

/** Portable equivalent of the sheet's rendering-mode/vibrancy trait environment. */
@Stable
internal data class IosSheetMaterialContext(
    val isDark: Boolean,
    private val initialVibrancy: Float,
    val groupedListStyle: GlasmioSheetGroupedListStyle = GlasmioSheetGroupedListStyle.Native,
    val directBackplateVisible: Boolean = true,
    private val animatedVibrancy: State<Float>? = null,
) {
    val vibrancy: Float get() = (animatedVibrancy?.value ?: initialVibrancy).coerceIn(0f, 1f)
    val hasVibrancy by derivedStateOf { vibrancy > 0f }
    val fullyVibrant by derivedStateOf { vibrancy >= 1f }
    val cellColor: Color get() = if (isDark) Color(0xFF272729) else Color.White
    val separatorColor: Color get() = if (isDark) Color(0xFF545458).copy(alpha = 0.5f)
        else Color(0xFF3C3C43).copy(alpha = 0.12f)
    val secondaryLabelColor: Color get() = if (isDark) Color(0xFFEBEBF5).copy(alpha = 0.6f)
        else Color(0xFF3C3C43).copy(alpha = 0.6f)
    val tableColor: Color get() {
        val glass = vibrancy
        return if (isDark) Color(0xFF1C1C1E).copy(alpha = 1f - glass)
        else lightSheetTableFill(glass)
    }

    fun opaque() = copy(initialVibrancy = 0f, animatedVibrancy = null)
}

internal val LocalIosSheetMaterialContext = compositionLocalOf<IosSheetMaterialContext?> { null }
internal val LocalIosSheetBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

internal fun lightSheetTableFill(glassFraction: Float): Color {
    val glass = glassFraction.coerceIn(0f, 1f)
    return lerp(Color(0xFFF5F5F4), Color(0xFFE2E2E7), glass)
        .copy(alpha = 1f - glass * (1f - SheetGroupedListBackgroundAlpha))
}

private val SheetCellFilter = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
    1f, 0f, 0f, 0f, .06f * 255f,
    0f, 1f, 0f, 0f, .06f * 255f,
    0f, 0f, 1f, 0f, .06f * 255f,
    0f, 0f, 0f, 1f, 0f,
)))
private val SheetCellPlusColor = Color(1f, 1f, 1f, 0.06f)

/**
 * Light cells fade their colored fill. Dark native cells retain their live +0.06 RGB bias.
 */
@Composable
internal fun Modifier.sheetCellBackground(
    context: IosSheetMaterialContext,
    backdrop: Backdrop?,
    shape: Shape,
): Modifier {
    if (!context.isDark || context.groupedListStyle == GlasmioSheetGroupedListStyle.ToolbarTint) {
        val fill: () -> Color = {
            context.cellColor.copy(alpha = 1f - context.vibrancy * (1f - SheetGroupedListBackgroundAlpha))
        }
        val paintCell: DrawScope.() -> Unit = {
            drawRect(fill())
        }
        return drawBehind(paintCell).controlLensBackground(shape, captureFill = fill) { paintCell() }
    }
    if (context.fullyVibrant && context.directBackplateVisible) {
        // Over an opaque sheet backplate, BlendMode.Plus with premultiplied (0.06, 0.06, 0.06, 0.06)
        // computes clamp(dst.rgb + 0.06, 0, 1) directly without saveLayer or backdrop DAG edges.
        return drawBehind { drawRect(SheetCellPlusColor, blendMode = BlendMode.Plus) }
            .controlLensBackground(shape, captureFill = { SheetCellPlusColor }, captureBlendMode = BlendMode.Plus) {
                drawRect(SheetCellPlusColor, blendMode = BlendMode.Plus)
            }
    }
    if (context.hasVibrancy && backdrop != null) {
        val capturePaint = remember { Paint() }
        return then(SheetCellBackgroundElement(context, backdrop)).controlLensBackground(shape) { coordinates ->
            drawFilteredSheetCell(context, backdrop, coordinates, Rect(Offset.Zero, size), capturePaint)
        }
    }
    return drawBehind { drawRect(context.cellColor) }.controlLensBackground(shape, captureFill = { context.cellColor }) {
        drawRect(context.cellColor)
    }
}

private fun DrawScope.drawFilteredSheetCell(
    context: IosSheetMaterialContext,
    backdrop: Backdrop,
    coordinates: LayoutCoordinates?,
    bounds: Rect,
    paint: Paint,
) {
    val vibrant = context.vibrancy.coerceIn(0f, 1f)
    if (vibrant < 1f) {
        drawRect(color = context.cellColor.copy(alpha = 1f - vibrant), topLeft = bounds.topLeft, size = bounds.size)
    }
    paint.colorFilter = SheetCellFilter
    paint.alpha = vibrant
    val canvas = drawContext.canvas
    canvas.saveLayer(bounds, paint)
    try {
        with(backdrop) { drawBackdrop(density = this@drawFilteredSheetCell, coordinates = coordinates, layerBlock = null) }
    } finally {
        canvas.restore()
    }
}

private class SheetCellBackgroundElement(
    private val context: IosSheetMaterialContext,
    private val backdrop: Backdrop,
) : ModifierNodeElement<SheetCellBackgroundNode>() {

    override fun create(): SheetCellBackgroundNode = SheetCellBackgroundNode(context, backdrop)

    override fun update(node: SheetCellBackgroundNode) {
        node.update(context, backdrop)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "sheetCellBackground"
        properties["context"] = context
        properties["backdrop"] = backdrop
    }

    override fun equals(other: Any?): Boolean =
        this === other || (other is SheetCellBackgroundElement && context == other.context && backdrop == other.backdrop)

    override fun hashCode(): Int = 31 * context.hashCode() + backdrop.hashCode()
}

private class SheetCellBackgroundNode(
    private var context: IosSheetMaterialContext,
    private var backdrop: Backdrop,
) : DrawModifierNode, GlobalPositionAwareModifierNode, Modifier.Node() {

    private val filterPaint = Paint()
    private val clipBounds = android.graphics.Rect()
    private val lastTransform = FloatArray(16)
    private val scratchTransform = FloatArray(16)
    private val sourceMatrix = Matrix()
    private var lastSourceSize = IntSize.Zero
    private var lastGraphicsLayer: GraphicsLayer? = null
    private var hasValidSource = false
    private var lastRootPosition = Offset.Unspecified
    private var coordinates: LayoutCoordinates? = null
    private var sourceObservation: (() -> Unit)? = null

    fun update(context: IosSheetMaterialContext, backdrop: Backdrop) {
        val contextChanged = this.context != context
        val backdropChanged = this.backdrop != backdrop
        if (!contextChanged && !backdropChanged) return
        this.context = context
        if (backdropChanged) {
            this.backdrop = backdrop
            hasValidSource = false
            lastGraphicsLayer = null
            lastRootPosition = Offset.Unspecified
            observeSource()
        }
        invalidateDraw()
    }

    private fun observeSource() {
        sourceObservation?.invoke()
        sourceObservation = if (isAttached) {
            backdrop.observeSourceChanges { checkSourceChangedAndInvalidate() }
        } else null
    }

    private fun checkSourceChangedAndInvalidate() {
        if (!isAttached) return
        val currentBackdrop = backdrop
        if (currentBackdrop !is LayerBackdrop) {
            invalidateDraw()
            return
        }
        val coords = coordinates?.takeIf { it.isAttached } ?: return
        val srcSize = currentBackdrop.snapshotTransformIn(coords, scratchTransform)
        if (!hasValidSource || srcSize == null || srcSize != lastSourceSize ||
            currentBackdrop.graphicsLayer !== lastGraphicsLayer || !scratchTransform.contentEquals(lastTransform)
        ) {
            invalidateDraw()
        }
    }

    override fun onAttach() {
        observeSource()
    }

    override fun onDetach() {
        sourceObservation?.invoke()
        sourceObservation = null
        coordinates = null
        hasValidSource = false
        lastGraphicsLayer = null
        lastRootPosition = Offset.Unspecified
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        if (!coordinates.isAttached) return
        this.coordinates = coordinates
        if (backdrop is LayerBackdrop) {
            checkSourceChangedAndInvalidate()
        } else {
            val pos = coordinates.positionInRoot()
            if (pos != lastRootPosition) {
                lastRootPosition = pos
                invalidateDraw()
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val canvas = drawContext.canvas
        val coords = coordinates?.takeIf { it.isAttached }
        if (canvas.nativeCanvas.getClipBounds(clipBounds)) {
            var left = maxOf(0f, clipBounds.left - 1f)
            var top = maxOf(0f, clipBounds.top - 1f)
            var right = minOf(size.width, clipBounds.right + 1f)
            var bottom = minOf(size.height, clipBounds.bottom + 1f)
            val currentBackdrop = backdrop
            if (currentBackdrop is LayerBackdrop && coords != null) {
                val srcSize = currentBackdrop.snapshotTransformIn(coords, lastTransform)
                if (srcSize != null) {
                    lastSourceSize = srcSize
                    lastGraphicsLayer = currentBackdrop.graphicsLayer
                    hasValidSource = true
                    lastTransform.copyInto(sourceMatrix.values, 0, 0, 16)
                    val mapped = sourceMatrix.map(
                        Rect(0f, 0f, srcSize.width.toFloat(), srcSize.height.toFloat()),
                    )
                    left = maxOf(left, mapped.left - 1f)
                    top = maxOf(top, mapped.top - 1f)
                    right = minOf(right, mapped.right + 1f)
                    bottom = minOf(bottom, mapped.bottom + 1f)
                } else {
                    hasValidSource = false
                }
            }
            if (right > left && bottom > top) {
                drawFilteredSheetCell(context, currentBackdrop, coords, Rect(left, top, right, bottom), filterPaint)
            }
        }
        drawContent()
    }
}

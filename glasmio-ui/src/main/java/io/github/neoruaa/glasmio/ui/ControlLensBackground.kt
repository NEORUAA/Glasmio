package io.github.neoruaa.glasmio.ui

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.modifier.modifierLocalConsumer
import androidx.compose.ui.modifier.modifierLocalOf
import androidx.compose.ui.modifier.modifierLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.toSize
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.render.Backdrop

private val ModifierLocalControlBackground = modifierLocalOf<Backdrop?> { null }

internal fun Modifier.clearLensBackground(): Modifier = modifierLocalProvider(ModifierLocalControlBackground) { null }

/** Paints this background and includes it in any descendant control lens inside a Sheet. */
@Composable
fun Modifier.glasmioControlBackground(color: Color, shape: Shape = RectangleShape): Modifier =
    background(color, shape).controlLensBackground(shape) { drawRect(color) }

/** Paints this background and includes it in any descendant control lens inside a Sheet. */
@Composable
fun Modifier.glasmioControlBackground(brush: Brush, shape: Shape = RectangleShape, alpha: Float = 1f): Modifier =
    background(brush, shape, alpha).controlLensBackground(shape) { drawRect(brush, alpha = alpha) }

@Composable
internal fun Modifier.controlLensBackground(
    shape: Shape,
    paint: DrawScope.(LayoutCoordinates) -> Unit,
): Modifier {
    val base = LocalSheetLensBackdrop.current ?: return this
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val draw by rememberUpdatedState(paint)
    val layer = remember(base, shape, density, direction) {
        ControlLensBackground(base, shape, density, direction) { draw(it) }
    }
    return onGloballyPositioned { layer.coordinates = it }
        .modifierLocalConsumer { layer.parent = ModifierLocalControlBackground.current ?: base }
        .modifierLocalProvider(ModifierLocalControlBackground) { layer }
}

internal class ControlLensSource(private val fallback: () -> Backdrop) {
    private var local by mutableStateOf<Backdrop?>(null)
    val backdrop: Backdrop get() = local ?: fallback()
    val modifier = Modifier.modifierLocalConsumer { local = ModifierLocalControlBackground.current }
}

@Composable
internal fun rememberControlLensSource(backdrop: Backdrop = LocalGlassBackdrop.current): ControlLensSource {
    val fallback by rememberUpdatedState(LocalSheetLensBackdrop.current ?: backdrop)
    return remember { ControlLensSource { fallback } }
}

private class ControlLensBackground(
    base: Backdrop,
    private val shape: Shape,
    private val density: Density,
    private val direction: LayoutDirection,
    private val paint: DrawScope.(LayoutCoordinates) -> Unit,
) : Backdrop {
    var parent by mutableStateOf(base)
    var coordinates: LayoutCoordinates? by mutableStateOf(null)
    private val sourceToLens = Matrix()
    private val path = Path()

    override val isCoordinatesDependent: Boolean get() = true

    override fun observeSourceChanges(observer: () -> Unit): () -> Unit = parent.observeSourceChanges(observer)

    override fun DrawScope.drawBackdrop(density: Density, coordinates: LayoutCoordinates?, layerBlock: (GraphicsLayerScope.() -> Unit)?) {
        with(parent) { drawBackdrop(density, coordinates, layerBlock) }
        val source = this@ControlLensBackground.coordinates?.takeIf { it.isAttached } ?: return
        if (coordinates == null || !coordinates.isAttached || source.findRootCoordinates() !== coordinates.findRootCoordinates()) return
        val bounds = source.size.toSize()
        if (bounds.isEmpty()) return
        sourceToLens.reset()
        coordinates.transformFrom(source, sourceToLens)
        if (!sourceToLens.values.all { it.isFinite() }) return
        withTransform({ transform(sourceToLens) }) {
            drawContext.size = bounds
            when (val outline = shape.createOutline(bounds, direction, this@ControlLensBackground.density)) {
                is Outline.Rectangle -> with(outline.rect) { clipRect(left, top, right, bottom) { paint(source) } }
                is Outline.Rounded -> {
                    path.rewind()
                    path.addRoundRect(outline.roundRect)
                    clipPath(path) { paint(source) }
                }
                is Outline.Generic -> clipPath(outline.path) { paint(source) }
            }
        }
    }
}

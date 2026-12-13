package io.github.neoruaa.glasmio.ui

import android.graphics.Rect as AndroidRect

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.modifier.modifierLocalConsumer
import androidx.compose.ui.modifier.modifierLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.toSize
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.glass.ControlLensPaintedBackground
import io.github.neoruaa.glasmio.glass.ControlLensSurfaceSource
import io.github.neoruaa.glasmio.glass.LocalControlLensBackdrop
import io.github.neoruaa.glasmio.glass.LocalControlLensHostBackdrop
import io.github.neoruaa.glasmio.glass.ModifierLocalControlLensBackground
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.emptyBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCanvasBackdrop

internal fun Modifier.clearLensBackground(): Modifier = modifierLocalProvider(ModifierLocalControlLensBackground) { null }

/** Paints this background and includes it in descendant control lenses. */
@Composable
fun Modifier.glasmioControlBackground(color: Color, shape: Shape = RectangleShape): Modifier =
    background(color, shape).controlLensBackground(shape) { drawRect(color) }

/** Paints this background and includes it in descendant control lenses. */
@Composable
fun Modifier.glasmioControlBackground(brush: Brush, shape: Shape = RectangleShape, alpha: Float = 1f): Modifier =
    background(brush, shape, alpha).controlLensBackground(shape) { drawRect(brush, alpha = alpha) }

@Composable
internal fun Modifier.controlLensBackground(
    shape: Shape,
    captureFill: (() -> Color)? = null,
    captureBlendMode: BlendMode = BlendMode.SrcOver,
    paint: DrawScope.(LayoutCoordinates) -> Unit,
): Modifier {
    val container = LocalControlLensBackdrop.current
    val base = container ?: rememberControlLensFallback()
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val draw by rememberUpdatedState(paint)
    val currentCaptureFill by rememberUpdatedState(captureFill)
    val layer = remember(container, base, shape, density, direction, captureBlendMode) {
        ControlLensBackground(container, base, shape, density, direction,
            { currentCaptureFill?.invoke() ?: Color.Unspecified }, captureBlendMode) { draw(it) }
    }
    return onGloballyPositioned { layer.coordinates = it }
        .modifierLocalConsumer {
            layer.parent = ModifierLocalControlLensBackground.current?.takeIf { it.container === container } ?: base
        }
        .modifierLocalProvider(ModifierLocalControlLensBackground) { layer }
}

@Composable
internal fun Modifier.controlLensCardBackground(shape: Shape, fill: Color): Modifier {
    val base = LocalGlassColors.current.groupedBackground.copy(alpha = 1f)
    val opaqueFill = fill.compositeOver(base)
    return controlLensBackground(shape, captureFill = { opaqueFill }) { drawRect(fill) }
}

internal class ControlLensSource(
    private val container: () -> Backdrop?,
    private val fallback: () -> Backdrop,
) {
    private var local by mutableStateOf<ControlLensPaintedBackground?>(null)
    private val localBackdrop: Backdrop? get() = local?.takeIf { it.container === container() }
    val backdrop: Backdrop get() = localBackdrop ?: container() ?: fallback()
    val modifier = Modifier.modifierLocalConsumer { local = ModifierLocalControlLensBackground.current }
}

@Composable
private fun rememberControlLensFallback(): Backdrop {
    val host = LocalControlLensHostBackdrop.current
    if (host != null && host !== emptyBackdrop()) return host
    return rememberControlLensColorBackdrop(LocalGlassColors.current.groupedBackground)
}

@Composable
internal fun rememberControlLensColorBackdrop(fill: Color): Backdrop {
    val clip = remember { AndroidRect() }
    val paint: DrawScope.() -> Unit = remember(fill, clip) { { drawControlLensFill(fill, clip) } }
    return rememberCanvasBackdrop(paint)
}

private fun DrawScope.drawControlLensFill(fill: Color, clip: AndroidRect, blendMode: BlendMode = BlendMode.SrcOver) {
    if (drawContext.canvas.nativeCanvas.getClipBounds(clip)) {
        drawRect(fill, Offset(clip.left.toFloat(), clip.top.toFloat()),
            Size(clip.width().toFloat(), clip.height().toFloat()), blendMode = blendMode)
    }
}

@Composable
internal fun rememberControlLensSource(
    backdrop: Backdrop = emptyBackdrop(),
    active: Boolean = true,
): ControlLensSource {
    val container = LocalControlLensBackdrop.current
    if (active && container is ControlLensSurfaceSource) {
        DisposableEffect(container) {
            container.acquire()
            onDispose { container.release() }
        }
    }
    val currentContainer by rememberUpdatedState(container)
    val fallback by rememberUpdatedState(
        if (backdrop === emptyBackdrop()) container ?: rememberControlLensFallback() else backdrop,
    )
    return remember { ControlLensSource({ currentContainer }, { fallback }) }
}

private class ControlLensBackground(
    override val container: Backdrop?,
    base: Backdrop,
    private val shape: Shape,
    private val density: Density,
    private val direction: LayoutDirection,
    private val captureFill: () -> Color,
    private val captureBlendMode: BlendMode,
    private val paint: DrawScope.(LayoutCoordinates) -> Unit,
) : ControlLensPaintedBackground {
    var parent by mutableStateOf(base)
    var coordinates: LayoutCoordinates? by mutableStateOf(null)
    private var transformMatrix: Matrix? = null
    private var roundedPath: Path? = null
    private var roundedBounds: RoundRect? = null
    private val captureClip = AndroidRect()

    override val isCoordinatesDependent: Boolean get() = true

    override fun observeSourceChanges(observer: () -> Unit): () -> Unit = parent.observeSourceChanges(observer)

    override fun DrawScope.drawBackdrop(density: Density, coordinates: LayoutCoordinates?, layerBlock: (GraphicsLayerScope.() -> Unit)?) {
        val fill = captureFill()
        val replacesParent = fill != Color.Unspecified && fill.alpha == 1f && captureBlendMode == BlendMode.SrcOver
        if (!replacesParent) with(parent) { drawBackdrop(density, coordinates, layerBlock) }
        if (fill != Color.Unspecified) {
            drawControlLensFill(fill, captureClip, captureBlendMode)
            return
        }
        val source = this@ControlLensBackground.coordinates?.takeIf { it.isAttached } ?: return
        if (coordinates == null || !coordinates.isAttached || source.findRootCoordinates() !== coordinates.findRootCoordinates()) return
        val bounds = source.size.toSize()
        if (bounds.isEmpty()) return
        val sourceToLens = transformMatrix ?: Matrix().also { transformMatrix = it }
        sourceToLens.reset()
        coordinates.transformFrom(source, sourceToLens)
        if (!sourceToLens.values.all { it.isFinite() }) return
        withTransform({ transform(sourceToLens) }) {
            drawContext.size = bounds
            if (shape === RectangleShape) {
                clipRect(0f, 0f, bounds.width, bounds.height) { paint(source) }
                return@withTransform
            }
            when (val outline = shape.createOutline(bounds, direction, this@ControlLensBackground.density)) {
                is Outline.Rectangle -> with(outline.rect) { clipRect(left, top, right, bottom) { paint(source) } }
                is Outline.Rounded -> {
                    val path = roundedPath ?: Path().also { roundedPath = it }
                    if (roundedBounds != outline.roundRect) {
                        path.rewind()
                        path.addRoundRect(outline.roundRect)
                        roundedBounds = outline.roundRect
                    }
                    clipPath(path) { paint(source) }
                }
                is Outline.Generic -> clipPath(outline.path) { paint(source) }
            }
        }
    }
}

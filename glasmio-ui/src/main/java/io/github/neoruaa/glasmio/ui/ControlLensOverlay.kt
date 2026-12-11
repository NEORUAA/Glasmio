package io.github.neoruaa.glasmio.ui

import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import io.github.neoruaa.glasmio.glass.render.Backdrop

internal val LocalSheetLensBackdrop = staticCompositionLocalOf<Backdrop?> { null }
internal val LocalSheetLensHost = staticCompositionLocalOf<ControlLensOverlayHost?> { null }

@Composable
internal fun currentSheetLensHost(): ControlLensOverlayHost? {
    val view = LocalView.current
    return LocalSheetLensHost.current?.takeIf { it.owner === view }
}

@Composable
internal fun rememberSheetControlLensOverlay(): ControlLensOverlay? {
    val host = currentSheetLensHost() ?: return null
    return remember(host) { ControlLensOverlay(host) }
}

internal class ControlLensOverlayHost(val owner: View) {
    val lenses = mutableStateListOf<ControlLensOverlay>()
    var rootTransform by mutableStateOf<ControlLensTransform?>(null)
        private set

    @Composable
    fun BoxScope.Render() {
        Box(Modifier.matchParentSize().onGloballyPositioned { rootTransform = it.lensTransform() }) {
            for (lens in lenses) key(lens) { with(lens) { Render() } }
        }
    }
}

/** Keeps a control in its layout and moves its lifted lens to the nearest Sheet's overlay. */
internal class ControlLensOverlay(private val host: ControlLensOverlayHost) {
    private data class Lens(val active: () -> Boolean, val content: @Composable BoxScope.() -> Unit)

    private var anchor by mutableStateOf<ControlLensTransform?>(null)
    private var lens by mutableStateOf<Lens?>(null)

    val anchorModifier = Modifier.onGloballyPositioned { anchor = it.lensTransform() }

    @Composable
    fun Attach(active: () -> Boolean, content: @Composable BoxScope.() -> Unit) {
        val context by rememberUpdatedState(currentCompositionLocalContext)
        val currentActive by rememberUpdatedState(active)
        val currentContent by rememberUpdatedState(content)
        DisposableEffect(this) {
            lens = Lens({ currentActive() }) { CompositionLocalProvider(context) { currentContent() } }
            host.lenses.add(this@ControlLensOverlay)
            onDispose {
                host.lenses.remove(this@ControlLensOverlay)
                lens = null
            }
        }
    }

    @Composable
    fun BoxScope.Render() {
        val lifted = lens ?: return
        if (!lifted.active() || anchor == null || host.rootTransform == null) return
        Box(
            Modifier.align(AbsoluteAlignment.TopLeft)
                .graphicsLayer {
                    val root = host.rootTransform
                    val source = anchor
                    if (root != null && source != null && root.scale.x != 0f && root.scale.y != 0f) {
                        transformOrigin = TransformOrigin(0f, 0f)
                        translationX = (source.origin.x - root.origin.x) / root.scale.x
                        translationY = (source.origin.y - root.origin.y) / root.scale.y
                        scaleX = source.scale.x / root.scale.x
                        scaleY = source.scale.y / root.scale.y
                    }
                }
                .layout { measurable, constraints ->
                    val size = anchor?.size ?: IntSize.Zero
                    val child = measurable.measure(Constraints.fixed(size.width, size.height))
                    layout(child.width.coerceIn(constraints.minWidth, constraints.maxWidth),
                        child.height.coerceIn(constraints.minHeight, constraints.maxHeight)) {
                        child.place(0, 0)
                    }
                },
            content = lifted.content,
        )
    }
}

/** Use for new lifted controls so the enclosing Sheet owns the layer by default. */
@Composable
internal fun BoxScope.PlaceControlLens(
    overlay: ControlLensOverlay?,
    active: () -> Boolean,
    visible: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    if (!visible) return
    if (overlay == null) content() else {
        overlay.Attach(active, content)
        if (!active()) content()
    }
}

internal data class ControlLensTransform(val origin: Offset, val size: IntSize, val scale: Offset)

private fun LayoutCoordinates.lensTransform(): ControlLensTransform? {
    if (size.width <= 0 || size.height <= 0) return null
    val origin = localToRoot(Offset.Zero)
    val end = localToRoot(Offset(size.width.toFloat(), size.height.toFloat()))
    return ControlLensTransform(origin, size, Offset((end.x - origin.x) / size.width, (end.y - origin.y) / size.height))
}

package io.github.neoruaa.glasmio.scaffold

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.LocalGlassAppearance
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.glass.GlasmioTopBarBackground
import io.github.neoruaa.glasmio.glass.LocalBlurBackdrop
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.progressiveBlurBackdrop
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.emptyBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCanvasBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCombinedBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.glass.trackBackdropPosition

internal val LocalPageScrollBarState = compositionLocalOf<ScrollableState?> { null }

/** Keep the track at the safe trailing edge, independent of the list's horizontal item padding. */
@Composable
internal fun BoxScope.PageScrollBar(
    state: ScrollableState,
    contentPadding: PaddingValues,
    reverseScrolling: Boolean = false,
) {
    val track = remember(contentPadding) {
        object : PaddingValues by PaddingValues(0.dp) {
            override fun calculateTopPadding() = contentPadding.calculateTopPadding()
            override fun calculateBottomPadding() = contentPadding.calculateBottomPadding()
        }
    }
    GlasmioVerticalScrollBar(
        state = state,
        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
            .windowInsetsPadding(glasmioPageHorizontalInsets(includeSidebar = true)),
        trackPadding = track,
        reverseScrolling = reverseScrolling,
    )
}

/**
 * Measures caller-owned bars and supplies their occupied space to the body.
 * Apply [content]'s padding once, for example with [GlasmioListPage].
 */
@Composable
fun GlasmioScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    contentWindowInsets: WindowInsets = WindowInsets.glasmioPageSafeDrawing,
    containerColor: Color = LocalGlassColors.current.groupedBackground,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        topBar = topBar,
        bottomBar = bottomBar,
        contentWindowInsets = contentWindowInsets,
        containerColor = containerColor,
        contentColor = LocalGlassColors.current.content,
        content = content,
    )
}

/**
 * With [edgeBlur], the top bar uses the selected scroll-edge effect and the bottom bar uses
 * progressive blur. Both sample the body and [containerColor]. A translucent or transparent
 * container needs a provided glass backdrop to sample the pixels behind it.
 * Without one, the bars keep the page's original compositing.
 */
@Composable
fun GlasmioScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    contentWindowInsets: WindowInsets = WindowInsets.glasmioPageSafeDrawing,
    containerColor: Color = LocalGlassColors.current.groupedBackground,
    edgeBlur: Boolean,
    content: @Composable (PaddingValues) -> Unit,
) {
    CompositionLocalProvider(
        LocalGlassBackdrop providesDefault emptyBackdrop(),
        LocalBlurBackdrop providesDefault emptyBackdrop(),
    ) {
        val parent = LocalGlassBackdrop.current
        val canSampleBackground = containerColor.alpha == 1f || parent !== emptyBackdrop()
        val body = if (edgeBlur && LocalGlassAppearance.current.usesBackdrop && canSampleBackground) {
            rememberLayerBackdrop()
        } else null
        val backdrop = when {
            body == null -> null
            containerColor.alpha == 1f -> rememberCombinedBackdrop(rememberCanvasBackdrop(containerColor), body)
            containerColor.alpha == 0f -> rememberCombinedBackdrop(parent, body)
            else -> rememberCombinedBackdrop(parent, rememberCanvasBackdrop(containerColor), body)
        }
        GlasmioScaffold(
            modifier = modifier,
            topBar = { ScaffoldEdgeBar(backdrop, bottomEdge = false, content = topBar) },
            bottomBar = { ScaffoldEdgeBar(backdrop, bottomEdge = true, content = bottomBar) },
            contentWindowInsets = contentWindowInsets,
            containerColor = containerColor,
        ) { padding ->
            val capture = if (body == null) Modifier else Modifier.layerBackdrop(body, reuseContent = true)
                .trackBackdropPosition(body)
            Box(Modifier.fillMaxSize().then(capture)) { content(padding) }
        }
    }
}

@Composable
private fun ScaffoldEdgeBar(
    backdrop: Backdrop?,
    bottomEdge: Boolean,
    content: @Composable () -> Unit,
) {
    Box {
        if (backdrop != null) {
            if (bottomEdge) {
                Box(Modifier.matchParentSize().progressiveBlurBackdrop(backdrop, active = true, alpha = { 1f }, bottomEdge = true))
            } else {
                GlasmioTopBarBackground(backdrop, Modifier.matchParentSize(), active = true, progress = { 1f })
            }
        }
        val sources = if (backdrop == null) emptyArray() else arrayOf(
            LocalGlassBackdrop provides backdrop,
            LocalBlurBackdrop provides backdrop,
        )
        CompositionLocalProvider(*sources, content = content)
    }
}

/** A lazy body for [GlasmioScaffold] with a draggable scroll bar and bounce for short content. */
@Composable
fun GlasmioListPage(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    state: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    Box(modifier.fillMaxSize()) {
        GlasmioOverscrollHost {
            LazyColumn(
                modifier = Modifier.fillMaxSize().consumeWindowInsets(contentPadding),
                state = state,
                flingBehavior = rememberGlasmioFlingBehavior(),
                contentPadding = contentPadding,
                content = content,
            )
        }
        if (LocalPageScrollBarState.current !== state) PageScrollBar(state, contentPadding)
    }
}

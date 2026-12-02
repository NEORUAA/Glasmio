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
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.LocalGlassAppearance
import io.github.neoruaa.glasmio.glass.GlasmioBackdropProvider
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.progressiveBlurBackdrop
import io.github.neoruaa.glasmio.glass.trackBackdropPosition
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCombinedBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop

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
 * With [edgeBlur], the bars sample the body through a progressive blur that fades toward the page.
 */
@Composable
fun GlasmioScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    contentWindowInsets: WindowInsets = WindowInsets.glasmioPageSafeDrawing,
    containerColor: Color = LocalGlassColors.current.groupedBackground,
    edgeBlur: Boolean = false,
    content: @Composable (PaddingValues) -> Unit,
) {
    val blur = edgeBlur && LocalGlassAppearance.current.usesBackdrop
    if (!blur) {
        Scaffold(
            modifier = modifier,
            topBar = topBar,
            bottomBar = bottomBar,
            contentWindowInsets = contentWindowInsets,
            containerColor = containerColor,
            contentColor = LocalGlassColors.current.content,
            content = content,
        )
        return
    }

    val body = rememberLayerBackdrop()
    val backdrop = rememberCombinedBackdrop(LocalGlassBackdrop.current, body)
    Scaffold(
        modifier = modifier,
        topBar = { ScaffoldEdgeBar(backdrop, bottomEdge = false, content = topBar) },
        bottomBar = { ScaffoldEdgeBar(backdrop, bottomEdge = true, content = bottomBar) },
        contentWindowInsets = contentWindowInsets,
        containerColor = containerColor,
        contentColor = LocalGlassColors.current.content,
    ) { padding ->
        Box(Modifier.fillMaxSize().layerBackdrop(body, reuseContent = true).trackBackdropPosition(body)) {
            content(padding)
        }
    }
}

@Composable
private fun ScaffoldEdgeBar(
    backdrop: Backdrop,
    bottomEdge: Boolean,
    content: @Composable () -> Unit,
) {
    Box {
        Box(
            Modifier.matchParentSize()
                .progressiveBlurBackdrop(backdrop, active = true, alpha = { 1f }, bottomEdge = bottomEdge),
        )
        GlasmioBackdropProvider(backdrop) { content() }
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
                contentPadding = contentPadding,
                content = content,
            )
        }
        if (LocalPageScrollBarState.current !== state) PageScrollBar(state, contentPadding)
    }
}

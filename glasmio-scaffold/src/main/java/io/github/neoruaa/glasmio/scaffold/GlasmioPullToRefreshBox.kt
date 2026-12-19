package io.github.neoruaa.glasmio.scaffold

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.LocalGlassColors
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import io.github.neoruaa.glasmio.ui.GlasmioActivityIndicator
import io.github.neoruaa.glasmio.ui.ProgressRingGlyph
import io.github.neoruaa.glasmio.ui.ProgressRingSpin
import io.github.neoruaa.glasmio.ui.spinRefreshRing

private val RefreshReveal = 56.dp
private val RefreshRingSize = 26.dp

/**
 * Reveals a refresh ring above a vertically scrollable child. [isRefreshing] controls how long
 * the ring spins and the space above the child stays open. [onRefresh] is called on release after
 * a sufficient pull. Use [indicatorPadding] to place the ring below a fixed toolbar.
 */
@Composable
fun GlasmioPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    indicatorPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val state = rememberPullToRefreshState()
    val motion = remember { RefreshMotion() }
    val density = LocalDensity.current.density
    val currentRefresh = rememberUpdatedState(onRefresh)
    val releaseObserver = remember(motion, density) {
        object : NestedScrollConnection {
            override suspend fun onPreFling(available: Velocity): Velocity {
                // UIKit measures vertical velocity in points per millisecond.
                val pointsPerMillis = abs(available.y) / (density * 1000f)
                motion.releaseStiffness = (pointsPerMillis * 48.333333f).coerceIn(5f, 150f)
                return Velocity.Zero
            }
        }
    }
    Box(
        modifier
            .clipToBounds()
            .nestedScroll(releaseObserver)
            .pullToRefresh(
                isRefreshing = isRefreshing,
                state = state,
                enabled = !isRefreshing,
                threshold = RefreshReveal,
                onRefresh = {
                    motion.pendingPopStiffness.floatValue = motion.releaseStiffness
                    currentRefresh.value()
                },
            ),
    ) {
        Box(
            Modifier.graphicsLayer {
                translationY = state.distanceFraction.coerceAtLeast(0f) * RefreshReveal.roundToPx()
            },
            content = content,
        )
        Box(Modifier.matchParentSize().padding(indicatorPadding).clipToBounds()) {
            RefreshRing(state, isRefreshing, motion, Modifier.align(Alignment.TopCenter))
        }
    }
}

private class RefreshMotion {
    var releaseStiffness = 5f
    val pendingPopStiffness = mutableFloatStateOf(0f)
    val spin = ProgressRingSpin()
    val exit = Animatable(0f)
    val active = mutableStateOf(false)
}

@Composable
private fun RefreshRing(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    motion: RefreshMotion,
    modifier: Modifier,
) {
    val releaseStiffness = motion.pendingPopStiffness.floatValue
    if (releaseStiffness > 0f) {
        // Attribute a handoff only to the composition that receives the pull request.
        SideEffect { motion.pendingPopStiffness.floatValue = 0f }
    }
    LaunchedEffect(state, isRefreshing, motion) {
        if (isRefreshing) {
            motion.exit.snapTo(0f)
            motion.active.value = true
            spinRefreshRing(motion.spin, releaseStiffness, coroutineContext[MotionDurationScale])
        } else if (motion.active.value) {
            coroutineScope {
                val exitAnimation = launch(start = CoroutineStart.UNDISPATCHED) {
                    motion.exit.animateTo(1f, tween(durationMillis = 300, easing = EaseInOut))
                }
                snapshotFlow { state.distanceFraction <= 0f }.first { it }
                exitAnimation.cancel()
            }
            motion.active.value = false
        }
    }
    val progressSemantics = if (isRefreshing) Modifier.semantics {
        progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
    } else Modifier
    Box(
        modifier
            .size(RefreshRingSize)
            .graphicsLayer {
                val reveal = state.distanceFraction.coerceAtLeast(0f) * RefreshReveal.roundToPx()
                translationY = (reveal - size.height) / 2f
                alpha = if (motion.active.value) {
                    (1f - motion.exit.value) * (reveal / size.height).coerceIn(0f, 1f)
                } else {
                    EaseInOut.transform((reveal / RefreshReveal.roundToPx()).coerceIn(0f, 1f))
                }
                val exitScale = if (motion.active.value) 1f - 0.999f * motion.exit.value else 1f
                scaleX = exitScale
                scaleY = exitScale
            }
            .then(progressSemantics),
    ) {
        ProgressRingGlyph(
            spin = motion.spin,
            size = RefreshRingSize,
            color = LocalGlassColors.current.content,
            pullFraction = { if (motion.active.value) null else state.distanceFraction },
            exitFraction = { motion.exit.value },
        )
    }
}

/** Displays the indeterminate, steadily ticking phase of the pull-to-refresh indicator. */
@Composable
fun GlasmioProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = LocalGlassColors.current.content,
    size: Dp = RefreshRingSize,
) {
    GlasmioActivityIndicator(modifier, color, size)
}

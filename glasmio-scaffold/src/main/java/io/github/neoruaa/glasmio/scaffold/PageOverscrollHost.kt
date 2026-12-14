package io.github.neoruaa.glasmio.scaffold

import androidx.compose.animation.core.DecayAnimation
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.getVelocityFromNanos
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.overscroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity
import kotlin.math.abs
import kotlinx.coroutines.CancellationException

val LocalPageOverscrollFactory = staticCompositionLocalOf<OverscrollFactory?> { null }

/** Bounce only the page body, including short, empty, and loading content. */
@Composable
fun GlasmioOverscrollHost(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val page = remember { PageOverscrollScope() }
    val decay = rememberSplineBasedDecay<Float>()
    val factory = remember(page, decay) { PageOverscrollFactory(page, decay) }
    val stationaryScroll = rememberScrollableState { 0f }
    CompositionLocalProvider(
        LocalPageOverscrollFactory provides factory,
        LocalOverscrollFactory provides factory,
    ) {
        Box(
            modifier.fillMaxSize()
                .pointerInput(page) {
                    // Compose also sends wheel stops to custom fling behaviors. Wheel
                    // deltas already have their own smoothing and need no extra decay.
                    awaitPointerEventScope {
                        while (true) {
                            when (awaitPointerEvent(PointerEventPass.Initial).type) {
                                PointerEventType.Scroll -> page.isWheelScroll = true
                                PointerEventType.Press -> page.isWheelScroll = false
                            }
                        }
                    }
                }
                .overscroll(page.effect)
                .nestedScroll(page.connection)
                .scrollable(stationaryScroll, Orientation.Vertical, flingBehavior = StationaryFling),
            content = content,
        )
    }
}

/**
 * The page's touch fling for a custom list or grid inside [GlasmioOverscrollHost].
 * The first display frame already advances along the Android spline.
 */
@Composable
fun rememberGlasmioFlingBehavior(): FlingBehavior =
    LocalPageOverscrollFactory.current as? PageOverscrollFactory ?: ScrollableDefaults.flingBehavior()

// This host only routes drags for short pages. Running another decay here would
// hold a child at its edge for two frames before returning the same velocity.
private object StationaryFling : FlingBehavior {
    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float = initialVelocity
}

private class PageOverscrollScope {
    val effect = GlasmioOverscrollEffect()
    var isWheelScroll = false
    var nativeScrollDepth = 0
    var nativeFlingDepth = 0
    private var hasFallbackDrag = false

    val connection = object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            // Scrollable children keep their own effect. Refresh and other nested consumers
            // have already had their turn before the fallback receives this remainder.
            if (nativeScrollDepth > 0 || available.y == 0f || source != NestedScrollSource.UserInput) {
                return Offset.Zero
            }
            hasFallbackDrag = true
            return effect.applyToScroll(Offset(0f, available.y), source) { Offset.Zero }
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (nativeFlingDepth > 0) {
                // Data can become scrollable during a pull. Settle the old page offset
                // without taking any velocity away from the newly scrollable child.
                if (hasFallbackDrag || effect.isInProgress) {
                    effect.applyToFling(Velocity.Zero) { Velocity.Zero }
                    hasFallbackDrag = false
                }
                return Velocity.Zero
            }
            if (!hasFallbackDrag && (isWheelScroll || available.y == 0f)) return Velocity.Zero
            val velocity = Velocity(0f, available.y)
            effect.applyToFling(velocity) { Velocity.Zero }
            hasFallbackDrag = false
            return velocity
        }
    }
}

private data class PageOverscrollFactory(
    private val page: PageOverscrollScope,
    private val decay: DecayAnimationSpec<Float>,
) : OverscrollFactory, FlingBehavior {
    override fun createOverscrollEffect(): OverscrollEffect =
        TrackedPageOverscrollEffect(page, GlasmioOverscrollEffect())

    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
        if (page.isWheelScroll) return 0f
        val period = (page.effect.framePeriodSeconds * 1_000_000_000.0).toLong()
        return performPageFling(decay, initialVelocity, period)
    }
}

// Advance only the page's decay. A custom snap or a parent's settle keeps its own frame clock.
internal suspend fun ScrollScope.performPageFling(
    decay: DecayAnimationSpec<Float>,
    initialVelocity: Float,
    framePeriodNanos: Long,
): Float {
    if (abs(initialVelocity) <= 1f) return initialVelocity
    val animation = DecayAnimation(decay, Float.VectorConverter, 0f, initialVelocity)
    var firstFrame = Long.MIN_VALUE
    var position = 0f
    var velocity = initialVelocity
    try {
        do {
            val finished = withFrameNanos { now ->
                if (firstFrame == Long.MIN_VALUE) firstFrame = now
                val playTime = now - firstFrame + framePeriodNanos
                val next = animation.getValueFromNanos(playTime)
                val delta = next - position
                position = next
                velocity = animation.getVelocityFromNanos(playTime)
                val consumed = scrollBy(delta)
                abs(delta - consumed) > .5f || animation.isFinishedFromNanos(playTime)
            }
        } while (!finished)
    } catch (_: CancellationException) {
        // Match Compose's velocity handoff when a scrollable detaches mid-fling.
    }
    return velocity
}

/** Track only the original effect's dispatch; its drawing node and physics stay intact. */
private class TrackedPageOverscrollEffect(
    private val page: PageOverscrollScope,
    private val delegate: OverscrollEffect,
) : OverscrollEffect {
    override val node = delegate.node
    override val isInProgress: Boolean get() = delegate.isInProgress

    override fun applyToScroll(
        delta: Offset,
        source: NestedScrollSource,
        performScroll: (Offset) -> Offset,
    ): Offset {
        val vertical = delta.y != 0f
        if (vertical) page.nativeScrollDepth++
        try {
            return delegate.applyToScroll(delta, source, performScroll)
        } finally {
            if (vertical) page.nativeScrollDepth--
        }
    }

    override suspend fun applyToFling(velocity: Velocity, performFling: suspend (Velocity) -> Velocity) {
        val vertical = velocity.y != 0f
        if (vertical) page.nativeFlingDepth++
        try {
            delegate.applyToFling(velocity, performFling)
        } finally {
            if (vertical) page.nativeFlingDepth--
        }
    }
}

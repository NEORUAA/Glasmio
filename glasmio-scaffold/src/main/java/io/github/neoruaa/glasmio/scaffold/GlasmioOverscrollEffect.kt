// Adapted from Miuix MiuixOverscrollEffect and SpringEngine.
// Copyright 2025, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0
//
// Glasmio carries the edge crossing and the unconsumed velocity into the rebound, starting it on
// the frame that crosses the edge. Springs advance on their first frame, and flings start at release.

package io.github.neoruaa.glasmio.scaffold

import androidx.compose.foundation.OverscrollEffect
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidatePlacement
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sign

internal class GlasmioOverscrollEffect : OverscrollEffect {
    internal val x = Axis()
    internal val y = Axis()

    // Injected by the node when attached.
    internal var invalidateNodePlacement: (() -> Unit)? = null
    internal var launchAnimation: ((suspend CoroutineScope.() -> Unit) -> Job)? = null
    internal var framePeriodSeconds = 1f / 60f
    private var activeFling: Job? = null
    private var edgeRemainder = Offset.Zero
    private var releaseClock: ReleaseFrameClock? = null

    override val isInProgress: Boolean get() = x.active || y.active
    override val node: DelegatableNode = GlasmioOverscrollNode(this)

    internal inner class Axis {
        private var lastPlaced = 0f
        var offset = 0f
            set(value) {
                if (field == value) return
                field = value
                val rounded = round(value)
                if (rounded != lastPlaced) {
                    lastPlaced = rounded
                    invalidateNodePlacement?.invoke()
                }
            }
        var range = 0f
        private var raw = 0f
        private val spring = SpringEngine()
        private var job: Job? = null
        private var reboundAtEdge = false

        val active: Boolean get() = abs(offset) > OffsetThreshold
        private val animating: Boolean get() = job?.isActive == true

        fun reset() {
            offset = 0f
            raw = 0f
        }

        fun drag(delta: Float) {
            if (delta == 0f || range == 0f) return
            raw = (raw + delta).coerceIn(-range, range)
            offset = sign(raw) * SpringMath.dampingDistance(min(abs(raw) / range, 1f), range)
        }

        /** A drag taking over a spring re-derives the touch distance from the current offset. */
        fun takeOverSpring() {
            if (animating) raw = sign(offset) * SpringMath.touchDistance(offset, range)
            job?.cancel()
            reboundAtEdge = false
        }

        fun cancel() {
            job?.cancel()
        }

        /** Return the drag distance left for the scrollable after unstretching this edge. */
        fun pullBack(delta: Float): Float {
            if (!active || delta == 0f || sign(delta) == sign(raw)) return delta
            if (abs(raw) <= abs(delta)) {
                val remainder = delta + raw
                reset()
                return remainder
            }
            drag(delta)
            return 0f
        }

        fun release(velocity: Float): Float {
            cancel()
            reboundAtEdge = false
            if (!active) {
                reset()
                return velocity
            }
            val returning = sign(velocity) != sign(offset)
            settle(velocity)
            return if (returning) velocity / ReleaseScrollRatio else 0f
        }

        /**
         * Rebounds on the frame a fling crosses the edge. Waiting for the fling to return resumes
         * through several dispatches and holds the edge for a frame.
         */
        fun reboundOnEdgeFrame(remainder: Float, velocity: Float) {
            if (animating || abs(remainder) <= .5f || sign(remainder) != sign(velocity)) return
            rebound(remainder, velocity)
            reboundAtEdge = true
        }

        fun rebound(remainder: Float, velocity: Float) {
            if (reboundAtEdge) {
                reboundAtEdge = false
                // A parent took the velocity after the edge frame: return without it.
                if (velocity == 0f && animating) {
                    cancel()
                    settle(0f)
                }
                return
            }
            if (animating || velocity == 0f) return
            // Compose tolerates up to half a pixel of rounding in a consumed fling step.
            if (abs(remainder) > .5f && sign(remainder) == sign(velocity)) {
                offset = remainder.coerceIn(-range / 3f, range / 3f)
                settle(velocity)
            } else {
                settle(velocity / PostFlingRatio)
            }
        }

        private fun settle(velocity: Float) {
            job = launchAnimation?.invoke {
                spring.run(offset, velocity, framePeriodSeconds) { offset = it }
                reset()
            }
        }
    }

    override fun applyToScroll(
        delta: Offset,
        source: NestedScrollSource,
        performScroll: (Offset) -> Offset,
    ): Offset {
        if (source != NestedScrollSource.UserInput) {
            releaseClock?.scrolled = true
            // A snap or a parent may already have reduced the requested distance.
            val consumed = performScroll(delta)
            if (activeFling != null) {
                edgeRemainder = delta - consumed
                y.reboundOnEdgeFrame(edgeRemainder.y, delta.y / framePeriodSeconds)
                x.reboundOnEdgeFrame(edgeRemainder.x, delta.x / framePeriodSeconds)
            }
            return consumed
        }
        activeFling = null
        y.takeOverSpring()
        x.takeOverSpring()
        val adjusted = Offset(x.pullBack(delta.x), y.pullBack(delta.y))
        val remaining = adjusted - performScroll(adjusted)
        y.drag(remaining.y)
        x.drag(remaining.x)
        return delta
    }

    override suspend fun applyToFling(velocity: Velocity, performFling: suspend (Velocity) -> Velocity) {
        val owner = currentCoroutineContext().job
        activeFling = owner
        edgeRemainder = Offset.Zero
        val offered = Velocity(x.release(velocity.x), y.release(velocity.y))
        try {
            // Nested scrolling and sheets get first use of the velocity. A new drag can
            // take ownership while the parent is still settling.
            val clock = currentCoroutineContext()[MonotonicFrameClock]
            val consumed = if (clock == null) performFling(offered) else {
                val release = ReleaseFrameClock(clock, (framePeriodSeconds * 1e9f).toLong())
                releaseClock = release
                try {
                    withContext(release) { performFling(offered) }
                } finally {
                    if (releaseClock === release) releaseClock = null
                }
            }
            val remaining = offered - consumed
            if (activeFling !== owner || !owner.isActive) return
            y.rebound(edgeRemainder.y, remaining.y)
            x.rebound(edgeRemainder.x, remaining.x)
        } finally {
            if (activeFling === owner) activeFling = null
        }
    }

    fun detach() {
        activeFling = null
        launchAnimation = null
        invalidateNodePlacement = null
        x.cancel()
        y.cancel()
        x.reset()
        y.reset()
    }
}

private class GlasmioOverscrollNode(
    val effect: GlasmioOverscrollEffect,
) : Modifier.Node(), CompositionLocalConsumerModifierNode, LayoutModifierNode {

    override fun onAttach() {
        updateEnvironment()
        // Undispatched: a spring started inside a frame awaits the very next frame.
        effect.launchAnimation = { block -> coroutineScope.launch(start = CoroutineStart.UNDISPATCHED, block = block) }
        effect.invalidateNodePlacement = { invalidatePlacement() }
    }

    override fun onDetach() = effect.detach()

    private fun updateEnvironment() {
        val density = currentValueOf(LocalDensity)
        val container = currentValueOf(LocalWindowInfo).containerDpSize
        with(density) {
            effect.y.range = container.height.toPx()
            effect.x.range = container.width.toPx()
        }
        val rate = currentValueOf(LocalView).display?.refreshRate ?: 0f
        if (rate > 1f) effect.framePeriodSeconds = 1f / rate
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        updateEnvironment()
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                translationX = round(effect.x.offset)
                translationY = round(effect.y.offset)
                clip = true
            }
        }
    }
}

internal object SpringMath {
    private const val MaxFrameSeconds = 0.016f
    private const val MinFrameSeconds = 0.001f
    private const val HighVelocity = 5000.0
    private const val StandardPeriod = 0.4f
    private const val HighVelocityPeriod = 0.55f

    /** Damping x - x^2 + x^3/3 of the normalized touch distance. */
    fun dampingDistance(normalized: Float, range: Float): Float {
        val x = normalized.coerceIn(0f, 1f).toDouble()
        return ((x - x * x + x.pow(3.0) / 3.0) * range).toFloat()
    }

    /** Inverse of [dampingDistance]: range - range^(2/3) * (range - 3|offset|)^(1/3). */
    fun touchDistance(offset: Float, range: Float): Float {
        val clamped = min(abs(offset), abs(dampingDistance(1f, range)))
        if (clamped <= 0f) return 0f
        val base = range - 3.0 * clamped
        return (range - range.toDouble().pow(2.0 / 3.0) * sign(base) * abs(base).pow(1.0 / 3.0)).toFloat()
    }

    fun frameSeconds(seconds: Float) = seconds.coerceIn(MinFrameSeconds, MaxFrameSeconds)
    fun period(velocity: Float) = if (abs(velocity) > HighVelocity) HighVelocityPeriod else StandardPeriod
}

/** Critically damped spring toward zero, integrated per frame with Euler steps. */
internal class SpringEngine {
    private var stiffness = 0.0
    private var damping = 0.0
    private var velocity = 0.0
    var position = 0.0
        private set
    private var initialPosition = 0.0
    private var initialVelocity = 0.0

    fun start(from: Float, velocity: Float) {
        val omega = 2.0 * PI / SpringMath.period(velocity)
        stiffness = omega * omega
        damping = 2.0 * omega
        position = from.toDouble()
        initialPosition = position
        this.velocity = velocity.toDouble()
        initialVelocity = this.velocity
    }

    /** Returns true once settled at rest. */
    fun step(seconds: Float): Boolean {
        val dt = SpringMath.frameSeconds(seconds)
        velocity = velocity * (1.0 - damping * dt) - stiffness * position * dt
        position += dt * velocity
        val settled = when {
            initialPosition < 0.0 && position > 0.0 -> true
            initialPosition <= 0.0 || position >= 0.0 ->
                (initialPosition == 0.0 && sign(initialVelocity) != sign(position)) || abs(position) < 1.0
            else -> true
        }
        if (settled) {
            position = 0.0
            velocity = 0.0
        }
        return settled
    }

    suspend fun run(from: Float, velocity: Float, firstFrameSeconds: Float, onFrame: (Float) -> Unit) {
        start(from, velocity)
        var last = -1L
        var finished = false
        while (!finished) {
            finished = withFrameNanos { now ->
                val seconds = if (last < 0L) firstFrameSeconds else (now - last) / 1_000_000_000f
                last = now
                val done = step(seconds)
                onFrame(position.toFloat())
                done
            }
        }
    }
}

private const val OffsetThreshold = 1f
private const val ReleaseScrollRatio = 2.13333f
private const val PostFlingRatio = 1.53333f

/**
 * Starts a fling's animation one display period before its first frame. The animation otherwise
 * starts on that frame at play time zero and holds the content for the frame after release.
 * Every frame keeps its spacing, so the distance is unchanged.
 */
private class ReleaseFrameClock(private val clock: MonotonicFrameClock, private val periodNanos: Long) : MonotonicFrameClock {
    /** Set when the first animation frame scrolls; a parent's settle (a sheet) keeps its own start. */
    var scrolled = false
    private var start = Long.MIN_VALUE
    private var shift = Long.MIN_VALUE

    override suspend fun <R> withFrameNanos(onFrame: (frameTimeNanos: Long) -> R): R {
        if (start == Long.MIN_VALUE) {
            start = System.nanoTime()
            return onFrame(start)
        }
        return clock.withFrameNanos {
            if (shift == Long.MIN_VALUE) shift = if (scrolled) maxOf(0L, start + periodNanos - it) else start - it
            onFrame(it + shift)
        }
    }
}

// Adapted from Miuix MiuixOverscrollEffect and SpringEngine.
// Copyright 2025, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0
//
// Changed for Glasmio: a fling that reaches an edge keeps moving through the frame that hits it,
// and its bounce starts at the fling's full velocity on that same frame. Springs advance on their
// first frame. A fling's first frame moves by one display period of its velocity.
// Miuix shortened that velocity by 1.53x, dropped the overshoot, and held the edge for one frame.

package io.github.neoruaa.glasmio.scaffold

import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sign

internal object GlasmioOverscrollFactory : OverscrollFactory {
    override fun createOverscrollEffect(): OverscrollEffect = GlasmioOverscrollEffect()
    override fun equals(other: Any?): Boolean = this === other
    override fun hashCode(): Int = 1
}

internal class GlasmioOverscrollEffect : OverscrollEffect {
    internal val x = Axis()
    internal val y = Axis()

    // Injected by the node when attached.
    internal var invalidateNodePlacement: (() -> Unit)? = null
    internal var launchAnimation: ((suspend CoroutineScope.() -> Unit) -> Job)? = null
    internal var framePeriodSeconds = 1f / 60f
    private var flinging = false
    /** One display period of the fling velocity, until the fling's first scroll frame. */
    private var flingLead = Offset.Zero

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
        /** Set when a fling frame crossed the edge; its bounce keeps the full fling velocity. */
        var flungIntoEdge = false

        val active: Boolean get() = abs(offset) > OffsetThreshold
        val animating: Boolean get() = job?.isActive == true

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
        }

        fun cancel() {
            job?.cancel()
        }

        /** Consumes a drag back toward rest; returns (consumed, remaining for the scroll). */
        fun pullBack(delta: Float): Pair<Float, Float> {
            if (!active || delta == 0f || sign(delta) == sign(raw)) return 0f to delta
            if (abs(raw) <= abs(delta)) {
                val consumed = -raw
                reset()
                return consumed to delta - consumed
            }
            drag(delta)
            return delta to 0f
        }

        /**
         * Starts the bounce on the frame that crosses the edge. Waiting for the fling to return
         * resumes through several dispatches and held the edge for two frames. The velocity is
         * this frame's fling distance per display period, so the motion stays continuous.
         */
        fun flingIntoEdge(overshoot: Float, velocity: Float) {
            offset += overshoot
            flungIntoEdge = true
            settle(velocity)
        }

        fun settle(velocity: Float) {
            if (abs(offset) <= OffsetThreshold && velocity == 0f) {
                reset()
                return
            }
            job?.cancel()
            job = launchAnimation?.invoke {
                spring.run(offset, velocity, framePeriodSeconds, onFrame = { offset = it }) {
                    if (abs(offset) <= OffsetThreshold) reset()
                }
            }
        }
    }

    override fun applyToScroll(
        delta: Offset,
        source: NestedScrollSource,
        performScroll: (Offset) -> Offset,
    ): Offset {
        if (source != NestedScrollSource.UserInput) {
            // The fling animation's first frame is at play time zero and scrolls nothing, which
            // stalls the frame after release. Scroll one display period of the velocity there.
            val lead = flingLead.takeIf { flinging && delta.getDistance() < it.getDistance() / 2f } ?: Offset.Zero
            flingLead = Offset.Zero
            val step = delta + lead
            // Exactly zero when the step is fully consumed; subtracting the lead back would not be.
            val left = step - performScroll(step)
            // A fling crossing the edge continues into the bounce on this frame. The remainder is
            // still reported as unconsumed so the fling ends and hands its velocity to applyToFling.
            if (flinging && left.y != 0f && !y.active && !y.animating) y.flingIntoEdge(left.y, step.y / framePeriodSeconds)
            if (flinging && left.x != 0f && !x.active && !x.animating) x.flingIntoEdge(left.x, step.x / framePeriodSeconds)
            return delta - left
        }
        y.takeOverSpring()
        x.takeOverSpring()
        val (backY, restY) = y.pullBack(delta.y)
        val (backX, restX) = x.pullBack(delta.x)
        val adjusted = Offset(restX, restY)
        val consumed = performScroll(adjusted)
        val remaining = adjusted - consumed
        y.drag(remaining.y)
        x.drag(remaining.x)
        return Offset(backX + consumed.x + remaining.x, backY + consumed.y + remaining.y)
    }

    override suspend fun applyToFling(velocity: Velocity, performFling: suspend (Velocity) -> Velocity) {
        val activeY = y.active
        val activeX = x.active
        y.cancel()
        x.cancel()
        y.flungIntoEdge = false
        x.flungIntoEdge = false
        var perform = velocity
        // Released while overscrolled: the spring takes the velocity; a fling back toward the
        // content also scrolls it at reduced speed.
        if (activeY && velocity.y != 0f) {
            y.settle(velocity.y)
            perform = Velocity(perform.x, if (sign(velocity.y) == sign(y.offset)) 0f else velocity.y / ReleaseScrollRatio)
        }
        if (activeX && velocity.x != 0f) {
            x.settle(velocity.x)
            perform = Velocity(if (sign(velocity.x) == sign(x.offset)) 0f else velocity.x / ReleaseScrollRatio, perform.y)
        }
        flinging = true
        flingLead = Offset(perform.x, perform.y) * framePeriodSeconds
        val remaining = try { perform - performFling(perform) } finally {
            flinging = false
            flingLead = Offset.Zero
        }
        // Like Miuix, the post-fling spring always restarts from the current offset. Only a fling
        // that crossed the edge keeps its full velocity; other remainders keep Miuix's attenuation.
        // A bounce started by the edge frame already runs with the fling's velocity.
        if (!y.flungIntoEdge || !y.animating) y.settle(if (y.flungIntoEdge) remaining.y else remaining.y / PostFlingRatio)
        if (!x.flungIntoEdge || !x.animating) x.settle(if (x.flungIntoEdge) remaining.x else remaining.x / PostFlingRatio)
        y.flungIntoEdge = false
        x.flungIntoEdge = false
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

    override fun onDetach() {
        effect.launchAnimation = null
        effect.invalidateNodePlacement = null
        effect.x.cancel()
        effect.y.cancel()
        effect.x.reset()
        effect.y.reset()
    }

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

    suspend fun run(from: Float, velocity: Float, firstFrameSeconds: Float, onFrame: (Float) -> Unit, onSettle: () -> Unit) {
        start(from, velocity)
        var last = -1L
        var finished = false
        try {
            while (!finished && currentCoroutineContext().isActive) {
                finished = withFrameNanos { now ->
                    // The first frame advances by one display period instead of holding the edge.
                    val seconds = if (last < 0L) firstFrameSeconds else (now - last) / 1_000_000_000f
                    last = now
                    val done = step(seconds)
                    onFrame(position.toFloat())
                    done
                }
            }
        } finally {
            onSettle()
        }
    }
}

private const val OffsetThreshold = 1f
private const val ReleaseScrollRatio = 2.13333f
private const val PostFlingRatio = 1.53333f

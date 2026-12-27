package io.github.neoruaa.glasmio.scaffold

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableFloatStateOf
import kotlin.math.*

/** SwiftUI Spring(duration:bounce:) expressed in seconds and logical units. */
internal data class HeaderSpring(val duration: Float, val bounce: Float) {
    val omega = (2.0 * PI / duration).toFloat()
    val damping = if (bounce >= 0f) 1f - bounce else 1f / (1f + bounce)
}

internal object HeaderSprings {
    val geometry = HeaderSpring(.416f, .25f)
    val interactive = HeaderSpring(.2f, 0f)
    val up = HeaderSpring(.292f, .5f)
    val downHeight = HeaderSpring(.416f, .416f)
    val downWidth = HeaderSpring(.416f, .5f)
    val kick = HeaderSpring(.25f, 0f)
    val returning = HeaderSpring(.5f, .166f)
}

/** UIKit/SwiftUI GlassContainer constants verified on iOS 27.2 navigation bar transitions. */
internal object HeaderMotionDefaults {
    const val DepartDelaySeconds = .1155f
    const val DropletScale = .2f
    const val MaterializeScale = 1.2f
    const val BlurRadiusDp = 10f
    const val SmoothnessDp = 12f
    const val SeparatedGapDp = 12f
    const val MergedGapDp = 8f
}

internal data class HeaderSlotPlanInput(
    val id: Any,
    val actionKeys: List<Any>,
)

internal data class HeaderSideMorphPlan(
    /** Maps destination slot index -> source slot index for matched/anchored pairs. */
    val targetToSource: Map<Int, Int>,
    /** Maps unmatched source slot index -> matched target slot index to shrink into. */
    val departingAnchors: Map<Int, Int>,
    /** Maps unmatched target slot index -> matched target slot index to emerge from. */
    val incomingAnchors: Map<Int, Int>,
) {
    val hasAnyAnchor: Boolean get() = targetToSource.isNotEmpty()
}

/**
 * Pairs header slots across navigation endpoints:
 * 1. Exact action-key overlap keeps semantic buttons matched even when groups change.
 * 2. Remaining unmatched slots pair from the outermost edge inward (trailing: right, leading: left).
 * 3. Unmatched slots shrink into / emerge from the nearest matched anchor on the same side.
 */
internal fun planHeaderSideMorph(
    from: List<HeaderSlotPlanInput>,
    to: List<HeaderSlotPlanInput>,
    leading: Boolean,
): HeaderSideMorphPlan {
    val usedFrom = mutableSetOf<Int>()
    val usedTo = mutableSetOf<Int>()
    val targetToSource = linkedMapOf<Int, Int>()

    // Pass 1: exact semantic action-key overlap.
    to.forEachIndexed { toIndex, target ->
        if (target.actionKeys.isEmpty()) return@forEachIndexed
        val targetKeys = target.actionKeys.toSet()
        val matchIndex = from.indices.firstOrNull { fromIndex ->
            fromIndex !in usedFrom && from[fromIndex].actionKeys.any { it in targetKeys }
        }
        if (matchIndex != null) {
            usedFrom += matchIndex
            usedTo += toIndex
            targetToSource[toIndex] = matchIndex
        }
    }

    // Pass 2: pair remaining slots from the outermost edge inward.
    val remFrom = from.indices.filter { it !in usedFrom }.let { if (leading) it else it.asReversed() }
    val remTo = to.indices.filter { it !in usedTo }.let { if (leading) it else it.asReversed() }
    val pairCount = min(remFrom.size, remTo.size)
    for (i in 0 until pairCount) {
        val fi = remFrom[i]
        val ti = remTo[i]
        usedFrom += fi
        usedTo += ti
        targetToSource[ti] = fi
    }

    val matchedTargets = targetToSource.keys.sorted()
    fun nearestTarget(index: Int, count: Int): Int? {
        if (matchedTargets.isEmpty()) return null
        val normalized = if (count <= 1) if (leading) 0f else 1f else index.toFloat() / (count - 1)
        val anchorCount = to.size
        return matchedTargets.minByOrNull { anchor ->
            val anchorNorm = if (anchorCount <= 1) if (leading) 0f else 1f else anchor.toFloat() / (anchorCount - 1)
            val dist = abs(normalized - anchorNorm)
            // Break ties toward the outer edge anchor (matching UIKit trailing/leading stability).
            val edgeBias = if (leading) anchorNorm * 1e-4f else (1f - anchorNorm) * 1e-4f
            dist + edgeBias
        }
    }

    val departingAnchors = linkedMapOf<Int, Int>()
    for (fi in from.indices) {
        if (fi !in usedFrom) {
            nearestTarget(fi, from.size)?.let { departingAnchors[fi] = it }
        }
    }
    val incomingAnchors = linkedMapOf<Int, Int>()
    for (ti in to.indices) {
        if (ti !in usedTo) {
            nearestTarget(ti, to.size)?.let { incomingAnchors[ti] = it }
        }
    }
    return HeaderSideMorphPlan(targetToSource, departingAnchors, incomingAnchors)
}

/** Exact damped oscillator integration; retargeting preserves both position and velocity. */
internal class HeaderTrack(
    initial: Float,
    private val positionTolerance: Float = .001f,
    private val velocityTolerance: Float = .015f,
) {
    var value by mutableFloatStateOf(initial)
        private set
    var velocity = 0f
        private set
    var target = initial
    var spring = HeaderSprings.geometry
    var delay = 0f
    val settled get() = abs(value - target) < positionTolerance && abs(velocity) < velocityTolerance && delay <= 0f

    fun snap(value: Float, velocity: Float = 0f) {
        this.value = value
        this.velocity = velocity
        target = value
        delay = 0f
    }

    fun advance(seconds: Float, reduceMotion: Boolean = false) {
        val dt = (seconds - delay.coerceAtLeast(0f)).coerceAtLeast(0f)
        delay = (delay - seconds).coerceAtLeast(0f)
        if (dt == 0f) return
        val w = spring.omega
        val z = if (reduceMotion) 1f else spring.damping
        val x = value - target
        val v = velocity
        val decay = exp(-z * w * dt)
        if (z < 1f) {
            val wd = w * sqrt(1f - z * z)
            val c = cos(wd * dt)
            val s = sin(wd * dt)
            value = target + decay * (x * c + (v + z * w * x) / wd * s)
            velocity = decay * (v * c - (z * w * v + w * w * x) / wd * s)
        } else {
            val b = v + w * x
            value = target + decay * (x + b * dt)
            velocity = decay * (v - w * b * dt)
        }
        if (settled) { value = target; velocity = 0f }
    }
}

internal class HeaderPulse {
    private val x = arrayOf(HeaderTrack(0f), HeaderTrack(1f))
    private val y = arrayOf(HeaderTrack(0f), HeaderTrack(1f))
    private var rising = 0
    fun trigger() {
        val up = rising
        val down = 1 - up
        for (channels in listOf(x, y)) {
            channels[up].target = 1f
            channels[up].spring = HeaderSprings.up
            channels[up].delay = 0f
            channels[down].target = 0f
        }
        x[down].spring = HeaderSprings.downWidth
        x[down].delay = .142f
        y[down].spring = HeaderSprings.downHeight
        y[down].delay = .113f
        rising = down
    }
    fun snap() { (x + y).forEach { it.snap(it.target) } }
    fun advance(dt: Float, reduced: Boolean) {
        (x + y).forEach { it.advance(dt, reduced) }
    }
    fun scale(size: Float, pointLimit: Float, horizontal: Boolean): Float {
        val r = min(sqrt(1.2f), sqrt(1f + pointLimit / size.coerceAtLeast(1f)))
        val channels = if (horizontal) x else y
        fun l(p: Float) = 1f / r + (r - 1f / r) * p
        return l(channels[0].value) * l(channels[1].value)
    }
    val settled get() = (x + y).all { it.settled }
}

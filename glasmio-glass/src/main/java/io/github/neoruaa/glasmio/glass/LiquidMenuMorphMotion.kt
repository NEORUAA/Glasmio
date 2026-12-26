package io.github.neoruaa.glasmio.glass

import io.github.neoruaa.glasmio.core.*
import io.github.neoruaa.glasmio.icons.*

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/** Physical geometry in screen coordinates; the renderer joins both lobes into one field. */
data class LiquidMenuMorphFrame(
    val bounds: Rect,
    val radiusX: Float,
    val radiusY: Float,
    val contentProgress: Float,
    val lensProgress: Float,
    val sourceLobe: Rect? = null,
    val sourceRadiusX: Float = 0f,
    val sourceRadiusY: Float = 0f,
    val smoothing: Float = 0f,
    val sourceOpacity: Float = 1f,
    val sourceBlur: Float = 0f,
    val sourceZoom: Float = 1f,
    val contentBlur: Float = 0f,
    val contentZoom: Float = 1f,
    val portalBlur: Float = 0f,
    val lensHeight: Float = 0f,
    val lensAmount: Float = 0f,
)

/**
 * Independent spring channels for the two liquid envelopes, their pivot, and the optical field.
 * Parameters follow AnimationKit V2. Its geometry helper applies withSpeed(0.7),
 * multiplying spring response while retaining each channel's live velocity.
 */
class LiquidMenuMorphMotion {
    var initialized by mutableStateOf(false)
        private set
    var isExpandedSettled by mutableStateOf(false)
        private set
    var frame by mutableStateOf(
        LiquidMenuMorphFrame(Rect.Zero, 0f, 0f, 0f, 0f),
    )
        private set

    private var source = Rect.Zero
    internal val sourceBounds: Rect get() = source
    // MagicMorphTransformView keeps the recorded content's aspect ratio independently of the skin.
    internal val contentFit: Float get() = menuFit.value
    internal val sourceContentScale: Float get() = sourceScale.value * sourceFit.value
    internal val renderedSourceBlend: Float
        get() = if (removedButton != null) 0f else
            ((1f - frame.contentProgress / .12f) * (sourceHandoff.value / .98f).coerceIn(0f, 1f))
            .coerceIn(0f, 1f)
    private var through = Rect.Zero
    private var removedButton: Rect? = null
    private val closingBounds: Rect get() = removedButton ?: source
    private var destination = Rect.Zero
    private var destinationRadius = 0f
    private var portalZoomReferenceHeight = 0f
    private var density = 1f
    private var openingDirection = 0f
    private var expanded = false
    private var elapsed = 0f
    private var correctionApplied = false
    private var smoothingReleased = false
    private var lensReleased = false
    private var closingKickReleased = false
    private var sourceKickReleased = false
    private var request = 0
    private var runningRequest: Int? = null
    private var runningJob: Job? = null

    private val x = LiquidMenuSpring()
    private val y = LiquidMenuSpring()
    private val width = LiquidMenuSpring()
    private val height = LiquidMenuSpring()
    private val radiusX = LiquidMenuSpring()
    private val radiusY = LiquidMenuSpring()
    private val sourceX = LiquidMenuSpring()
    private val sourceY = LiquidMenuSpring()
    private val sourceWidth = LiquidMenuSpring()
    private val sourceHeight = LiquidMenuSpring()
    private val sourceScale = LiquidMenuSpring(0.0005f, 0.01f)
    private val sourceHandoff = LiquidMenuSpring(0.001f, 0.01f)
    private val menuFit = LiquidMenuSpring(0.0005f, 0.01f)
    private val sourceFit = LiquidMenuSpring(0.0005f, 0.01f)
    private val incomingScale = LiquidMenuSpring(0.0005f, 0.01f)
    private val kick = LiquidMenuSpring()
    private val sourceKick = LiquidMenuSpring()
    private val content = LiquidMenuSpring(0.001f, 0.01f)
    private val sourceContent = LiquidMenuSpring(0.001f, 0.01f)
    private val lens = LiquidMenuSpring(0.001f, 0.01f)
    private val portalBlur = LiquidMenuSpring(0.001f, 0.01f)
    private val lensHeight = LiquidMenuSpring(0.05f, 1f)
    private val displacement = LiquidMenuSpring(0.05f, 1f)
    private val smoothing = LiquidMenuSpring(0.05f, 1f)
    private val channels = listOf(
        x, y, width, height, radiusX, radiusY, menuFit, sourceFit,
        sourceX, sourceY, sourceWidth, sourceHeight, sourceScale, sourceHandoff, incomingScale,
        kick, sourceKick, content, sourceContent, lens, lensHeight, displacement, portalBlur, smoothing,
    )

    fun initialize(source: Rect, target: Rect, targetRadius: Float, density: Float = 1f, through: Rect = source) {
        require(source.isFiniteAndPositive() && target.isFiniteAndPositive() && through.isFiniteAndPositive())
        require(targetRadius.isFinite() && targetRadius >= 0f)
        require(density.isFinite() && density > 0f)
        this.source = source
        this.through = through
        removedButton = null
        destination = target
        destinationRadius = targetRadius.coerceAtMost(target.size.minDimension / 2f)
        portalZoomReferenceHeight = target.height
        this.density = density
        openingDirection = kotlin.math.sign(target.center.y - through.center.y)
        val diameter = initialIncomingDiameter()
        val incomingCenter = initialIncomingCenter()
        x.reset(incomingCenter.x)
        y.reset(incomingCenter.y)
        // UIKit starts from a square base item and a separate transform. Multiplying
        // the animated height by that scale keeps the growing droplet rounder than a
        // direct interpolation between the small and final physical rectangles.
        width.reset(target.width)
        height.reset(target.width)
        radiusX.reset(target.width / 2f)
        radiusY.reset(target.width / 2f)
        incomingScale.reset(diameter / target.width)
        sourceX.reset(source.center.x)
        sourceY.reset(source.center.y)
        sourceWidth.reset(source.width)
        sourceHeight.reset(source.height)
        sourceScale.reset(1f)
        sourceHandoff.reset(0f)
        menuFit.reset(1f)
        sourceFit.reset(1f)
        kick.reset(0f)
        sourceKick.reset(0f)
        content.reset(0f)
        sourceContent.reset(1f)
        lens.reset(0f)
        // The glass effect starts at 20 pt, while the portal map starts neutral.
        lensHeight.reset(20f * density)
        displacement.reset(0f)
        portalBlur.reset(0f)
        smoothing.reset(0f)
        expanded = false
        elapsed = 0f
        correctionApplied = false
        smoothingReleased = false
        lensReleased = false
        closingKickReleased = false
        sourceKickReleased = false
        initialized = true
        isExpandedSettled = false
        frame = calculateFrame()
    }

    /** Follow the original button's decaying press transform without restarting its springs. */
    fun updateSource(source: Rect, through: Rect = source) {
        if (!initialized || removedButton != null || !source.isFiniteAndPositive() || !through.isFiniteAndPositive()) return
        this.source = source
        this.through = through
        if (!expanded) configureCollapse()
    }

    /** Collapse without restoring foreground pixels when the source button is gone. */
    @androidx.annotation.RestrictTo(androidx.annotation.RestrictTo.Scope.LIBRARY_GROUP)
    fun closeWithoutButton(button: Rect) {
        if (!initialized || removedButton != null) return
        removedButton = button.takeIf { it.isFiniteAndPositive() } ?: through
        through = closingBounds
        if (!expanded) configureCollapse()
    }

    @androidx.annotation.RestrictTo(androidx.annotation.RestrictTo.Scope.LIBRARY_GROUP)
    fun setOpeningDirection(opensAbove: Boolean) {
        openingDirection = if (opensAbove) -1f else 1f
    }

    suspend fun animateTo(expanded: Boolean) {
        if (!initialized) return
        retarget(expanded)
        animateCurrentTargets()
    }

    /** Resize the destination without replaying the eject, blur or lens actions. */
    fun updateTarget(target: Rect, targetRadius: Float): Boolean {
        if (!initialized || !target.isFiniteAndPositive() || !targetRadius.isFinite() || targetRadius < 0f) return false
        val radius = targetRadius.coerceAtMost(target.size.minDimension / 2f)
        if (destination == target && destinationRadius == radius) return false
        destination = target
        destinationRadius = radius
        isExpandedSettled = false
        if (expanded) configureExpansionGeometry() else configureCollapse()
        frame = calculateFrame()
        return true
    }

    /** Continue an active opening, or start its geometry clock again after it has settled. */
    suspend fun animateToTarget(target: Rect, targetRadius: Float) {
        if (!updateTarget(target, targetRadius) || runningRequest == request && runningJob?.isActive == true) return
        animateCurrentTargets()
    }

    private suspend fun animateCurrentTargets() {
        val currentRequest = ++request
        runningRequest = currentRequest
        runningJob = currentCoroutineContext().job
        try {
            val durationScale = currentCoroutineContext()[MotionDurationScale]
            var previousFrame: Long? = null
            while (currentRequest == request) {
                val done = withFrameNanos { now ->
                    val previous = previousFrame
                    previousFrame = now
                    val factor = durationScale?.scaleFactor ?: 1f
                    when {
                        currentRequest != request -> true
                        factor <= 0f -> {
                            finishTimeline()
                            true
                        }
                        previous == null -> false
                        else -> advanceBy((now - previous) / 1_000_000_000f / factor)
                    }
                }
                if (done) return
            }
        } finally {
            if (runningRequest == currentRequest) {
                runningRequest = null
                runningJob = null
            }
        }
    }

    /** Retarget every live channel. Values and velocities are never reset on interruption. */
    fun retarget(expanded: Boolean) {
        if (!initialized) return
        // Only the fully hidden source can be re-seeded. During a reversal both
        // surfaces retain their local bounds, independent scales and momentum.
        if (!expanded && isExpandedSettled) {
            val pivot = collapsedPivot()
            sourceX.reset(pivot.x)
            sourceY.reset(pivot.y)
            val side = closingBounds.size.minDimension
            sourceWidth.reset(side)
            sourceHeight.reset(side)
            sourceFit.reset(side / closingBounds.width)
        }
        this.expanded = expanded
        isExpandedSettled = false
        portalZoomReferenceHeight = destination.height
        elapsed = 0f
        correctionApplied = false
        smoothingReleased = false
        lensReleased = false
        closingKickReleased = false
        sourceKickReleased = expanded
        portalBlur.target(1f, BlurInSpring)
        // Lens on and Change lensing dimension share a transaction. The final
        // displacement target uses the arriving item's short side and main spring.
        val main = if (expanded) EjectSpring else AbsorbSpring
        lens.target(1f, main)
        val arriving = if (expanded) destination else closingBounds
        val depth = 0.3f * minOf(arriving.size.minDimension, 250f * density)
        lensHeight.target(depth, main)
        displacement.target(depth, main)
        sourceFit.target(1f, main)
        if (expanded) {
            removedButton = null
            configureExpansionGeometry()
            menuFit.target(1f, EjectSpring)
            sourceHandoff.target(0f, EjectSpring)
            incomingScale.target(1f, EjectSpring)
            sourceKick.target(0f, EjectSpring)
            sourceContent.target(0f, EjectSpring)
            content.target(1f, EjectSpring)
            smoothing.target(20f * density, SmoothingSpring)
        } else {
            val menuAspect = destination.width / destination.height
            val sourceAspect = closingBounds.width / closingBounds.height
            menuFit.target(maxOf(1f, menuAspect / sourceAspect), AbsorbSpring)
            sourceHandoff.target(1f, AbsorbSpring)
            configureCollapse()
        }
        frame = calculateFrame()
    }

    private fun configureExpansionGeometry() {
        val pivot = collapsedPivot()
        sourceX.target(pivot.x, EjectSpring)
        sourceY.target(pivot.y, EjectSpring)
        sourceWidth.target(source.size.minDimension, CollapseSpring)
        sourceHeight.target(source.size.minDimension, CollapseSpring)
        // Native bounds keep their collapse spring while their transform follows Eject.
        sourceScale.target(0.25f, EjectSpring)
        x.target(destination.center.x, EjectSpring)
        y.target(destination.center.y, EjectSpring)
        width.target(destination.width, EjectSpring)
        height.target(destination.height, EjectSpring)
        // A late resize must retain the correction action that has already occurred.
        radiusX.target(if (correctionApplied) destinationRadius else destination.width, EjectSpring)
        radiusY.target(if (correctionApplied) destinationRadius else destination.width, EjectSpring)
        if (!correctionApplied) kick.target(kickAmount(-80f), KickSpring)
    }

    /** Advance the exact second-order solutions, splitting at timeline action boundaries. */
    fun advanceBy(seconds: Float): Boolean {
        if (!initialized) return true
        var remaining = seconds.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
        while (remaining > 0f) {
            applyTimelineActions()
            val nextAction = minOf(
                if (expanded && !correctionApplied) CorrectionDelay else Float.POSITIVE_INFINITY,
                if (!lensReleased) opticalReleaseDelay() else Float.POSITIVE_INFINITY,
                if (!smoothingReleased) {
                    if (expanded) SmoothingReleaseDelay else AbsorbSmoothingReleaseDelay
                } else Float.POSITIVE_INFINITY,
                if (!expanded && !closingKickReleased) AbsorbEjecteeUnkickDelay else Float.POSITIVE_INFINITY,
                if (!expanded && !sourceKickReleased) AbsorbSourceUnkickDelay else Float.POSITIVE_INFINITY,
            )
            val step = minOf(remaining, (nextAction - elapsed).coerceAtLeast(0f))
            if (step <= 0f) {
                applyTimelineActions()
                continue
            }
            channels.forEach { it.advance(step, snapWhenSettled = false) }
            elapsed += step
            remaining -= step
        }
        applyTimelineActions()
        val nextFrame = calculateFrame()
        val timelineFinished = smoothingReleased && (expanded || sourceKickReleased)
        val settled = timelineFinished && (channels.all { it.isSettled } || (!expanded && visuallyCollapsed(nextFrame)))
        if (settled) finishTimeline() else frame = nextFrame
        return settled
    }

    private fun finishTimeline() {
        elapsed = maxOf(elapsed, SmoothingReleaseDelay)
        applyTimelineActions()
        channels.forEach { it.finish() }
        frame = calculateFrame()
        isExpandedSettled = expanded
    }

    private fun applyTimelineActions() {
        if (!lensReleased && elapsed + 0.000001f >= opticalReleaseDelay()) {
            lensReleased = true
            portalBlur.target(0f, BlurOutSpring)
            val release = if (expanded) EjectLensOffSpring else AbsorbLensOffSpring
            lens.target(0f, release)
            lensHeight.target(0f, release)
            displacement.target(0f, release)
        }
        if (!expanded) {
            if (!closingKickReleased && elapsed + 0.000001f >= AbsorbEjecteeUnkickDelay) {
                closingKickReleased = true
                kick.target(0f, AbsorbSpring)
            }
            if (!sourceKickReleased && elapsed + 0.000001f >= AbsorbSourceUnkickDelay) {
                sourceKickReleased = true
                sourceKick.target(0f, AbsorbSpring)
            }
            if (!smoothingReleased && elapsed + 0.000001f >= AbsorbSmoothingReleaseDelay) {
                smoothingReleased = true
                smoothing.target(0f, SmoothingReleaseSpring)
            }
            return
        }
        if (!correctionApplied && elapsed + 0.000001f >= CorrectionDelay) {
            correctionApplied = true
            // Overrounding settles independently after the eject has already gained momentum.
            radiusX.target(destinationRadius, CorrectionSpring)
            radiusY.target(destinationRadius, CorrectionSpring)
            kick.target(0f, EjectSpring)
        }
        if (!smoothingReleased && elapsed + 0.000001f >= SmoothingReleaseDelay) {
            smoothingReleased = true
            smoothing.target(0f, SmoothingReleaseSpring)
        }
    }

    private fun configureCollapse() {
        val target = closingBounds
        val diameter = initialIncomingDiameter()
        // Keep the shrinking menu droplet aligned with the trigger preview while the
        // fused source envelope returns to its own center.
        val incomingCenter = if (removedButton != null) target.center else initialIncomingCenter()
        x.target(incomingCenter.x, AbsorbSpring)
        y.target(incomingCenter.y, AbsorbSpring)
        width.target(destination.width, AbsorbSpring)
        height.target(destination.width, AbsorbSpring)
        incomingScale.target(diameter / destination.width, AbsorbSpring)
        // The synthetic through item is a square base with half-width raw radii.
        // Keep those radii separate from its scale, including during a reversal.
        radiusX.target(destination.width / 2f, AbsorbSpring)
        radiusY.target(destination.width / 2f, AbsorbSpring)
        // Match horizontal travel to contraction so the wide panel stays inside the window.
        sourceX.target(target.center.x, AbsorbSpring)
        sourceY.target(target.center.y, AbsorbSpring)
        sourceWidth.target(target.width, AbsorbSpring)
        sourceHeight.target(target.height, AbsorbSpring)
        sourceScale.target(1f, AbsorbSpring)
        if (!closingKickReleased && removedButton == null) kick.target(kickAmount(-80f), KickSpring)
        else kick.target(0f, AbsorbSpring)
        sourceKick.target(if (removedButton != null || sourceKickReleased) 0f else kickAmount(40f), AbsorbSpring)
        content.target(0f, AbsorbSpring)
        sourceContent.target(if (removedButton != null) 0f else 1f, AbsorbSpring)
        val radius = if (smoothingReleased) 0f else 20f * density
        val spring = if (smoothingReleased) SmoothingReleaseSpring else SmoothingSpring
        smoothing.target(radius, spring)
    }

    private fun visuallyCollapsed(frame: LiquidMenuMorphFrame): Boolean {
        if (!x.isSettled || !sourceScale.isSettled || !sourceWidth.isSettled || !sourceHeight.isSettled) return false
        if (!sourceX.isSettled || !sourceY.isSettled || !sourceKick.isSettled) return false
        val shell = frame.sourceLobe ?: return false
        val epsilon = 0.25f
        val target = closingBounds
        if (abs(shell.left - target.left) > epsilon || abs(shell.top - target.top) > epsilon ||
            abs(shell.right - target.right) > epsilon || abs(shell.bottom - target.bottom) > epsilon
        ) return false
        val incoming = frame.bounds
        val sourceOpacitySettled = if (removedButton != null) frame.sourceOpacity < 0.02f else frame.sourceOpacity > 0.98f
        return incoming.left >= target.left - epsilon && incoming.top >= target.top - epsilon &&
            incoming.right <= target.right + epsilon && incoming.bottom <= target.bottom + epsilon &&
            frame.contentProgress < 0.02f && sourceOpacitySettled &&
            abs(kick.value) < epsilon && abs(sourceKick.value) < epsilon &&
            frame.smoothing < epsilon && frame.lensProgress < 0.02f
    }

    private fun collapsedPivot(): Offset {
        val center = through.center * 0.75f + destination.center * 0.25f
        val side = closingBounds.size.minDimension
        val inset = side / 8f
        val pivot = alignedCenter(Offset(
            boundedCenter(center.x, destination.left, destination.right, inset),
            boundedCenter(center.y, destination.top, destination.bottom, inset),
        ), side)
        // The shrunken source must clear the curved corners as well as the straight edges.
        val radius = maxOf(destinationRadius, inset).coerceAtMost(destination.size.minDimension / 2f)
        val nearest = Offset(
            boundedCenter(pivot.x, destination.left, destination.right, radius),
            boundedCenter(pivot.y, destination.top, destination.bottom, radius),
        )
        val delta = pivot - nearest
        val distance = delta.getDistance()
        val clearance = (radius - inset).coerceAtLeast(0f)
        return if (distance > clearance) nearest + delta * (clearance / distance) else pivot
    }

    private fun initialIncomingDiameter(): Float =
        (destination.width * 0.5f * through.height / maxOf(destination.width, destination.height))
            .coerceAtLeast(1f)

    private fun initialIncomingCenter(): Offset = alignedCenter(Offset(
        boundedCenter(through.center.x, source.left, source.right, through.width / 2f),
        boundedCenter(through.center.y, source.top, source.bottom, through.height / 2f),
    ), destination.width)

    private fun boundedCenter(value: Float, start: Float, end: Float, inset: Float): Float {
        val minimum = start + inset
        val maximum = end - inset
        // Independently rounded anchors can exceed their host by a fraction of a pixel.
        // An item that cannot fit is centered, minimizing overflow equally on both sides.
        return if (minimum <= maximum) value.coerceIn(minimum, maximum) else start + (end - start) / 2f
    }

    private fun alignedCenter(center: Offset, side: Float): Offset {
        // AnimationKit aligns the synthetic base rect's origin in point coordinates,
        // using nearest rounding with ties away from zero, before applying its scale.
        fun aligned(value: Float): Float {
            val points = value / density
            return (if (points < 0f) ceil(points - 0.5f) else floor(points + 0.5f)) * density
        }
        return Offset(aligned(center.x - side / 2f) + side / 2f,
            aligned(center.y - side / 2f) + side / 2f)
    }

    private fun kickAmount(points: Float): Float {
        val heightPoints = destination.height / density
        val heightFactor = ((heightPoints - 60f) / 140f).coerceIn(0.5f, 1f)
        // UIKit supplies the resolved edge (0 or 1), not the center of the trigger.
        return -points * density * heightFactor * openingDirection
    }

    private fun calculateFrame(): LiquidMenuMorphFrame {
        val scaleIn = incomingScale.value.coerceAtLeast(if (removedButton != null) 0f else 0.001f)
        val size = Size((width.value * scaleIn).coerceAtLeast(1f), (height.value * scaleIn).coerceAtLeast(1f))
        val incoming = Rect(
            // MagicMorph's kick transformer multiplies translation by the live scaleY.
            Offset(x.value - size.width / 2f, y.value + kick.value * scaleIn - size.height / 2f),
            size,
        )
        val scale = sourceScale.value.coerceAtLeast(0.01f)
        val sourceSize = Size(
            (sourceWidth.value * scale).coerceAtLeast(1f),
            (sourceHeight.value * scale).coerceAtLeast(1f),
        )
        val sourceCenter = Offset(sourceX.value, sourceY.value + sourceKick.value * scale)
        val sourceBounds = Rect(
            Offset(sourceCenter.x - sourceSize.width / 2f, sourceCenter.y - sourceSize.height / 2f),
            sourceSize,
        )
        val sourceRadius = sourceSize.minDimension / 2f
        // The radius springs overdrive the droplet during ejection. Keep their momentum,
        // but fit each visible corner to its half-extent so adjacent arcs meet tangentially.
        return LiquidMenuMorphFrame(
            bounds = incoming,
            radiusX = (radiusX.value * scaleIn).coerceIn(0f, size.width / 2f),
            radiusY = (radiusY.value * scaleIn).coerceIn(0f, size.height / 2f),
            contentProgress = content.value.coerceIn(0f, 1f),
            lensProgress = lens.value.coerceIn(0f, 1f),
            sourceLobe = sourceBounds,
            sourceRadiusX = sourceRadius,
            sourceRadiusY = sourceRadius,
            smoothing = smoothing.value.coerceAtLeast(0f),
            sourceOpacity = sourceContent.value.coerceIn(0f, 1f),
            sourceBlur = 4f * density * (1f - sourceContent.value.coerceIn(0f, 1f)),
            sourceZoom = 1f + (portalZoomScale() - 1f) * portalBlur.value,
            contentBlur = 4f * density * (1f - content.value.coerceIn(0f, 1f)),
            contentZoom = 1f + (portalZoomScale() - 1f) * portalBlur.value,
            portalBlur = 4f * density * portalBlur.value.coerceAtLeast(0f),
            lensHeight = lensHeight.value.coerceAtLeast(0f),
            lensAmount = -maxOf(displacement.value, 0.001f * density),
        )
    }

    private fun opticalReleaseDelay(): Float = if (expanded) EjectOpticalReleaseDelay else AbsorbOpticalReleaseDelay

    private fun portalZoomScale(): Float {
        // Optical actions belong to the current opening/closing transaction. Content resizing
        // only retargets geometry, avoiding an instantaneous portal zoom change mid-flight.
        val heightFactor = ((portalZoomReferenceHeight / density - 215f) / 305f).coerceIn(0f, 1f)
        return 1.65f + (1.2f - 1.65f) * heightFactor
    }

    private companion object {
        const val GeometrySpeed = 0.7f
        // Presentation retargets, not the earlier model-layer writes. Medians of the
        // iOS 27.2 traces in docs/menu-motion.md, in seconds rather than frame counts.
        const val CorrectionDelay = 0.078f
        const val SmoothingReleaseDelay = 0.3f * GeometrySpeed
        const val EjectOpticalReleaseDelay = 0.095f
        const val AbsorbEjecteeUnkickDelay = 0.072f
        const val AbsorbSourceUnkickDelay = 0.122f
        const val AbsorbOpticalReleaseDelay = AbsorbEjecteeUnkickDelay
        const val AbsorbSmoothingReleaseDelay = AbsorbEjecteeUnkickDelay
        val CollapseSpring = LiquidMenuSpringSpec(1f, 0.3f * GeometrySpeed)
        val EjectSpring = LiquidMenuSpringSpec(0.75f, 0.5f * GeometrySpeed)
        val CorrectionSpring = EjectSpring
        val KickSpring = LiquidMenuSpringSpec(1f, 0.2f * GeometrySpeed)
        val BlurInSpring = LiquidMenuSpringSpec(1f, 0.3f * GeometrySpeed)
        val BlurOutSpring = LiquidMenuSpringSpec(0.8f, 0.45f * GeometrySpeed)
        val EjectLensOffSpring = LiquidMenuSpringSpec(1f, 0.6f * GeometrySpeed)
        val AbsorbLensOffSpring = LiquidMenuSpringSpec(1f, 0.4f * GeometrySpeed)
        val AbsorbSpring = LiquidMenuSpringSpec(0.8f, 0.7f * GeometrySpeed)
        val SmoothingSpring = LiquidMenuSpringSpec(1f, 0.1f * GeometrySpeed)
        val SmoothingReleaseSpring = LiquidMenuSpringSpec(1f, 0.6f * GeometrySpeed)
    }
}

@androidx.annotation.RestrictTo(androidx.annotation.RestrictTo.Scope.LIBRARY_GROUP)
val GlassExpansionSpring = LiquidMenuSpringSpec(0.7f, 0.5f)

data class LiquidMenuSpringSpec(val dampingRatio: Float, val response: Float) {
    val omega = (2.0 * PI / response).toFloat()
    val alpha = dampingRatio * omega
    val frequency = if (dampingRatio >= 0.9999f) 0f else omega * sqrt(1f - dampingRatio * dampingRatio)
}

/** Closed-form damped oscillator; integrating a long frame never injects numerical energy. */
class LiquidMenuSpring(
    private val valueTolerance: Float = 0.2f,
    private val velocityTolerance: Float = 3f,
) {
    var value = 0f
        private set
    var velocity = 0f
        private set
    private var destination = 0f
    private var spec = LiquidMenuSpringSpec(1f, 0.3f)
    val isSettled: Boolean get() = abs(value - destination) < valueTolerance && abs(velocity) < velocityTolerance

    fun reset(value: Float) {
        this.value = value
        destination = value
        velocity = 0f
    }

    fun target(value: Float, spec: LiquidMenuSpringSpec) {
        destination = value
        this.spec = spec
    }

    @androidx.annotation.RestrictTo(androidx.annotation.RestrictTo.Scope.LIBRARY_GROUP)
    fun target(value: Float, spec: LiquidMenuSpringSpec, retargetImpulse: Float) {
        velocity += (value - destination) * spec.omega * spec.omega * retargetImpulse
        target(value, spec)
    }

    fun finish() {
        value = destination
        velocity = 0f
    }

    fun advance(seconds: Float) = advance(seconds, snapWhenSettled = true)

    internal fun advance(seconds: Float, snapWhenSettled: Boolean) {
        val omega = spec.omega
        val displacement = value - destination
        val alpha = spec.alpha
        val decay = exp(-alpha * seconds)
        if (spec.dampingRatio >= 0.9999f) {
            val coefficient = velocity + omega * displacement
            val nextDisplacement = decay * (displacement + coefficient * seconds)
            velocity = decay * (velocity - omega * coefficient * seconds)
            value = destination + nextDisplacement
        } else {
            val frequency = spec.frequency
            val cosine = cos(frequency * seconds)
            val sine = sin(frequency * seconds)
            val coefficient = (velocity + alpha * displacement) / frequency
            val nextDisplacement = decay * (displacement * cosine + coefficient * sine)
            velocity = decay * (
                -alpha * (displacement * cosine + coefficient * sine) +
                    frequency * (-displacement * sine + coefficient * cosine)
                )
            value = destination + nextDisplacement
        }
        if (snapWhenSettled && isSettled) finish()
    }
}

private fun Rect.isFiniteAndPositive(): Boolean =
    left.isFinite() && top.isFinite() && right.isFinite() && bottom.isFinite() &&
        width > 0f && height > 0f

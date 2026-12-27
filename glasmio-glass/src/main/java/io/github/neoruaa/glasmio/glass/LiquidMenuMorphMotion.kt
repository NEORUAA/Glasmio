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
        LiquidMenuMorphFrame(Rect.Zero, 0f, 0f, 0f, 1f),
    )
        private set

    private var source = Rect.Zero
    internal val sourceBounds: Rect get() = source
    internal val renderedSourceBlend: Float
        get() = if (removedButton != null) 0f else (1f - frame.contentProgress / .12f).coerceIn(0f, 1f)
    private var through = Rect.Zero
    private var destinationAnchorY = 0.5f
    private var removedButton: Rect? = null
    private val closingBounds: Rect get() = removedButton ?: source
    private var destination = Rect.Zero
    private var destinationRadius = 0f
    private var sourceRadiusLimit = Float.POSITIVE_INFINITY
    private var portalZoomReferenceHeight = 0f
    private var density = 1f
    private var expanded = false
    private var elapsed = 0f
    private var correctionApplied = false
    private var smoothingReleased = false
    private var lensReleased = false
    private var largeKickReleased = false
    private var smallKickReleased = false
    private var portalBlurReleased = false
    private var request = 0
    private var runningRequest: Int? = null
    private var runningJob: Job? = null

    // Each surface retains its own state when the direction changes. Area
    // selects the roles in the transaction, independently of the trigger type.
    private var menu = Element()
    private var button = Element()
    private var sharedForeground: Element? = null
    internal val menuViewport: Rect
        get() = if (sharedForeground === button) requireNotNull(frame.sourceLobe) else frame.bounds
    internal val buttonViewport: Rect?
        get() = if (sharedForeground === menu) frame.bounds else frame.sourceLobe
    private var largerIsButton = false
    private val ejecting get() = expanded != largerIsButton
    private val larger get() = if (largerIsButton) button else menu
    private val smaller get() = if (largerIsButton) menu else button
    private val largeBounds get() = if (largerIsButton) closingBounds else destination
    private val smallBounds get() = if (largerIsButton) destination else closingBounds
    private val buttonRadius get() = minOf(sourceRadiusLimit, closingBounds.size.minDimension / 2f)
    private val largeRadius get() = if (largerIsButton) buttonRadius else destinationRadius
    private val smallRadius get() = if (largerIsButton) destinationRadius else buttonRadius
    private val content = LiquidMenuSpring(0.001f, 0.01f)
    private val sourceContent = LiquidMenuSpring(0.001f, 0.01f)
    private val lens = LiquidMenuSpring(0.001f, 0.01f)
    private val portalBlur = LiquidMenuSpring(0.001f, 0.01f)
    private val lensHeight = LiquidMenuSpring(0.05f, 1f)
    private val displacement = LiquidMenuSpring(0.05f, 1f)
    private val menuFit = LiquidMenuSpring(.0005f, .01f)
    private val sourceFit = LiquidMenuSpring(.0005f, .01f)
    internal val contentFit get() = menuFit.value
    internal val sourceContentScale get() = button.scale.value * sourceFit.value
    private val smoothing = LiquidMenuSpring(0.05f, 1f)
    private val channels = menu.channels + button.channels +
        listOf(content, sourceContent, lens, lensHeight, displacement, menuFit, sourceFit, portalBlur, smoothing)

    private class Element {
        val x = LiquidMenuSpring()
        val y = LiquidMenuSpring()
        val width = LiquidMenuSpring()
        val height = LiquidMenuSpring()
        val radius = LiquidMenuSpring()
        val scale = LiquidMenuSpring(.0005f, .01f)
        val kick = LiquidMenuSpring()
        val channels = listOf(x, y, width, height, radius, scale, kick)

        fun reset(center: Offset, size: Size, cornerRadius: Float, transform: Float) {
            x.reset(center.x)
            y.reset(center.y)
            width.reset(size.width)
            height.reset(size.height)
            radius.reset(cornerRadius)
            scale.reset(transform)
            kick.reset(0f)
        }

        fun target(
            center: Offset,
            size: Size,
            cornerRadius: Float,
            transform: Float,
            spring: LiquidMenuSpringSpec,
            boundsSpring: LiquidMenuSpringSpec = spring,
            positionSpring: LiquidMenuSpringSpec = spring,
        ) {
            x.target(center.x, positionSpring)
            y.target(center.y, positionSpring)
            width.target(size.width, boundsSpring)
            height.target(size.height, boundsSpring)
            radius.target(cornerRadius, boundsSpring)
            scale.target(transform, spring)
        }

        fun bounds(): Rect {
            // The kick is local to this layer, inside its animated transform.
            val factor = scale.value.coerceAtLeast(.001f)
            val size = Size((width.value * factor).coerceAtLeast(1f), (height.value * factor).coerceAtLeast(1f))
            val center = Offset(x.value, y.value + kick.value * factor)
            return Rect(center - Offset(size.width, size.height) * .5f, size)
        }

        fun visibleRadius(bounds: Rect) =
            (radius.value * scale.value).coerceIn(0f, bounds.size.minDimension / 2f)
    }

    fun initialize(source: Rect, target: Rect, targetRadius: Float, density: Float = 1f, through: Rect = source) {
        initialize(source, target, targetRadius, density, through, sourceHasGlassBackground = true)
    }

    @androidx.annotation.RestrictTo(androidx.annotation.RestrictTo.Scope.LIBRARY_GROUP)
    fun initialize(
        source: Rect,
        target: Rect,
        targetRadius: Float,
        density: Float,
        through: Rect,
        sourceHasGlassBackground: Boolean,
    ) {
        require(source.isFiniteAndPositive() && target.isFiniteAndPositive() && through.isFiniteAndPositive())
        require(targetRadius.isFinite() && targetRadius >= 0f)
        require(density.isFinite() && density > 0f)
        this.source = source
        this.through = through
        destinationAnchorY = 0.5f
        removedButton = null
        destination = target
        destinationRadius = targetRadius.coerceAtMost(target.size.minDimension / 2f)
        portalZoomReferenceHeight = target.height
        this.density = density
        // UIButtonConfiguration's default plain preview has a 17 pt corner.
        // A glass plate supplies its full capsule, including in a button group.
        sourceRadiusLimit = if (sourceHasGlassBackground) Float.POSITIVE_INFINITY else 17f * density
        expanded = false
        sharedForeground = null
        largerIsButton = buttonIsLarger(opening = true)
        button.reset(source.center, source.size, buttonRadius, 1f)
        resetHiddenElement()
        content.reset(0f)
        sourceContent.reset(1f)
        lens.reset(0f)
        // The displacement map starts neutral with a nonzero falloff height.
        lensHeight.reset(20f * density)
        displacement.reset(0f)
        menuFit.reset(1f)
        sourceFit.reset(1f)
        portalBlur.reset(0f)
        smoothing.reset(0f)
        elapsed = 0f
        correctionApplied = false
        smoothingReleased = false
        lensReleased = false
        largeKickReleased = false
        smallKickReleased = false
        portalBlurReleased = false
        initialized = true
        isExpandedSettled = false
        frame = calculateFrame()
    }

    /** Follow the original button's decaying press transform without restarting its springs. */
    fun updateSource(source: Rect, through: Rect = source) {
        if (!initialized || removedButton != null || !source.isFiniteAndPositive() || !through.isFiniteAndPositive()) return
        this.source = source
        this.through = through
        if (!expanded) configureGeometry()
    }

    /** Collapse without restoring foreground pixels when the source button is gone. */
    @androidx.annotation.RestrictTo(androidx.annotation.RestrictTo.Scope.LIBRARY_GROUP)
    fun closeWithoutButton(button: Rect) {
        if (!initialized || removedButton != null) return
        removedButton = button.takeIf { it.isFiniteAndPositive() } ?: through
        through = closingBounds
        if (!expanded) configureGeometry()
    }

    @androidx.annotation.RestrictTo(androidx.annotation.RestrictTo.Scope.LIBRARY_GROUP)
    fun setOpeningDirection(opensAbove: Boolean) {
        setDestinationAnchorY(if (opensAbove) 1f else 0f)
    }

    @androidx.annotation.RestrictTo(androidx.annotation.RestrictTo.Scope.LIBRARY_GROUP)
    fun setDestinationAnchorY(fraction: Float) {
        require(fraction in 0f..1f)
        destinationAnchorY = fraction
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
        configureGeometry()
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
        val context = currentCoroutineContext()
        runningJob = context.job
        val durationScale = context[MotionDurationScale]
        try {
            // AnimationKit starts the action clock when the transaction is
            // registered. The spring clock starts on its first display frame.
            var previousActionTime = System.nanoTime()
            var actionTime = elapsed
            var previousFrame = withFrameNanos { it }
            while (currentRequest == request) {
                val factor = durationScale?.scaleFactor ?: 1f
                if (factor <= 0f) {
                    applyTimelineActions(Float.POSITIVE_INFINITY)
                    finishTransition()
                    return
                }
                val currentFrame = withFrameNanos { it }
                if (currentRequest != request) return
                val now = System.nanoTime()
                val seconds = ((currentFrame - previousFrame) / 1_000_000_000.0).toFloat().coerceAtLeast(0f) / factor
                actionTime += ((now - previousActionTime) / 1_000_000_000.0).toFloat() / factor
                previousActionTime = now
                previousFrame = currentFrame
                if (advanceDisplayFrame(seconds, maxOf(actionTime, elapsed + seconds))) return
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
        if (expanded) removedButton = null
        if (this.expanded != expanded) {
            val atRest = isExpandedSettled || (!this.expanded && channels.all { it.isSettled })
            val nextLargerIsButton = buttonIsLarger(opening = expanded)
            if (atRest) sharedForeground = null
            if (largerIsButton != nextLargerIsButton && (isExpandedSettled || sharedForeground != null)) {
                // When the area order flips, UIKit reuses the existing two
                // physical elements and crossfades both contents on the live one.
                if (sharedForeground == null) sharedForeground = menu
                val previousMenu = menu
                menu = button
                button = previousMenu
            }
            largerIsButton = nextLargerIsButton
            if (atRest && sharedForeground == null) {
                resetHiddenElement()
                if (expanded) {
                    menuFit.reset(1f)
                    lensHeight.reset(20f * density)
                    displacement.reset(0f)
                }
            }
        }
        this.expanded = expanded
        isExpandedSettled = false
        // An interrupted resize must not change the gain of a running blur spring.
        if (portalBlur.isSettled) portalZoomReferenceHeight = destination.height
        elapsed = 0f
        correctionApplied = false
        smoothingReleased = false
        lensReleased = false
        largeKickReleased = false
        smallKickReleased = ejecting
        portalBlurReleased = false
        portalBlur.target(1f, BlurInSpring)
        val mainSpring = if (ejecting) EjectSpring else AbsorbSpring
        lens.target(1f, mainSpring)
        val arriving = if (expanded) destination else closingBounds
        val depth = .3f * minOf(arriving.size.minDimension, 250f * density)
        lensHeight.target(depth, mainSpring)
        displacement.target(depth, mainSpring)
        sourceFit.target(1f, mainSpring)
        sourceContent.target(if (expanded || removedButton != null) 0f else 1f, mainSpring)
        content.target(if (expanded) 1f else 0f, mainSpring)
        smoothing.target(20f * density, SmoothingSpring)
        configureGeometry()
        frame = calculateFrame()
    }

    private fun buttonIsLarger(opening: Boolean): Boolean {
        val buttonArea = closingBounds.width * closingBounds.height
        val menuArea = destination.width * destination.height
        // On a tie AnimationKit absorbs the departing surface.
        return if (opening) buttonArea >= menuArea else buttonArea > menuArea
    }

    private fun resetHiddenElement() {
        if (ejecting) {
            val side = smallBounds.size.minDimension
            smaller.reset(collapsedPivot(), Size(side, side), side / 2f, .25f)
            if (smaller === button) sourceFit.reset(side / closingBounds.width)
        } else {
            val side = largeBounds.width
            larger.reset(previewCenter(), Size(side, side), side / 2f, previewScale())
        }
    }

    private fun configureGeometry() {
        // Only a list returning through the square base needs aspect compensation.
        val fit = if (!expanded && larger === menu && sharedForeground == null) {
            val menuAspect = destination.width / destination.height
            maxOf(1f, menuAspect / (closingBounds.width / closingBounds.height))
        } else 1f
        menuFit.target(fit, if (ejecting) EjectSpring else AbsorbSpring)
        // Both local bounds and scale animate. Multiplying them happens only
        // when reading an element's presentation frame.
        if (ejecting) {
            val side = smallBounds.size.minDimension
            // A departing list contracts its position with its local bounds.
            // A departing control follows the main transform toward the pivot.
            smaller.target(
                collapsedPivot(), Size(side, side), side / 2f, .25f, EjectSpring,
                boundsSpring = CollapseSpring,
                positionSpring = if (smaller === menu) CollapseSpring else EjectSpring,
            )
            larger.target(largeBounds.center, largeBounds.size,
                if (correctionApplied) largeRadius else largeBounds.width, 1f, EjectSpring)
            smaller.kick.target(0f, EjectSpring)
            if (correctionApplied) larger.kick.target(0f, EjectSpring)
            else larger.kick.target(kickAmount(-80f), KickSpring)
        } else {
            val side = largeBounds.width
            larger.target(previewCenter(), Size(side, side), side / 2f, previewScale(), AbsorbSpring)
            smaller.target(smallBounds.center, smallBounds.size, smallRadius, 1f, AbsorbSpring)
            if (largeKickReleased) larger.kick.target(0f, AbsorbSpring)
            else larger.kick.target(kickAmount(-80f), KickSpring)
            smaller.kick.target(if (smallKickReleased || removedButton != null) 0f else kickAmount(40f), AbsorbSpring)
        }
    }

    /** Dispatch due actions at the current presentation state, retaining velocity. */
    internal fun advanceDisplayFrame(seconds: Float, actionTime: Float): Boolean {
        if (!initialized) return true
        advanceSprings(seconds)
        applyTimelineActions(actionTime)
        return publishFrame()
    }

    /** Deterministic playback without a display clock visits each action deadline exactly. */
    fun advanceBy(seconds: Float): Boolean {
        if (!initialized) return true
        var remaining = seconds.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
        while (remaining > 0f) {
            applyTimelineActions()
            val nextAction = minOf(
                if (ejecting && !correctionApplied) CorrectionDelay else Float.POSITIVE_INFINITY,
                if (!lensReleased) opticalReleaseDelay() else Float.POSITIVE_INFINITY,
                if (!portalBlurReleased) opticalReleaseDelay() else Float.POSITIVE_INFINITY,
                if (!smoothingReleased) {
                    if (ejecting) SmoothingReleaseDelay else AbsorbSmoothingReleaseDelay
                } else Float.POSITIVE_INFINITY,
                if (!ejecting && !largeKickReleased) AbsorbLargeUnkickDelay else Float.POSITIVE_INFINITY,
                if (!ejecting && !smallKickReleased) AbsorbSmallUnkickDelay else Float.POSITIVE_INFINITY,
            )
            val step = minOf(remaining, (nextAction - elapsed).coerceAtLeast(0f))
            if (step <= 0f) {
                applyTimelineActions()
                continue
            }
            advanceSprings(step)
            remaining -= step
        }
        applyTimelineActions()
        return publishFrame()
    }

    private fun advanceSprings(seconds: Float) {
        channels.forEach { it.advance(seconds, snapWhenSettled = expanded) }
        elapsed += seconds
    }

    private fun publishFrame(): Boolean {
        val nextFrame = calculateFrame()
        val timelineFinished = smoothingReleased && (ejecting || smallKickReleased)
        val settled = timelineFinished && (channels.all { it.isSettled } || (!expanded && visuallyCollapsed(nextFrame)))
        if (!expanded && settled) {
            finishTransition()
        } else {
            frame = nextFrame
            isExpandedSettled = expanded && settled
        }
        return settled
    }

    private fun finishTransition() {
        channels.forEach { it.finish() }
        frame = calculateFrame()
        isExpandedSettled = expanded
    }

    private fun applyTimelineActions(time: Float = elapsed + 0.000001f) {
        if (!portalBlurReleased && time >= opticalReleaseDelay()) {
            portalBlurReleased = true
            portalBlur.target(0f, BlurOutSpring)
        }
        if (!lensReleased && time >= opticalReleaseDelay()) {
            lensReleased = true
            val release = if (ejecting) EjectLensOffSpring else AbsorbLensOffSpring
            lens.target(0f, release)
            lensHeight.target(0f, release)
            displacement.target(0f, release)
        }
        if (!ejecting) {
            if (!largeKickReleased && time >= AbsorbLargeUnkickDelay) {
                largeKickReleased = true
                larger.kick.target(0f, AbsorbSpring)
            }
            if (!smallKickReleased && time >= AbsorbSmallUnkickDelay) {
                smallKickReleased = true
                smaller.kick.target(0f, AbsorbSpring)
            }
            if (!smoothingReleased && time >= AbsorbSmoothingReleaseDelay) {
                smoothingReleased = true
                smoothing.target(0f, SmoothingReleaseSpring)
            }
            return
        }
        if (!correctionApplied && time >= CorrectionDelay) {
            correctionApplied = true
            // Overrounding settles independently after the eject has already gained momentum.
            larger.radius.target(largeRadius, EjectSpring)
            larger.kick.target(0f, EjectSpring)
        }
        if (!smoothingReleased && time >= SmoothingReleaseDelay) {
            smoothingReleased = true
            smoothing.target(0f, SmoothingReleaseSpring)
        }
    }

    private fun visuallyCollapsed(frame: LiquidMenuMorphFrame): Boolean {
        if (removedButton != null) return frame.contentProgress == 0f
        if (!menu.x.isSettled || !button.scale.isSettled || !button.width.isSettled || !button.height.isSettled) return false
        val shell = frame.sourceLobe ?: return false
        val epsilon = 0.25f
        val target = closingBounds
        if (abs(shell.left - target.left) > epsilon || abs(shell.top - target.top) > epsilon ||
            abs(shell.right - target.right) > epsilon || abs(shell.bottom - target.bottom) > epsilon
        ) return false
        val incoming = frame.bounds
        return incoming.left >= target.left - epsilon && incoming.top >= target.top - epsilon &&
            incoming.right <= target.right + epsilon && incoming.bottom <= target.bottom + epsilon &&
            frame.contentProgress < 0.02f && frame.sourceOpacity > 0.98f &&
            abs(menu.kick.value) < epsilon && abs(button.kick.value) < epsilon &&
            frame.smoothing < epsilon && frame.lensProgress < 0.02f
    }

    private fun collapsedPivot(): Offset {
        val center = through.center * .75f + largeBounds.center * .25f
        val side = smallBounds.size.minDimension
        val inset = side / 8f
        return alignedCenter(Offset(
            boundedCenter(center.x, largeBounds.left, largeBounds.right, inset),
            boundedCenter(center.y, largeBounds.top, largeBounds.bottom, inset),
        ), side)
    }

    private fun previewScale() = .5f * through.height / largeBounds.size.maxDimension

    private fun previewCenter(): Offset {
        if (removedButton != null) return closingBounds.center
        return alignedCenter(Offset(
            boundedCenter(through.center.x, smallBounds.left, smallBounds.right, through.width / 2f),
            boundedCenter(through.center.y, smallBounds.top, smallBounds.bottom, through.height / 2f),
        ), largeBounds.width)
    }

    private fun boundedCenter(value: Float, start: Float, end: Float, inset: Float): Float {
        // CGRectGetMin/Max standardize the inset rectangle even when the
        // continuing preview is wider or taller than the smaller surface.
        val a = start + inset
        val b = end - inset
        return value.coerceIn(minOf(a, b), maxOf(a, b))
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
        val heightPoints = largeBounds.height / density
        val heightFactor = ((heightPoints - 60f) / 140f).coerceIn(0.5f, 1f)
        val anchorY = if (largerIsButton || destinationAnchorY == 0.5f) {
            ((through.center.y - largeBounds.top) / largeBounds.height).coerceIn(0f, 1f)
        } else destinationAnchorY
        return points * density * heightFactor * (2f * anchorY - 1f)
    }

    private fun calculateFrame(): LiquidMenuMorphFrame {
        val incoming = menu.bounds()
        val radius = menu.visibleRadius(incoming)
        val sourceBounds = button.bounds()
        val sourceRadius = button.visibleRadius(sourceBounds)
        return LiquidMenuMorphFrame(
            bounds = incoming,
            radiusX = radius,
            radiusY = radius,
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
            lensAmount = -maxOf(displacement.value, .001f * density),
        )
    }

    private fun opticalReleaseDelay(): Float = if (ejecting) EjectOpticalReleaseDelay else AbsorbOpticalReleaseDelay

    private fun portalZoomScale(): Float {
        // Optical actions belong to the current opening/closing transaction. Content resizing
        // only retargets geometry, avoiding an instantaneous portal zoom change mid-flight.
        val heightFactor = ((portalZoomReferenceHeight / density - 215f) / 305f).coerceIn(0f, 1f)
        return 1.65f + (1.2f - 1.65f) * heightFactor
    }

    private companion object {
        const val GeometrySpeed = 0.7f
        const val CorrectionDelay = 0.1f * GeometrySpeed
        const val SmoothingReleaseDelay = 0.3f * GeometrySpeed
        const val EjectOpticalReleaseDelay = 0.12f * GeometrySpeed
        const val AbsorbOpticalReleaseDelay = 0.1f * GeometrySpeed
        const val AbsorbLargeUnkickDelay = 0.1f * GeometrySpeed
        const val AbsorbSmallUnkickDelay = 0.15f * GeometrySpeed
        const val AbsorbSmoothingReleaseDelay = 0.1f * GeometrySpeed
        val CollapseSpring = LiquidMenuSpringSpec(1f, 0.3f * GeometrySpeed)
        val EjectSpring = LiquidMenuSpringSpec(0.75f, 0.5f * GeometrySpeed)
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

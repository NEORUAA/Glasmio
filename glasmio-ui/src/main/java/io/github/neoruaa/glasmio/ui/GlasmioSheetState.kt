package io.github.neoruaa.glasmio.ui

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlin.math.abs

/** A modal presentation's semantic detents, independent of its window and content. */
enum class GlasmioSheetValue { Hidden, Medium, Large }

/** Window-relative top offsets in physical pixels, increasing towards the bottom edge. */
@Immutable
data class GlasmioSheetAnchors(
    val hidden: Float,
    val large: Float,
    val medium: Float? = null,
) {
    init {
        require(hidden.isFinite() && large.isFinite() && hidden > large) {
            "The hidden offset must be finite and below the large detent."
        }
        require(medium == null || medium.isFinite() && medium > large && medium < hidden) {
            "The medium detent must be strictly between large and hidden."
        }
    }

    internal fun offsetOf(value: GlasmioSheetValue): Float = when (value) {
        GlasmioSheetValue.Hidden -> hidden
        GlasmioSheetValue.Medium -> medium ?: large
        GlasmioSheetValue.Large -> large
    }

    internal fun values(includeHidden: Boolean): List<GlasmioSheetValue> = buildList {
        add(GlasmioSheetValue.Large)
        if (medium != null) add(GlasmioSheetValue.Medium)
        if (includeHidden) add(GlasmioSheetValue.Hidden)
    }
}

/**
 * State for an iOS modal sheet. The presenter resolves geometry; this state owns only detent
 * selection, interruption, drag resistance and the spring that follows a release.
 *
 * [currentValue] changes after settling. In particular, a closing sheet stays visible until its
 * spring reaches [GlasmioSheetValue.Hidden], allowing its host to retain the window and backdrop.
 */
@Stable
class GlasmioSheetState(
    val skipPartiallyExpanded: Boolean = true,
    val initialValue: GlasmioSheetValue =
        if (skipPartiallyExpanded) GlasmioSheetValue.Large else GlasmioSheetValue.Medium,
    private val confirmValueChange: (GlasmioSheetValue) -> Boolean = { true },
) {
    var mediumHeight by mutableStateOf<Dp?>(null)
        internal set

    var dragEnabled by mutableStateOf(true)
        internal set
    internal var showsGrabber by mutableStateOf(true)
    internal var expandFittedForKeyboard by mutableStateOf(false)

    init {
        require(!skipPartiallyExpanded || initialValue != GlasmioSheetValue.Medium) {
            "A medium initial value requires skipPartiallyExpanded = false."
        }
    }

    private var settledDetent by mutableStateOf(GlasmioSheetValue.Hidden)
    internal var requestedDetent by mutableStateOf(GlasmioSheetValue.Hidden)
        private set
    private var expandedForKeyboard = false
    private data class KeyboardTransition(val destination: GlasmioSheetValue, val initialOffset: Float, val initialProgress: Float)
    private var keyboardTransition: KeyboardTransition? = null
    internal val savedDetent: GlasmioSheetValue
        get() = if (expandedForKeyboard) GlasmioSheetValue.Medium else requestedDetent
    private var controllerDetent by mutableStateOf<GlasmioSheetValue?>(null)

    val currentValue: GlasmioSheetValue get() = availableDetent(settledDetent)
    val targetValue: GlasmioSheetValue get() = availableDetent(requestedDetent)
    var offset by mutableFloatStateOf(0f)
        private set
    var velocity by mutableFloatStateOf(0f)
        private set
    var isDragging by mutableStateOf(false)
        private set
    var isAnimationRunning by mutableStateOf(false)
        private set
    /** Only a downward settle between visible detents resizes through the overshoot. */
    internal var settlingToMedium by mutableStateOf(false)
        private set
    internal var displayFrameNanos = 16_666_667L
    /**
     * A presentation controller translates the chosen platter without traversing other detents.
     * A finished dismissal retains this value until the presenter removes its window.
     */
    val presentationDetent: GlasmioSheetValue? get() = controllerDetent?.let(::availableDetent)
    internal var dismissalLayoutTop by mutableStateOf<Float?>(null)
        private set

    private var anchors by mutableStateOf<GlasmioSheetAnchors?>(null)
    private var density = 1f
    private var safeAreaTop = 0f
    private var anchorsRevision = 0
    private var generation = 0
    private var animationJob: Job? = null
    private var rawOffset = 0f
    private var dragOrigin = GlasmioSheetValue.Large
    private var dragDismissible = true
    internal var rubberBandsAtRestingDetent by mutableStateOf(false)
        private set
    private var controllerClosing = false
    private var controllerDimmingActive by mutableStateOf(false)
    private var controllerDimming by mutableFloatStateOf(0f)
    private var controllerDimmingVelocity = 0f

    val hasAnchors: Boolean get() = anchors != null
    val hasMediumDetent: Boolean get() = anchors?.medium != null && !skipPartiallyExpanded
    val isVisible: Boolean get() = anchors?.let {
        targetValue != GlasmioSheetValue.Hidden || currentValue != GlasmioSheetValue.Hidden ||
            offset < it.hidden
    } ?: false
    val progress: Float get() = anchors?.let {
        ((it.hidden - offset) / (it.hidden - it.large)).coerceIn(0f, 1f)
    } ?: 0f
    /** Controller dimming has its own spring; interactive dimming is full at the medium detent. */
    val presentationProgress: Float get() = if (controllerDimmingActive) {
        controllerDimming.coerceIn(0f, 1f)
    } else interactivePresentationProgress

    private val interactivePresentationProgress: Float get() = anchors?.let {
        ((it.hidden - offset) / (it.hidden - (it.medium ?: it.large))).coerceIn(0f, 1f)
    } ?: 0f
    val expansionProgress: Float get() = anchors?.let {
        val medium = it.medium ?: return@let progress
        ((medium - offset) / (medium - it.large)).coerceIn(0f, 1f)
    } ?: 0f

    /**
     * Relocate settled detents and preserve the presentation position and velocity of active motion.
     * [safeAreaTop] and [density] convert UIKit's geometry-dependent rubber-band extents and speeds.
     */
    fun updateAnchors(anchors: GlasmioSheetAnchors, density: Float = 1f, safeAreaTop: Float = 0f) {
        require(density.isFinite() && density > 0f) { "Density must be finite and positive." }
        require(safeAreaTop.isFinite()) { "The top safe area must be finite." }
        val resolved = if (skipPartiallyExpanded) anchors.copy(medium = null) else anchors
        val previous = this.anchors
        this.density = density
        this.safeAreaTop = safeAreaTop
        if (previous == resolved) return
        this.anchors = resolved
        anchorsRevision++
        if (resolved.medium == null && !isDragging && (keyboardTransition != null || expandedForKeyboard)) {
            generation++
            animationJob?.cancel()
            animationJob = null
            keyboardTransition = null
            expandedForKeyboard = false
            isAnimationRunning = false
            settlingToMedium = false
            velocity = 0f
            requestedDetent = GlasmioSheetValue.Medium
            settledDetent = GlasmioSheetValue.Medium
        }
        when {
            previous == null -> offset = resolved.hidden
            isDragging -> {
                // Preserve the finger's position through an inset/layout change. Extents are
                // re-evaluated on the next delta rather than mapping a gesture to a new fraction.
                Unit
            }
            isAnimationRunning -> Unit // The animation observes the new target next frame.
            else -> offset = resolved.offsetOf(settledDetent)
        }
        rawOffset = if (isDragging) unconstrainedOffset(resolved) else offset
    }

    suspend fun show() {
        val resting = controllerDetent?.takeIf { controllerClosing && isVisible } ?: if (initialValue == GlasmioSheetValue.Hidden) {
            if (skipPartiallyExpanded) GlasmioSheetValue.Large else GlasmioSheetValue.Medium
        } else initialValue
        animateRequested(resting, velocity, presentationMotion = true, restingDetent = resting)
    }

    suspend fun hide() = animateRequested(
        GlasmioSheetValue.Hidden, velocity, presentationMotion = true,
        restingDetent = visibleRestingDetent(),
    )
    suspend fun expand() = animateTo(GlasmioSheetValue.Large)
    suspend fun partialExpand() {
        check(!skipPartiallyExpanded) { "The medium detent is disabled." }
        animateTo(GlasmioSheetValue.Medium)
    }

    internal suspend fun expandForKeyboard() {
        if (!hasMediumDetent || isDragging || requestedDetent != GlasmioSheetValue.Medium) return
        animateRequested(GlasmioSheetValue.Large, velocity, presentationMotion = false, keyboardExpansion = true)
    }

    internal suspend fun restoreAfterKeyboard() {
        if (expandedForKeyboard && isDragging) snapshotFlow { isDragging }.first { !it }
        if (!expandedForKeyboard) return
        expandedForKeyboard = false
        partialExpand()
    }

    /** Follow the interpolated window inset for the lifetime of the platform IME animation. */
    internal fun syncKeyboardDetent(expanding: Boolean, progress: Float, finished: Boolean) {
        val geometry = anchors ?: return
        if (!hasMediumDetent || isDragging || requestedDetent == GlasmioSheetValue.Hidden) return
        val destination = if (expanding) GlasmioSheetValue.Large else GlasmioSheetValue.Medium
        val active = keyboardTransition
        val transition = if (active?.destination == destination) active else {
            if ((expanding && requestedDetent != GlasmioSheetValue.Medium) || (!expanding && !expandedForKeyboard)) return
            if (!confirmValueChange(destination)) return
            generation++
            animationJob?.cancel()
            animationJob = null
            controllerDetent = null
            controllerDimmingActive = false
            settlingToMedium = false
            rubberBandsAtRestingDetent = false
            velocity = 0f
            requestedDetent = destination
            expandedForKeyboard = expanding
            KeyboardTransition(destination, offset, if (active == null) 0f else progress).also { keyboardTransition = it }
        }
        val end = geometry.offsetOf(destination)
        val fraction = if (finished) 1f else
            ((progress - transition.initialProgress) / (1f - transition.initialProgress).coerceAtLeast(.001f)).coerceIn(0f, 1f)
        offset = transition.initialOffset + (end - transition.initialOffset) * fraction
        rawOffset = offset
        isAnimationRunning = !finished
        if (finished) {
            settledDetent = destination
            keyboardTransition = null
        }
    }

    /** Programmatic retargeting starts with the current presentation velocity by default. */
    suspend fun animateTo(value: GlasmioSheetValue, initialVelocity: Float = velocity) =
        animateRequested(value, initialVelocity, presentationMotion = false)

    private suspend fun animateRequested(
        value: GlasmioSheetValue,
        initialVelocity: Float,
        presentationMotion: Boolean,
        restingDetent: GlasmioSheetValue? = null,
        keyboardExpansion: Boolean = false,
    ) {
        if (anchors == null) snapshotFlow { anchors }.filterNotNull().first()
        val requested = if (skipPartiallyExpanded && value == GlasmioSheetValue.Medium) GlasmioSheetValue.Large else value
        if (!confirmValueChange(availableDetent(requested))) return
        animateConfirmed(
            requested, initialVelocity.takeIf { it.isFinite() } ?: 0f,
            presentationMotion = presentationMotion,
            restingDetent = restingDetent,
            keyboardExpansion = keyboardExpansion,
        )
    }

    fun beginDrag() {
        val geometry = anchors ?: return
        if (!dragEnabled || !isVisible || isDragging) return
        dragOrigin = controllerDetent ?: if (requestedDetent == GlasmioSheetValue.Hidden) {
            IosSheetMotion.closestValue(offset, 0f, geometry, false, density)
        } else requestedDetent
        dragDismissible = confirmValueChange(GlasmioSheetValue.Hidden)
        generation++
        keyboardTransition = null
        animationJob?.cancel()
        animationJob = null
        isAnimationRunning = false
        settlingToMedium = false
        isDragging = true
        controllerDetent = null
        dismissalLayoutTop = null
        controllerDimmingActive = false
        controllerClosing = false
        controllerDimmingVelocity = 0f
        rubberBandsAtRestingDetent = false
        rawOffset = unconstrainedOffset(geometry)
        velocity = 0f
    }

    /**
     * Apply a downward-positive finger delta. Scroll arbitration can disable [allowOverdrag] so
     * remaining upward movement passes directly into the child when the large detent is reached.
     */
    fun dragBy(deltaPx: Float, allowOverdrag: Boolean = true): Float =
        dragBy(deltaPx, allowOverdrag, rubberBandAtRestingDetent = false)

    internal fun dragBy(deltaPx: Float, allowOverdrag: Boolean, rubberBandAtRestingDetent: Boolean): Float {
        if (!dragEnabled || !deltaPx.isFinite() || deltaPx == 0f) return 0f
        if (!isDragging) beginDrag()
        if (!isDragging) return 0f
        if (rubberBandAtRestingDetent) rubberBandsAtRestingDetent = true
        val fullGeometry = anchors ?: return 0f
        val geometry = dragAnchors(fullGeometry)
        val previousOffset = offset
        val lower = if (dragDismissible) geometry.hidden else geometry.medium ?: geometry.large
        rawOffset += deltaPx
        offset = if (!allowOverdrag) {
            rawOffset = rawOffset.coerceIn(geometry.large, lower)
            rawOffset
        } else when {
            rawOffset < geometry.large -> geometry.large + IosSheetMotion.rubberBand(
                rawOffset - geometry.large,
                IosSheetMotion.upperRubberBandExtent(geometry, safeAreaTop, density),
            )
            rawOffset > lower -> lower + IosSheetMotion.rubberBand(
                rawOffset - lower, IosSheetMotion.lowerRubberBandExtent(fullGeometry, density),
            )
            else -> rawOffset
        }
        return offset - previousOffset
    }

    suspend fun endDrag(velocityPxPerSecond: Float) {
        if (!isDragging) return
        if (!dragEnabled) {
            cancelDrag()
            return
        }
        val fullGeometry = anchors ?: return
        val geometry = dragAnchors(fullGeometry)
        val releaseVelocity = velocityPxPerSecond.takeIf { it.isFinite() } ?: 0f
        val dragTarget = IosSheetMotion.closestValue(rawOffset, releaseVelocity, geometry, dragDismissible, density)
        val candidate = if (dragTarget == GlasmioSheetValue.Large && geometry !== fullGeometry) GlasmioSheetValue.Medium else dragTarget
        val destination = if (confirmValueChange(candidate)) candidate else dragOrigin
        val lower = if (dragDismissible) geometry.hidden else geometry.medium ?: geometry.large
        val constrainedVelocity = IosSheetMotion.constrainedReleaseVelocity(
            releaseVelocity, rawOffset, geometry.large, lower,
            IosSheetMotion.upperRubberBandExtent(geometry, safeAreaTop, density),
            IosSheetMotion.lowerRubberBandExtent(fullGeometry, density), density,
        )
        animateConfirmed(
            destination, constrainedVelocity,
            highSpeed = abs(releaseVelocity) >= IosSheetMotion.HighSpeedThreshold * density,
            releaseNudge = true,
            preserveRestingDetentRubberBand = rubberBandsAtRestingDetent,
        )
    }

    suspend fun cancelDrag() {
        if (!isDragging) return
        animateConfirmed(
            dragOrigin, 0f,
            preserveRestingDetentRubberBand = rubberBandsAtRestingDetent,
            keyboardExpansion = expandedForKeyboard,
        )
    }

    private fun availableDetent(value: GlasmioSheetValue): GlasmioSheetValue =
        if (value == GlasmioSheetValue.Medium && anchors?.medium == null) GlasmioSheetValue.Large else value

    private fun visibleRestingDetent(): GlasmioSheetValue = controllerDetent
        ?: requestedDetent.takeIf { it != GlasmioSheetValue.Hidden }
        ?: settledDetent.takeIf { it != GlasmioSheetValue.Hidden }
        ?: initialValue.takeIf { it != GlasmioSheetValue.Hidden }
        ?: if (skipPartiallyExpanded) GlasmioSheetValue.Large else GlasmioSheetValue.Medium

    private fun presentationVelocity(): Float {
        if (controllerDimmingActive) return controllerDimmingVelocity
        val geometry = anchors ?: return 0f
        val firstDetent = geometry.medium ?: geometry.large
        return if (offset > firstDetent && offset < geometry.hidden) {
            -velocity / (geometry.hidden - firstDetent)
        } else 0f
    }

    private fun dragAnchors(geometry: GlasmioSheetAnchors): GlasmioSheetAnchors {
        val medium = geometry.medium ?: return geometry
        return if (rubberBandsAtRestingDetent) geometry.copy(large = medium, medium = null) else geometry
    }

    private fun unconstrainedOffset(anchors: GlasmioSheetAnchors): Float {
        val geometry = dragAnchors(anchors)
        val lower = if (dragDismissible) geometry.hidden else geometry.medium ?: geometry.large
        return when {
            offset < geometry.large -> geometry.large + IosSheetMotion.unconstrainedExcess(
                offset - geometry.large,
                IosSheetMotion.upperRubberBandExtent(geometry, safeAreaTop, density),
            )
            offset > lower -> lower + IosSheetMotion.unconstrainedExcess(
                offset - lower, IosSheetMotion.lowerRubberBandExtent(anchors, density),
            )
            else -> offset
        }
    }

    private suspend fun animateConfirmed(
        value: GlasmioSheetValue,
        initialVelocity: Float,
        highSpeed: Boolean = abs(initialVelocity) >= IosSheetMotion.HighSpeedThreshold * density,
        presentationMotion: Boolean = false,
        restingDetent: GlasmioSheetValue? = null,
        releaseNudge: Boolean = false,
        preserveRestingDetentRubberBand: Boolean = false,
        keyboardExpansion: Boolean = false,
    ) = coroutineScope {
        val initialDimming = presentationProgress
        val initialDimmingVelocity = presentationVelocity()
        val token = ++generation
        keyboardTransition = null
        animationJob?.cancel()
        animationJob = coroutineContext.job
        isDragging = false
        rubberBandsAtRestingDetent = preserveRestingDetentRubberBand &&
            (value != GlasmioSheetValue.Large || anchors?.medium == null)
        isAnimationRunning = true
        requestedDetent = value
        val destination = requireNotNull(anchors).offsetOf(targetValue)
        settlingToMedium = !presentationMotion && targetValue == GlasmioSheetValue.Medium &&
            !rubberBandsAtRestingDetent && offset < destination
        expandedForKeyboard = keyboardExpansion
        velocity = initialVelocity
        val motionDurationScale = coroutineContext[MotionDurationScale]
        if (releaseNudge && velocity != 0f) {
            if (offset == destination) {
                // HyperAnimator disambiguates a zero-distance release by one millisecond of motion.
                offset += velocity * 0.001f
            } else {
                // Start at the first spring sample, preserving both position and velocity.
                val scale = motionDurationScale?.scaleFactor ?: 1f
                val time = if (scale > 0f) (displayFrameNanos / scale).toLong() else 0L
                val spring = IosSheetMotion.springSpec(highSpeed)
                val start = offset
                offset = spring.getValueFromNanos(time, start, destination, initialVelocity)
                velocity = spring.getVelocityFromNanos(time, start, destination, initialVelocity)
            }
        }
        if (presentationMotion) {
            controllerDetent = restingDetent ?: visibleRestingDetent()
            controllerClosing = value == GlasmioSheetValue.Hidden
            dismissalLayoutTop = if (controllerClosing) {
                requireNotNull(anchors).offsetOf(requireNotNull(presentationDetent))
            } else null
            controllerDimming = initialDimming
            controllerDimmingVelocity = initialDimmingVelocity
            controllerDimmingActive = true
        } else {
            controllerDetent = null
            dismissalLayoutTop = null
            controllerClosing = false
            controllerDimmingActive = false
            controllerDimmingVelocity = 0f
        }
        val dimmingTarget = if (value == GlasmioSheetValue.Hidden) 0f else 1f
        try {
            do {
                val revision = anchorsRevision
                val target = requireNotNull(anchors).offsetOf(targetValue)
                val dimmingStart = controllerDimming
                val dimmingStartVelocity = controllerDimmingVelocity
                if (offset == target && velocity == 0f && (!presentationMotion ||
                        dimmingStart == dimmingTarget && dimmingStartVelocity == 0f)) break
                val spec = if (presentationMotion) IosSheetPresentationMotion else IosSheetMotion.springSpec(highSpeed)
                AnimationState(offset, velocity).animateTo(target, spec) {
                    if (revision != anchorsRevision) {
                        cancelAnimation()
                    } else {
                        this@GlasmioSheetState.offset = this.value
                        this@GlasmioSheetState.velocity = this.velocity
                        if (presentationMotion) {
                            val durationScale = motionDurationScale?.scaleFactor ?: 1f
                            val playTime = if (durationScale == 0f) {
                                IosSheetPresentationMotion.DurationMillis * 1_000_000L
                            } else ((lastFrameTimeNanos - startTimeNanos) / durationScale).toLong()
                            controllerDimming = IosSheetPresentationMotion.getValueFromNanos(
                                playTime, dimmingStart, dimmingTarget, dimmingStartVelocity,
                            )
                            controllerDimmingVelocity = IosSheetPresentationMotion.getVelocityFromNanos(
                                playTime, dimmingStart, dimmingTarget, dimmingStartVelocity,
                            )
                        }
                    }
                }
            } while (token == generation && revision != anchorsRevision)
            if (token == generation) {
                offset = requireNotNull(anchors).offsetOf(targetValue)
                rawOffset = offset
                settledDetent = requestedDetent
                velocity = 0f
                if (presentationMotion) {
                    controllerDimming = dimmingTarget
                    controllerDimmingVelocity = 0f
                    if (targetValue != GlasmioSheetValue.Hidden) {
                        controllerDetent = null
                        controllerClosing = false
                        controllerDimmingActive = false
                    }
                }
            }
        } finally {
            if (token == generation) {
                isAnimationRunning = false
                settlingToMedium = false
                rubberBandsAtRestingDetent = false
                animationJob = null
            }
        }
    }
}

@Composable
fun rememberGlasmioSheetState(
    skipPartiallyExpanded: Boolean = true,
    initialValue: GlasmioSheetValue =
        if (skipPartiallyExpanded) GlasmioSheetValue.Large else GlasmioSheetValue.Medium,
    mediumHeight: Dp? = null,
    confirmValueChange: (GlasmioSheetValue) -> Boolean = { true },
): GlasmioSheetState = rememberGlasmioSheetState(
    dragEnabled = true,
    skipPartiallyExpanded = skipPartiallyExpanded,
    initialValue = initialValue,
    mediumHeight = mediumHeight,
    confirmValueChange = confirmValueChange,
)

/** Set [dragEnabled] to false to disable direct drags and scroll-driven detent changes. */
@Composable
fun rememberGlasmioSheetState(
    skipPartiallyExpanded: Boolean = true,
    initialValue: GlasmioSheetValue =
        if (skipPartiallyExpanded) GlasmioSheetValue.Large else GlasmioSheetValue.Medium,
    mediumHeight: Dp? = null,
    dragEnabled: Boolean,
    showsGrabber: Boolean = dragEnabled,
    expandFittedForKeyboard: Boolean = false,
    confirmValueChange: (GlasmioSheetValue) -> Boolean = { true },
): GlasmioSheetState {
    require(mediumHeight == null || (!skipPartiallyExpanded && mediumHeight.value.isFinite() && mediumHeight.value > 0f)) {
        "A custom medium height must be positive, finite and enabled."
    }
    val confirm by rememberUpdatedState(confirmValueChange)
    fun newState(detent: GlasmioSheetValue) =
        GlasmioSheetState(skipPartiallyExpanded, detent) { confirm(it) }.also {
            it.mediumHeight = mediumHeight
            it.dragEnabled = dragEnabled
            it.showsGrabber = showsGrabber
            it.expandFittedForKeyboard = expandFittedForKeyboard
        }
    val state = rememberSaveable(
        skipPartiallyExpanded, initialValue,
        saver = Saver(
            save = { state: GlasmioSheetState ->
                state.savedDetent.takeUnless { it == GlasmioSheetValue.Hidden }?.name ?: initialValue.name
            },
            restore = { saved: String -> newState(GlasmioSheetValue.valueOf(saved)) },
        ),
    ) {
        newState(initialValue)
    }
    androidx.compose.runtime.SideEffect {
        state.mediumHeight = mediumHeight
        state.dragEnabled = dragEnabled
        state.showsGrabber = showsGrabber
        state.expandFittedForKeyboard = expandFittedForKeyboard
    }
    return state
}

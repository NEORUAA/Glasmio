package io.github.neoruaa.glasmio.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.util.lerp
import io.github.neoruaa.glasmio.glass.InteractiveHighlight
import io.github.neoruaa.glasmio.glass.LiquidMenuSpring
import io.github.neoruaa.glasmio.glass.LiquidMenuSpringSpec
import io.github.neoruaa.glasmio.glass.awaitHorizontalControlGesture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs

/** Advances the tab capsule, lens lift and flex on the same clock with independent springs. */
internal class NavigationTabMotion(
    private val animationScope: CoroutineScope,
    private val isTopBar: Boolean,
    private val density: Float,
    initialCenterPx: Float,
    initialWidthPx: Float,
    private val heightPx: Float,
    private val dragCoordinateSpace: () -> LayoutCoordinates?,
    private val onDragStarted: NavigationTabMotion.(position: Offset) -> Unit,
    private val onDragStopped: NavigationTabMotion.(position: Offset, isTap: Boolean) -> Unit,
    private val onDragCancelled: NavigationTabMotion.() -> Unit,
    private val onDrag: NavigationTabMotion.(position: Offset, amount: Offset) -> Unit,
    private val sharedPositionAnimation: Animatable<Float, AnimationVector1D>? = null,
    private val positionStepPx: Float = 1f,
) {
    private val center = LiquidMenuSpring(.05f * density, .5f * density).apply { reset(initialCenterPx) }
    private val width = LiquidMenuSpring(.05f * density, .5f * density).apply { reset(initialWidthPx) }
    private val lift = LiquidMenuSpring(.001f, .015f)
    private val horizontalFlex = LiquidMenuSpring(.001f, .015f).apply { reset(1f) }
    private val verticalFlex = LiquidMenuSpring(.001f, .015f).apply { reset(1f) }
    private val flexDrift = LiquidMenuSpring(.05f * density, .5f * density)
    private var targetCenter = initialCenterPx
    private var targetWidth = initialWidthPx
    private var tracking = false
    private var liftRequested = false
    private var releasePending = false
    private var liftedFor = 0f
    private var renderJob: Job? = null
    private var positionJob: Job? = null

    private var filteredPosition = initialCenterPx / density
    private var filteredVelocity = 0f
    private var filteredAcceleration = 0f
    private var movementPending = false
    private var flexSizeFraction = -1f
    private var flexSpec = GlasmioLoupeFlexMotion()
    private var trackingFlexSpring = LiquidMenuSpringSpec(.90f, .50f)
    private var restingFlexSpring = LiquidMenuSpringSpec(1f, .50f)

    private var animatedCenterPx by mutableFloatStateOf(initialCenterPx)
    val centerPx: Float get() = sharedPositionAnimation?.let { it.value * positionStepPx } ?: animatedCenterPx
    var widthPx by mutableFloatStateOf(initialWidthPx)
        private set
    private val liftProgress = mutableFloatStateOf(0f)
    val pressProgressState: State<Float> get() = liftProgress
    val pressProgress: Float get() = liftProgress.floatValue
    private var flexScale by mutableStateOf(Offset(1f, 1f))
    val scaleX: Float get() = flexScale.x
    val scaleY: Float get() = flexScale.y
    var flexOffsetPx by mutableFloatStateOf(0f)
        private set
    var isDragging = false
        private set
    private val isCenterMoving: Boolean get() = sharedPositionAnimation?.let {
        positionJob?.isActive == true || it.isRunning
    } ?: !center.isSettled
    val isMoving: Boolean get() = isCenterMoving || !width.isSettled

    private var inputCoordinates: LayoutCoordinates? = null
    fun gestureModifier(
        highlight: InteractiveHighlight? = null,
        canTrackFrom: ((Offset) -> Boolean)? = null,
        onPressChange: ((Offset?) -> Unit)? = null,
    ): Modifier = Modifier
        .onGloballyPositioned { inputCoordinates = it }
        .pointerInput(this, highlight, canTrackFrom, onPressChange) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val downPosition = inTabCoordinates(down.position)
                val tracksDrag = canTrackFrom?.invoke(downPosition) ?: true
                isDragging = tracksDrag
                try {
                    onPressChange?.invoke(downPosition)
                    if (tracksDrag) {
                        highlight?.startPress(down.position)
                        press()
                        onDragStarted(downPosition)
                    }
                    awaitHorizontalControlGesture(
                        down = down,
                        allowPointerHandoff = false,
                        onTap = { up ->
                            if (!tracksDrag) {
                                isDragging = true
                                press()
                            }
                            val isTap = !tracksDrag || up.uptimeMillis - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis
                            finishDrag(up.position, isTap)
                        },
                        onDrag = if (tracksDrag) { _, position, _ ->
                            if (isDragging) {
                                val current = inTabCoordinates(position)
                                onDrag(current, current - downPosition)
                            }
                        } else null,
                        onDragEnd = { _, position -> finishDrag(position, isTap = false) },
                    )
                } finally {
                    onPressChange?.invoke(null)
                    highlight?.endPress()
                    cancelDrag()
                }
            }
        }

    private fun inTabCoordinates(position: Offset): Offset {
        val source = inputCoordinates
        val destination = dragCoordinateSpace()
        return if (source?.isAttached == true && destination?.isAttached == true) {
            destination.localPositionOf(source, position)
        } else position
    }

    private fun finishDrag(position: Offset, isTap: Boolean) {
        if (!isDragging) return
        isDragging = false
        onDragStopped(inTabCoordinates(position), isTap)
        release()
    }

    private fun cancelDrag() {
        if (!isDragging) return
        isDragging = false
        onDragCancelled()
        release()
    }

    fun moveTo(centerPx: Float, widthPx: Float, tracking: Boolean = false) {
        if (targetCenter == centerPx && targetWidth == widthPx && this.tracking == tracking &&
            (sharedPositionAnimation == null || sharedPositionAnimation.targetValue == centerPx / positionStepPx)
        ) return
        targetCenter = centerPx
        targetWidth = widthPx
        this.tracking = tracking
        // Retarget the same oscillators so the release and reversals inherit their momentum.
        val centerSpring = when {
            tracking -> TrackingCenter
            isTopBar -> TopRestingCenter
            else -> BottomRestingCenter
        }
        if (sharedPositionAnimation == null) {
            center.target(centerPx, centerSpring)
        } else {
            // A shared segment position stays in item-index units and exposes its running state.
            val angularFrequency = (2 * PI / centerSpring.response).toFloat()
            positionJob = animationScope.launch {
                sharedPositionAnimation.animateTo(
                    centerPx / positionStepPx,
                    spring(centerSpring.dampingRatio, angularFrequency * angularFrequency, .05f * density / positionStepPx),
                )
            }
        }
        width.target(widthPx, when {
            !tracking -> RestingWidth
            isTopBar -> TopTrackingWidth
            else -> BottomTrackingWidth
        })
        requestFrames()
    }

    fun snapTo(centerPx: Float, widthPx: Float) {
        targetCenter = centerPx
        targetWidth = widthPx
        tracking = false
        center.reset(centerPx)
        if (sharedPositionAnimation != null) positionJob = animationScope.launch {
            sharedPositionAnimation.snapTo(centerPx / positionStepPx)
        }
        width.reset(widthPx)
        resetFlex()
        publish()
    }

    fun press() {
        releasePending = false
        if (!liftRequested) liftedFor = 0f
        liftRequested = true
        lift.target(1f, LensLift)
        requestFrames()
    }

    fun release() {
        if (!liftRequested) return
        releasePending = true
        requestFrames()
    }

    fun cancelPress() {
        isDragging = false
        liftRequested = false
        releasePending = false
        liftedFor = 0f
        lift.reset(0f)
        resetFlex()
        publish()
    }

    private val needsFrame: Boolean
        get() = isMoving || !lift.isSettled || releasePending ||
            (liftRequested && liftedFor < MinimumLiftSeconds) ||
            movementPending || !horizontalFlex.isSettled || !verticalFlex.isSettled || !flexDrift.isSettled

    private fun requestFrames() {
        if (renderJob?.isActive == true || !needsFrame) return
        renderJob = animationScope.launch {
            var previousFrame = 0L
            val motion = coroutineContext[MotionDurationScale]
            while (needsFrame) withFrameNanos { now ->
                val scale = motion?.scaleFactor ?: 1f
                if (scale <= 0f) {
                    center.finish()
                    width.finish()
                    if (releasePending) liftRequested = false
                    releasePending = false
                    liftedFor = MinimumLiftSeconds
                    lift.reset(if (liftRequested) 1f else 0f)
                    resetFlex()
                    publish()
                } else if (previousFrame != 0L) {
                    advance((now - previousFrame) / 1_000_000_000f / scale)
                }
                previousFrame = now
            }
        }
    }

    internal fun advance(seconds: Float) {
        if (seconds <= 0f) return
        val dt = seconds.coerceAtMost(.1f)
        val positionWasMoving = isCenterMoving
        center.advance(dt)
        width.advance(dt)
        lift.advance(dt)
        if (liftRequested) liftedFor = (liftedFor + dt).coerceAtMost(MinimumLiftSeconds)
        if (releasePending && liftedFor >= MinimumLiftSeconds &&
            abs(currentCenter() - targetCenter) <= 8f * density
        ) {
            releasePending = false
            liftRequested = false
            lift.target(0f, LensLift)
        }
        if (positionWasMoving || movementPending) updateFlex(dt)
        horizontalFlex.advance(dt)
        verticalFlex.advance(dt)
        flexDrift.advance(dt)
        publish()
    }

    private fun currentCenter(): Float = if (sharedPositionAnimation == null) center.value else centerPx

    private fun updateFlex(dt: Float) {
        val position = currentCenter() / density
        val alpha = loupeLowPassAlpha(.3f, dt)
        val nextPosition = lerp(filteredPosition, position, alpha)
        val nextVelocity = lerp(filteredVelocity, (nextPosition - filteredPosition) / dt, alpha)
        val acceleration = (abs(nextVelocity) - abs(filteredVelocity)) / dt
        filteredAcceleration = lerp(filteredAcceleration, acceleration, alpha)
        filteredPosition = nextPosition
        filteredVelocity = nextVelocity
        movementPending = isCenterMoving || abs(filteredPosition - position) > .01f ||
            abs(filteredVelocity) > .1f || abs(filteredAcceleration) > 2f
        val liveWidth = (width.value / density + 16f * lift.value).coerceAtLeast(1f)
        val liveHeight = heightPx / density + 16f * lift.value
        val sizeFraction = ((minOf(liveWidth, liveHeight) - 37f) / 33f).coerceIn(0f, 1f)
        if (sizeFraction != flexSizeFraction) {
            flexSizeFraction = sizeFraction
            flexSpec = GlasmioLoupeFlexMotion(
                minScale = lerp(.90f, .75f, sizeFraction),
                maxScale = lerp(1.10f, 1.15f, sizeFraction),
                scalePoints = lerp(10f, 100f, sizeFraction),
                normalization = lerp(2000f, 2500f, sizeFraction),
            )
            val response = lerp(.444f, .50f, sizeFraction)
            trackingFlexSpring = LiquidMenuSpringSpec(lerp(.56f, .90f, sizeFraction), response)
            restingFlexSpring = LiquidMenuSpringSpec(lerp(.56f, 1f, sizeFraction), response)
        }
        val spring = if (tracking) trackingFlexSpring else restingFlexSpring
        val flex = if (movementPending) loupeFlex(
            Offset(filteredAcceleration, 0f), Offset(filteredVelocity, 0f),
            liveWidth, liveHeight, flexSpec,
        ) else GlasmioLoupeFlex()
        horizontalFlex.target(flex.scale.x, spring)
        verticalFlex.target(flex.scale.y, spring)
        flexDrift.target(flex.drift.x * density, spring)
    }

    private fun resetFlex() {
        filteredPosition = currentCenter() / density
        filteredVelocity = 0f
        filteredAcceleration = 0f
        movementPending = false
        horizontalFlex.reset(1f)
        verticalFlex.reset(1f)
        flexDrift.reset(0f)
    }

    private fun publish() {
        animatedCenterPx = center.value
        widthPx = width.value
        liftProgress.floatValue = lift.value
        flexScale = Offset(horizontalFlex.value, verticalFlex.value)
        flexOffsetPx = flexDrift.value
    }

    private companion object {
        const val MinimumLiftSeconds = .22f
        val TrackingCenter = LiquidMenuSpringSpec(.85f, .20f)
        val TopRestingCenter = LiquidMenuSpringSpec(.90f, .40f)
        val BottomRestingCenter = LiquidMenuSpringSpec(.85f, .40f)
        val TopTrackingWidth = LiquidMenuSpringSpec(.90f, .30f)
        val BottomTrackingWidth = LiquidMenuSpringSpec(.85f, .30f)
        val RestingWidth = LiquidMenuSpringSpec(.85f, .60f)
        val LensLift = LiquidMenuSpringSpec(1f, .25f)
    }
}

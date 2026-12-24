// Copyright 2025, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

/*
 * Copyright 2025 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

@file:JvmName("GlasmioNavDisplayKt")

package io.github.neoruaa.glasmio.scaffold.navigation

import androidx.collection.mutableObjectFloatMapOf
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.RectangleShape
import io.github.neoruaa.glasmio.glass.navigationGlassDropShadow
import io.github.neoruaa.glasmio.glass.SkiaConvexShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.layout.layout
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import androidx.compose.runtime.withFrameNanos
import io.github.neoruaa.glasmio.glass.LiquidMenuSpring
import io.github.neoruaa.glasmio.glass.LiquidMenuSpringSpec
import kotlinx.coroutines.isActive
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import android.view.RoundedCorner
import androidx.compose.ui.platform.LocalView
import com.kyant.capsule.AbsoluteContinuousRoundedRectangle
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import io.github.neoruaa.glasmio.core.GlasmioSwipeBackExclusionRegistry
import io.github.neoruaa.glasmio.core.LocalGlasmioSwipeBackExclusions
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import androidx.compose.ui.util.fastForEachReversed
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavMetadataKey
import androidx.navigation3.runtime.get
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.NavigationBackHandler
import androidx.navigation3.scene.OverlayScene
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneDecoratorStrategy
import androidx.navigation3.scene.SceneInfo
import androidx.navigation3.scene.SceneState
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SinglePaneSceneStrategy
import androidx.navigation3.scene.rememberNavigationEventState
import androidx.navigation3.scene.rememberSceneState
import androidx.navigation3.ui.NavDisplay.popTransitionSpec
import androidx.navigation3.ui.NavDisplay.predictivePopTransitionSpec
import androidx.navigation3.ui.NavDisplay.transitionSpec
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventTransitionState.Idle
import androidx.navigationevent.NavigationEventTransitionState.InProgress
import androidx.navigationevent.compose.NavigationEventState
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filter
import kotlin.jvm.JvmMultifileClass
import kotlin.jvm.JvmName
import kotlin.reflect.KClass

// Maintained from miuix-navigation3-ui 0.9.3. Single-pane only; header and body share the clock.
import androidx.navigation3.ui.*
import io.github.neoruaa.glasmio.scaffold.*
import kotlin.math.roundToLong

@Composable
fun <T : Any> GlasmioNavDisplay(
    backStack: List<T>,
    motion: GlasmioNavHeaderMotion,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    onBack: () -> Unit = {
        if (backStack is MutableList<T>) {
            backStack.removeLastOrNull()
        }
    },
    entryDecorators: List<NavEntryDecorator<T>> =
        listOf(rememberSaveableStateHolderNavEntryDecorator()),
    sizeTransform: SizeTransform? = null,
    transitionSpec: AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform =
        iosTransitionSpec(LocalLayoutDirection.current, LocalDensity.current.density),
    popTransitionSpec: AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform =
        iosPopTransitionSpec(LocalLayoutDirection.current, LocalDensity.current.density),
    predictivePopTransitionSpec:
    AnimatedContentTransitionScope<Scene<T>>.(@NavigationEvent.SwipeEdge Int) -> ContentTransform =
        iosPredictivePopTransitionSpec(LocalLayoutDirection.current, LocalDensity.current.density),
    transitionEffects: NavDisplayTransitionEffects = IosNavigationTransitionEffects,
    swipeBackEnabled: Boolean = true,
    retainedTabKeys: Set<Any> = emptySet(),
    entryProvider: (key: T) -> NavEntry<T>,
) {
    require(backStack.isNotEmpty()) { "NavDisplay backstack cannot be empty" }

    val entries =
        rememberDecoratedNavEntries(
            backStack = backStack,
            entryDecorators = entryDecorators,
            entryProvider = entryProvider,
        )

    GlasmioDecoratedNavDisplay(
        entries = entries,
        motion = motion,
        modifier = modifier,
        contentAlignment = contentAlignment,
        sizeTransform = sizeTransform,
        transitionSpec = transitionSpec,
        popTransitionSpec = popTransitionSpec,
        predictivePopTransitionSpec = predictivePopTransitionSpec,
        transitionEffects = transitionEffects,
        swipeBackEnabled = swipeBackEnabled,
        retainedTabKeys = retainedTabKeys,
        onBack = onBack,
    )
}

/**
 * A nav display that renders and animates between different [Scene]s, each of which can render one
 * or more [NavEntry]s.
 *
 * The [Scene]s are calculated with the given list of [SceneStrategy] in the order of the list. If
 * no [Scene] is calculated, the fallback will be to a [SinglePaneSceneStrategy].
 *
 * It is allowable for different [Scene]s to render the same [NavEntry]s, perhaps on some conditions
 * as determined by the [sceneStrategies] based on window size, form factor, other arbitrary logic.
 *
 * If this happens, and these [Scene]s are rendered at the same time due to animation or predictive
 * back, then the content for the [NavEntry] will only be rendered in the most recent [Scene] that
 * is the target for being the current scene as determined by [sceneStrategies]. This enforces a
 * unique invocation of each [NavEntry], even if it is displayable by two different [Scene]s.
 *
 * By default, AnimatedContent transitions are prioritized in this order:
 * ```
 * transitioning [NavEntry.metadata] > current [Scene.metadata] > NavDisplay defaults
 * ```
 *
 * However, a [Scene.metadata] does have the ability to override [NavEntry.metadata]. Nevertheless,
 * the final fallback will always be the NavDisplay's default transitions.
 *
 * **WHEN TO USE** This overload can be used when you need to switch between different backStacks
 * and each with their own separate decorator states, or when you want to concatenate backStacks and
 * their states to form a larger backstack.
 *
 * **HOW TO USE** The [entries] can first be created via [rememberDecoratedNavEntries] in order to
 * associate a backStack with a particular set of states.
 *
 * @param entries the list of [NavEntry] built from a backStack. The entries can be created from a
 *   backStack decorated with [NavEntryDecorator] via [rememberDecoratedNavEntries].
 * @param modifier the modifier to be applied to the layout.
 * @param contentAlignment The [Alignment] of the [AnimatedContent]
 * @param sceneStrategies the list of [SceneStrategy] to determine which scene to render a list of
 *   entries.
 * @param sceneDecoratorStrategies list of [SceneDecoratorStrategy] to add content to the scene.
 * @param sharedTransitionScope the [SharedTransitionScope] to allow transitions between scenes.
 * @param sizeTransform the [SizeTransform] for the [AnimatedContent].
 * @param transitionSpec Default [ContentTransform] when navigating to [NavEntry]s.
 * @param popTransitionSpec Default [ContentTransform] when popping [NavEntry]s.
 * @param predictivePopTransitionSpec Default [ContentTransform] when popping [NavEntry]s with
 *   predictive back.
 * @param transitionEffects configuration for MIUI-specific transition effects (corner clipping,
 *   dimming, input blocking).
 * @param onBack a callback for handling system back press.
 * @see [rememberDecoratedNavEntries]
 */
@Composable
fun <T : Any> GlasmioDecoratedNavDisplay(
    entries: List<NavEntry<T>>,
    motion: GlasmioNavHeaderMotion,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    sizeTransform: SizeTransform? = null,
    transitionSpec: AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform =
        iosTransitionSpec(LocalLayoutDirection.current, LocalDensity.current.density),
    popTransitionSpec: AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform =
        iosPopTransitionSpec(LocalLayoutDirection.current, LocalDensity.current.density),
    predictivePopTransitionSpec:
    AnimatedContentTransitionScope<Scene<T>>.(@NavigationEvent.SwipeEdge Int) -> ContentTransform =
        iosPredictivePopTransitionSpec(LocalLayoutDirection.current, LocalDensity.current.density),
    transitionEffects: NavDisplayTransitionEffects = IosNavigationTransitionEffects,
    swipeBackEnabled: Boolean = true,
    retainedTabKeys: Set<Any> = emptySet(),
    onBack: () -> Unit,
) {
    require(entries.isNotEmpty()) { "NavDisplay entries cannot be empty" }

    val sceneState =
        rememberSceneState(
            entries,
            listOf(SinglePaneSceneStrategy()),
            emptyList(),
            null,
            onBack,
        )

    // Predictive Back Handling
    val navigationEventState = rememberNavigationEventState(sceneState)
    NavigationBackHandler(sceneState, navigationEventState, onBack)

    GlasmioNavDisplay(
        sceneState,
        motion,
        navigationEventState,
        modifier,
        contentAlignment,
        sizeTransform,
        transitionSpec,
        popTransitionSpec,
        predictivePopTransitionSpec,
        transitionEffects,
        swipeBackEnabled = swipeBackEnabled,
        retainedTabKeys = retainedTabKeys,
        onBack = onBack,
    )
}

/**
 * A nav display that renders and animates between different [Scene]s, each of which can render one
 * or more [NavEntry]s.
 *
 * By default, AnimatedContent transitions are prioritized in this order:
 * ```
 * transitioning [NavEntry.metadata] > current [Scene.metadata] > NavDisplay defaults
 * ```
 *
 * However, a [Scene.metadata] does have the ability to override [NavEntry.metadata]. Nevertheless,
 * the final fallback will always be the NavDisplay's default transitions.
 *
 * @param sceneState the state that determines what current scene of the NavDisplay.
 * @param modifier the modifier to be applied to the layout.
 * @param contentAlignment The [Alignment] of the [AnimatedContent]
 * @param navigationEventState the [NavigationEventState] responsible for handling back navigation
 * @param sizeTransform the [SizeTransform] for the [AnimatedContent].
 * @param transitionSpec Default [ContentTransform] when navigating to [NavEntry]s.
 * @param popTransitionSpec Default [ContentTransform] when popping [NavEntry]s.
 * @param predictivePopTransitionSpec Default [ContentTransform] when popping [NavEntry]s with
 *   predictive back.
 * @param transitionEffects configuration for MIUI-specific transition effects (corner clipping,
 *   dimming, input blocking).
 * @see [rememberSceneState]
 */
@Composable
fun <T : Any> GlasmioNavDisplay(
    sceneState: SceneState<T>,
    motion: GlasmioNavHeaderMotion,
    navigationEventState: NavigationEventState<SceneInfo<T>>,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    sizeTransform: SizeTransform? = null,
    transitionSpec: AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform =
        iosTransitionSpec(LocalLayoutDirection.current, LocalDensity.current.density),
    popTransitionSpec: AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform =
        iosPopTransitionSpec(LocalLayoutDirection.current, LocalDensity.current.density),
    predictivePopTransitionSpec:
    AnimatedContentTransitionScope<Scene<T>>.(@NavigationEvent.SwipeEdge Int) -> ContentTransform =
        iosPredictivePopTransitionSpec(LocalLayoutDirection.current, LocalDensity.current.density),
    transitionEffects: NavDisplayTransitionEffects = IosNavigationTransitionEffects,
    swipeBackEnabled: Boolean = true,
    retainedTabKeys: Set<Any> = emptySet(),
    onBack: (() -> Unit)? = null,
) {
    // Keep a closing scene's destination until its outgoing layer has left the display.
    // The latest back stack can still change while the visible destination accepts input.
    var closingScene by remember { mutableStateOf<Scene<T>?>(null) }
    val scene = closingScene ?: sceneState.currentScene
    val transitionState = remember {
        // The state returned here cannot be nullable cause it produces the input of the
        // transitionSpec passed into the AnimatedContent and that must match the non-nullable
        // scope exposed by the transitions on the NavHost and composable APIs.
        SeekableTransitionState(scene)
    }

    val transition = rememberTransition(transitionState, label = "scene")
    val headerClock = remember(transitionState, transition) {
        { (transitionState.fraction.toDouble() * transition.totalDurationNanos).roundToLong() }
    }
    SideEffect { motion.bindClock(headerClock) }

    // Transition Handling
    // Track content keys (value-based) to reliably detect pop vs push, even during
    // rapid consecutive navigations where entry references may be recreated.
    // Uses a ref-holder to avoid writing mutableStateOf during composition.
    val currentContentKeys = remember(sceneState.entries) {
        sceneState.entries.map { it.contentKey }
    }
    val isPopRef = remember {
        object {
            var previousKeys = currentContentKeys
            var isPop = false
        }
    }
    if (closingScene == null && isPopRef.previousKeys != currentContentKeys) {
        isPopRef.isPop = isPop(isPopRef.previousKeys, currentContentKeys, retainedTabKeys) &&
            motion.resolveOperation(isPopRef.previousKeys.last(), currentContentKeys.last(), true) != GlasmioNavigationOperation.Tab
        isPopRef.previousKeys = currentContentKeys
    }
    val isPop = isPopRef.isPop

    // Set up Gesture Back tracking
    val previousScene = if (closingScene == null) sceneState.previousScenes.lastOrNull() else null

    val hasPreviousScene = previousScene != null && motion.resolveOperation(scene.entries.last().contentKey,
        previousScene.entries.last().contentKey, true) != GlasmioNavigationOperation.Tab
    val swipe = remember { IosSwipeBackState() }
    val systemTracking = navigationEventState.transitionState is InProgress
    SideEffect { if (systemTracking) swipe.cancel() }
    val layoutDirection = LocalLayoutDirection.current
    val density = LocalDensity.current
    val windowInsets = LocalView.current.rootWindowInsets
    val fallbackCorner = if (transitionEffects.enableCornerClip && windowInsets == null) getRoundedCorner() else 0.dp
    val windowShape = remember(density, windowInsets, fallbackCorner) {
        with(density) {
            fun radius(position: Int) = if (windowInsets == null) fallbackCorner
                else (windowInsets.getRoundedCorner(position)?.radius ?: 0).toDp()
            AbsoluteContinuousRoundedRectangle(
                topLeft = radius(RoundedCorner.POSITION_TOP_LEFT),
                topRight = radius(RoundedCorner.POSITION_TOP_RIGHT),
                bottomRight = radius(RoundedCorner.POSITION_BOTTOM_RIGHT),
                bottomLeft = radius(RoundedCorner.POSITION_BOTTOM_LEFT),
            )
        }
    }
    val exclusions = remember { GlasmioSwipeBackExclusionRegistry() }
    val displayCoordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val currentOnBack by androidx.compose.runtime.rememberUpdatedState(onBack)
    val currentScene by androidx.compose.runtime.rememberUpdatedState(scene)
    var predictivePresentation by remember { mutableStateOf(false) }
    val previousSceneKey = previousScene?.let(::AnimatedSceneKey)
    val currentPreviousSceneKey by androidx.compose.runtime.rememberUpdatedState(previousSceneKey)
    val entryClock = remember { object { var durationNanos = 350_000_000L } }
    fun currentPopProgress(): Float {
        val currentKey = AnimatedSceneKey(currentScene)
        val prevKey = currentPreviousSceneKey
        return when {
            prevKey != null && AnimatedSceneKey(transitionState.currentState) == prevKey &&
                AnimatedSceneKey(transitionState.targetState) == currentKey ->
                1f - iosNavigationPosition(transitionState.fraction, entryClock.durationNanos)
            predictivePresentation && AnimatedSceneKey(transitionState.currentState) == currentKey ->
                transitionState.fraction
            else -> 0f
        }.coerceIn(0f, 1f)
    }
    val canSwipeBack = swipeBackEnabled && hasPreviousScene && onBack != null
    val currentCanSwipeBack by androidx.compose.runtime.rememberUpdatedState(canSwipeBack)
    val swipeModifier = Modifier.onGloballyPositioned { displayCoordinates[0] = it }.iosSwipeBack(
        enabled = swipeBackEnabled && onBack != null,
        canStart = { currentCanSwipeBack },
        direction = layoutDirection, entryKey = scene.key, state = swipe, registry = exclusions,
        coordinates = { displayCoordinates[0] },
        systemOwnsGesture = { navigationEventState.transitionState is InProgress },
        anchorProgress = { currentPopProgress() },
        onCommit = { currentOnBack?.invoke() },
    )
    val inPredictiveBack by remember(hasPreviousScene) {
        derivedStateOf {
            (navigationEventState.transitionState is InProgress || swipe.tracking && swipe.entryKey == currentScene.key) && hasPreviousScene
        }
    }
    val swipeEdge by remember(layoutDirection) {
        derivedStateOf {
            if (swipe.tracking) {
                if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Ltr) NavigationEvent.EDGE_LEFT else NavigationEvent.EDGE_RIGHT
            } else when (val gesture = navigationEventState.transitionState) {
                is Idle -> NavigationEvent.EDGE_NONE
                is InProgress -> gesture.latestEvent.swipeEdge
            }
        }
    }

    // Remember the swipe edge for use after finger lift (when isPop but not inPredictiveBack)
    var lastSwipeEdge by remember { mutableStateOf(NavigationEvent.EDGE_NONE) }
    var localPredictive by remember { mutableStateOf(false) }
    var interruptedPushPresentation by remember { mutableStateOf(false) }
    val sceneKey = AnimatedSceneKey(scene)
    val hasPendingNavigation = closingScene != null && AnimatedSceneKey(sceneState.currentScene) != sceneKey
    val initialKey = AnimatedSceneKey(transition.currentState)
    val targetKey = AnimatedSceneKey(transition.targetState)
    // If Back returns to the still-visible source, reverse the existing entry clock.
    fun reversesPush(initial: AnimatedSceneKey, target: AnimatedSceneKey): Boolean =
        isPop && !inPredictiveBack && !predictivePresentation && initial == sceneKey && target != sceneKey
    val isReversingPush = reversesPush(initialKey, targetKey)
    if (!inPredictiveBack && !predictivePresentation && transition.totalDurationNanos > 0L) {
        entryClock.durationNanos = transition.totalDurationNanos
    }
    if (inPredictiveBack) {
        if (!predictivePresentation) {
            interruptedPushPresentation = previousSceneKey != null &&
                AnimatedSceneKey(transition.currentState) == previousSceneKey
        }
        predictivePresentation = true
        localPredictive = swipe.tracking && navigationEventState.transitionState !is InProgress
        lastSwipeEdge = swipeEdge
    }

    // Track currently rendered Scenes and their ZIndices
    val sceneMap = remember { mutableStateMapOf<AnimatedSceneKey, Scene<T>>() }
    val zIndices = remember { mutableObjectFloatMapOf<AnimatedSceneKey>() }
    val initialZIndex = zIndices.getOrPut(initialKey) { 0f }
    // Preserve existing z-index for scenes already tracked in the current transition.
    // This prevents z-index from flipping during settle animations (e.g. after committing
    // a predictive back that interrupted a forward push).
    val isInterruptingEntry = inPredictiveBack &&
        previousSceneKey != null &&
        AnimatedSceneKey(transition.currentState) == previousSceneKey
    val targetZIndex =
        when {
            initialKey == targetKey -> initialZIndex
            zIndices.containsKey(targetKey) -> zIndices[targetKey]
            (isPop || inPredictiveBack) && !isInterruptingEntry -> initialZIndex - 1f
            else -> initialZIndex + 1f
        }
    sceneMap[targetKey] = transition.targetState
    zIndices[targetKey] = targetZIndex

    // Determine which NavEntry's transition to use(if any), prioritizing the one with highest
    // zIndex
    val transitionScene =
        if (initialZIndex >= targetZIndex) {
            transition.currentState
        } else {
            transition.targetState
        }
    val usesDefaultEntryMotion = transitionScene.contentTransform(NavDisplay.TransitionKey) == null

    fun presentedProgress(): Float =
        if ((predictivePresentation && !interruptedPushPresentation) ||
            (!usesDefaultEntryMotion && (isReversingPush || interruptedPushPresentation))
        ) {
            transitionState.fraction
        } else {
            iosNavigationPosition(transitionState.fraction, transition.totalDurationNanos)
        }

    if (inPredictiveBack && previousScene != null && previousSceneKey != null) {
        LaunchedEffect(previousSceneKey) {
            val targetPrevious = previousScene
            val activeScene = scene
            motion.begin(activeScene.entries.last().contentKey, targetPrevious.entries.last().contentKey,
                GlasmioNavigationOperation.Pop, GlasmioNavigationPhase.Tracking)
            val initialProgress = if (swipe.tracking) swipe.startProgress else currentPopProgress()
            val following = LiquidMenuSpring(valueTolerance = 0.0001f, velocityTolerance = 0.001f).apply {
                reset(initialProgress)
            }
            val trackingSpring = LiquidMenuSpringSpec(dampingRatio = 0.85f, response = 0.08f)
            fun latestSample(): Pair<Float, Long>? =
                (navigationEventState.transitionState as? InProgress)?.latestEvent?.let {
                    (initialProgress + it.progress).coerceIn(0f, 1f) to it.frameTimeMillis
                } ?: if (swipe.tracking) swipe.progress to swipe.lastEventTimeMillis else null
            // Register the destination even at zero progress; an immediate Back commit
            // must still settle toward the previous scene rather than snap to it.
            if (AnimatedSceneKey(transition.currentState) == previousSceneKey) {
                val target = if (AnimatedSceneKey(transitionState.targetState) == sceneKey) transitionState.targetState else activeScene
                transitionState.seekTo(iosNavigationFraction(1f - initialProgress, entryClock.durationNanos), target)
            } else {
                val target = if (sameSceneIdentity(transitionState.targetState, targetPrevious)) transitionState.targetState else targetPrevious
                transitionState.seekTo(following.value.coerceIn(0f, 1f), target)
            }
            var previousFrame = withFrameNanos { it }
            var previousSample: Pair<Float, Long>? = null
            var sample = latestSample()
            // Retarget one running oscillator rather than restart animateTo at every MOVE.
            // Once settled, suspend on input instead of requesting idle frames indefinitely.
            while (isActive && sample != null) {
                if (sample != previousSample) {
                    motion.gesture(sample.first, sample.second)
                    following.target(sample.first, trackingSpring)
                    previousSample = sample
                }
                if (following.isSettled) {
                    sample = snapshotFlow { latestSample() }.first { it != previousSample }
                    if (sample == null) break
                    // Time spent resting must not be integrated into the newly retargeted spring.
                    previousFrame = withFrameNanos { it }
                    continue
                }
                val frame = withFrameNanos { it }
                following.advance(((frame - previousFrame) / 1e9).toFloat())
                previousFrame = frame
                val progress = following.value.coerceIn(0f, 1f)
                if (AnimatedSceneKey(transition.currentState) == previousSceneKey) {
                    val target = if (AnimatedSceneKey(transitionState.targetState) == sceneKey) transitionState.targetState else activeScene
                    transitionState.seekTo(iosNavigationFraction(1f - progress, entryClock.durationNanos), target)
                } else {
                    val target = if (sameSceneIdentity(transitionState.targetState, targetPrevious)) transitionState.targetState else targetPrevious
                    transitionState.seekTo(progress, target)
                }
                sample = latestSample()
            }
        }
    } else {
        LaunchedEffect(sceneKey) {
            val targetScene = scene
            val targetKey = sceneKey
            val key = targetScene.entries.last().contentKey
            val gestureFrame = motion.frame.value
            val resolvesGesture = key == gestureFrame.fromEntryKey || key == gestureFrame.toEntryKey
            if (predictivePresentation && !resolvesGesture) {
                // A new push owns the presentation immediately. It must not finish the old
                // swipe's cancellation and then snap directly to the unrelated destination.
                predictivePresentation = false
                interruptedPushPresentation = false
            }
            if (motion.frame.value.phase == GlasmioNavigationPhase.Tracking && resolvesGesture) {
                motion.phase(if (motion.frame.value.toEntryKey == key) GlasmioNavigationPhase.Settling else GlasmioNavigationPhase.Canceling)
            } else if (motion.frame.value.toEntryKey != key || motion.frame.value.phase == GlasmioNavigationPhase.Tracking) {
                motion.beginNavigation(motion.interactionKey, key, isPop)
            }
            // The previous animation may have finished between composition and this effect.
            val currentTransitionKey = AnimatedSceneKey(transitionState.currentState)
            val targetTransitionKey = AnimatedSceneKey(transitionState.targetState)
            val reversePush = reversesPush(currentTransitionKey, targetTransitionKey)
            val commitsPop = isPop && (!predictivePresentation || gestureFrame.toEntryKey == key)
            val ownsClosingScene = commitsPop && (currentTransitionKey != targetKey || targetTransitionKey != targetKey)
            if (ownsClosingScene) {
                closingScene = targetScene
            }
            try {
                val canSettleActive = (predictivePresentation || reversePush) &&
                    (targetTransitionKey == targetKey || currentTransitionKey == targetKey)
                if (!canSettleActive && predictivePresentation) {
                    predictivePresentation = false
                    interruptedPushPresentation = false
                }
                if (canSettleActive) {
                    // Settle on the active transform so the page keeps its position at the handoff.
                    val entryDuration = entryClock.durationNanos
                    val usesEntryTransform =
                        (reversePush || interruptedPushPresentation) && usesDefaultEntryMotion && entryDuration > 0L
                    val finalFraction = if (targetTransitionKey == targetKey) 1f else 0f
                    val velocity = if (localPredictive) swipe.releaseVelocity else motion.frame.value.gestureVelocity
                    val releaseVelocity = when {
                        !predictivePresentation -> 0f
                        usesEntryTransform -> -velocity
                        else -> velocity
                    }
                    val startPosition = if (usesEntryTransform) {
                        iosNavigationPosition(transitionState.fraction, entryDuration)
                    } else transitionState.fraction
                    val settling = TargetBasedAnimation(
                        animationSpec = spring(
                            dampingRatio = if (predictivePresentation) 0.85f else 1f,
                            stiffness = IosNavigationStiffness,
                            visibilityThreshold = 0.001f,
                        ),
                        typeConverter = Float.VectorConverter,
                        initialValue = startPosition,
                        targetValue = finalFraction,
                        initialVelocity = releaseVelocity,
                    )
                    if (!settling.isFinishedFromNanos(0L)) {
                        val startTimeNanos = withFrameNanos { it }
                        while (isActive) {
                            val frameTimeNanos = withFrameNanos { it }
                            val playTimeNanos = (frameTimeNanos - startTimeNanos).coerceAtLeast(0L)
                            val position = settling.getValueFromNanos(playTimeNanos)
                            if (shouldStopCommittedSettle(commitsPop, finalFraction, position)) {
                                transitionState.seekTo(finalFraction)
                                break
                            }
                            val fraction = if (usesEntryTransform) {
                                iosNavigationFraction(position, entryDuration)
                            } else position.coerceIn(0f, 1f)
                            transitionState.seekTo(fraction)
                            if (settling.isFinishedFromNanos(playTimeNanos)) break
                        }
                    }
                    transitionState.snapTo(
                        resolveSnapTarget(
                            targetScene = targetScene,
                            currentState = transitionState.currentState,
                            targetState = transitionState.targetState,
                            finalFraction = finalFraction,
                        ),
                    )
                } else if (
                    AnimatedSceneKey(transitionState.currentState) != targetKey ||
                    AnimatedSceneKey(transitionState.targetState) != targetKey
                ) {
                    transitionState.animateTo(targetScene)
                }
                if (
                    AnimatedSceneKey(transitionState.currentState) == targetKey &&
                    AnimatedSceneKey(transitionState.targetState) == targetKey
                ) {
                    motion.finish(key)
                    predictivePresentation = false
                    interruptedPushPresentation = false
                }
            } finally {
                if (ownsClosingScene && closingScene === targetScene) closingScene = null
            }
        }
    }

    val activeSwipeEdge = if (inPredictiveBack) swipeEdge else lastSwipeEdge

    val contentTransform: AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform = {
        when {
            isReversingPush || interruptedPushPresentation -> {
                transitionScene.contentTransform(NavDisplay.TransitionKey)?.invoke(this)
                    ?: transitionSpec(this)
            }

            inPredictiveBack || predictivePresentation -> {
                transitionScene.predictivePopSpec()?.invoke(this, activeSwipeEdge)
                    ?: predictivePopTransitionSpec(activeSwipeEdge)
            }

            isPop -> {
                transitionScene.contentTransform(NavDisplay.PopTransitionKey)?.invoke(this)
                    ?: popTransitionSpec(this)
            }

            else -> {
                transitionScene.contentTransform(NavDisplay.TransitionKey)?.invoke(this)
                    ?: transitionSpec(this)
            }
        }
    }

    val retainedScenes = remember { mutableStateMapOf<Any, RetainedTabHolder<T>>() }
    if (retainedTabKeys.isNotEmpty()) {
        fun retainIfAbsentOrChanged(key: Any, candidate: Scene<T>) {
            if (key !in retainedTabKeys) return
            val existing = retainedScenes[key]?.scene
            // Preserve an already-mounted retained tab Scene when rememberDecoratedNavEntries
            // only re-wrapped the same entry key; replacing the Scene forces a full tab recompose.
            val sameIdentity = existing != null && sameSceneIdentity(existing, candidate)
            if (!sameIdentity) {
                retainedScenes[key] = RetainedTabHolder(candidate)
            }
        }
        retainIfAbsentOrChanged(transition.currentState.entries.last().contentKey, transition.currentState)
        retainIfAbsentOrChanged(transition.targetState.entries.last().contentKey, transition.targetState)
        sceneState.previousScenes.fastForEach { prev ->
            retainIfAbsentOrChanged(prev.entries.last().contentKey, prev)
        }
        if (retainedScenes.keys.any { it !in retainedTabKeys }) {
            retainedScenes.keys.toList().forEach { k ->
                if (k !in retainedTabKeys) retainedScenes.remove(k)
            }
        }
    } else if (retainedScenes.isNotEmpty()) {
        retainedScenes.clear()
    }

    // allows OverlayScenes to access animatedContentScope even if it's no-op so that
    // LocalNavAnimatedContentScope doesn't need to be nullable
    lateinit var animatedContentScope: AnimatedContentScope

    Box(modifier = modifier.then(swipeModifier)) {
        if (retainedTabKeys.isNotEmpty()) {
            // Scope retained-tab zIndex inside this container so non-tab detail scenes in
            // AnimatedContent always composite above the underlying retained tab during Push/Pop.
            Box(Modifier.fillMaxSize()) {
                val currentEntryKey = transition.currentState.entries.last().contentKey
                val targetEntryKey = transition.targetState.entries.last().contentKey
                val isSettled = AnimatedSceneKey(transition.currentState) == AnimatedSceneKey(transition.targetState)
                val isTabTransition = (currentEntryKey in retainedTabKeys && targetEntryKey in retainedTabKeys) ||
                    motion.resolveOperation(currentEntryKey, targetEntryKey, isPop) == GlasmioNavigationOperation.Tab
                retainedScenes.forEach { (tabKey, tabScene) ->
                    key(tabKey) {
                        val active = tabKey == targetEntryKey || (!isSettled && tabKey == currentEntryKey)
                        val tabAlphaState = transition.animateFloat(
                            transitionSpec = { spring(stiffness = Spring.StiffnessMediumLow) },
                            label = "retainedTabAlpha",
                        ) { state ->
                            if (state.entries.last().contentKey == tabKey) 1f else 0f
                        }
                        val tabLifecycleOwner = rememberLifecycleOwner(
                            maxLifecycle = when {
                                isSettled && tabKey == targetEntryKey -> Lifecycle.State.RESUMED
                                active -> Lifecycle.State.STARTED
                                else -> Lifecycle.State.CREATED
                            },
                        )
                        CompositionLocalProvider(
                            LocalGlasmioSwipeBackExclusions provides exclusions,
                            LocalLifecycleOwner provides tabLifecycleOwner,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .zIndex(if (tabKey == targetEntryKey) 1f else 0f)
                                    .then(if (active) CancelTabGesturesOnDetach else UnplacedTab)
                                    .graphicsLayer {
                                        val liveCurrent = transition.currentState.entries.last().contentKey
                                        val liveTarget = transition.targetState.entries.last().contentKey
                                        val liveSettled = liveCurrent == liveTarget
                                        val liveIsTabTransition = !liveSettled && (
                                            (liveCurrent in retainedTabKeys && liveTarget in retainedTabKeys) ||
                                                motion.resolveOperation(liveCurrent, liveTarget, isPopRef.isPop) == GlasmioNavigationOperation.Tab
                                            )
                                        val needsTabAlpha = liveIsTabTransition && tabKey == liveTarget && liveCurrent in retainedTabKeys
                                        val needsParallax = !liveSettled && !liveIsTabTransition && (tabKey == liveTarget || tabKey == liveCurrent)
                                        val visual = resolveRetainedTabVisualState(
                                            tabKey = tabKey,
                                            liveCurrentKey = liveCurrent,
                                            liveTargetKey = liveTarget,
                                            retainedTabKeys = retainedTabKeys,
                                            isTabTransition = liveIsTabTransition,
                                            tabAlpha = if (needsTabAlpha) tabAlphaState.value else 1f,
                                            presentedProgress = if (needsParallax) presentedProgress() else 0f,
                                            parallaxOffsetPx = if (needsParallax) {
                                                iosNavigationParallaxOffset(size.width.roundToInt(), density.density).toFloat()
                                            } else 0f,
                                            layoutSign = if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Ltr) 1f else -1f,
                                            dimAmount = 0f,
                                        )
                                        alpha = visual.alpha
                                        translationX = visual.translationX
                                    }
                                    // Once a new route is already queued behind a closing pop, swallow
                                    // further taps on the stale tab so impatient taps cannot stack phantom routes.
                                    .then(
                                        if (hasPendingNavigation && active) {
                                            Modifier.pointerInput(tabKey) {
                                                awaitEachGesture {
                                                    val down = awaitFirstDown(
                                                        requireUnconsumed = false,
                                                        pass = PointerEventPass.Initial,
                                                    )
                                                    down.consume()
                                                    do {
                                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                                        event.changes.fastForEach { it.consume() }
                                                    } while (event.changes.any { it.pressed })
                                                }
                                            }
                                        } else Modifier,
                                    ),
                            ) {
                                RetainedTabContent(tabScene)
                                if (transitionEffects.dimAmount > 0f && !isTabTransition && !isSettled && active) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                val liveCurrent = transition.currentState.entries.last().contentKey
                                                val liveTarget = transition.targetState.entries.last().contentKey
                                                val liveSettled = liveCurrent == liveTarget
                                                val liveIsTabTransition = !liveSettled && (
                                                    (liveCurrent in retainedTabKeys && liveTarget in retainedTabKeys) ||
                                                        motion.resolveOperation(liveCurrent, liveTarget, isPopRef.isPop) == GlasmioNavigationOperation.Tab
                                                    )
                                                val needsDim = !liveSettled && !liveIsTabTransition && (tabKey == liveTarget || tabKey == liveCurrent)
                                                val visual = resolveRetainedTabVisualState(
                                                    tabKey = tabKey,
                                                    liveCurrentKey = liveCurrent,
                                                    liveTargetKey = liveTarget,
                                                    retainedTabKeys = retainedTabKeys,
                                                    isTabTransition = liveIsTabTransition,
                                                    tabAlpha = 1f,
                                                    presentedProgress = if (needsDim) presentedProgress() else 0f,
                                                    parallaxOffsetPx = 0f,
                                                    layoutSign = 1f,
                                                    dimAmount = transitionEffects.dimAmount,
                                                )
                                                alpha = visual.dimAlpha
                                            }
                                            .background(Color.Black),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        transition.AnimatedContent(
            contentKey = { scene -> AnimatedSceneKey(scene) },
            contentAlignment = contentAlignment,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                ContentTransform(
                    targetContentEnter = contentTransform(this).targetContentEnter,
                    initialContentExit = contentTransform(this).initialContentExit,
                    // z-index increases during navigate and decreases during pop.
                    targetContentZIndex = targetZIndex,
                    sizeTransform = sizeTransform,
                )
            },
        ) { targetScene ->
            if (targetScene.entries.last().contentKey in retainedTabKeys) {
                Spacer(Modifier.fillMaxSize())
                return@AnimatedContent
            }
            // If there is a transition in progress, set the maximum state of the scene (and every
            // entry within the scene) to STARTED - only allow the RESUMED state when the
            // AnimatedContent has settled into its final state
            val isSettled = AnimatedSceneKey(transition.currentState) == AnimatedSceneKey(transition.targetState)
            val sceneLifecycleOwner =
                rememberLifecycleOwner(
                    maxLifecycle =
                        if (isSettled) Lifecycle.State.RESUMED
                        else Lifecycle.State.STARTED
                )
            animatedContentScope = remember { this }
            CompositionLocalProvider(
                LocalGlasmioSwipeBackExclusions provides exclusions,
                LocalLifecycleOwner provides sceneLifecycleOwner,
                LocalNavAnimatedContentScope provides animatedContentScope,
            ) {
                val animatedSceneKey = AnimatedSceneKey(targetScene)
                val myZIndex =
                    zIndices.getOrElse(animatedSceneKey) { targetZIndex }
                val topZIndex = maxOf(initialZIndex, targetZIndex)

                val isTopScene =
                    !isSettled &&
                            myZIndex > minOf(initialZIndex, targetZIndex) &&
                            initialZIndex != targetZIndex

                val hasMovingPageEdge = isTopScene && motion.operation != GlasmioNavigationOperation.Tab
                val roundedModifier = if (transitionEffects.enableCornerClip && hasMovingPageEdge) {
                    Modifier.clip(SkiaConvexShape(windowShape))
                } else {
                    Modifier
                }

                val blockerCoordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
                val inputSceneKey = if (isReversingPush) sceneKey else targetKey
                val blockInputModifier =
                    if (transitionEffects.blockInputDuringTransition && !isSettled &&
                        (hasPendingNavigation || animatedSceneKey != inputSceneKey)
                    ) {
                        Modifier.onGloballyPositioned { blockerCoordinates[0] = it }.pointerInput(targetScene.key) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                val point = blockerCoordinates[0]?.takeIf { it.isAttached }?.localToWindow(down.position)
                                val allowNavigationMove = currentCanSwipeBack && point != null && !exclusions.hitTest(point)
                                down.consume()
                                do {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    event.changes.fastForEach { change ->
                                        // Keep outgoing content inert to taps while allowing the parent
                                        // navigation recognizer to grab the visible moving presentation.
                                        if (!allowNavigationMove || change.positionChangeIgnoreConsumed() == Offset.Zero || !change.pressed) {
                                            change.consume()
                                        }
                                    }
                                } while (event.changes.any { it.pressed })
                            }
                        }
                    } else Modifier
                val shadowModifier = if (hasMovingPageEdge) {
                    Modifier.navigationGlassDropShadow(shape = { if (transitionEffects.enableCornerClip) windowShape else RectangleShape }, cacheBlurResult = true,
                        shadowRadius = 12.dp, shadowOffsetY = (-3).dp, shadowAlpha = 0.04f)
                } else Modifier

                Box(
                    modifier =
                        Modifier
                            .then(shadowModifier)
                            .then(roundedModifier)
                            .then(blockInputModifier),
                ) {
                    targetScene.content()

                    if (transitionEffects.dimAmount > 0f && myZIndex < topZIndex) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val liveCurrentKey = AnimatedSceneKey(transition.currentState)
                                        val liveTargetKey = AnimatedSceneKey(transition.targetState)
                                        val settled = liveCurrentKey == liveTargetKey
                                        alpha = if (!settled) {
                                            val physical = presentedProgress()
                                            (if (animatedSceneKey == liveCurrentKey) physical else 1f - physical) *
                                                transitionEffects.dimAmount
                                        } else {
                                            0f
                                        }
                                    }
                                    .background(Color.Black),
                        )
                    }
                }
            }
        }
    }

    // Clean-up scene book-keeping once the transition is finished
    LaunchedEffect(transition) {
        snapshotFlow {
            shouldCleanupTransitionBookkeeping(
                isRunning = transition.isRunning,
                currentKey = AnimatedSceneKey(transition.currentState),
                targetKey = AnimatedSceneKey(transition.targetState),
            )
        }
            .filter { it }
            .collect {
                val targetKey = AnimatedSceneKey(transition.targetState)
                // Creating a copy to avoid ConcurrentModificationException
                @Suppress("ListIterator")
                sceneMap.keys.toList().forEach { key ->
                    if (key != targetKey) {
                        sceneMap.remove(key)
                    }
                }
                // Creating a copy to avoid ConcurrentModificationException
                zIndices.removeIf { key, _ -> key != targetKey }
                lastSwipeEdge = NavigationEvent.EDGE_NONE
            }
    }


}

private val CancelTabGesturesOnDetach = Modifier.pointerInput(Unit) {}
private val UnplacedTab = Modifier.layout { _, _ -> layout(0, 0) {} }

@Stable
private class RetainedTabHolder<T : Any>(val scene: Scene<T>)

@Composable
private fun <T : Any> RetainedTabContent(holder: RetainedTabHolder<T>) {
    holder.scene.content()
}

private fun <T : Any> isPop(
    oldBackStack: List<T>,
    newBackStack: List<T>,
    retainedTabKeys: Set<Any>,
): Boolean {
    if (oldBackStack.isEmpty() || newBackStack.isEmpty()) return false
    // Retained tabs always composite underneath AnimatedContent's pushed detail layers.
    // Leaving a secondary destination for any retained tab (e.g. [Home, Detail] -> [Home, Library])
    // must pop the detail page off the top to the right rather than pushing the underlying tab.
    if (oldBackStack.last() !in retainedTabKeys && newBackStack.last() in retainedTabKeys) {
        return true
    }
    // entire stack replaced
    if (oldBackStack.first() != newBackStack.first()) return false
    // navigated
    if (newBackStack.size > oldBackStack.size) return false

    val divergingIndex =
        newBackStack.indices.firstOrNull { index -> newBackStack[index] != oldBackStack[index] }
    // if newBackStack never diverged from oldBackStack, then it is a clean subset of the oldStack
    // and is a pop
    return divergingIndex == null && newBackStack.size != oldBackStack.size
}

@Suppress("UNCHECKED_CAST")
private fun <T : Any> Scene<T>.contentTransform(
    key: NavMetadataKey<AnimatedContentTransitionScope<Scene<*>>.() -> ContentTransform>,
): (AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform)? {
    return metadata[key] as? AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform
}

@Suppress("UNCHECKED_CAST")
private fun <T : Any> Scene<T>.predictivePopSpec():
        (AnimatedContentTransitionScope<Scene<T>>.(@NavigationEvent.SwipeEdge Int) -> ContentTransform?)? {
    return metadata[NavDisplay.PredictivePopTransitionKey]
            as?
            AnimatedContentTransitionScope<Scene<T>>.(@NavigationEvent.SwipeEdge Int) -> ContentTransform?
}

internal data class AnimatedSceneKey(val clazz: KClass<*>, val key: Any) {
    constructor(scene: Scene<*>) : this(scene::class, scene.key)
}

internal fun <T : Any> sameSceneIdentity(a: Scene<T>, b: Scene<T>): Boolean =
    AnimatedSceneKey(a) == AnimatedSceneKey(b) &&
        a.entries.size == b.entries.size &&
        a.entries.indices.all { i -> a.entries[i].contentKey == b.entries[i].contentKey }

internal fun <T : Any> resolveSnapTarget(
    targetScene: Scene<T>,
    currentState: Scene<T>,
    targetState: Scene<T>,
    finalFraction: Float,
): Scene<T> = when {
    finalFraction == 1f && sameSceneIdentity(targetState, targetScene) -> targetState
    finalFraction == 0f && sameSceneIdentity(currentState, targetScene) -> currentState
    else -> targetScene
}

internal fun shouldStopCommittedSettle(
    commitsPop: Boolean,
    finalFraction: Float,
    position: Float,
): Boolean = commitsPop && (
    (finalFraction == 1f && position >= 1f) ||
        (finalFraction == 0f && position <= 0f)
    )

internal fun shouldCleanupTransitionBookkeeping(
    isRunning: Boolean,
    currentKey: AnimatedSceneKey,
    targetKey: AnimatedSceneKey,
): Boolean = !isRunning && currentKey == targetKey

internal data class RetainedTabVisualState(
    val active: Boolean,
    val alpha: Float,
    val translationX: Float,
    val dimAlpha: Float,
)

internal fun resolveRetainedTabVisualState(
    tabKey: Any,
    liveCurrentKey: Any,
    liveTargetKey: Any,
    retainedTabKeys: Set<Any>,
    isTabTransition: Boolean,
    tabAlpha: Float,
    presentedProgress: Float,
    parallaxOffsetPx: Float,
    layoutSign: Float,
    dimAmount: Float,
): RetainedTabVisualState {
    val liveSettled = liveCurrentKey == liveTargetKey
    val liveActive = tabKey == liveTargetKey || (!liveSettled && tabKey == liveCurrentKey)
    return when {
        !liveActive -> RetainedTabVisualState(
            active = false,
            alpha = 0f,
            translationX = 0f,
            dimAlpha = 0f,
        )
        liveSettled -> RetainedTabVisualState(
            active = true,
            alpha = 1f,
            translationX = 0f,
            dimAlpha = 0f,
        )
        isTabTransition -> RetainedTabVisualState(
            active = true,
            // Outgoing tab stays opaque underneath to avoid a second full-screen
            // FP16 offscreen layer; incoming tab fades cleanly 0 -> 1 on top.
            alpha = if (tabKey == liveTargetKey && liveCurrentKey in retainedTabKeys) tabAlpha else 1f,
            translationX = 0f,
            dimAlpha = 0f,
        )
        else -> {
            val tx = if (tabKey == liveCurrentKey) {
                -parallaxOffsetPx * presentedProgress * layoutSign
            } else {
                -parallaxOffsetPx * (1f - presentedProgress) * layoutSign
            }
            val dim = (if (tabKey == liveCurrentKey) presentedProgress else 1f - presentedProgress) * dimAmount
            RetainedTabVisualState(
                active = true,
                alpha = 1f,
                translationX = tx,
                dimAlpha = dim,
            )
        }
    }
}

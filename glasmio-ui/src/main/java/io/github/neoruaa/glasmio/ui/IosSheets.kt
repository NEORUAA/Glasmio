package io.github.neoruaa.glasmio.ui

import android.os.SystemClock

import android.graphics.Color as AndroidColor
import android.os.Build
import android.view.RoundedCorner
import io.github.neoruaa.glasmio.glass.render.SyncOverlayWindowDynamicRange
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationSource
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import android.view.WindowManager
import androidx.core.view.WindowCompat
import io.github.neoruaa.glasmio.glass.LocalControlLensBackdrop
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.conditionalLayerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCombinedBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.glass.render.drawDirectBackdrop
import io.github.neoruaa.glasmio.glass.render.drawPlainBackdrop
import com.kyant.capsule.ContinuousRoundedRectangle
import com.kyant.shapes.Capsule
import io.github.neoruaa.glasmio.core.glasmioSafeDrawing
import io.github.neoruaa.glasmio.core.IosCardGroupSpacing
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.LocalGlassAppearance
import io.github.neoruaa.glasmio.core.LocalGlasmioHorizontalSafeAreaEnabled
import io.github.neoruaa.glasmio.glass.GlasmioHeaderOverscroll
import io.github.neoruaa.glasmio.glass.LocalGlasmioHeaderOverscroll
import io.github.neoruaa.glasmio.glass.rememberGlasmioHeaderReveal
import io.github.neoruaa.glasmio.glass.LocalBlurBackdrop
import io.github.neoruaa.glasmio.glass.LocalBottomControlContact
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.LocalIosToolbarActionGroup
import io.github.neoruaa.glasmio.glass.LocalToolbarActionSeparation
import io.github.neoruaa.glasmio.glass.glassBackdropSource
import io.github.neoruaa.glasmio.glass.GlasmioProgressiveBlurExtension
import io.github.neoruaa.glasmio.glass.GlasmioTopBarBackground
import io.github.neoruaa.glasmio.glass.GlasmioTopBarEffect
import io.github.neoruaa.glasmio.glass.LocalGlasmioTopBarEffect
import io.github.neoruaa.glasmio.glass.scrollEdgeContentFade
import io.github.neoruaa.glasmio.glass.trackBackdropPosition
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
private fun resolveSheetHorizontalInsets(
    density: androidx.compose.ui.unit.Density,
    layoutDirection: LayoutDirection,
    view: android.view.View,
    windowSize: IntSize,
): WindowInsets {
    // Bottom sheets live in a separate edge-to-edge Dialog window. On some Android builds that
    // window reports zero Compose safeDrawing values, so retain the display-wide metrics fallback.
    val composeLeft = WindowInsets.glasmioSafeDrawing.getLeft(density, layoutDirection)
    val composeRight = WindowInsets.glasmioSafeDrawing.getRight(density, layoutDirection)
    val rootInsets = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) view.rootWindowInsets else null
    val platformInsets = rootInsets?.getInsetsIgnoringVisibility(
        android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout(),
    )
    val cutout = rootInsets?.displayCutout
    // Query the window manager when window geometry changes, including multi-window resize.
    val metricsInsets = remember(view, windowSize, rootInsets, LocalConfiguration.current) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.context.getSystemService(android.view.WindowManager::class.java)
                ?.currentWindowMetrics?.windowInsets
        } else null
    }
    val metricsPlatformInsets = metricsInsets?.getInsetsIgnoringVisibility(
        android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout(),
    )
    val metricsCutout = metricsInsets?.displayCutout
    val left = maxOf(
        composeLeft,
        platformInsets?.left ?: 0,
        cutout?.safeInsetLeft ?: 0,
        metricsPlatformInsets?.left ?: 0,
        metricsCutout?.safeInsetLeft ?: 0,
    )
    val right = maxOf(
        composeRight,
        platformInsets?.right ?: 0,
        cutout?.safeInsetRight ?: 0,
        metricsPlatformInsets?.right ?: 0,
        metricsCutout?.safeInsetRight ?: 0,
    )
    return WindowInsets(left = left, top = 0, right = right, bottom = 0)
}

/** Safe content spacing for a sheet with a pinned [GlasmioBottomSheet] top bar.
 * Apply the top inset to scroll-content padding, rather than the scroll viewport, so rows
 * can pass behind the pinned header. Include the bottom inset in the padding reserved for a pinned footer.
 * Without a top-bar slot the modal continues to apply these insets itself.
 */
val LocalGlasmioSheetContentPadding = staticCompositionLocalOf { PaddingValues() }

internal val SheetCardGroupArrangement: Arrangement.Vertical = Arrangement.spacedBy(IosCardGroupSpacing)

/** Stack card groups in a sheet with the standard distance between adjacent groups. */
@Composable
fun GlasmioSheetCardGroups(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier, verticalArrangement = SheetCardGroupArrangement, content = content)
}

/** Scrollable sheet card groups. Provide one group per item. */
@Composable
fun GlasmioSheetCardList(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(),
    content: LazyListScope.() -> Unit,
) {
    LazyColumn(
        modifier = modifier,
        state = state,
        contentPadding = contentPadding,
        verticalArrangement = SheetCardGroupArrangement,
        content = content,
    )
}

/** Draggable reports zero velocity for cancellation; retain its actual interaction kind. */
private class SheetDragInteractions : MutableInteractionSource {
    private val delegate = MutableInteractionSource()
    var cancelled = false
        private set
    override val interactions: Flow<Interaction> get() = delegate.interactions
    private fun track(interaction: Interaction) {
        if (interaction is DragInteraction.Start) cancelled = false
        if (interaction is DragInteraction.Cancel) cancelled = true
    }
    override suspend fun emit(interaction: Interaction) { track(interaction); delegate.emit(interaction) }
    override fun tryEmit(interaction: Interaction): Boolean { track(interaction); return delegate.tryEmit(interaction) }
}

/**
 * UIKit-style modal presentation with its own detents, scroll arbitration and window lifetime.
 * Keep the call mounted and change [visible] for an animated programmatic dismissal.
 * [fitContent] is for short action panels; medium/large sheets lay out content at the live height.
 * Text input expands a medium sheet. Closing the keyboard restores that medium detent when the
 * expansion came from the input. The content avoids the keyboard while the surface stays anchored.
 * With [topBar], content extends behind all chrome. Read [LocalGlasmioSheetContentPadding]
 * to keep initial scroll content and footer controls clear of the pinned bar and system insets.
 * [topBarBlurProgress] defaults to hidden; drive it from the content's scroll-edge progress.
 * [contentBackground] participates in the backdrop. Only progressive blur fades the foreground.
 * Set [prefersScrollingExpandsWhenScrolledToEdge] to false to scroll the body at either detent.
 * With a [topBar], direct dragging then starts in the header, including the grabber.
 * Short windows use a full-screen modal.
 */
@Composable
fun GlasmioBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    skipPartiallyExpanded: Boolean = true,
    backdrop: Backdrop = LocalBlurBackdrop.current,
    contentWindowInsets: @Composable () -> WindowInsets = { WindowInsets.statusBars.union(WindowInsets.ime) },
    sheetState: GlasmioSheetState = rememberGlasmioSheetState(skipPartiallyExpanded),
    contentNavigationBarInsets: @Composable () -> WindowInsets = { WindowInsets.navigationBars },
    visible: Boolean = true,
    fitContent: Boolean = false,
    dismissOnClickOutside: Boolean = true,
    dismissOnBackPress: Boolean = true,
    prefersScrollingExpandsWhenScrolledToEdge: Boolean = true,
    title: String = "Sheet",
    topBar: (@Composable () -> Unit)? = null,
    topBarBlurProgress: Float = 0f,
    contentBackground: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) = GlasmioBottomSheet(
    onDismissRequest = onDismissRequest,
    modifier = modifier,
    skipPartiallyExpanded = skipPartiallyExpanded,
    backdrop = backdrop,
    contentWindowInsets = contentWindowInsets,
    sheetState = sheetState,
    contentNavigationBarInsets = contentNavigationBarInsets,
    visible = visible,
    fitContent = fitContent,
    dismissOnClickOutside = dismissOnClickOutside,
    dismissOnBackPress = dismissOnBackPress,
    prefersScrollingExpandsWhenScrolledToEdge = prefersScrollingExpandsWhenScrolledToEdge,
    title = title,
    topBar = topBar,
    topBarBlurProgress = topBarBlurProgress,
    contentBackground = contentBackground,
    edgeAttachedInCompactHeight = false,
    content = content,
)

/**
 * Presents a modal sheet with explicit control over placement in short windows.
 * Set [edgeAttachedInCompactHeight] to use a bottom sheet within the horizontal safe area.
 */
@Composable
fun GlasmioBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    skipPartiallyExpanded: Boolean = true,
    backdrop: Backdrop = LocalBlurBackdrop.current,
    contentWindowInsets: @Composable () -> WindowInsets = { WindowInsets.statusBars.union(WindowInsets.ime) },
    sheetState: GlasmioSheetState = rememberGlasmioSheetState(skipPartiallyExpanded),
    contentNavigationBarInsets: @Composable () -> WindowInsets = { WindowInsets.navigationBars },
    visible: Boolean = true,
    fitContent: Boolean = false,
    dismissOnClickOutside: Boolean = true,
    dismissOnBackPress: Boolean = true,
    prefersScrollingExpandsWhenScrolledToEdge: Boolean = true,
    title: String = "Sheet",
    topBar: (@Composable () -> Unit)? = null,
    topBarBlurProgress: Float = 0f,
    contentBackground: (@Composable BoxScope.() -> Unit)? = null,
    edgeAttachedInCompactHeight: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) = GlasmioBottomSheet(
    onDismissRequest = onDismissRequest,
    modifier = modifier,
    skipPartiallyExpanded = skipPartiallyExpanded,
    backdrop = backdrop,
    contentWindowInsets = contentWindowInsets,
    sheetState = sheetState,
    contentNavigationBarInsets = contentNavigationBarInsets,
    visible = visible,
    fitContent = fitContent,
    dismissOnClickOutside = dismissOnClickOutside,
    dismissOnBackPress = dismissOnBackPress,
    prefersScrollingExpandsWhenScrolledToEdge = prefersScrollingExpandsWhenScrolledToEdge,
    title = title,
    topBar = topBar,
    topBarBlurProgress = topBarBlurProgress,
    contentBackground = contentBackground,
    edgeAttachedInCompactHeight = edgeAttachedInCompactHeight,
    windowOverlay = null,
    content = content,
)

/**
 * Places [windowOverlay] above the sheet in the same dialog, outside the sheet's measured bounds.
 * The overlay owns its input and dismissal behavior and stays mounted until the dialog closes.
 */
@Composable
fun GlasmioBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    skipPartiallyExpanded: Boolean = true,
    backdrop: Backdrop = LocalBlurBackdrop.current,
    contentWindowInsets: @Composable () -> WindowInsets = { WindowInsets.statusBars.union(WindowInsets.ime) },
    sheetState: GlasmioSheetState = rememberGlasmioSheetState(skipPartiallyExpanded),
    contentNavigationBarInsets: @Composable () -> WindowInsets = { WindowInsets.navigationBars },
    visible: Boolean = true,
    fitContent: Boolean = false,
    dismissOnClickOutside: Boolean = true,
    dismissOnBackPress: Boolean = true,
    prefersScrollingExpandsWhenScrolledToEdge: Boolean = true,
    title: String = "Sheet",
    topBar: (@Composable () -> Unit)? = null,
    topBarBlurProgress: Float = 0f,
    contentBackground: (@Composable BoxScope.() -> Unit)? = null,
    edgeAttachedInCompactHeight: Boolean = false,
    windowOverlay: (@Composable BoxScope.() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) = GlasmioBottomSheet(
    onDismissRequest = onDismissRequest,
    avoidKeyboard = true,
    modifier = modifier,
    skipPartiallyExpanded = skipPartiallyExpanded,
    backdrop = backdrop,
    contentWindowInsets = contentWindowInsets,
    sheetState = sheetState,
    contentNavigationBarInsets = contentNavigationBarInsets,
    visible = visible,
    fitContent = fitContent,
    dismissOnClickOutside = dismissOnClickOutside,
    dismissOnBackPress = dismissOnBackPress,
    prefersScrollingExpandsWhenScrolledToEdge = prefersScrollingExpandsWhenScrolledToEdge,
    title = title,
    topBar = topBar,
    topBarBlurProgress = topBarBlurProgress,
    contentBackground = contentBackground,
    edgeAttachedInCompactHeight = edgeAttachedInCompactHeight,
    windowOverlay = windowOverlay,
    content = content,
)

/**
 * Presents a modal sheet with explicit keyboard avoidance. Set [avoidKeyboard] to false to
 * allow the keyboard to cover the content. Text input still controls automatic detent changes.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GlasmioBottomSheet(
    onDismissRequest: () -> Unit,
    avoidKeyboard: Boolean,
    modifier: Modifier = Modifier,
    skipPartiallyExpanded: Boolean = true,
    backdrop: Backdrop = LocalBlurBackdrop.current,
    contentWindowInsets: @Composable () -> WindowInsets = { WindowInsets.statusBars.union(WindowInsets.ime) },
    sheetState: GlasmioSheetState = rememberGlasmioSheetState(skipPartiallyExpanded),
    contentNavigationBarInsets: @Composable () -> WindowInsets = { WindowInsets.navigationBars },
    visible: Boolean = true,
    fitContent: Boolean = false,
    dismissOnClickOutside: Boolean = true,
    dismissOnBackPress: Boolean = true,
    prefersScrollingExpandsWhenScrolledToEdge: Boolean = true,
    title: String = "Sheet",
    topBar: (@Composable () -> Unit)? = null,
    topBarBlurProgress: Float = 0f,
    contentBackground: (@Composable BoxScope.() -> Unit)? = null,
    edgeAttachedInCompactHeight: Boolean = false,
    windowOverlay: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val currentDismiss by rememberUpdatedState(onDismissRequest)
    val currentVisible by rememberUpdatedState(visible)
    var presented by remember { mutableStateOf(visible) }
    var shown by remember(sheetState) { mutableStateOf(false) }
    var dismissRequested by remember(sheetState) { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (visible) {
            if (!presented) shown = false
            presented = true
        }
    }
    LaunchedEffect(sheetState) {
        snapshotFlow {
            shown && !sheetState.isDragging && !sheetState.isAnimationRunning &&
                sheetState.currentValue == GlasmioSheetValue.Hidden &&
                sheetState.targetValue == GlasmioSheetValue.Hidden
        }.distinctUntilChanged().collect { dismissed ->
            if (dismissed && presented) {
                dismissRequested = false
                presented = false
                if (currentVisible) currentDismiss()
            }
        }
    }
    if (!presented) return
    val hostView = LocalView.current
    val closingRequested = !visible || dismissRequested
    val dismiss = { dismissRequested = true }
    Dialog(
        onDismissRequest = { if (dismissOnBackPress) dismiss() },
        properties = DialogProperties(
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val colors = LocalGlassColors.current
        val focus = LocalFocusManager.current
        LaunchedEffect(closingRequested, sheetState) {
            if (closingRequested) {
                focus.clearFocus(force = true)
                if (!shown) {
                    dismissRequested = false
                    presented = false
                    if (currentVisible) currentDismiss()
                    return@LaunchedEffect
                }
                sheetState.hide()
                if (!currentVisible && sheetState.currentValue == GlasmioSheetValue.Hidden) presented = false
                if (sheetState.targetValue != GlasmioSheetValue.Hidden) dismissRequested = false
            }
        }
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SyncOverlayWindowDynamicRange(hostView = hostView, dialogWindow = window)
        // Let a fresh gesture reach the host while the dismissal spring settles.
        val finishingDismissal by remember(sheetState) {
            derivedStateOf {
                shown && sheetState.targetValue == GlasmioSheetValue.Hidden &&
                    !sheetState.isDragging && sheetState.presentationProgress <= 0.05f
            }
        }
        if (finishingDismissal && window != null) {
            DisposableEffect(window) {
                val flags = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                val added = flags and window.attributes.flags.inv()
                window.addFlags(added)
                onDispose { window.clearFlags(added) }
            }
        }
        DisposableEffect(window, colors.isDark) {
            window?.apply {
                setWindowAnimations(0)
                setDimAmount(0f)
                @Suppress("DEPRECATION")
                run {
                    statusBarColor = AndroidColor.TRANSPARENT
                    navigationBarColor = AndroidColor.TRANSPARENT
                    navigationBarDividerColor = AndroidColor.TRANSPARENT
                    isNavigationBarContrastEnforced = false
                }
                WindowCompat.getInsetsController(this, decorView).apply {
                    isAppearanceLightStatusBars = !colors.isDark
                    isAppearanceLightNavigationBars = !colors.isDark
                }
            }
            onDispose { }
        }
        val loupeFill = rememberControlLensColorBackdrop(if (colors.isDark) Color(0xFF1C1C1E) else Color.White)
        GlasmioTextEditingWindow(backdrop, loupeFallback = loupeFill) {
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = AbsoluteAlignment.TopLeft) {
                val density = LocalDensity.current
                val heightPx = constraints.maxHeight.toFloat()
                val widthPx = constraints.maxWidth.toFloat()
                val insets = contentWindowInsets()
                val topInset = insets.getTop(density).toFloat()
                val lowerInset = if (avoidKeyboard) insets.getBottom(density).toFloat() else 0f
                val navigationInsets = contentNavigationBarInsets()
                val safeBottom = navigationInsets.getBottom(density).toFloat()
                val view = LocalView.current
                val layoutDirection = LocalLayoutDirection.current
                val hardwareInsets = resolveSheetHorizontalInsets(
                    density, layoutDirection, view, IntSize(constraints.maxWidth, constraints.maxHeight),
                )
                val hardwareLeft = hardwareInsets.getLeft(density, layoutDirection).toFloat()
                val hardwareRight = hardwareInsets.getRight(density, layoutDirection).toFloat()
                val wantsFittedDetent = fitContent && sheetState.skipPartiallyExpanded
                var measuredContentHeight by remember(widthPx, heightPx) { mutableStateOf(0) }
                val layout = IosSheetLayout.page(
                    width = widthPx,
                    height = heightPx,
                    safeTop = topInset,
                    safeLeft = hardwareLeft,
                    safeBottom = safeBottom,
                    safeRight = hardwareRight,
                    keyboardBottom = if (wantsFittedDetent) 0f else lowerInset,
                    density = density.density,
                    hasMultipleDetents = !sheetState.skipPartiallyExpanded,
                    edgeAttachedInCompactHeight = edgeAttachedInCompactHeight,
                    fitContent = wantsFittedDetent,
                )
                val fullScreen = layout.placement == IosSheetPlacement.FullScreen
                val floating = layout.placement == IosSheetPlacement.Floating
                val compactEdge = layout.placement == IosSheetPlacement.CompactEdge
                val contentSized = wantsFittedDetent && !fullScreen
                val imeSource = WindowInsets.imeAnimationSource.getBottom(density)
                val imeTarget = WindowInsets.imeAnimationTarget.getBottom(density)
                val imeCurrent = WindowInsets.ime.getBottom(density)
                val imeVisible = WindowInsets.isImeVisible
                val imeAnimating = imeSource != imeTarget
                val imeShowing = if (imeAnimating) imeTarget > 0 else imeVisible || imeTarget > 0
                val fittedKeyboardExpansion = if (contentSized && sheetState.expandFittedForKeyboard) {
                    when {
                        imeAnimating && minOf(imeSource, imeTarget) == 0 ->
                            (imeCurrent.toFloat() / maxOf(imeSource, imeTarget, 1)).coerceIn(0f, 1f)
                        imeShowing -> 1f
                        else -> 0f
                    }
                } else null
                val keyboardOverlap = layout.keyboardOverlap(lowerInset)
                val fittedKeyboardOverlap = if (contentSized) {
                    (keyboardOverlap - layout.safeBottom).coerceAtLeast(0f)
                } else 0f
                val fittedHeight = measuredContentHeight.takeIf { contentSized && it > 0 }?.toFloat()
                val restingAnchors = layout.anchors(sheetState.skipPartiallyExpanded, fittedHeight)
                val anchors = layout.anchors(
                    sheetState.skipPartiallyExpanded,
                    fittedHeight,
                    sheetState.mediumHeight?.let { with(density) { it.toPx() } },
                    fittedKeyboardOverlap = fittedKeyboardOverlap,
                    fittedKeyboardExpansion = fittedKeyboardExpansion,
                ).copy(hidden = heightPx)
                SideEffect {
                    val refreshRate = view.display?.refreshRate?.takeIf { it > 1f } ?: 60f
                    sheetState.displayFrameNanos = (1_000_000_000.0 / refreshRate).toLong()
                    sheetState.updateAnchors(anchors, density.density, topInset)
                }
                val ready = sheetState.hasAnchors && (!contentSized || measuredContentHeight > 0)
                LaunchedEffect(closingRequested, sheetState, ready) {
                    if (!closingRequested && ready && (!shown || sheetState.targetValue == GlasmioSheetValue.Hidden)) {
                        shown = true
                        sheetState.show()
                    }
                }
                LaunchedEffect(
                    sheetState, visible, shown, anchors.medium, anchors.large, sheetState.isDragging,
                    imeSource, imeTarget, imeCurrent, imeShowing,
                ) {
                    if (visible && shown && anchors.medium != null) {
                        val progress = if (imeAnimating) (imeCurrent - imeSource).toFloat() / (imeTarget - imeSource) else 1f
                        sheetState.syncKeyboardDetent(imeShowing, progress.coerceIn(0f, 1f), finished = !imeAnimating)
                    }
                }
                val scrollDetent = if (anchors.medium != null) GlasmioSheetValue.Medium else GlasmioSheetValue.Large
                val restingTop = anchors.offsetOf(scrollDetent)
                // A new window must measure its fitted content before reusing any presentation geometry.
                val dismissalLayoutTop = if (shown) sheetState.dismissalLayoutTop else null
                val controllerTop = if (shown) {
                    dismissalLayoutTop ?: sheetState.presentationDetent?.let { anchors.offsetOf(it) }
                } else null
                val canFullyExpand = !contentSized || fittedKeyboardExpansion != null || restingAnchors.large <= layout.fullTop
                val fixedLayoutTop = remember(sheetState, controllerTop, restingTop) {
                    derivedStateOf {
                        controllerTop ?: restingTop.takeIf { sheetState.rubberBandsAtRestingDetent && sheetState.offset < it }
                    }
                }
                val frame = remember(layout, sheetState, anchors, restingAnchors, fixedLayoutTop, canFullyExpand) {
                    derivedStateOf {
                        val offset = fixedLayoutTop.value ?: if (sheetState.hasAnchors) sheetState.offset else anchors.hidden
                        layout.frame(
                            offset,
                            if (contentSized) restingAnchors.large else restingTop,
                            fullHeightDetentAvailable = canFullyExpand,
                            settlingToMedium = anchors.medium != null && sheetState.settlingToMedium,
                        )
                    }
                }
                val reboundExtent = with(density) { 100.dp.toPx() }
                val contentOverscroll = remember(sheetState, scope, reboundExtent) { SheetContentOverscroll(scope, reboundExtent) }
                val parentOverscroll = LocalOverscrollFactory.current
                val allowsSheetDragging = sheetState.dragEnabled && !fullScreen
                LaunchedEffect(sheetState, allowsSheetDragging) {
                    if (!allowsSheetDragging) sheetState.cancelDrag()
                }
                val contentOverscrollFactory = remember(contentOverscroll, parentOverscroll, allowsSheetDragging) {
                    if (allowsSheetDragging) contentOverscroll.factory(parentOverscroll) else parentOverscroll
                }
                val currentLarge by rememberUpdatedState(anchors.large)
                val currentScrollDetent by rememberUpdatedState(scrollDetent)
                val currentRestingTop by rememberUpdatedState(restingTop)
                val nestedScroll = remember(sheetState, contentOverscroll, prefersScrollingExpandsWhenScrolledToEdge) {
                    object : NestedScrollConnection {
                        private var contentScrolledDuringDrag = false
                        private var sheetOwnsScrollDrag = false
                        private var startedByPull = false
                        private var lastContentRelease = Long.MIN_VALUE / 2
                        private var quickContentReentry: Boolean? = null

                        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                            if (!currentVisible || source != NestedScrollSource.UserInput || available.y == 0f) return Offset.Zero
                            if (quickContentReentry == null) {
                                quickContentReentry = SystemClock.uptimeMillis() - lastContentRelease < 400L &&
                                    !sheetState.isAnimationRunning
                            }
                            val offset = sheetState.offset
                            if (available.y > 0f) {
                                // Keep the reversal on the sheet until upward travel actually reached the list.
                                if (!sheetOwnsScrollDrag || contentScrolledDuringDrag) return Offset.Zero
                                sheetState.dragBy(available.y)
                                return Offset(0f, available.y)
                            }
                            if (contentScrolledDuringDrag && !sheetOwnsScrollDrag) return Offset.Zero
                            if ((sheetState.isDragging && sheetState.rubberBandsAtRestingDetent) ||
                                (offset > currentRestingTop && (startedByPull || !prefersScrollingExpandsWhenScrolledToEdge))
                            ) {
                                sheetState.dragBy(available.y, allowOverdrag = true, rubberBandAtRestingDetent = true)
                                sheetOwnsScrollDrag = sheetState.isDragging
                                return if (sheetState.isDragging) Offset(0f, available.y) else Offset.Zero
                            }
                            if (prefersScrollingExpandsWhenScrolledToEdge) {
                                if (offset <= currentLarge) return Offset.Zero
                                val handled = sheetState.dragBy(available.y, allowOverdrag = false)
                                if (!sheetOwnsScrollDrag && sheetState.isDragging) contentOverscroll.reset()
                                sheetOwnsScrollDrag = sheetState.isDragging
                                return Offset(0f, handled)
                            }
                            if (offset < currentRestingTop) {
                                if (sheetOwnsScrollDrag && sheetState.isDragging) {
                                    sheetOwnsScrollDrag = false
                                    scope.launch(start = CoroutineStart.UNDISPATCHED) { settleAtScrollDetent() }
                                }
                                if (sheetState.isAnimationRunning && sheetState.targetValue == currentScrollDetent) {
                                    return Offset(0f, available.y)
                                }
                            }
                            return Offset.Zero
                        }

                        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                            if (!currentVisible || source != NestedScrollSource.UserInput) return Offset.Zero
                            if (consumed.y != 0f) contentScrolledDuringDrag = true
                            // A child-owned pan keeps its own rebound. A sheet-owned pan can return
                            // from the list at its leading edge without stretching the list.
                            if (available.y > 0f && !sheetOwnsScrollDrag &&
                                (contentScrolledDuringDrag || quickContentReentry == true)
                            ) {
                                return Offset(0f, contentOverscroll.pull(available.y))
                            }
                            if (available.y == 0f) return Offset.Zero
                            if (available.y < 0f && (!prefersScrollingExpandsWhenScrolledToEdge ||
                                sheetState.offset <= currentLarge)) return Offset.Zero
                            val consumed = sheetState.dragBy(available.y, allowOverdrag = available.y > 0f)
                            if (!sheetOwnsScrollDrag && sheetState.isDragging) {
                                contentOverscroll.reset()
                                startedByPull = available.y > 0f
                            }
                            sheetOwnsScrollDrag = sheetState.isDragging
                            // The interactor owns resisted input as well as displayed travel;
                            // forwarding the difference would also stretch the child scroller.
                            return Offset(0f, if (available.y > 0f && sheetState.isDragging) available.y else consumed)
                        }

                        override suspend fun onPreFling(available: Velocity): Velocity {
                            val contentScrolled = contentScrolledDuringDrag
                            val owned = resetScrollDrag()
                            if (!owned || !sheetState.isDragging) return Velocity.Zero
                            val scrollStop = if (prefersScrollingExpandsWhenScrolledToEdge) currentLarge else currentRestingTop
                            val passesIntoContent = !sheetState.rubberBandsAtRestingDetent &&
                                sheetState.offset <= scrollStop && (available.y < 0f || contentScrolled && available.y == 0f)
                            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                finishScrollDrag(if (passesIntoContent) 0f else available.y)
                            }
                            return if (passesIntoContent) Velocity.Zero else available
                        }

                        private fun resetScrollDrag(): Boolean {
                            if (contentScrolledDuringDrag && !sheetOwnsScrollDrag) lastContentRelease = SystemClock.uptimeMillis()
                            val owned = sheetOwnsScrollDrag
                            contentScrolledDuringDrag = false
                            sheetOwnsScrollDrag = false
                            startedByPull = false
                            quickContentReentry = null
                            return owned
                        }

                        private suspend fun finishScrollDrag(velocity: Float) {
                            if (!prefersScrollingExpandsWhenScrolledToEdge && !sheetState.rubberBandsAtRestingDetent &&
                                velocity < 0f && sheetState.offset > currentRestingTop
                            ) {
                                settleAtScrollDetent()
                            } else {
                                sheetState.endDrag(velocity)
                            }
                        }

                        private suspend fun settleAtScrollDetent() {
                            sheetState.animateTo(currentScrollDetent, initialVelocity = 0f)
                            if (sheetState.isDragging) sheetState.cancelDrag()
                        }
                    }
                }
                Box(
                    Modifier.fillMaxSize()
                        .graphicsLayer { alpha = sheetState.presentationProgress }
                        .background(Color.Black.copy(alpha = if (colors.isDark) 0.48f else 0.2f))
                        .then(if (dismissOnClickOutside && !fullScreen) Modifier.clickable(
                            interactionSource = null, indication = null, onClick = dismiss,
                        ) else Modifier),
                )
                val glass = remember(sheetState) { Animatable(1f) }
                val glassFractionProvider = remember(glass) { { glass.value } }
                val largeBackground by remember(frame) {
                    derivedStateOf(structuralEqualityPolicy()) { frame.value.expansionProgress > 0.5f }
                }
                val fittedAvoidingKeyboard = fittedKeyboardOverlap > 0f || (fittedKeyboardExpansion ?: 0f) > 0f
                val fixesFittedViewport = contentSized && (fittedAvoidingKeyboard || dismissalLayoutTop != null) &&
                    fittedHeight != null
                val surfaceHeightState = remember(frame, fixesFittedViewport) {
                    derivedStateOf(structuralEqualityPolicy()) {
                        val height = if (contentSized && !fixesFittedViewport) {
                            layout.containerHeight - layout.fullTop
                        } else frame.value.naturalHeight
                        height.roundToInt().coerceAtLeast(1)
                    }
                }
                val closing = controllerTop != null && sheetState.targetValue == GlasmioSheetValue.Hidden
                val targetGlassFraction = if (largeBackground && !closing && sheetState.isVisible) 0f else 1f
                LaunchedEffect(targetGlassFraction) {
                    glass.animateTo(
                        targetGlassFraction,
                        if (controllerTop != null) IosSheetPresentationMotion else IosSheetMotion.materialSpringSpec(),
                    )
                }
                val systemInsets = view.rootWindowInsets
                val shapeState = remember(frame, systemInsets, density, layoutDirection, fullScreen, floating, compactEdge) {
                    val floatingShape = ContinuousRoundedRectangle(32.dp)
                    val compactEdgeShape = ContinuousRoundedRectangle(topStart = 38.dp, topEnd = 38.dp)
                    val minimumBottom = with(density) { 20.dp.toPx() }
                    val leftRadius = systemInsets?.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)?.radius ?: 0
                    val rightRadius = systemInsets?.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT)?.radius ?: 0
                    val isLtr = layoutDirection == LayoutDirection.Ltr
                    var cachedKey = Long.MIN_VALUE
                    var cachedShape: Shape = compactEdgeShape
                    derivedStateOf(structuralEqualityPolicy()) {
                        val geometry = frame.value
                        when {
                            fullScreen -> RectangleShape
                            geometry.capsularProgress > 0f -> {
                                val halfPx = geometry.naturalHeight.roundToInt().coerceAtLeast(0)
                                val key = -(halfPx.toLong() + 1L)
                                if (key != cachedKey) {
                                    cachedKey = key
                                    cachedShape = ContinuousRoundedRectangle(with(density) { (halfPx * 0.5f).toDp() })
                                }
                                cachedShape
                            }
                            floating -> floatingShape
                            compactEdge -> compactEdgeShape
                            else -> {
                                val leftHalfPx = (max(minimumBottom, leftRadius - geometry.sideInset) * 2f).roundToInt().coerceAtLeast(0)
                                val rightHalfPx = (max(minimumBottom, rightRadius - geometry.sideInset) * 2f).roundToInt().coerceAtLeast(0)
                                val key = (leftHalfPx.toLong() shl 32) or (rightHalfPx.toLong() and 0xFFFF_FFFFL)
                                if (key != cachedKey) {
                                    cachedKey = key
                                    cachedShape = with(density) {
                                        val left = (leftHalfPx * 0.5f).toDp()
                                        val right = (rightHalfPx * 0.5f).toDp()
                                        ContinuousRoundedRectangle(
                                            topStart = 38.dp, topEnd = 38.dp,
                                            bottomStart = if (isLtr) left else right,
                                            bottomEnd = if (isLtr) right else left,
                                        )
                                    }
                                }
                                cachedShape
                            }
                        }
                    }
                }
                val dragInteractions = remember { SheetDragInteractions() }
                val dragFromHeader = topBar != null && !prefersScrollingExpandsWhenScrolledToEdge
                val sheetDragModifier = Modifier.draggable(
                    state = rememberDraggableState { sheetState.dragBy(it) },
                    orientation = Orientation.Vertical,
                    enabled = !closingRequested && allowsSheetDragging,
                    interactionSource = dragInteractions,
                    startDragImmediately = sheetState.isAnimationRunning && !imeAnimating,
                    onDragStarted = { sheetState.beginDrag() },
                    onDragStopped = {
                        if (dragInteractions.cancelled) sheetState.cancelDrag() else sheetState.endDrag(it)
                    },
                )
                val lensHost = remember(view) { ControlLensOverlayHost(view) }
                val overlayBackdrop = if (windowOverlay != null) remember { mutableStateOf<Backdrop?>(null) } else null
                val groupedStyle = LocalGlasmioSheetGroupedListStyle.current
                val headerOverscroll = remember { GlasmioHeaderOverscroll() }
                val bounceReveal by rememberGlasmioHeaderReveal(headerOverscroll.visible)
                val headerProgress = maxOf(topBarBlurProgress, bounceReveal)
                val directBackplate = contentBackground == null && headerProgress <= 0.001f
                val contentMaterial = remember(colors.isDark, glass, groupedStyle, directBackplate) {
                    IosSheetMaterialContext(colors.isDark, 1f, groupedStyle, directBackplate, glass.asState())
                }
                CompositionLocalProvider(
                    LocalIosSheetMaterialContext provides contentMaterial,
                    LocalSheetLensHost provides lensHost,
                ) {
                GlasmioSheetSurface(
                    modifier = Modifier
                        .absoluteOffset {
                            val geometry = frame.value
                            val translation = fixedLayoutTop.value?.let { sheetState.offset - it } ?: 0f
                            IntOffset(geometry.visibleLeft.roundToInt(), (geometry.visibleTop + translation).roundToInt())
                        }
                        .width(with(density) { layout.naturalWidth.toDp() })
                        .graphicsLayer {
                            alpha = if (!sheetState.hasAnchors || contentSized && measuredContentHeight == 0) 0f else 1f
                            scaleX = frame.value.scale
                            scaleY = scaleX
                            transformOrigin = TransformOrigin(0f, 0f)
                        }
                        .then(modifier)
                        .then(if (dragFromHeader) Modifier else sheetDragModifier)
                        .then(if (allowsSheetDragging) Modifier.nestedScroll(nestedScroll) else Modifier)
                        .semantics {
                            paneTitle = title
                            stateDescription = sheetState.currentValue.name
                            dismiss { dismiss(); true }
                            if (allowsSheetDragging && sheetState.hasMediumDetent) {
                                if (sheetState.currentValue == GlasmioSheetValue.Large) {
                                    collapse { scope.launch { sheetState.partialExpand() }; true }
                                } else {
                                    expand { scope.launch { sheetState.expand() }; true }
                                }
                            }
                        },
                    backdrop = backdrop,
                    shapeProvider = { shapeState.value },
                    applyDragScale = false,
                    interactive = false,
                    glassFractionProvider = glassFractionProvider,
                    paintsTableBackground = topBar != null,
                ) {
                    val chromeBackdrop = rememberLayerBackdrop()
                    val chromeColors = LocalGlassColors.current
                    val sheetBackplate = LocalIosSheetBackdrop.current
                    val surfaceLensBackdrop = requireNotNull(LocalControlLensBackdrop.current)
                    val appearance = LocalGlassAppearance.current
                    val bodyLensBackdrop = if (topBar != null) {
                        val bodyFill = rememberControlLensColorBackdrop(chromeColors.groupedBackground)
                        rememberCombinedBackdrop(surfaceLensBackdrop, bodyFill)
                    } else surfaceLensBackdrop
                    val customBackgroundBackdrop = if (contentBackground != null) rememberLayerBackdrop() else null
                    val lensBackdrop = if (customBackgroundBackdrop != null) {
                        rememberCombinedBackdrop(bodyLensBackdrop, customBackgroundBackdrop)
                    } else bodyLensBackdrop
                    if (overlayBackdrop != null) SideEffect { overlayBackdrop.value = lensBackdrop }

                    @Composable
                    fun BoxScope.CustomBackground() {
                        if (contentBackground != null && customBackgroundBackdrop != null) {
                            Box(
                                Modifier.matchParentSize().conditionalLayerBackdrop(
                                    customBackgroundBackdrop,
                                    captureEnabled = appearance.usesBackdrop,
                                    reuseContent = true,
                                ),
                                content = contentBackground,
                            )
                        }
                    }

                    var toolbarHeight by remember(density.density) { mutableStateOf(with(density) { 54.dp.roundToPx() }) }
                    val showsGrabber = allowsSheetDragging && sheetState.showsGrabber
                    val handleHeight = when {
                        fullScreen -> with(density) { topInset.toDp() }
                        else -> 20.dp
                    }
                    val headerHeight = handleHeight + with(density) { toolbarHeight.toDp() }
                    val bottomContentInset = max(if (floating) 0f else safeBottom, keyboardOverlap)
                    val chromePadding = if (topBar != null) PaddingValues(
                        top = headerHeight,
                        bottom = with(density) { bottomContentInset.toDp() },
                    ) else PaddingValues()
                    val horizontalSafeAreaEnabled = LocalGlasmioHorizontalSafeAreaEnabled.current
                    val horizontalSafeZone = if (horizontalSafeAreaEnabled && !floating && !compactEdge) {
                        max(hardwareLeft, hardwareRight).roundToInt()
                    } else 0
                    val sheetHorizontalInsets = WindowInsets(
                        left = horizontalSafeZone, top = 0, right = horizontalSafeZone, bottom = 0,
                    )
                    val sheetVerticalInsets = (if (floating) WindowInsets(0, 0, 0, 0)
                        else navigationInsets.only(WindowInsetsSides.Vertical))
                        .union(WindowInsets(bottom = keyboardOverlap.roundToInt()))
                    @Composable
                    fun SheetGrabber() {
                        Box(Modifier.fillMaxWidth().height(handleHeight), contentAlignment = Alignment.TopCenter) {
                            Box(
                                Modifier.size(60.dp, handleHeight).then(if (visible) {
                                    Modifier.clickable(
                                        interactionSource = null,
                                        indication = null,
                                        role = Role.Button,
                                        onClickLabel = when {
                                            imeShowing -> "Hide keyboard"
                                            !sheetState.hasMediumDetent -> "Dismiss sheet"
                                            sheetState.targetValue == GlasmioSheetValue.Large -> "Collapse sheet"
                                            else -> "Expand sheet"
                                        },
                                    ) {
                                        when {
                                            imeShowing -> focus.clearFocus()
                                            !sheetState.hasMediumDetent -> dismiss()
                                            else -> scope.launch {
                                                if (sheetState.targetValue == GlasmioSheetValue.Large) sheetState.partialExpand()
                                                else sheetState.expand()
                                            }
                                        }
                                    }.semantics { contentDescription = "Sheet grabber" }
                                } else Modifier),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                Box(Modifier.padding(top = 6.dp).size(60.dp, 4.dp)
                                    .background(colors.tertiaryContent.copy(alpha = 0.55f), Capsule()))
                            }
                        }
                    }

                    @Composable
                    fun ColumnScope.SheetContent() {
                        CompositionLocalProvider(
                            LocalGlasmioSheetContentPadding provides chromePadding,
                            LocalOverscrollFactory provides contentOverscrollFactory,
                            LocalGlasmioHeaderOverscroll provides headerOverscroll.takeIf { topBar != null },
                            LocalControlLensBackdrop provides lensBackdrop,
                        ) { content() }
                    }
                    Layout(
                        content = {
                            if (topBar == null) {
                                Box(Modifier.fillMaxWidth(), propagateMinConstraints = true) {
                                    CustomBackground()
                                    Column(Modifier.fillMaxWidth().windowInsetsPadding(sheetVerticalInsets)) {
                                        if (showsGrabber) SheetGrabber()
                                        else Box(Modifier.height(handleHeight))
                                        SheetBodyColumn(Modifier.fillMaxWidth().windowInsetsPadding(sheetHorizontalInsets)) {
                                            SheetContent()
                                        }
                                    }
                                }
                            } else {
                                val fadeContent = LocalGlasmioTopBarEffect.current == GlasmioTopBarEffect.ProgressiveBlur
                                // A fitted sheet keeps the same minimum height when its overlay changes or hides.
                                val minHeight = headerHeight + if (appearance.usesBackdrop) GlasmioProgressiveBlurExtension else 0.dp
                                Box(Modifier.fillMaxWidth().heightIn(min = minHeight)) {
                                    Box(
                                        (if (contentSized) Modifier.fillMaxWidth() else Modifier.fillMaxSize())
                                            .conditionalLayerBackdrop(
                                                chromeBackdrop,
                                                captureEnabled = appearance.usesBackdrop,
                                                maxCaptureHeight = headerHeight + 48.dp,
                                                reuseContent = true,
                                            )
                                            .trackBackdropPosition(chromeBackdrop),
                                    ) {
                                        Box(
                                            Modifier.matchParentSize()
                                                .then(if (sheetBackplate != null && chromeColors.groupedBackground.alpha < 1f) Modifier.drawDirectBackdrop(
                                                    sheetBackplate,
                                                ) else Modifier)
                                                .background(chromeColors.groupedBackground),
                                        ) { CustomBackground() }
                                        SheetBodyColumn(
                                            (if (contentSized) Modifier.fillMaxWidth() else Modifier.fillMaxSize())
                                                .windowInsetsPadding(sheetHorizontalInsets)
                                                .then(if (fadeContent) {
                                                    Modifier.scrollEdgeContentFade(headerProgress, headerHeight, headerTop = handleHeight)
                                                } else Modifier),
                                        ) {
                                            SheetContent()
                                        }
                                    }
                                    // Record the body only: the bar and grabber must never sample themselves.
                                    if (headerProgress > 0.001f) {
                                        GlasmioTopBarBackground(
                                            backdrop = chromeBackdrop,
                                            modifier = Modifier.fillMaxWidth(),
                                            active = true,
                                            progress = { headerProgress },
                                            headerHeight = headerHeight,
                                            headerTop = handleHeight,
                                            backgroundColor = chromeColors.groupedBackground,
                                        )
                                    }
                                    Box(
                                        Modifier.fillMaxWidth().then(if (dragFromHeader) sheetDragModifier else Modifier),
                                    ) {
                                        Box(
                                            Modifier.fillMaxWidth()
                                                .padding(top = handleHeight)
                                                .onSizeChanged { toolbarHeight = it.height },
                                        ) {
                                            CompositionLocalProvider(
                                                LocalGlassBackdrop provides chromeBackdrop,
                                                LocalControlLensBackdrop provides lensBackdrop,
                                            ) {
                                                topBar()
                                            }
                                        }
                                        if (showsGrabber) SheetGrabber()
                                    }
                                }
                            }
                        },
                    ) { measurables, constraints ->
                        val height = surfaceHeightState.value
                        val child = measurables.single().measure(Constraints(
                            minWidth = constraints.maxWidth,
                            maxWidth = constraints.maxWidth,
                            minHeight = if (contentSized && !fixesFittedViewport) 0 else height,
                            maxHeight = height,
                        ))
                        if (contentSized && dismissalLayoutTop == null &&
                            (!fittedAvoidingKeyboard || measuredContentHeight == 0)
                        ) {
                            val heightWithoutKeyboard = (child.height - fittedKeyboardOverlap.roundToInt()).coerceAtLeast(1)
                            if (measuredContentHeight != heightWithoutKeyboard) measuredContentHeight = heightWithoutKeyboard
                        }
                        layout(child.width, child.height) { child.place(0, 0) }
                    }
                }
                if (windowOverlay != null) {
                    val lensBackdrop = overlayBackdrop?.value ?: loupeFill
                    CompositionLocalProvider(
                        LocalControlLensBackdrop provides lensBackdrop,
                        LocalBottomControlContact provides null,
                        LocalIosToolbarActionGroup provides null,
                        LocalToolbarActionSeparation provides null,
                    ) {
                        Box(Modifier.matchParentSize(), content = windowOverlay)
                    }
                }
                with(lensHost) { Render() }
                }
            }
        }
    }
}

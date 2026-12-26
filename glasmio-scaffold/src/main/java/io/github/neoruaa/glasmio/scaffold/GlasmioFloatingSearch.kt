package io.github.neoruaa.glasmio.scaffold

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationSource
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.zIndex
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCombinedBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.core.LocalGlassAppearance
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.LocalGlassDimensions
import io.github.neoruaa.glasmio.glass.GlassSurfaceStyle
import io.github.neoruaa.glasmio.glass.BottomNavigationContact
import io.github.neoruaa.glasmio.glass.LocalBottomControlContact
import io.github.neoruaa.glasmio.glass.LocalBottomControlContactMemberActive
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.trackBackdropPosition
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.ui.CompactBottomControlIconSize
import io.github.neoruaa.glasmio.ui.CompactBottomControlSize
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioNavigationBar
import io.github.neoruaa.glasmio.ui.GlasmioNavigationIcon
import io.github.neoruaa.glasmio.ui.GlasmioNavigationBarStyle
import io.github.neoruaa.glasmio.ui.GlasmioTabItem
import io.github.neoruaa.glasmio.ui.GlasmioBadgedBox
import io.github.neoruaa.glasmio.ui.GlasmioBarButtonItemBadge
import io.github.neoruaa.glasmio.ui.glasmioBadgeSemantics
import io.github.neoruaa.glasmio.ui.GlasmioSearchToolbar
import io.github.neoruaa.glasmio.ui.LocalGlasmioFloatingSearchToolbar
import io.github.neoruaa.glasmio.ui.NavigationBarSurfaceHeight
import kotlin.math.roundToInt

/**
 * Coordinates a caller-owned search route, results overlay and floating input toolbar.
 * [content] stays composed, so an empty query reveals the host's search landing page.
 * Apply the [results] padding once, for example as a lazy list's content padding.
 *
 * Route changes and the entry-focus flag remain owned by the host. By default its navigation
 * dispatcher handles Back; [handleBack] opts into dismissal only while the IME is absent.
 * Leaving an active search clears its input and restores the window's soft-input policy.
 * [sourceBoundsInWindow] optionally supplies the measured collapsed endpoint in window pixels.
 * [glassFusion] lets the bottom search field and its close button share a contact surface.
 */
@Composable
fun GlasmioFloatingSearch(
    active: Boolean,
    query: TextFieldValue,
    onQueryChange: (TextFieldValue) -> Unit,
    onSearch: (String) -> Unit,
    onDismiss: () -> Unit,
    placeholder: String,
    cancelLabel: String,
    modifier: Modifier = Modifier,
    autoFocus: Boolean = true,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    extraBottomSpacing: Dp = 0.dp,
    resultsBottomSpacing: Dp = LocalGlassDimensions.current.iconButtonSize + 8.dp,
    handleBack: Boolean = false,
    transition: GlasmioSearchTransition? = null,
    sourceBoundsInWindow: Rect? = null,
    results: @Composable BoxScope.(PaddingValues) -> Unit = {},
    glassFusion: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val density = LocalDensity.current
    val topTabs = LocalGlasmioNavigationLayout.current == GlasmioNavigationLayout.TopTabs
    val searchHeight = LocalGlassDimensions.current.iconButtonSize
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val view = LocalView.current
    val window = remember(view) {
        (view.parent as? DialogWindowProvider)?.window ?: view.context.findActivity()?.window
    }
    val currentQuery by rememberUpdatedState(query)
    val currentOnQueryChange by rememberUpdatedState(onQueryChange)
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val currentOnSearch by rememberUpdatedState(onSearch)
    val clearInput = remember(focusManager, keyboard) {
        {
            focusManager.clearFocus()
            keyboard?.hide()
            if (currentQuery != TextFieldValue()) currentOnQueryChange(TextFieldValue())
        }
    }
    val dismiss = remember(clearInput) {
        {
            clearInput()
            currentOnDismiss()
        }
    }
    DisposableEffect(active, window, clearInput) {
        val previousMode = window?.attributes?.softInputMode
        if (active && previousMode != null) {
            window?.setSoftInputMode(
                (previousMode and WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST.inv()) or
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING,
            )
        }
        onDispose {
            if (active) {
                clearInput()
                if (previousMode != null) window?.setSoftInputMode(previousMode)
            }
        }
    }

    val navigationInsets = WindowInsets.navigationBars
    val imeInsets = WindowInsets.ime
    val topInsets = WindowInsets.systemBars.only(WindowInsetsSides.Top)
    val baseBottomInsets = WindowInsets.glasmioBottomControlInsets
    val bottomControlInsets = remember(baseBottomInsets, extraBottomSpacing) {
        baseBottomInsets.add(WindowInsets(bottom = extraBottomSpacing))
    }
    val searchBottomInsets = remember(imeInsets, bottomControlInsets, extraBottomSpacing) {
        bottomControlInsets.union(
            imeInsets.add(WindowInsets(bottom = 8.dp + extraBottomSpacing)),
        ).only(WindowInsetsSides.Bottom)
    }
    val horizontalInsets = glasmioPageHorizontalInsets()
    val toolbarPadding = remember(searchBottomInsets, topInsets, density, topTabs) {
        if (topTabs) topInsets
            .add(WindowInsets(top = GlasmioAdaptiveNavigationDefaults.SearchTopPadding))
            .asPaddingValues(density)
        else searchBottomInsets.asPaddingValues(density)
    }
    val resultsHeaderInset = if (topTabs) topInsets.asPaddingValues(density).calculateTopPadding() +
        GlasmioAdaptiveNavigationDefaults.TopBarHeight else 0.dp
    val resultsPadding = remember(topInsets, searchBottomInsets, resultsBottomSpacing, navigationInsets, imeInsets, horizontalInsets, density, topTabs, searchHeight) {
        if (topTabs) horizontalInsets.add(navigationInsets.union(imeInsets).only(WindowInsetsSides.Bottom))
            .add(WindowInsets(top = GlasmioAdaptiveNavigationDefaults.SearchTopPadding + searchHeight + 8.dp - GlasmioAdaptiveNavigationDefaults.TopBarHeight))
            .asPaddingValues(density)
        else topInsets.add(searchBottomInsets).add(horizontalInsets)
            .add(WindowInsets(bottom = resultsBottomSpacing))
            .asPaddingValues(density)
    }
    // Only the IME's visibility boundary affects Back routing; animated inset values are
    // otherwise read by padding during measurement, without recomposing the search body.
    val imeVisible by remember(imeInsets, density) {
        derivedStateOf { imeInsets.getBottom(density) > 0 }
    }
    BackHandler(enabled = active && handleBack && !imeVisible, onBack = dismiss)

    val resultsBackdrop = rememberLayerBackdrop()
    val toolbarBackdrop = rememberCombinedBackdrop(backdrop, resultsBackdrop)
    val usesBackdrop = LocalGlassAppearance.current.usesBackdrop
    val morph = transition ?: rememberGlasmioSearchTransition(active)
    var openingSourceBounds by remember { mutableStateOf(sourceBoundsInWindow) }
    val currentSourceBounds by rememberUpdatedState(sourceBoundsInWindow)
    LaunchedEffect(active, topTabs) {
        if (active) {
            withFrameNanos { }
            openingSourceBounds = currentSourceBounds
        }
    }
    LaunchedEffect(sourceBoundsInWindow) {
        if (active && openingSourceBounds == null) openingSourceBounds = sourceBoundsInWindow
    }
    Box(modifier.fillMaxSize()) {
        Box(Modifier.matchParentSize().then(
            if (active && query.text.isNotEmpty()) Modifier.clearAndSetSemantics {} else Modifier,
        )) { content() }
        // Record the fading results alone. The toolbar remains a sibling and can never
        // feed its own glass pixels back into the sampled source.
        Box(
            Modifier.matchParentSize().glasmioAdaptiveContent().padding(top = resultsHeaderInset).then(
                if (usesBackdrop) Modifier.layerBackdrop(resultsBackdrop).trackBackdropPosition(resultsBackdrop)
                else Modifier,
            ),
        ) {
            AnimatedVisibility(visible = active, enter = fadeIn(), exit = fadeOut()) {
                Box(
                    Modifier.fillMaxSize().background(
                        if (query.text.isEmpty()) Color.Transparent else MaterialTheme.colorScheme.background,
                    ),
                ) {
                    if (query.text.isNotEmpty()) results(resultsPadding)
                }
            }
        }
        SearchBarLayer(
            active = active,
            progress = morph.progressState,
            controlHeight = searchHeight,
            toolbarPadding = toolbarPadding,
            backdrop = toolbarBackdrop,
            query = query,
            onQueryChange = onQueryChange,
            onSearch = {
                focusManager.clearFocus()
                keyboard?.hide()
                currentOnSearch(it)
            },
            onCancel = dismiss,
            cancelLabel = cancelLabel,
            placeholder = placeholder,
            autoFocus = active && autoFocus,
            sourceBoundsInWindow = openingSourceBounds,
            topAligned = topTabs,
            glassFusion = glassFusion && !topTabs,
        )
    }
}

/**
 * Grows the search capsule leftwards from the trailing search button. The navigation bar and
 * this capsule share [GlasmioSearchTransition], so both sides of the swap follow one spring.
 */
@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun BoxScope.SearchBarLayer(
    active: Boolean,
    progress: State<Float>,
    controlHeight: Dp,
    toolbarPadding: PaddingValues,
    backdrop: Backdrop,
    query: TextFieldValue,
    onQueryChange: (TextFieldValue) -> Unit,
    onSearch: (String) -> Unit,
    onCancel: () -> Unit,
    cancelLabel: String,
    placeholder: String,
    autoFocus: Boolean,
    sourceBoundsInWindow: Rect?,
    topAligned: Boolean,
    glassFusion: Boolean,
) {
    val isCollapsed by remember(progress) { derivedStateOf { progress.value <= 0f } }
    if (!active && isCollapsed) {
        return
    }
    val direction = LocalLayoutDirection.current
    val sidePadding = if (!topAligned) {
        val ime = WindowInsets.ime
        val imeSource = WindowInsets.imeAnimationSource
        val imeTarget = WindowInsets.imeAnimationTarget
        val insets = if (usesHorizontalNavigationBar()) {
            Modifier.padding(glasmioHorizontalContentPadding())
        } else {
            Modifier.windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal))
        }
        insets.layout { measurable, constraints ->
            // Track the same inset frames as the toolbar's bottom padding.
            val margin = floatingSearchSideMargin(
                ime.getBottom(this), imeSource.getBottom(this), imeTarget.getBottom(this),
            ).roundToPx().coerceAtMost(constraints.maxWidth / 2)
            val child = measurable.measure(constraints.offset(horizontal = -2 * margin))
            layout(child.width + 2 * margin, child.height) { child.place(margin, 0) }
        }
    } else Modifier.padding(glasmioHorizontalContentPadding(PaddingValues(horizontal = 8.dp)))
    val dimensions = LocalGlassDimensions.current
    val toolbarDimensions = remember(dimensions, controlHeight) { dimensions.copy(iconButtonSize = controlHeight) }
    var toolbarOriginInWindow by remember { mutableStateOf<Offset?>(null) }
    val source = sourceBoundsInWindow?.takeIf {
        it.width > 0f && it.height > 0f &&
            it.left.isFinite() && it.top.isFinite() && it.right.isFinite() && it.bottom.isFinite()
    }
    Box(
        modifier = Modifier
            .align(if (topAligned) Alignment.TopCenter else Alignment.BottomCenter)
            .fillMaxWidth()
            .then(sidePadding)
            .padding(toolbarPadding),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .onGloballyPositioned { toolbarOriginInWindow = it.positionInWindow() }
                .graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }
                .layout { measurable, constraints ->
                    val targetHeight = controlHeight.roundToPx()
                    val maxWidth = constraints.maxWidth
                    val startWidth = source?.width ?: targetHeight.toFloat()
                    val startHeight = source?.height ?: targetHeight.toFloat()
                    val fraction = progress.value.coerceIn(0f, 1f)
                    val width = (startWidth + (maxWidth - startWidth) * fraction)
                        .roundToInt().coerceIn(1, maxWidth.coerceAtLeast(1))
                    val height = (startHeight + (targetHeight - startHeight) * fraction).roundToInt().coerceAtLeast(1)
                    val envelopeHeight = maxOf(targetHeight, startHeight.roundToInt())
                    val origin = toolbarOriginInWindow
                    val startX = if (source != null && origin != null) source.left - origin.x
                    else if (direction == LayoutDirection.Ltr) maxWidth - startWidth else 0f
                    val startBottom = if (source != null && origin != null) source.bottom - origin.y
                    else envelopeHeight.toFloat()
                    val x = (startX * (1f - fraction)).roundToInt()
                    val bottom = (startBottom + (envelopeHeight - startBottom) * fraction).roundToInt()
                    val placeable = measurable.measure(Constraints.fixed(width, height))
                    layout(maxWidth, envelopeHeight) { placeable.place(x, bottom - height) }
                },
        ) {
            CompositionLocalProvider(
                LocalGlassBackdrop provides backdrop,
                LocalGlassDimensions provides toolbarDimensions,
                LocalGlasmioFloatingSearchToolbar provides !topAligned,
            ) {
                GlasmioSearchToolbar(
                    query = query,
                    onQueryChange = onQueryChange,
                    onSearch = onSearch,
                    onCancel = onCancel,
                    cancelLabel = cancelLabel,
                    placeholder = placeholder,
                    autoFocus = autoFocus,
                    morphProgress = progress.value,
                    modifier = Modifier.fillMaxSize(),
                    glassFusion = glassFusion,
                )
            }
        }
    }
}

internal fun floatingSearchSideMargin(imeBottom: Int, sourceBottom: Int, targetBottom: Int): Dp {
    val resting = GlasmioAdaptiveNavigationDefaults.PortraitLayoutSideMargin
    val keyboard = 8.dp
    if (imeBottom <= 0) return resting
    if (minOf(sourceBottom, targetBottom) > 0) return keyboard
    val fullHeight = maxOf(sourceBottom, targetBottom, 1)
    val fraction = (imeBottom.toFloat() / fullHeight).coerceAtMost(1f)
    return resting + (keyboard - resting) * fraction
}

/**
 * A navigation item can share the main capsule or occupy its own trailing capsule.
 * Selection and actions keep the same keys in both presentations. The host owns routes,
 * search state and outer window insets; [onItemBoundsChanged] reports actual window pixels.
 */
@Composable
fun <T> GlasmioNavigationBarWithTrailingItem(
    items: List<GlasmioTabItem<T>>,
    trailingItem: GlasmioTabItem<T>,
    selectedKey: T,
    onSelected: (T) -> Unit,
    onExpand: () -> Unit,
    compactProgress: State<Float>,
    modifier: Modifier = Modifier,
    detachTrailingItem: Boolean = true,
    compactSize: Dp = CompactBottomControlSize,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    onItemBoundsChanged: ((T, Rect) -> Unit)? = null,
) = GlasmioNavigationBarWithTrailingItem(
    items, trailingItem, selectedKey, onSelected, onReselect = null, onExpand, compactProgress,
    modifier, detachTrailingItem, compactSize, backdrop, onItemBoundsChanged,
)

/** [onReselect] observes a tap on the already selected navigation tab. */
@Composable
fun <T> GlasmioNavigationBarWithTrailingItem(
    items: List<GlasmioTabItem<T>>,
    trailingItem: GlasmioTabItem<T>,
    selectedKey: T,
    onSelected: (T) -> Unit,
    onReselect: ((T) -> Unit)?,
    onExpand: () -> Unit,
    compactProgress: State<Float>,
    modifier: Modifier = Modifier,
    detachTrailingItem: Boolean = true,
    compactSize: Dp = CompactBottomControlSize,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    onItemBoundsChanged: ((T, Rect) -> Unit)? = null,
) = GlasmioNavigationBarWithTrailingItem(
    items, trailingItem, selectedKey, onSelected, onExpand, compactProgress, GlasmioNavigationBarStyle.Portrait,
    onReselect, modifier, detachTrailingItem, compactSize, backdrop, onItemBoundsChanged,
)

/**
 * The horizontal layout centers joined items and places detached controls at the host's start and end.
 * Detached horizontal controls reserve [horizontalAccessorySpace] between their surfaces when possible.
 * When [equalHorizontalTabs] is true in [GlasmioNavigationBarStyle.Horizontal], main tabs share the
 * available width equally instead of sizing to their natural label widths.
 */
@Composable
fun <T> GlasmioNavigationBarWithTrailingItem(
    items: List<GlasmioTabItem<T>>,
    trailingItem: GlasmioTabItem<T>,
    selectedKey: T,
    onSelected: (T) -> Unit,
    onExpand: () -> Unit,
    compactProgress: State<Float>,
    style: GlasmioNavigationBarStyle,
    onReselect: ((T) -> Unit)? = null,
    modifier: Modifier = Modifier,
    detachTrailingItem: Boolean = true,
    compactSize: Dp = CompactBottomControlSize,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    onItemBoundsChanged: ((T, Rect) -> Unit)? = null,
    horizontalAccessorySpace: Dp = 0.dp,
    onExpandedMainWidthChanged: ((Int) -> Unit)? = null,
    equalHorizontalTabs: Boolean = false,
) = GlasmioNavigationBarWithTrailingItem(
    items, trailingItem, selectedKey, onSelected, onExpand, compactProgress, style, onReselect,
    modifier, detachTrailingItem, compactSize, backdrop, onItemBoundsChanged,
    horizontalAccessorySpace, onExpandedMainWidthChanged, equalHorizontalTabs, iconOverrides = emptyMap(),
)

/**
 * Renders [iconOverrides] by key for both main tabs and the trailing item, joined or detached.
 * [style] defaults to [GlasmioNavigationBarStyle.Portrait].
 */
@Composable
fun <T> GlasmioNavigationBarWithTrailingItem(
    items: List<GlasmioTabItem<T>>,
    trailingItem: GlasmioTabItem<T>,
    selectedKey: T,
    onSelected: (T) -> Unit,
    onExpand: () -> Unit,
    compactProgress: State<Float>,
    style: GlasmioNavigationBarStyle = GlasmioNavigationBarStyle.Portrait,
    onReselect: ((T) -> Unit)? = null,
    modifier: Modifier = Modifier,
    detachTrailingItem: Boolean = true,
    compactSize: Dp = CompactBottomControlSize,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    onItemBoundsChanged: ((T, Rect) -> Unit)? = null,
    horizontalAccessorySpace: Dp = 0.dp,
    onExpandedMainWidthChanged: ((Int) -> Unit)? = null,
    equalHorizontalTabs: Boolean = false,
    iconOverrides: Map<T, GlasmioNavigationIcon>,
) {
    require(items.isNotEmpty()) { "At least one main navigation item is required." }
    require(items.none { it.key == trailingItem.key }) { "The trailing item key must be unique." }
    val mainItems = remember(items, trailingItem, detachTrailingItem) {
        if (detachTrailingItem) items else items + trailingItem
    }
    val trailingIcon = iconOverrides[trailingItem.key]
    val isHorizontal = style == GlasmioNavigationBarStyle.Horizontal
    val surfaceHeight = style.surfaceHeight
    val auxiliaryActive = remember(compactProgress, detachTrailingItem) {
        derivedStateOf { detachTrailingItem || compactProgress.value > 0f }
    }
    val auxiliaryContactActive = remember(auxiliaryActive) { { auxiliaryActive.value } }
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    var hostOrigin by remember { mutableStateOf(Offset.Zero) }
    var sourceIconBounds by remember(style, isLtr) { mutableStateOf<Rect?>(null) }
    val sourceIconCenter = remember(style, isLtr) { derivedStateOf { sourceIconBounds?.center?.minus(hostOrigin) } }
    BottomNavigationContact(
        backdrop = backdrop,
        modifier = modifier,
        mergedProgress = if (detachTrailingItem) null else compactProgress,
    ) {
        // UIKit retains the auxiliary identity in both targets. The expanded merged
        // target contributes only its main-row item; its auxiliary is an unplaced dummy.
        Layout(
            modifier = Modifier.weight(1f).onGloballyPositioned { hostOrigin = it.positionInWindow() },
            content = {
                GlasmioNavigationBar(
                    items = mainItems,
                    selectedKey = selectedKey,
                    onSelected = onSelected,
                    onReselect = onReselect,
                    onExpand = onExpand,
                    compactProgress = compactProgress,
                    style = style,
                    equalHorizontalTabs = equalHorizontalTabs,
                    iconOverrides = iconOverrides,
                    compactSize = compactSize,
                    backdrop = backdrop,
                    modifier = Modifier.zIndex(1f),
                    compactItem = if (!detachTrailingItem && selectedKey == trailingItem.key) items.first() else null,
                    onItemBoundsChanged = { key, bounds ->
                        if (key != trailingItem.key || detachTrailingItem || compactProgress.value <= 0f) {
                            onItemBoundsChanged?.invoke(key, bounds)
                        }
                    },
                    onItemIconBoundsChanged = { key, bounds ->
                        if (key == trailingItem.key && compactProgress.value <= 0f) sourceIconBounds = bounds
                    },
                )
                CompositionLocalProvider(LocalBottomControlContactMemberActive provides auxiliaryContactActive) {
                    val iconMovement = Modifier.graphicsLayer {
                        if (!detachTrailingItem) {
                            translationY = ((sourceIconCenter.value?.y ?: size.height / 2f) -
                                surfaceHeight.toPx() / 2f) * (1f - compactProgress.value)
                        }
                    }
                    FloatingNavigationControl(
                        compactProgress = compactProgress,
                        onClick = { onSelected(trailingItem.key) },
                        backdrop = backdrop,
                        compactSize = compactSize,
                        surfaceHeight = surfaceHeight,
                        modifier = Modifier.zIndex(2f).graphicsLayer {
                            alpha = if (detachTrailingItem) 1f else compactProgress.value.coerceIn(0f, 1f)
                        },
                        itemSelected = trailingItem.key == selectedKey,
                        itemActive = auxiliaryActive.value,
                        itemContentDescription = trailingItem.contentDescription,
                        itemBadge = trailingItem.badge,
                        onBoundsChanged = { bounds -> onItemBoundsChanged?.invoke(trailingItem.key, bounds) },
                    ) {
                        GlasmioBadgedBox(
                            trailingItem.badge,
                            modifier = iconMovement,
                            announceBadge = false,
                        ) {
                            val iconTint = LocalGlassColors.current.let {
                                if (trailingItem.key == selectedKey) it.accent else it.content
                            }
                            if (trailingIcon != null) {
                                trailingIcon(Modifier, style.iconSize, iconTint)
                            } else {
                                SfIcon(
                                    trailingItem.symbol,
                                    contentDescription = trailingItem.contentDescription,
                                    tint = iconTint,
                                    size = style.iconSize,
                                    fontSize = if (isHorizontal) TextUnit.Unspecified else 16.sp,
                                    weight = if (isHorizontal) null else FontWeight.Medium,
                                    fontFeatureSettings = "'ss16' 1",
                                    fitGlyphToBounds = isHorizontal,
                                )
                            }
                        }
                    }
                }
            },
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val height = surfaceHeight.roundToPx()
            val auxiliaryWidth = height
            val gap = 8.dp.roundToPx()
            val availableMainWidth = when {
                !detachTrailingItem -> width
                isHorizontal && horizontalAccessorySpace > 0.dp -> {
                    val available = (width - auxiliaryWidth - gap).coerceAtLeast(1)
                    (width - auxiliaryWidth - horizontalAccessorySpace.roundToPx())
                        .coerceIn(compactSize.roundToPx().coerceIn(1, available), available)
                }
                else -> (width - auxiliaryWidth - gap).coerceAtLeast(1)
            }
            val mainConstraints = if (isHorizontal) {
                Constraints(maxWidth = availableMainWidth, minHeight = height, maxHeight = height)
            } else Constraints.fixed(availableMainWidth, height)
            val main = measurables[0].measure(mainConstraints)
            onExpandedMainWidthChanged?.invoke(main.width)
            val auxiliary = measurables[1].measure(Constraints.fixed(auxiliaryWidth, height))
            layout(width, height) {
                val progress = if (detachTrailingItem) 0f else compactProgress.value.coerceIn(0f, 1f)
                val leadingX = if (isLtr) 0 else width - main.width
                val joinedX = (width - main.width) / 2
                val mainX = if (isHorizontal && !detachTrailingItem) {
                    (joinedX + (leadingX - joinedX) * progress).roundToInt()
                } else leadingX
                main.place(mainX, 0)
                // An alpha-zero selectable would still intercept input. Keep the node
                // alive, but do not place the merged expanded dummy in the hit tree.
                val targetX = if (isLtr) width - auxiliaryWidth else 0
                if (detachTrailingItem) {
                    auxiliary.place(targetX, 0)
                } else if (progress > 0f) {
                    val iconFraction = (if (isLtr) mainItems.lastIndex + .5f else .5f) / mainItems.size
                    val center = sourceIconCenter.value?.x ?: joinedX + main.width * iconFraction
                    val sourceX = center - auxiliaryWidth / 2f
                    auxiliary.place((sourceX + (targetX - sourceX) * progress).roundToInt(), 0)
                }
            }
        }
    }
}

/** The navigation's adjacent search control, sharing the caller's compact progress. */
@Composable
fun GlasmioFloatingSearchButton(
    compactProgress: State<Float>,
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalGlassBackdrop.current,
) {
    FloatingNavigationControl(compactProgress, onClick, modifier, backdrop) {
        SfIcon(
            SfSymbol.Search,
            contentDescription = contentDescription,
            tint = LocalGlassColors.current.content,
            size = CompactBottomControlIconSize,
            fontSize = 16.sp,
            weight = FontWeight.Medium,
            fontFeatureSettings = "'ss16' 1",
            fitGlyphToBounds = false,
        )
    }
}

@Composable
private fun FloatingNavigationControl(
    compactProgress: State<Float>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop,
    compactSize: Dp = CompactBottomControlSize,
    surfaceHeight: Dp = NavigationBarSurfaceHeight,
    itemSelected: Boolean? = null,
    itemActive: Boolean = true,
    itemContentDescription: String? = null,
    itemBadge: GlasmioBarButtonItemBadge? = null,
    onBoundsChanged: ((Rect) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val contact = LocalBottomControlContact.current
    Box(
        modifier.size(surfaceHeight)
            .then(contact?.takeIf { it.capturesLensSource.value }?.neighborRecordingModifier ?: Modifier)
            .glasmioBadgeSemantics(itemBadge.takeIf { itemActive })
            .then(if (!itemActive) Modifier.clearAndSetSemantics {} else if (itemSelected != null) Modifier.clearAndSetSemantics {
                role = Role.Tab
                selected = itemSelected
                itemContentDescription?.let { contentDescription = it }
                onClick { onClick(); true }
            } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        GlasmioIconButton(
            onClick = onClick,
            enabled = itemActive,
            backdrop = backdrop,
            style = GlassSurfaceStyle.Navigation,
            nativeNavigationFlex = true,
            modifier = Modifier.layout { measurable, constraints ->
                val side = surfaceHeight - (surfaceHeight - compactSize) * compactProgress.value
                val pixels = if (side.isSpecified) side.roundToPx().coerceAtLeast(0) else Constraints.Infinity
                val childConstraints = if (pixels == Constraints.Infinity) constraints else Constraints.fixed(
                    constraints.constrainWidth(pixels), constraints.constrainHeight(pixels),
                )
                val child = measurable.measure(childConstraints)
                layout(child.width, child.height) { child.placeRelative(0, 0) }
            }
                .onGloballyPositioned { coordinates ->
                    if (itemActive) onBoundsChanged?.invoke(coordinates.boundsInWindow())
                },
            morphProgress = compactProgress,
            morphCaptureWidth = surfaceHeight,
        ) {
            content()
        }
    }
}

private fun Context.findActivity(): Activity? {
    var context = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        val base = context.baseContext
        if (base === context) return null
        context = base
    }
    return context as? Activity
}

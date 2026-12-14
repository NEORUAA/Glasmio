package io.github.neoruaa.glasmio.sample

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.keyframesWithSpline
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import com.kyant.capsule.ContinuousRoundedRectangle
import com.kyant.shapes.Capsule
import io.github.neoruaa.glasmio.core.*
import io.github.neoruaa.glasmio.glass.*
import io.github.neoruaa.glasmio.glass.render.backdrops.emptyBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCanvasBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCombinedBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.glass.render.drawPlainBackdrop
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.scaffold.*
import io.github.neoruaa.glasmio.ui.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.roundToInt

private const val OakRidgeSecret = "Moof!"
private const val OakRidgeLetterStaggerMillis = 67
private const val OakRidgeLetterBounceMillis = 680
private const val OakRidgeLetterLiftDp = 10f
private val AppleParkSectionSpacing = 20.dp

private val OakRidgeLetterColors = listOf(
    Color(0xFF4085FF),
    Color(0xFF6B3DE6),
    Color(0xFFB333A6),
    Color(0xFFE0406B),
    Color(0xFFFF6B38),
)

/** Keep the card's unused drag and fling with the same effect that the page uses. */
private class PreviewOverscroll(
    private val delegate: OverscrollEffect,
    private val onEdgeDrag: (Float) -> Unit,
) : OverscrollEffect by delegate {
    private var scrollRemainder = Offset.Zero
    private var flingRemainder = Velocity.Zero

    val boundary = object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            scrollRemainder = Offset(0f, available.y)
            return scrollRemainder
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            flingRemainder = Velocity(0f, available.y)
            return flingRemainder
        }
    }

    override fun applyToScroll(
        delta: Offset,
        source: NestedScrollSource,
        performScroll: (Offset) -> Offset,
    ): Offset {
        var edgeY = 0f
        val consumed = delegate.applyToScroll(delta, source) { adjusted ->
            scrollRemainder = Offset.Zero
            // Compose counts the boundary's consumption. Return the remainder to the local effect.
            val scrolled = performScroll(adjusted) - scrollRemainder
            edgeY = delta.y - scrolled.y
            scrolled
        }
        if (source == NestedScrollSource.UserInput) onEdgeDrag(-edgeY)
        return consumed
    }

    override suspend fun applyToFling(velocity: Velocity, performFling: suspend (Velocity) -> Velocity) {
        delegate.applyToFling(velocity) { adjusted ->
            flingRemainder = Velocity.Zero
            performFling(adjusted) - flingRemainder
        }
    }
}

internal fun glassDiffusionLabel(value: Float): String {
    val d = normalizeGlassDiffusion(value)
    return when {
        abs(d - DefaultGlassDiffusion) < 0.025f -> "Default"
        d <= 0.15f -> "Clear"
        d >= 0.85f -> "Tinted"
        else -> "${(d * 100f).roundToInt()}%"
    }
}

private fun snapGlassDiffusionDetent(value: Float): Float {
    val clamped = normalizeGlassDiffusion(value)
    return if (abs(clamped - DefaultGlassDiffusion) < 0.02f) DefaultGlassDiffusion else clamped
}

@Composable
internal fun LiquidGlassDemo(
    listState: LazyListState,
    contentPadding: PaddingValues,
    largeTitle: @Composable () -> Unit,
    glassDiffusion: Float,
    onGlassDiffusion: (Float) -> Unit,
) {
    val appearance = LocalGlassAppearance.current
    val enabled = !appearance.reduceTransparency
    LazyColumn(
        state = listState,
        flingBehavior = rememberGlasmioFlingBehavior(),
        modifier = Modifier.fillMaxSize().glasmioHorizontalEdgeToEdge().consumeWindowInsets(contentPadding),
        contentPadding = glasmioHorizontalContentPadding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item { largeTitle() }
        item {
            LiquidGlassPreviewCard()
        }
        item {
            GlasmioCard(Modifier.fillMaxWidth()) {
                LiquidGlassDiffusionSliderRow(
                    value = glassDiffusion,
                    onValueChange = onGlassDiffusion,
                    enabled = enabled,
                )
            }
        }
    }
}

@Composable
private fun LiquidGlassPreviewCard() {
    val colors = LocalGlassColors.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val cardBackground = if (colors.isDark) Color(0xFF211F1C) else Color(0xFFE8E4DE)
    val cardHeight = 360.dp
    val overlayInset = 20.dp
    val searchHeight = LocalGlassDimensions.current.iconButtonSize
    val heroFadeAlpha = remember { Animatable(0f) }
    var bottomOverscrollPx by remember { mutableFloatStateOf(0f) }
    var touchPullPx by remember { mutableFloatStateOf(0f) }
    var isTouchingCard by remember { mutableStateOf(false) }
    var overscrollGeneration by remember { mutableIntStateOf(0) }

    var userInteracted by remember { mutableStateOf(false) }
    var ignoreCardGesture by remember { mutableStateOf(false) }
    var oakRidgeUnlocked by remember { mutableStateOf(false) }
    var lockedScrollEnd by remember { mutableIntStateOf(0) }
    var imageReveal by remember { mutableFloatStateOf(0f) }
    var cursorVisible by remember { mutableStateOf(true) }

    val windowHeight = LocalWindowInfo.current.containerDpSize.height
    val overscrollExtentPx = with(density) { windowHeight.toPx() }
    val fullRevealPullPx = with(density) { 240.dp.toPx() }
    val revealedCharCount by remember(overscrollExtentPx, fullRevealPullPx) {
        derivedStateOf {
            if (oakRidgeUnlocked) {
                OakRidgeSecret.length
            } else if (bottomOverscrollPx <= 0f || overscrollExtentPx <= 0f) {
                0
            } else {
                // Invert the page effect's drag curve only to map its rebound back to letters.
                val remaining = (1f - 3f * bottomOverscrollPx / overscrollExtentPx).coerceAtLeast(0f)
                val pull = overscrollExtentPx * (1f - cbrt(remaining))
                (pull / fullRevealPullPx * OakRidgeSecret.length).toInt()
                    .coerceIn(0, OakRidgeSecret.lastIndex)
            }
        }
    }

    val onEdgeDrag by rememberUpdatedState<(Float) -> Unit> { delta ->
        if (scrollState.canScrollForward) {
            touchPullPx = 0f
        } else if (isTouchingCard && !oakRidgeUnlocked && delta != 0f) {
            val characterDistance = fullRevealPullPx / OakRidgeSecret.length
            val previousCount = (touchPullPx / characterDistance).toInt()
            touchPullPx = (touchPullPx + delta).coerceAtLeast(0f)
            if (touchPullPx >= fullRevealPullPx) {
                lockedScrollEnd = scrollState.maxValue
                ignoreCardGesture = true
                oakRidgeUnlocked = true
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            } else if ((touchPullPx / characterDistance).toInt() > previousCount) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }
    val overscrollFactory = LocalPageOverscrollFactory.current ?: LocalOverscrollFactory.current
    val cardOverscroll = remember(overscrollFactory, overscrollGeneration) {
        overscrollFactory?.createOverscrollEffect()?.let { PreviewOverscroll(it) { delta -> onEdgeDrag(delta) } }
    }
    val demoPeekPx = with(density) { 112.dp.roundToPx() }

    // Subtle initial scroll-peek demo from AppearancePreferencesFramework (0.08s fade, 1.3s peek, settle back).
    LaunchedEffect(Unit) {
        delay(80L)
        heroFadeAlpha.animateTo(1f, tween(durationMillis = 260))
        delay(1300L)
        if (!userInteracted) {
            scrollState.animateScrollTo(
                demoPeekPx.coerceAtMost(scrollState.maxValue),
                tween(durationMillis = 720, easing = CubicBezierEasing(0.33f, 0f, 0.2f, 1f)),
            )
            delay(850L)
            if (!userInteracted) {
                scrollState.animateScrollTo(
                    0,
                    tween(durationMillis = 720, easing = CubicBezierEasing(0.33f, 0f, 0.2f, 1f)),
                )
            }
        }
    }

    // Blinking Apple-Intelligence-style cursor while OakRidge text is visible.
    LaunchedEffect(revealedCharCount > 0, oakRidgeUnlocked) {
        if (revealedCharCount == 0 || oakRidgeUnlocked) {
            cursorVisible = false
            return@LaunchedEffect
        }
        cursorVisible = true
        delay(500L)
        while (true) {
            delay(300L)
            cursorVisible = !cursorVisible
        }
    }

    LaunchedEffect(oakRidgeUnlocked) {
        if (oakRidgeUnlocked) {
            snapshotFlow { scrollState.maxValue }.first { it > lockedScrollEnd }
            scrollState.scroll(MutatePriority.PreventUserInput) {
                // Transfer the elastic offset to real scroll before moving the image into view.
                scrollBy(bottomOverscrollPx.roundToInt().toFloat())
                overscrollGeneration++
                val remaining = (scrollState.maxValue - scrollState.value).toFloat()
                var scrolled = 0f
                animate(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = tween(420, easing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)),
                ) { progress, _ ->
                    scrolled += scrollBy(remaining * progress - scrolled)
                    imageReveal = progress
                }
                scrollBy((scrollState.maxValue - scrollState.value).toFloat())
            }
        }
    }

    GlasmioBackdropHost(
        modifier = Modifier
            .fillMaxWidth()
            .height(cardHeight)
            .clip(ContinuousRoundedRectangle(32.dp))
            .background(cardBackground)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    userInteracted = true
                    ignoreCardGesture = oakRidgeUnlocked && imageReveal < 1f
                    touchPullPx = 0f
                    isTouchingCard = true
                    try {
                        while (currentEvent.changes.any { it.pressed }) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (ignoreCardGesture) {
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                            awaitPointerEvent(PointerEventPass.Final)
                        }
                    } finally {
                        isTouchingCard = false
                    }
                }
            }
            .then(cardOverscroll?.let { Modifier.nestedScroll(it.boundary) } ?: Modifier)
            .scrollable(
                state = scrollState,
                orientation = Orientation.Vertical,
                overscrollEffect = cardOverscroll,
                reverseDirection = true,
            )
            .testTag("liquid-glass-preview"),
        sampledContent = {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(cardBackground)
                    .overscroll(cardOverscroll)
                    .onGloballyPositioned { viewport ->
                        val parent = viewport.parentLayoutCoordinates
                        if (parent != null) {
                            bottomOverscrollPx = (-parent.localPositionOf(viewport, Offset.Zero).y).coerceAtLeast(0f)
                        }
                    }
                    .verticalScroll(scrollState, overscrollEffect = null, enabled = false),
            ) {
                Image(
                    painter = painterResource(R.drawable.glass_preview_apple_park),
                    contentDescription = "Apple Park",
                    alignment = AbsoluteAlignment.CenterRight,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(316.dp)
                        .alpha(heroFadeAlpha.value),
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                ) {
                    Spacer(Modifier.height(AppleParkSectionSpacing))
                    Text(
                        text = "Welcome to Apple Park",
                        style = IosTypography.title1.copy(fontWeight = FontWeight.Bold),
                        color = colors.content,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Cupertino, California",
                        style = IosTypography.title1,
                        color = colors.secondaryContent,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Learn about the design and history of Apple Park, and discover its unique nature and beauty.",
                        style = IosTypography.subheadline,
                        color = colors.content,
                    )

                    Spacer(Modifier.height(AppleParkSectionSpacing))
                    AppleParkPreviewSection(
                        title = "The Architecture",
                        description = "Apple Park was made for walking and exploring. The innovative design elements emphasize openness and connection to nature.",
                        imageResId = R.drawable.glass_preview_architecture,
                        aspectRatio = 1616f / 1080f,
                        contentColor = colors.content,
                    )

                    Spacer(Modifier.height(AppleParkSectionSpacing))
                    AppleParkPreviewSection(
                        title = "The Pond",
                        description = "With gently lapping waves and a surrounding of trees, it’s one of the most serene spots on campus.",
                        imageResId = R.drawable.glass_preview_pond,
                        aspectRatio = 1620f / 1080f,
                        contentColor = colors.content,
                    )

                    Spacer(Modifier.height(AppleParkSectionSpacing))
                    AppleParkPreviewSection(
                        title = "The Rainbow",
                        description = "One of the most iconic features of Apple Park, the Rainbow brings much joy to all who experience it.",
                        imageResId = R.drawable.glass_preview_rainbow,
                        aspectRatio = 1614f / 1803f,
                        contentColor = colors.content,
                        scaleCropBleed = true,
                    )
                }

                if (oakRidgeUnlocked) {
                    Spacer(Modifier.height(AppleParkSectionSpacing))
                    Image(
                        painter = painterResource(R.drawable.glass_preview_clarus),
                        contentDescription = "Moof!",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(cardHeight).graphicsLayer {
                            alpha = imageReveal
                            translationY = 24.dp.toPx() * (1f - imageReveal)
                        },
                    )
                } else {
                    Spacer(Modifier.height(searchHeight + overlayInset + AppleParkSectionSpacing))
                }
            }
        },
        overlayContent = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(start = overlayInset, end = overlayInset, bottom = overlayInset),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                GlasmioToolbarActionGroup {
                    GlasmioIconButton(onClick = {}) {
                        SfIcon("line.3.horizontal.decrease", "Filter")
                    }
                }
                GlassSurface(
                    modifier = Modifier.weight(1f).height(searchHeight),
                    shape = Capsule(),
                    material = NavigationGlassMaterial.RegularMedium,
                    contentAlignment = Alignment.CenterStart,
                    onClick = {
                        if (oakRidgeUnlocked) {
                            coroutineScope.launch {
                                scrollState.animateScrollTo(
                                    scrollState.maxValue,
                                    tween(durationMillis = 650),
                                )
                            }
                        }
                    },
                ) {
                    OakRidgeRevealField(
                        revealedCount = revealedCharCount,
                        playEntrance = oakRidgeUnlocked,
                        cursorVisible = cursorVisible,
                        contentColor = LocalGlassContentColor.current ?: colors.content,
                        modifier = Modifier.padding(start = 11.dp, end = 10.dp),
                    )
                }
            }
        },
    )
}

@Composable
private fun AppleParkPreviewSection(
    title: String,
    description: String,
    imageResId: Int,
    aspectRatio: Float,
    contentColor: Color,
    scaleCropBleed: Boolean = false,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Image(
            painter = painterResource(imageResId),
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspectRatio)
                .clip(ContinuousRoundedRectangle(18.dp))
                .then(
                    if (scaleCropBleed) Modifier.graphicsLayer { scaleX = 1.03f; scaleY = 1.03f }
                    else Modifier,
                ),
        )
        Spacer(Modifier.height(AppleParkSectionSpacing))
        Text(
            text = title,
            style = IosTypography.headline.copy(fontWeight = FontWeight.Bold),
            color = contentColor,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = description,
            style = IosTypography.subheadline,
            color = contentColor,
        )
    }
}

@Composable
private fun OakRidgeRevealField(
    revealedCount: Int,
    playEntrance: Boolean,
    cursorVisible: Boolean,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SfIcon(
            "magnifyingglass", null,
            modifier = Modifier.width(20.dp),
            size = 16.dp,
            tint = contentColor,
            weight = FontWeight.Medium,
        )
        Spacer(Modifier.width(4.dp))
        if (revealedCount <= 0) {
            Text(
                text = "Search",
                style = IosTypography.body,
                color = LocalGlassColors.current.tertiaryContent,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                for (index in 0 until revealedCount.coerceAtMost(OakRidgeSecret.length)) {
                    OakRidgeLetter(
                        index = index,
                        color = contentColor,
                        playEntrance = playEntrance,
                    )
                }
                OakRidgeCursor(visible = cursorVisible)
            }
        }
    }
}

@Composable
private fun OakRidgeLetter(
    index: Int,
    color: Color,
    playEntrance: Boolean,
) {
    val colorProgress = remember { Animatable(0f) }
    val bounceOffsetY = remember { Animatable(0f) }
    val scale = remember { Animatable(1f) }
    LaunchedEffect(playEntrance) {
        if (playEntrance) {
            delay(index * OakRidgeLetterStaggerMillis.toLong())
            launch {
                colorProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = keyframes {
                        durationMillis = 820
                        0f at 35
                        1f at 150
                        1f at 630
                    },
                )
            }
            launch {
                scale.animateTo(
                    targetValue = 1f,
                    animationSpec = keyframesWithSpline {
                        durationMillis = OakRidgeLetterBounceMillis
                        1.15f at 165
                        1.15f at 240
                        1f at 350
                        0.94f at 420
                        1f at 585
                    },
                )
            }
            bounceOffsetY.animateTo(
                targetValue = 0f,
                animationSpec = keyframesWithSpline {
                    durationMillis = OakRidgeLetterBounceMillis
                    -2.2f at 50
                    -9.6f at 150
                    -OakRidgeLetterLiftDp at 185
                    -9.6f at 250
                    0.3f at 350
                    3f at 450
                    1.6f at 560
                },
            )
        }
    }
    Text(
        text = OakRidgeSecret[index].toString(),
        style = IosTypography.body,
        color = lerp(color, OakRidgeLetterColors[index], colorProgress.value),
        maxLines = 1,
        modifier = Modifier.graphicsLayer {
            translationY = bounceOffsetY.value * density
            scaleX = scale.value
            scaleY = scale.value
        },
    )
}

@Composable
private fun OakRidgeCursor(visible: Boolean) {
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 150),
        label = "oakRidgeCursorAlpha",
    )
    Box(
        modifier = Modifier
            .padding(start = 1.dp)
            .size(width = 2.dp, height = 18.dp)
            .alpha(alpha)
            .clip(Capsule())
            .background(LocalGlassColors.current.accent),
    )
}

@Composable
private fun LiquidGlassDiffusionSliderRow(
    value: Float,
    onValueChange: (Float) -> Unit,
    enabled: Boolean,
) {
    val iconSize = 22.dp
    val rowHeight = 52.dp
    val iconInset = (rowHeight - iconSize) / 2
    Row(
        modifier = Modifier.fillMaxWidth()
            .height(rowHeight)
            .padding(horizontal = iconInset),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LiquidGlassDiffusionEndpoint(
            symbol = "capsule.on.rectangle.liquid.glass",
            description = "Clear",
            size = iconSize,
            enabled = enabled,
            onClick = { onValueChange(0f) },
        )
        LiquidGlassDiffusionSlider(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            modifier = Modifier.weight(1f).fillMaxHeight().testTag("liquid-glass-diffusion-slider"),
        )
        LiquidGlassDiffusionEndpoint(
            symbol = "capsule.on.rectangle.fill",
            description = "Tinted",
            size = iconSize,
            enabled = enabled,
            onClick = { onValueChange(1f) },
        )
    }
}

@Composable
private fun LiquidGlassDiffusionEndpoint(
    symbol: String,
    description: String,
    size: Dp,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val viewConfiguration = LocalViewConfiguration.current
    val iconViewConfiguration = remember(viewConfiguration, size) {
        object : ViewConfiguration by viewConfiguration {
            override val minimumTouchTargetSize = DpSize(size, size)
        }
    }
    CompositionLocalProvider(LocalViewConfiguration provides iconViewConfiguration) {
        SfIcon(
            systemName = symbol,
            contentDescription = description,
            modifier = Modifier.clickable(
                interactionSource = null,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
            tint = LocalGlassColors.current.secondaryContent,
            size = size,
            weight = FontWeight.Medium,
        )
    }
}

@Composable
private fun LiquidGlassDiffusionSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalGlassColors.current
    val appearance = LocalGlassAppearance.current
    val light = !colors.isDark
    val track = (if (light) {
        Color(0xFF787878).copy(alpha = 0.20f)
    } else {
        Color(0xFF787880).copy(alpha = 0.36f)
    }).let {
        if (appearance.reduceTransparency) it.compositeOver(colors.elevatedBackground) else it
    }
    val trackBackdrop = rememberLayerBackdrop()
    val currentEnabled by rememberUpdatedState(enabled)
    val currentValue by rememberUpdatedState(normalizeGlassDiffusion(value))
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    var dragValue by remember(enabled) { mutableFloatStateOf(currentValue) }
    var dragging by remember(enabled) { mutableStateOf(false) }
    val displayedValue = if (dragging) dragValue else currentValue
    val updateValue by rememberUpdatedState<(Float) -> Unit> { next ->
        val target = snapGlassDiffusionDetent(next)
        val previous = if (dragging) dragValue else currentValue
        if (dragging) dragValue = target
        if (target != previous) currentOnValueChange(target)
    }

    BoxWithConstraints(
        modifier
            .swipeBackExcluded(enabled)
            .fillMaxWidth()
            .progressSemantics(displayedValue, 0f..1f)
            .semantics {
                if (!enabled) disabled()
                setProgress { requested ->
                    if (!enabled || !requested.isFinite()) false else {
                        val target = normalizeGlassDiffusion(requested)
                        if (target == displayedValue) false else {
                            updateValue(target)
                            true
                        }
                    }
                }
            }
            .onKeyEvent { event ->
                if (!currentEnabled || event.type != KeyEventType.KeyDown) return@onKeyEvent false
                val next = when (event.key) {
                    Key.DirectionLeft -> (displayedValue - 0.05f).coerceIn(0f, 1f)
                    Key.DirectionRight -> (displayedValue + 0.05f).coerceIn(0f, 1f)
                    Key.MoveHome -> 0f
                    Key.MoveEnd -> 1f
                    else -> return@onKeyEvent false
                }
                if (next == displayedValue) false else {
                    currentOnValueChange(next)
                    true
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val density = LocalDensity.current
        val trackWidth = constraints.maxWidth
        val thumbWidthPx = with(density) { 37.dp.roundToPx() }.coerceAtMost(trackWidth)
        val ltr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val currentTrackWidth by rememberUpdatedState(trackWidth)
        val currentThumbWidth by rememberUpdatedState(thumbWidthPx)
        val currentLtr by rememberUpdatedState(ltr)
        val scope = rememberCoroutineScope()
        val animation = remember(scope, enabled) {
            DampedDragAnimation(
                animationScope = scope,
                initialValue = currentValue,
                valueRange = 0f..1f,
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 1.5f,
                onDragStarted = {},
                onDragStopped = {},
                onDrag = { _, _ -> },
                lensStyle = NativeControlLensStyle.SliderThumb,
            )
        }
        val updateFromPosition by rememberUpdatedState<(Float) -> Unit> { x ->
            val fraction = ((x - currentThumbWidth / 2f) /
                (currentTrackWidth - currentThumbWidth).coerceAtLeast(1)).coerceIn(0f, 1f)
            updateValue(if (currentLtr) fraction else 1f - fraction)
        }
        val finishGesture by rememberUpdatedState {
            dragging = false
            animation.release()
        }
        val thumbBackdrop = rememberCombinedBackdrop(
            rememberCanvasBackdrop(colors.elevatedBackground), trackBackdrop,
        )
        val thumbGlassModifier = remember(thumbBackdrop, animation, appearance, colors.isDark, colors.accent) {
            Modifier.drawPlainBackdrop(
                backdrop = if (appearance.usesRefraction) thumbBackdrop else emptyBackdrop(),
                shape = { Capsule() },
                effects = {
                    if (appearance.usesRefraction) {
                        nativeControlLens(
                            style = NativeControlLensStyle.SliderThumb,
                            liftProgress = animation.pressProgress,
                            isDark = colors.isDark,
                            tint = colors.accent,
                        )
                    }
                },
                onDrawSurface = {
                    if (!appearance.usesRefraction) {
                        drawRect(Color.White)
                        drawRoundRect(
                            color = Color.Black.copy(alpha = 0.12f),
                            cornerRadius = CornerRadius(size.height / 2f),
                            style = Stroke(width = 1.dp.toPx()),
                        )
                    }
                },
            )
        }

        Canvas(
            Modifier.fillMaxSize()
                .then(if (appearance.usesRefraction) Modifier.layerBackdrop(trackBackdrop, reuseContent = true) else Modifier),
        ) {
            val trackHeight = 6.dp.toPx()
            val trackTop = (size.height - trackHeight) / 2f
            val trackRadius = CornerRadius(trackHeight / 2f)
            drawRoundRect(
                color = track,
                topLeft = Offset(0f, trackTop),
                size = Size(size.width, trackHeight),
                cornerRadius = trackRadius,
            )
            val fillWidth = size.width * displayedValue
            if (fillWidth > 0f) {
                drawRoundRect(
                    color = colors.accent,
                    topLeft = Offset(if (ltr) 0f else size.width - fillWidth, trackTop),
                    size = Size(fillWidth, trackHeight),
                    cornerRadius = trackRadius,
                )
            }
            val dotRadius = 1.5.dp.toPx()
            val dotY = trackTop + trackHeight + 4.dp.toPx() + dotRadius
            val travel = (size.width - thumbWidthPx).coerceAtLeast(0f)
            listOf(0f, 0.5f, 1f).forEach { detent ->
                val distance = thumbWidthPx * 0.5f + travel * detent
                drawCircle(
                    color = track,
                    radius = dotRadius,
                    center = Offset(if (ltr) distance else size.width - distance, dotY),
                )
            }
        }

        Box(
            Modifier
                .offset {
                    IntOffset(((trackWidth - thumbWidthPx) * displayedValue).fastRoundToInt(), 0)
                }
                .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
                .size(width = 37.dp, height = 24.dp)
                .layout { measurable, constraints ->
                    val restingW = constraints.maxWidth
                    val restingH = constraints.maxHeight
                    val progress = if (appearance.usesRefraction) animation.pressProgress else 0f
                    val width = (restingW * (1f + 0.55f * progress)).fastRoundToInt().coerceAtLeast(1)
                    val height = (restingH * (1f + 0.55f * progress)).fastRoundToInt().coerceAtLeast(1)
                    val placeable = measurable.measure(Constraints.fixed(width, height))
                    layout(restingW, restingH) {
                        placeable.place((restingW - width) / 2, (restingH - height) / 2)
                    }
                }
                .then(thumbGlassModifier),
        )

        Box(
            Modifier.fillMaxSize()
                .pointerInput(enabled, animation) {
                    if (!enabled) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        animation.press()
                        try {
                            awaitHorizontalControlGesture(
                                down,
                                onTap = { up -> updateFromPosition(up.position.x) },
                                onDrag = { _, position, _ ->
                                    if (!dragging) {
                                        dragValue = currentValue
                                        dragging = true
                                    }
                                    updateFromPosition(position.x)
                                },
                            )
                        } finally {
                            if (dragging) finishGesture() else animation.release()
                        }
                    }
                },
        )
    }
}

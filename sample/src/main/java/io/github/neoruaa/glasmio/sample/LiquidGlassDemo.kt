package io.github.neoruaa.glasmio.sample

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.kyant.capsule.ContinuousRoundedRectangle
import com.kyant.shapes.Capsule
import io.github.neoruaa.glasmio.core.*
import io.github.neoruaa.glasmio.glass.*
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.emptyBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCombinedBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.glass.render.drawPlainBackdrop
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.scaffold.*
import io.github.neoruaa.glasmio.ui.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

private const val OakRidgeSecret = "Moof!"
private const val OakRidgeInitialThresholdDp = 14f
private const val OakRidgeThresholdStepDp = 8f
private const val OakRidgeRepeatResetDp = 5f
private const val OakRidgeRevealCooldownMs = 80L

private val OakRidgeCursorColors = listOf(
    Color(0xFF4085FF),
    Color(0xFF6B3DE6),
    Color(0xFFB333A6),
    Color(0xFFE0406B),
    Color(0xFFFF6B38),
)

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
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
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

    val cardBackground = if (colors.isDark) Color(0xFF1C1C1E) else Color.White
    val heroFadeAlpha = remember { Animatable(0f) }
    val overscrollPullPx = remember { Animatable(0f) }

    var userInteracted by remember { mutableStateOf(false) }
    var revealedCharCount by remember { mutableIntStateOf(0) }
    var oakRidgeUnlocked by remember { mutableStateOf(false) }
    var cursorVisible by remember { mutableStateOf(true) }

    // Track pull distance thresholds so either repeated bottom tugs or a single deep pull
    // progressively reveals "Moof!" without double-firing on noisy pointer deltas.
    var armedForReveal by remember { mutableStateOf(true) }
    var nextThresholdDp by remember { mutableFloatStateOf(OakRidgeInitialThresholdDp) }
    var lastRevealUptimeMs by remember { mutableLongStateOf(0L) }

    val maxElasticDragPx = with(density) { 110.dp.toPx() }
    val maxVisualElasticPx = with(density) { 52.dp.toPx() }
    val demoPeekPx = with(density) { 54.dp.roundToPx() }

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
    LaunchedEffect(revealedCharCount) {
        if (revealedCharCount <= 0) {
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

    // Reveal Clarus the Dogcow after the final character ("!") completes "Moof!".
    LaunchedEffect(revealedCharCount) {
        if (revealedCharCount >= OakRidgeSecret.length && !oakRidgeUnlocked) {
            delay(280L)
            oakRidgeUnlocked = true
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    // Smoothly bring the newly revealed Clarus card into view once expanded.
    LaunchedEffect(oakRidgeUnlocked) {
        if (oakRidgeUnlocked) {
            delay(320L)
            scrollState.animateScrollTo(
                scrollState.maxValue,
                tween(durationMillis = 700, easing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)),
            )
        }
    }

    val nestedScrollConnection = remember(density, maxElasticDragPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    userInteracted = true
                }
                if (source == NestedScrollSource.UserInput && overscrollPullPx.value > 0f && available.y > 0f) {
                    val consumedY = minOf(available.y, overscrollPullPx.value)
                    val remaining = (overscrollPullPx.value - consumedY).coerceAtLeast(0f)
                    coroutineScope.launch { overscrollPullPx.snapTo(remaining) }
                    val remainingDp = with(density) { remaining.toDp().value }
                    if (remainingDp < OakRidgeRepeatResetDp) {
                        armedForReveal = true
                        nextThresholdDp = OakRidgeInitialThresholdDp +
                            (revealedCharCount * 2.5f)
                    }
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                val atBottom = !scrollState.canScrollForward && scrollState.maxValue > 0
                if (atBottom && available.y < 0f) {
                    val nextPull = (overscrollPullPx.value - available.y).coerceIn(0f, maxElasticDragPx * 2f)
                    coroutineScope.launch { overscrollPullPx.snapTo(nextPull) }

                    val pullDp = with(density) { nextPull.toDp().value }
                    val now = SystemClock.uptimeMillis()
                    if (
                        revealedCharCount < OakRidgeSecret.length &&
                        armedForReveal &&
                        pullDp >= nextThresholdDp &&
                        now - lastRevealUptimeMs >= OakRidgeRevealCooldownMs
                    ) {
                        lastRevealUptimeMs = now
                        revealedCharCount += 1
                        nextThresholdDp = pullDp + OakRidgeThresholdStepDp
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    return available
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (overscrollPullPx.value > 0f) {
                    overscrollPullPx.animateTo(
                        0f,
                        spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                    )
                    armedForReveal = true
                    nextThresholdDp = OakRidgeInitialThresholdDp + (revealedCharCount * 2.5f)
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (overscrollPullPx.value > 0f) {
                    overscrollPullPx.animateTo(
                        0f,
                        spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                    )
                    armedForReveal = true
                    nextThresholdDp = OakRidgeInitialThresholdDp + (revealedCharCount * 2.5f)
                }
                return Velocity.Zero
            }
        }
    }

    GlasmioBackdropHost(
        modifier = Modifier
            .fillMaxWidth()
            .height(296.dp)
            .clip(ContinuousRoundedRectangle(28.dp))
            .background(cardBackground)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    userInteracted = true
                }
            }
            .nestedScroll(nestedScrollConnection)
            .testTag("liquid-glass-preview"),
        sampledContent = {
            Box(Modifier.fillMaxSize().background(cardBackground)) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .offset {
                            val pull = overscrollPullPx.value
                            val y = if (pull <= 0f) 0f
                            else maxVisualElasticPx * (1f - exp(-pull / maxElasticDragPx))
                            IntOffset(0, -y.roundToInt())
                        },
                ) {
                Image(
                    painter = painterResource(R.drawable.glass_preview_apple_park),
                    contentDescription = "Apple Park",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(232.dp)
                        .alpha(heroFadeAlpha.value),
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Text(
                        text = "Welcome to Apple Park",
                        style = IosTypography.title2.copy(fontWeight = FontWeight.Bold),
                        color = colors.content,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Cupertino, California",
                        style = IosTypography.subheadline.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.content,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Learn about the design and history of Apple Park, and discover its unique nature and beauty.",
                        style = IosTypography.subheadline,
                        color = colors.secondaryContent,
                    )

                    Spacer(Modifier.height(20.dp))
                    AppleParkPreviewSection(
                        title = "The Architecture",
                        description = "Apple Park was made for walking and exploring. The innovative design elements emphasize openness and connection to nature.",
                        imageResId = R.drawable.glass_preview_architecture,
                        aspectRatio = 1616f / 1080f,
                        contentColor = colors.content,
                        secondaryColor = colors.secondaryContent,
                    )

                    Spacer(Modifier.height(20.dp))
                    AppleParkPreviewSection(
                        title = "The Pond",
                        description = "With gently lapping waves and a surrounding of trees, it’s one of the most serene spots on campus.",
                        imageResId = R.drawable.glass_preview_pond,
                        aspectRatio = 1620f / 1080f,
                        contentColor = colors.content,
                        secondaryColor = colors.secondaryContent,
                    )

                    Spacer(Modifier.height(20.dp))
                    AppleParkPreviewSection(
                        title = "The Rainbow",
                        description = "One of the most iconic features of Apple Park, the Rainbow brings much joy to all who experience it.",
                        imageResId = R.drawable.glass_preview_rainbow,
                        aspectRatio = 1614f / 1803f,
                        contentColor = colors.content,
                        secondaryColor = colors.secondaryContent,
                        scaleCropBleed = true,
                    )

                    AnimatedVisibility(
                        visible = oakRidgeUnlocked,
                        enter = fadeIn(
                            spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                        ) + expandVertically(
                            spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                        ),
                    ) {
                        Column(Modifier.fillMaxWidth()) {
                            Spacer(Modifier.height(24.dp))
                            Image(
                                painter = painterResource(R.drawable.glass_preview_clarus),
                                contentDescription = "Moof!",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1471f / 1960f)
                                    .clip(ContinuousRoundedRectangle(16.dp)),
                            )
                        }
                    }

                    Spacer(Modifier.height(if (oakRidgeUnlocked) 20.dp else 12.dp))
                }
                }
            }
        },
        overlayContent = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassSurface(
                    modifier = Modifier.height(42.dp),
                    shape = Capsule(),
                    material = NavigationGlassMaterial.Clear,
                    onClick = {},
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SfIcon("square.and.arrow.up", null, size = 18.dp, tint = colors.content)
                        SfIcon("ellipsis", null, size = 18.dp, tint = colors.content)
                    }
                }
                GlassSurface(
                    modifier = Modifier.size(42.dp),
                    shape = CircleShape,
                    material = NavigationGlassMaterial.Clear,
                    onClick = {},
                ) {
                    SfIcon("square.on.square", null, size = 18.dp, tint = colors.content)
                }
                GlassSurface(
                    modifier = Modifier.weight(1f).height(42.dp),
                    shape = Capsule(),
                    material = NavigationGlassMaterial.Clear,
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
                        cursorVisible = cursorVisible,
                        contentColor = colors.content,
                        modifier = Modifier.padding(horizontal = 14.dp),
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
    secondaryColor: Color,
    scaleCropBleed: Boolean = false,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = IosTypography.headline.copy(fontWeight = FontWeight.Bold),
            color = contentColor,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = description,
            style = IosTypography.subheadline,
            color = secondaryColor,
        )
        Spacer(Modifier.height(10.dp))
        Image(
            painter = painterResource(imageResId),
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspectRatio)
                .clip(ContinuousRoundedRectangle(16.dp))
                .then(
                    if (scaleCropBleed) Modifier.graphicsLayer { scaleX = 1.03f; scaleY = 1.03f }
                    else Modifier,
                ),
        )
    }
}

@Composable
private fun OakRidgeRevealField(
    revealedCount: Int,
    cursorVisible: Boolean,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SfIcon("magnifyingglass", null, size = 16.dp, tint = contentColor)
        if (revealedCount <= 0) {
            Text(
                text = "Search",
                style = IosTypography.body,
                color = contentColor,
                maxLines = 1,
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                for (index in 0 until revealedCount.coerceAtMost(OakRidgeSecret.length)) {
                    OakRidgeLetter(
                        character = OakRidgeSecret[index],
                        color = contentColor,
                    )
                }
                OakRidgeCursor(visible = cursorVisible)
            }
        }
    }
}

@Composable
private fun OakRidgeLetter(
    character: Char,
    color: Color,
) {
    val progress = remember { Animatable(0f) }
    val bounceOffsetY = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch {
            progress.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = 420f))
        }
        bounceOffsetY.animateTo(
            targetValue = 0f,
            animationSpec = keyframes {
                durationMillis = 360
                6f at 0
                -4f at 160
                0f at 360
            },
        )
    }
    Text(
        text = character.toString(),
        style = IosTypography.body,
        color = color,
        maxLines = 1,
        modifier = Modifier.graphicsLayer {
            val p = progress.value
            val s = lerp(0.72f, 1f, p)
            alpha = p.coerceIn(0f, 1f)
            scaleX = s
            scaleY = s
            translationY = bounceOffsetY.value * density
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
            .background(Brush.verticalGradient(OakRidgeCursorColors)),
    )
}

@Composable
private fun LiquidGlassDiffusionSliderRow(
    value: Float,
    onValueChange: (Float) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalGlassColors.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable(enabled = enabled, role = Role.Button) { onValueChange(0f) },
            contentAlignment = Alignment.Center,
        ) {
            LiquidGlassGlyph(
                tinted = false,
                tint = colors.secondaryContent,
                modifier = Modifier.size(22.dp),
            )
        }
        LiquidGlassDiffusionSlider(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            modifier = Modifier.weight(1f).testTag("liquid-glass-diffusion-slider"),
        )
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable(enabled = enabled, role = Role.Button) { onValueChange(1f) },
            contentAlignment = Alignment.Center,
        ) {
            LiquidGlassGlyph(
                tinted = true,
                tint = colors.secondaryContent,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun LiquidGlassGlyph(
    tinted: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val paneSize = Size(w * 0.66f, h * 0.66f)
        val corner = CornerRadius(w * 0.18f, h * 0.18f)
        val stroke = Stroke(width = 1.5.dp.toPx())
        val backTopLeft = Offset(0f, 0f)
        val frontTopLeft = Offset(w - paneSize.width, h - paneSize.height)
        if (tinted) {
            drawRoundRect(
                color = tint.copy(alpha = 0.45f),
                topLeft = backTopLeft,
                size = paneSize,
                cornerRadius = corner,
            )
            drawRoundRect(
                color = tint.copy(alpha = 0.88f),
                topLeft = frontTopLeft,
                size = paneSize,
                cornerRadius = corner,
            )
        } else {
            drawRoundRect(
                color = tint.copy(alpha = 0.55f),
                topLeft = backTopLeft,
                size = paneSize,
                cornerRadius = corner,
                style = stroke,
            )
            drawRoundRect(
                color = tint,
                topLeft = frontTopLeft,
                size = paneSize,
                cornerRadius = corner,
                style = stroke,
            )
        }
    }
}

@Composable
private fun LiquidGlassDiffusionSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalGlassBackdrop.current,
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
    val detentColor = colors.secondaryContent.copy(alpha = 0.65f)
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
            .height(48.dp)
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
        val thumbWidthPx = with(density) { 37.dp.toPx() }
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
                (currentTrackWidth - currentThumbWidth).coerceAtLeast(1f)).coerceIn(0f, 1f)
            updateValue(if (currentLtr) fraction else 1f - fraction)
        }
        val finishGesture by rememberUpdatedState {
            dragging = false
            animation.release()
        }
        val thumbBackdrop = rememberCombinedBackdrop(backdrop, trackBackdrop)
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

        Canvas(Modifier.fillMaxSize()) {
            val dotRadius = 1.5.dp.toPx()
            val dotY = size.height * 0.5f + 11.dp.toPx()
            val travel = (size.width - thumbWidthPx).coerceAtLeast(0f)
            listOf(0f, 0.5f, 1f).forEach { detent ->
                val f = if (ltr) detent else 1f - detent
                val dotX = thumbWidthPx * 0.5f + travel * f
                drawCircle(
                    color = detentColor,
                    radius = dotRadius,
                    center = Offset(dotX, dotY),
                )
            }
        }

        Box(
            Modifier
                .then(if (appearance.usesRefraction) Modifier.layerBackdrop(trackBackdrop, reuseContent = true) else Modifier)
                .fillMaxWidth(),
        ) {
            Box(
                Modifier
                    .clip(Capsule())
                    .background(track)
                    .height(6.dp)
                    .fillMaxWidth(),
            )
        }

        Box(
            Modifier
                .graphicsLayer {
                    translationX = (trackWidth - size.width).coerceAtLeast(0f) * displayedValue * if (ltr) 1f else -1f
                    alpha = if (enabled) 1f else 0.45f
                }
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

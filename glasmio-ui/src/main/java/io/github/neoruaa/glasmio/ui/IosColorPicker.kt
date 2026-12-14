package io.github.neoruaa.glasmio.ui

import io.github.neoruaa.glasmio.core.*
import io.github.neoruaa.glasmio.glass.*
import io.github.neoruaa.glasmio.icons.*

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.capsule.ContinuousRoundedRectangle
import com.kyant.shapes.Capsule
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCombinedBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.glass.render.drawPlainBackdrop
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Localizable labels for the color picker. */
@androidx.compose.runtime.Immutable
data class GlasmioColorPickerLabels(
    val grid: String = "Grid",
    val spectrum: String = "Spectrum",
    val sliders: String = "Sliders",
    val opacity: String = "Opacity",
)

private val ColorPickerSwatchShape = SkiaConvexShape(ContinuousRoundedRectangle(16.dp))

private val IosColorGrid = listOf(
    listOf(0xFFFEFFFE, 0xFFEBEBEB, 0xFFD6D6D6, 0xFFC2C2C2, 0xFFADADAD, 0xFF999999, 0xFF858585, 0xFF707070, 0xFF5C5C5C, 0xFF474747, 0xFF333333, 0xFF000000),
    listOf(0xFF00374A, 0xFF011D57, 0xFF11053B, 0xFF2E063D, 0xFF3C071B, 0xFF5C0701, 0xFF5A1C00, 0xFF583300, 0xFF563D00, 0xFF666100, 0xFF4F5504, 0xFF263E0F),
    listOf(0xFF004D65, 0xFF012F7B, 0xFF1A0A52, 0xFF450D59, 0xFF551029, 0xFF831100, 0xFF7B2900, 0xFF7A4A00, 0xFF785800, 0xFF8D8602, 0xFF6F760A, 0xFF38571A),
    listOf(0xFF016E8F, 0xFF0042A9, 0xFF2C0977, 0xFF61187C, 0xFF791A3D, 0xFFB51A00, 0xFFAD3E00, 0xFFA96800, 0xFFA67B01, 0xFFC4BC00, 0xFF9BA50E, 0xFF4E7A27),
    listOf(0xFF008CB4, 0xFF0056D6, 0xFF371A94, 0xFF7A219E, 0xFF99244F, 0xFFE22400, 0xFFDA5100, 0xFFD38301, 0xFFD19D01, 0xFFF5EC00, 0xFFC3D117, 0xFF669D34),
    listOf(0xFF00A1D8, 0xFF0061FD, 0xFF4D22B2, 0xFF982ABC, 0xFFB92D5D, 0xFFFF4015, 0xFFFF6A00, 0xFFFFAB01, 0xFFFCC700, 0xFFFEFB41, 0xFFD9EC37, 0xFF76BB40),
    listOf(0xFF01C7FC, 0xFF3A87FD, 0xFF5E30EB, 0xFFBE38F3, 0xFFE63B7A, 0xFFFE6250, 0xFFFE8648, 0xFFFEB43F, 0xFFFECB3E, 0xFFFFF76B, 0xFFE4EF65, 0xFF96D35F),
    listOf(0xFF52D6FC, 0xFF74A7FF, 0xFF864FFD, 0xFFD357FE, 0xFFEE719E, 0xFFFF8C82, 0xFFFEA57D, 0xFFFEC777, 0xFFFED977, 0xFFFFF994, 0xFFEAF28F, 0xFFB1DD8B),
    listOf(0xFF93E3FC, 0xFFA7C6FF, 0xFFB18CFE, 0xFFE292FE, 0xFFF4A4C0, 0xFFFFB5AF, 0xFFFFC5AB, 0xFFFED9A8, 0xFFFDE4A8, 0xFFFFFBB9, 0xFFF1F7B7, 0xFFCDE8B5),
    listOf(0xFFCBF0FF, 0xFFD2E2FE, 0xFFD8C9FE, 0xFFEFCafe, 0xFFF9D3E0, 0xFFFFDAD8, 0xFFFFE2D6, 0xFFFEecd4, 0xFFFEF1D5, 0xFFFDFBDD, 0xFFF6FADB, 0xFFDEEED4),
).map { row -> row.map(::Color) }

/** Figma nodes 3147:15989 and 3147:15999. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun GlasmioColorPicker(
    visible: Boolean,
    selectedColor: Color,
    onColorSelected: (Color) -> Unit,
    onDismiss: () -> Unit,
    title: String,
    labels: GlasmioColorPickerLabels = GlasmioColorPickerLabels(),
) {
    var mode by remember { mutableIntStateOf(0) }
    var opacity by remember { mutableFloatStateOf(selectedColor.alpha) }
    var color by remember { mutableStateOf(selectedColor) }
    val scrollState = rememberScrollState()
    LaunchedEffect(visible) {
        if (visible) {
            mode = 0
            color = selectedColor
            opacity = selectedColor.alpha
            scrollState.scrollTo(0)
        }
    }
    val previewColor = color.copy(alpha = 1f)
    val quickColors = listOf(0xFF34C759, 0xFFFFCC00, 0xFFFF8D28, 0xFFFF383C, 0xFFCB30E0, 0xFF0088FF, 0xFF6155F5, 0xFFFF2D55, 0xFFAC7F5E).map(::Color)

    GlasmioBottomSheet(
        onDismissRequest = onDismiss,
        fitContent = true,
        visible = visible,
        title = title,
        topBar = {
            GlasmioSheetTopToolbar(
                title = title,
                navigation = {
                    GlasmioSheetToolbarButton(onClick = onDismiss) { SfIcon("xmark", "Close") }
                },
                actions = {
                    GlasmioSheetToolbarButton(onClick = {}) { SfIcon("eyedropper", "Eyedropper") }
                },
            )
        },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(LocalGlasmioSheetContentPadding.current)
                .verticalScroll(scrollState)
                .padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
        ) {
            GlasmioSegmentedControl(
                items = listOf(0 to labels.grid, 1 to labels.spectrum, 2 to labels.sliders),
                selected = mode,
                onSelected = { mode = it },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
            // Keep fit-content sheet geometry stable across picker modes.
            Box(Modifier.fillMaxWidth().height(296.dp)) {
                when (mode) {
                    0 -> Column(Modifier.fillMaxSize().clip(ColorPickerSwatchShape)) {
                        IosColorGrid.forEach { row ->
                            Row(Modifier.fillMaxWidth().weight(1f)) {
                                row.forEach { swatch ->
                                    Box(
                                        Modifier.weight(1f).fillMaxSize().background(swatch).clickable {
                                            color = swatch.copy(alpha = opacity)
                                            onColorSelected(color)
                                        },
                                    ) {
                                        if (swatch.toArgb() == color.copy(alpha = 1f).toArgb()) {
                                            Box(Modifier.fillMaxSize().border(3.dp, Color.White))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    1 -> SpectrumPicker { next ->
                        color = next.copy(alpha = opacity)
                        onColorSelected(color)
                    }
                    else -> SliderPicker(color) { next ->
                        color = next.copy(alpha = opacity)
                        onColorSelected(color)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                labels.opacity.uppercase(),
                style = IosTypography.caption,
                color = LocalGlassColors.current.secondaryContent,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.padding(bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                IosOpacitySlider(
                    value = opacity,
                    color = previewColor,
                    label = labels.opacity,
                    onValueChange = { next ->
                        opacity = next
                        color = color.copy(alpha = next)
                        onColorSelected(color)
                    },
                    modifier = Modifier.weight(1f),
                )
                val percentageStyle = IosTypography.headline.copy(fontFeatureSettings = "'tnum' 1")
                val textMeasurer = rememberTextMeasurer()
                val percentageWidth = with(LocalDensity.current) {
                    textMeasurer.measure("100%", style = percentageStyle, maxLines = 1).size.width.toDp() + 28.dp
                }
                Box(
                    Modifier
                        .width(maxOf(72.dp, percentageWidth))
                        .background(LocalGlassColors.current.elevatedBackground, Capsule())
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("${(opacity * 100).toInt()}%", style = percentageStyle, maxLines = 1)
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(LocalGlassColors.current.separator))
            Row(
                Modifier.fillMaxWidth().padding(top = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(30.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    Modifier.size(75.dp).clip(ColorPickerSwatchShape).drawWithCache {
                        val upperLeft = Path().apply {
                            moveTo(0f, 0f)
                            lineTo(size.width, 0f)
                            lineTo(0f, size.height)
                            close()
                        }
                        onDrawBehind {
                            drawRect(Color.White)
                            drawPath(upperLeft, Color.Black)
                            drawRect(color.copy(alpha = opacity))
                        }
                    },
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(15.dp)) {
                    quickColors.chunked(5).forEachIndexed { rowIndex, swatches ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            swatches.forEach { swatch ->
                                ColorDot(swatch, color, opacity) { next ->
                                    color = next
                                    onColorSelected(next)
                                }
                            }
                            if (rowIndex == 1) {
                                Box(
                                    Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (LocalGlassColors.current.isDark) Color(0xFF2C2C2E)
                                            else Color(0xFFE5E5EA),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) { SfIcon("plus", null, size = 17.dp) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IosOpacitySlider(
    value: Float,
    color: Color,
    label: String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val density = LocalDensity.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val appearance = LocalGlassAppearance.current
    val isDark = LocalGlassColors.current.isDark
    val scope = rememberCoroutineScope()
    val animation = remember(scope) {
        DampedDragAnimation(
            animationScope = scope,
            initialValue = value,
            valueRange = 0f..1f,
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 1.55f,
            onDragStarted = {},
            onDragStopped = {},
            onDrag = { _, _ -> },
            lensStyle = NativeControlLensStyle.SliderThumb,
        )
    }
    val useGlass by remember(animation, appearance.usesRefraction) {
        derivedStateOf { appearance.usesRefraction && animation.pressProgress > 0f }
    }
    val trackBackdrop = rememberLayerBackdrop()
    val lensOverlay = requireNotNull(rememberSheetControlLensOverlay())
    val lensSource = rememberControlLensSource(active = appearance.usesRefraction)
    val thumbBackdrop = rememberCombinedBackdrop(lensSource.backdrop, trackBackdrop)
    BoxWithConstraints(
        modifier.swipeBackExcluded()
            .height(34.dp)
            .then(lensSource.modifier)
            .then(lensOverlay.anchorModifier)
            .progressSemantics(value)
            .semantics {
                contentDescription = label
                setProgress { requested ->
                    val next = requested.coerceIn(0f, 1f)
                    if (!next.isFinite() || next == value) false else {
                        onValueChange(next)
                        true
                    }
                }
            },
    ) {
        val knobPx = minOf(with(density) { 34.dp.roundToPx() }, constraints.maxWidth)
        val travelPx = constraints.maxWidth - knobPx
        Box(
            Modifier
                .fillMaxSize()
                .then(if (useGlass) Modifier.layerBackdrop(trackBackdrop, reuseContent = true) else Modifier)
                .clip(CircleShape)
                .drawWithCache {
                    val cell = size.height / 3f
                    val columns = if (cell > 0f) ceil(size.width / cell).toInt() else 0
                    val cellSize = Size(cell, cell)
                    val transparent = color.copy(alpha = 0f)
                    val tint = Brush.horizontalGradient(if (isLtr) listOf(transparent, color) else listOf(color, transparent))
                    onDrawBehind {
                        for (row in 0 until 3) {
                            for (column in 0 until columns) {
                                drawRect(
                                    if ((row + column) % 2 == 0) Color.White else Color.Black,
                                    topLeft = Offset(column * cell, row * cell),
                                    size = cellSize,
                                )
                            }
                        }
                        drawRect(tint)
                    }
                },
        )
        val thumbPosition = Modifier
            .offset { IntOffset((travelPx * currentValue).roundToInt(), 0) }
            .size(with(density) { knobPx.toDp() })
        if (appearance.usesRefraction) {
            lensOverlay.Attach(active = { useGlass }) {
                Box(Modifier.align(Alignment.CenterStart).then(thumbPosition)) {
                    Box(
                        Modifier.fillMaxSize()
                            .nativeControlLensGeometry(NativeControlLensStyle.SliderThumb, { animation.pressProgress })
                            .drawPlainBackdrop(
                                backdrop = thumbBackdrop,
                                shape = { CircleShape },
                                effects = {
                                    nativeControlLens(
                                        style = NativeControlLensStyle.SliderThumb,
                                        liftProgress = animation.pressProgress,
                                        isDark = isDark,
                                        tint = color,
                                    )
                                },
                            ),
                    )
                }
            }
        }
        if (!useGlass) {
            Box(
                Modifier.align(Alignment.CenterStart).then(thumbPosition)
                    .graphicsLayer {
                        shadowElevation = 2.dp.toPx()
                        shape = CircleShape
                    }
                    .background(Color.White, CircleShape),
            )
        }
        Box(Modifier.fillMaxSize().pointerInput(knobPx, travelPx, isLtr, animation, appearance.usesRefraction) {
            fun logicalX(x: Float) = if (isLtr) x else size.width - x
            fun update(x: Float) {
                if (travelPx == 0) return
                val next = ((x - knobPx / 2f) / travelPx).coerceIn(0f, 1f)
                if (next != currentValue) currentOnValueChange(next)
            }
            awaitEachGesture {
                val down = awaitFirstDown()
                val center = travelPx * currentValue + knobPx / 2f
                val offset = logicalX(down.position.x) - center
                val startsOnThumb = abs(offset) <= knobPx / 2f
                if (appearance.usesRefraction && startsOnThumb) animation.press()
                var dragging = false
                try {
                    awaitHorizontalControlGesture(
                        down,
                        onTap = { up -> if (!startsOnThumb) update(logicalX(up.position.x)) },
                        onDrag = { _, position, _ ->
                            if (!dragging) {
                                dragging = true
                                if (appearance.usesRefraction && !startsOnThumb) animation.press()
                            }
                            update(logicalX(position.x) - if (startsOnThumb) offset else 0f)
                        },
                    )
                } finally {
                    if (appearance.usesRefraction && (startsOnThumb || dragging)) animation.release()
                }
            }
        })
    }
}

@Composable
private fun ColorDot(
    swatch: Color,
    selectedColor: Color,
    opacity: Float,
    onSelected: (Color) -> Unit,
) {
    val selected = swatch.toArgb() == selectedColor.copy(alpha = 1f).toArgb()
    Box(
        Modifier.size(30.dp).clip(CircleShape).background(swatch).clickable {
            onSelected(swatch.copy(alpha = opacity))
        },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Box(Modifier.size(22.dp).border(2.dp, Color.White, CircleShape))
    }
}

@Composable
private fun SpectrumPicker(onColor: (Color) -> Unit) {
    val spectrum = listOf(0xFFFF3B30, 0xFFFF9500, 0xFFFFCC00, 0xFF34C759, 0xFF00C7BE, 0xFF0088FF, 0xFF5856D6, 0xFFAF52DE, 0xFFFF2D55).map(::Color)
    Row(Modifier.fillMaxSize().clip(ColorPickerSwatchShape)) {
        spectrum.forEach { swatch -> Box(Modifier.weight(1f).fillMaxSize().background(swatch).clickable { onColor(swatch) }) }
    }
}

@Composable
private fun SliderPicker(color: Color, onColor: (Color) -> Unit) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
        listOf("R" to color.red, "G" to color.green, "B" to color.blue).forEachIndexed { index, (label, value) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = IosTypography.headline, modifier = Modifier.width(24.dp))
                GlasmioSlider(value, { next ->
                    onColor(when (index) { 0 -> color.copy(red = next); 1 -> color.copy(green = next); else -> color.copy(blue = next) })
                }, Modifier.weight(1f))
            }
        }
    }
}

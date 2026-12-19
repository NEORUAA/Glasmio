package io.github.neoruaa.glasmio.ui

import android.graphics.Bitmap

import io.github.neoruaa.glasmio.core.*
import io.github.neoruaa.glasmio.glass.*
import io.github.neoruaa.glasmio.icons.*

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.foundation.gestures.drag
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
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
    val close: String = "Close",
    val eyedropper: String = "Eyedropper",
    val saveColor: String = "Save color",
    val red: String = "Red",
    val green: String = "Green",
    val blue: String = "Blue",
    val hex: String = "Hex Color",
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
    eyedropperSource: ImageBitmap? = null,
) {
    var sampling by remember(visible, eyedropperSource) { mutableStateOf(false) }
    var mode by remember { mutableIntStateOf(0) }
    var color by remember { mutableStateOf(selectedColor) }
    var pendingColor by remember { mutableStateOf<Color?>(null) }
    var deliveredColor by remember { mutableStateOf<Color?>(null) }
    val onSelection by rememberUpdatedState(onColorSelected)
    fun publishPendingColor() {
        val pending = pendingColor ?: return
        pendingColor = null
        deliveredColor = pending
        onSelection(pending)
    }
    fun pick(next: Color) {
        color = next
        pendingColor = next
    }
    fun dismiss() {
        publishPendingColor()
        onDismiss()
    }
    LaunchedEffect(Unit) {
        snapshotFlow { pendingColor }.collect { pending ->
            if (pending != null) {
                withFrameNanos { }
                publishPendingColor()
            }
        }
    }
    val opacity = color.alpha
    val scrollState = rememberScrollState()
    LaunchedEffect(visible) {
        if (visible) {
            mode = 0
            scrollState.scrollTo(0)
        }
    }
    LaunchedEffect(visible, selectedColor) {
        if (visible && (pendingColor == null || selectedColor != deliveredColor)) {
            pendingColor = null
            color = selectedColor
        }
    }
    val previewColor = color.copy(alpha = 1f)
    var favorites by rememberSaveable { mutableStateOf(intArrayOf()) }
    val quickColors = remember(favorites) { (favorites.map { Color(it) } + listOf(0xFF34C759, 0xFFFFCC00, 0xFFFF8D28, 0xFFFF383C, 0xFFCB30E0, 0xFF0088FF, 0xFF6155F5, 0xFFFF2D55, 0xFFAC7F5E).map(::Color)).distinctBy { it.toArgb() }.take(9) }

    val sheetState = rememberGlasmioSheetState(
        dragEnabled = true,
        showsGrabber = false,
        expandFittedForKeyboard = true,
    )
    GlasmioBottomSheet(
        onDismissRequest = ::dismiss,
        sheetState = sheetState,
        fitContent = true,
        edgeAttachedInCompactHeight = true,
        visible = visible,
        title = title,
        topBar = {
            GlasmioSheetTopToolbar(
                title = title,
                navigation = {
                    GlasmioSheetToolbarButton(onClick = ::dismiss) { SfIcon("xmark", labels.close) }
                },
                actions = {
                    if (eyedropperSource != null) {
                        GlasmioSheetToolbarButton(onClick = { sampling = !sampling }) {
                            SfIcon("eyedropper", labels.eyedropper, tint = if (sampling) LocalGlassColors.current.accent else LocalGlassColors.current.content)
                        }
                    }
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
                onSelected = {
                    sampling = false
                    mode = it
                },
                onReselect = { sampling = false },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
            // Keep fit-content sheet geometry stable across picker modes.
            Box(Modifier.fillMaxWidth().height(296.dp)) {
                if (sampling && eyedropperSource != null) {
                    Eyedropper(eyedropperSource, labels.eyedropper) { sample ->
                        sampling = false
                        pick(sample.copy(alpha = opacity))
                    }
                } else when (mode) {
                    0 -> ColorPickerGrid(color) { pick(it.copy(alpha = opacity)) }
                    1 -> SpectrumPicker(previewColor, labels.spectrum) { next ->
                        pick(next.copy(alpha = opacity))
                    }
                    else -> SliderPicker(previewColor, labels) { next ->
                        pick(next.copy(alpha = opacity))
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
                ColorChannelSlider(
                    value = opacity,
                    color = previewColor,
                    label = labels.opacity,
                    onValueChange = { next ->
                        pick(color.copy(alpha = next))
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
                                ColorDot(swatch, color, opacity, ::pick)
                            }
                            if (rowIndex == 1) {
                                Box(
                                    Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .clickable(role = Role.Button) {
                                            favorites = (listOf(previewColor.toArgb()) + favorites.toList())
                                                .distinct().take(9).toIntArray()
                                        }
                                        .background(
                                            if (LocalGlassColors.current.isDark) Color(0xFF2C2C2E)
                                            else Color(0xFFE5E5EA),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) { SfIcon("plus", labels.saveColor, size = 17.dp) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorChannelSlider(
    value: Float,
    color: Color,
    label: String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    startColor: Color = color.copy(alpha = 0f),
    endColor: Color = color,
    alphaChannel: Boolean = true,
) {
    val stretch = rememberEndpointStretch()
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
    val lensOverlay = rememberSheetControlLensOverlay()
    val lensSource = rememberControlLensSource(active = appearance.usesRefraction)
    val thumbBackdrop = rememberCombinedBackdrop(lensSource.backdrop, trackBackdrop)
    BoxWithConstraints(
        modifier.swipeBackExcluded()
            .height(34.dp)
            .then(lensSource.modifier)
            .then(lensOverlay?.anchorModifier ?: Modifier)
            .progressSemantics(if (alphaChannel) value else (value * 255f).roundToInt().toFloat(),
                if (alphaChannel) 0f..1f else 0f..255f, if (alphaChannel) 0 else 254)
            .semantics {
                contentDescription = label
                setProgress { requested ->
                    val next = if (alphaChannel) requested.coerceIn(0f, 1f)
                        else if (requested.isFinite()) requested.roundToInt().coerceIn(0, 255) / 255f else return@setProgress false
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
                .elasticTrack(stretch, isLtr)
                .then(if (useGlass) Modifier.layerBackdrop(trackBackdrop, reuseContent = true) else Modifier)
                .clip(CircleShape)
                .drawWithCache {
                    val cell = size.height / 3f
                    val columns = if (cell > 0f) ceil(size.width / cell).toInt() else 0
                    val cellSize = Size(cell, cell)
                    val inset = minOf(size.height, size.width - 1f).coerceAtLeast(0f) / 2f
                    val tint = Brush.horizontalGradient(
                        if (isLtr) listOf(startColor, endColor) else listOf(endColor, startColor),
                        startX = inset, endX = maxOf(inset + 1f, size.width - inset),
                    )
                    onDrawBehind {
                        if (alphaChannel) for (row in 0 until 3) {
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
            .offset {
                val position = travelPx * currentValue
                val shift = stretch.trackOffset(position + knobPx * .5f, (travelPx + knobPx).toFloat(), 20.dp.toPx())
                IntOffset((position + shift).roundToInt(), 0)
            }
            .size(with(density) { knobPx.toDp() })
        PlaceControlLens(lensOverlay.takeIf { appearance.usesRefraction }, active = { useGlass }) {
            Box(Modifier.align(Alignment.CenterStart).then(thumbPosition)) {
                val lens = if (useGlass) Modifier
                    .nativeControlLensGeometry(
                        NativeControlLensStyle.SliderThumb,
                        { animation.pressProgress * stretch.horizontal },
                        { animation.pressProgress * stretch.vertical },
                    )
                    .drawPlainBackdrop(
                        backdrop = thumbBackdrop,
                        shape = { CircleShape },
                        effects = {
                            nativeControlLens(
                                style = NativeControlLensStyle.SliderThumb,
                                liftProgress = animation.pressProgress,
                                isDark = isDark,
                                tint = color,
                                restingColor = Color.Transparent,
                            )
                        },
                    )
                else Modifier
                Box(Modifier.fillMaxSize().then(lens).drawBehind {
                    val rest = if (useGlass) (1f - animation.pressProgress).coerceIn(0f, 1f) else 1f
                    if (rest > 0f) {
                        val rim = minOf(3.dp.toPx(), size.minDimension / 2f)
                        val radius = (size.minDimension - rim) / 2f
                        drawCircle(Color.Black, radius, alpha = .16f * rest, style = Stroke(rim + 1.dp.toPx()))
                        drawCircle(Color.White, radius, alpha = rest, style = Stroke(rim))
                    }
                })
            }
        }
        Box(Modifier.fillMaxSize().pointerInput(knobPx, travelPx, isLtr, animation, appearance.usesRefraction) {
            fun logicalX(x: Float) = if (isLtr) x else size.width - x
            fun update(x: Float) {
                if (travelPx == 0) return
                val raw = (x - knobPx / 2f) / travelPx
                val progress = raw.coerceIn(0f, 1f)
                val next = if (alphaChannel) progress else (progress * 255).roundToInt() / 255f
                stretch.drag((raw - progress) * travelPx, 20.dp.toPx())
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
                    stretch.release()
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
        Modifier.size(30.dp).clip(CircleShape).background(swatch).swatchLabel(swatch, selectedColor).clickable {
            onSelected(swatch.copy(alpha = opacity))
        },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Box(Modifier.size(22.dp).border(2.dp, Color.White, CircleShape))
    }
}

@Composable
private fun Eyedropper(source: ImageBitmap, label: String, onPick: (Color) -> Unit) {
    var cursor by remember(source) { mutableStateOf<Offset?>(null) }
    val latest by rememberUpdatedState(onPick)
    Box(Modifier.fillMaxSize().clip(ColorPickerSwatchShape)) {
        Image(
            source, label, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().pointerInput(source) {
                val pixel = IntArray(1)
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    cursor = down.position
                    try {
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (change.isConsumed) break
                            val position = change.position
                            cursor = position
                            if (change.changedToUp()) {
                                change.consume()
                                if (position.x in 0f..size.width.toFloat() && position.y in 0f..size.height.toFloat()) {
                                    val scale = maxOf(size.width.toFloat() / source.width, size.height.toFloat() / source.height)
                                    val column = (source.width / 2f + (position.x - size.width / 2f) / scale).toInt()
                                    val row = (source.height / 2f + (position.y - size.height / 2f) / scale).toInt()
                                    source.readPixels(pixel, column.coerceIn(0, source.width - 1), row.coerceIn(0, source.height - 1), 1, 1)
                                    latest(Color(pixel[0]))
                                }
                                break
                            }
                            if (change.positionChanged()) change.consume()
                        }
                    } finally {
                        cursor = null
                    }
                }
            },
        )
        Canvas(Modifier.fillMaxSize()) {
            cursor?.let { drawCircle(Color.White, 12.dp.toPx(), it, style = Stroke(2.dp.toPx())) }
        }
    }
}

@Composable
private fun ColorPickerGrid(color: Color, onPick: (Color) -> Unit) {
    val opaqueColor = color.copy(alpha = 1f).toArgb()
    val rowIndex = IosColorGrid.indexOfFirst { row -> row.any { it.toArgb() == opaqueColor } }
    val columnIndex = IosColorGrid.getOrNull(rowIndex)?.indexOfFirst { it.toArgb() == opaqueColor } ?: -1
    val frameColor = if (LocalGlassColors.current.isDark) Color.Black else Color.White
    Box(
        Modifier.fillMaxSize().drawWithCache {
            if (rowIndex < 0 || columnIndex < 0) {
                onDrawBehind {}
            } else {
                val columnCount = IosColorGrid[rowIndex].size
                val cellWidth = size.width / columnCount
                val cellHeight = size.height / IosColorGrid.size
                val left = columnIndex * cellWidth
                val top = rowIndex * cellHeight
                val bounds = Rect(left, top, left + cellWidth, top + cellHeight)
                val firstRow = rowIndex == 0
                val lastRow = rowIndex == IosColorGrid.lastIndex
                val firstColumn = columnIndex == 0
                val lastColumn = columnIndex == columnCount - 1
                fun radius(outerCorner: Boolean) = CornerRadius(
                    if (outerCorner) minOf(18.dp.toPx(), cellWidth, cellHeight) else 1.dp.toPx(),
                )
                val frame = Path().apply {
                    addRoundRect(
                        RoundRect(
                            bounds,
                            topLeft = radius(firstRow && firstColumn),
                            topRight = radius(firstRow && lastColumn),
                            bottomRight = radius(lastRow && lastColumn),
                            bottomLeft = radius(lastRow && firstColumn),
                        ),
                    )
                }.asAndroidPath()
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    style = android.graphics.Paint.Style.STROKE
                    strokeWidth = 2.5.dp.toPx()
                    this.color = frameColor.toArgb()
                    setShadowLayer(4.dp.toPx(), 0f, 0f, 0x33000000)
                }
                onDrawWithContent {
                    drawContent()
                    drawIntoCanvas { it.nativeCanvas.drawPath(frame, paint) }
                }
            }
        },
    ) {
        Column(Modifier.fillMaxSize().clip(ColorPickerSwatchShape)) {
            IosColorGrid.forEach { row ->
                Row(Modifier.fillMaxWidth().weight(1f)) {
                    row.forEach { swatch ->
                        Box(
                            Modifier.weight(1f).fillMaxSize().background(swatch).swatchLabel(swatch, color)
                                .clickable { onPick(swatch) },
                        )
                    }
                }
            }
        }
    }
}

private fun Modifier.swatchLabel(swatch: Color, current: Color) = semantics {
    contentDescription = "#%06X".format(swatch.toArgb() and 0xffffff)
    selected = swatch.toArgb() == current.copy(alpha = 1f).toArgb()
}

@Composable
fun GlasmioColorWell(
    color: Color,
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val ring = remember { Brush.sweepGradient((0..6).map { Color.hsv(it * 60f, .86f, 1f) }) }
    Box(
        modifier.size(34.dp).clip(CircleShape).border(3.dp, ring, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics {
                this.contentDescription = contentDescription
                stateDescription = "#%08X".format(color.toArgb())
            }.padding(5.dp).background(color, CircleShape),
    )
}

@Composable
private fun SpectrumPicker(color: Color, label: String, onColor: (Color) -> Unit) {
    val spectrum = remember {
        val side = 256
        val shades = List(side) { spectrumShade((it + .5f) / side) }
        val hues = List(side) { spectrumHue((it + .5f) / side) }
        val pixels = IntArray(side * side) { index ->
            val hue = hues[index / side]
            val (scale, bias) = shades[index % side]
            Color(hue.red * scale + bias, hue.green * scale + bias, hue.blue * scale + bias).toArgb()
        }
        Bitmap.createBitmap(pixels, side, side, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
    val selectedPosition = remember(color) { spectrumPositionOf(color) }
    val latest by rememberUpdatedState(onColor)
    var pickedPoint by remember { mutableStateOf<Pair<Color, Offset>?>(null) }
    Canvas(
        Modifier.fillMaxSize().clip(ColorPickerSwatchShape)
            .semantics { contentDescription = label }
            .pointerInput(Unit) {
                fun pick(position: Offset) {
                    val horizontal = (position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val vertical = (position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val point = Offset(horizontal, vertical)
                    val picked = spectrumColorAt(point)
                    pickedPoint = picked to point
                    latest(picked)
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    pick(down.position)
                    drag(down.id) { change ->
                        change.consume()
                        pick(change.position)
                    }
                }
            },
    ) {
        drawImage(spectrum, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
        val cursor = pickedPoint?.takeIf { it.first.toArgb() == color.toArgb() }?.second
            ?: selectedPosition
        val center = Offset(cursor.x * size.width, cursor.y * size.height)
        drawCircle(Color.Black.copy(.4f), 11.dp.toPx(), center, style = Stroke(4.dp.toPx()))
        drawCircle(Color.White, 11.dp.toPx(), center, style = Stroke(2.dp.toPx()))
    }
}

@Composable
private fun SliderPicker(color: Color, labels: GlasmioColorPickerLabels, onColor: (Color) -> Unit) {
    val channels = remember(labels) { listOf(labels.red, labels.green, labels.blue) }
    val current by rememberUpdatedState(color)
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
        channels.forEachIndexed { index, label ->
            fun channel(next: Float) = when (index) {
                0 -> current.copy(red = next)
                1 -> current.copy(green = next)
                else -> current.copy(blue = next)
            }
            val value = when (index) {
                0 -> color.red
                1 -> color.green
                else -> color.blue
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(label.uppercase(), style = IosTypography.footnote, color = LocalGlassColors.current.secondaryContent)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    ColorChannelSlider(
                        value, color, label, { onColor(channel(it)) }, Modifier.weight(1f),
                        startColor = channel(0f), endColor = channel(1f), alphaChannel = false,
                    )
                    ChannelField(label, (value * 255).roundToInt().toString(), false) { onColor(channel(it / 255f)) }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(labels.hex, style = IosTypography.body)
            ChannelField(labels.hex, "%06X".format(color.toArgb() and 0xffffff), true) {
                onColor(Color(it or 0xff000000.toInt()))
            }
        }
    }
}

@Composable
private fun ChannelField(label: String, value: String, hex: Boolean, onValue: (Int) -> Unit) {
    var draft by remember { mutableStateOf<String?>(null) }
    var lastEdit by remember { mutableStateOf(value) }
    LaunchedEffect(value) { if (value != lastEdit) draft = null }
    val focus = LocalFocusManager.current
    val colors = LocalGlassColors.current
    BasicTextField(
        value = draft ?: value,
        onValueChange = { input ->
            val text = input.removePrefix("#").uppercase()
            val radix = if (hex) 16 else 10
            if (text.length <= (if (hex) 6 else 3) && text.all { it.digitToIntOrNull(radix) != null }) {
                val number = text.toIntOrNull(radix)
                if (number == null || hex || number <= 255) {
                    draft = text
                    if (number != null && (!hex || text.length == 6)) {
                        lastEdit = if (hex) text else number.toString()
                        onValue(number)
                    }
                }
            }
        },
        modifier = Modifier.width(if (hex) 108.dp else 72.dp)
            .background(colors.elevatedBackground, ConvexCapsule)
            .onFocusChanged { if (!it.isFocused) draft = null }
            .semantics { contentDescription = if (hex) label else "$label (0–255)" }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        textStyle = IosTypography.headline.copy(color = colors.content, textAlign = TextAlign.Center, fontFeatureSettings = "'tnum' 1"),
        cursorBrush = SolidColor(colors.accent),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (hex) KeyboardType.Ascii else KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
    )
}

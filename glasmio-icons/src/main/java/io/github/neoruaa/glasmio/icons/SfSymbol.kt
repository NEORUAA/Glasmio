package io.github.neoruaa.glasmio.icons

import androidx.annotation.RestrictTo
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.isUnspecified
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import java.lang.ref.WeakReference
import java.util.WeakHashMap
import kotlin.math.roundToInt

/** Code points are resolved by the SF Symbols CLI using exact-name matching. */
@Immutable
enum class SfSymbol(
    val systemName: String,
    val codePoint: Int,
    val autoMirrored: Boolean = false,
) {
    House("house", 0x10039E),
    HouseFilled("house.fill", 0x10039F),
    MusicHouse("music.house", 0x1004BC),
    MusicHouseFilled("music.house.fill", 0x1004BD),
    SquareStack("square.stack", 0x10040B),
    SquareStackFilled("square.stack.fill", 0x10040C),
    Layers("square.3.layers.3d", 0x100BF0),
    InfoCircle("info.circle", 0x100174),
    Sparkles("sparkles", 0x1001BF),
    MusicNote("music.note", 0x10046A),
    MusicNoteSquareStackFilled("music.note.square.stack.fill", 0x10343A),
    RadioWaves("dot.radiowaves.left.and.right", 0x100319),
    RadioFilled("radio.fill", 0x100A95),
    Safari("safari", 0x1003AC),
    SafariFilled("safari.fill", 0x1003AD),
    MusicNoteList("music.note.list", 0x10046C),
    Microphone("mic", 0x1002B0),
    Heart("heart", 0x1002B4),
    Star("star", 0x1002C2),
    StarFilled("star.fill", 0x1002C3),
    Download("arrow.down.circle", 0x100078),
    DownloadFilled("arrow.down.circle.fill", 0x100079),
    Cloud("icloud", 0x10030B),
    CloudFilled("icloud.fill", 0x10030C),
    Clock("clock", 0x10042B),
    ClockFilled("clock.fill", 0x10042C),
    ArrowClockwise("arrow.clockwise", 0x100148),
    Warning("exclamationmark.triangle", 0x1001FE),
    Search("magnifyingglass", 0x1002AB),
    Settings("gear", 0x10035F),
    Gearshape("gearshape", 0x1008CB),
    PersonFilled("person.fill", 0x10026A),
    Waveform("waveform", 0x10066B),
    PlayFilled("play.fill", 0x100284),
    PauseFilled("pause.fill", 0x100286),
    ForwardFilled("forward.fill", 0x10028C),
    BackwardFilled("backward.fill", 0x10028A),
    Ellipsis("ellipsis", 0x100360),
    Close("xmark", 0x100184),
    ChevronBack("chevron.left", 0x100189, autoMirrored = true),
}

private data class SfGlyphDrawCache(
    val paint: Paint,
    val bounds: Rect,
    val glyph: String,
    val inkBounds: RectF?,
)

/** Shared lazily by font, with weak ownership so a replaced provider can be released. */
private class SfGlyphCoverage(typeface: Typeface) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.typeface = typeface }
    private val supported = mutableMapOf<Int, Boolean>()

    fun hasGlyph(codePoint: Int): Boolean = supported.getOrPut(codePoint) {
        paint.hasGlyph(String(Character.toChars(codePoint)))
    }
}

private val sfGlyphCoverage = WeakHashMap<Typeface, WeakReference<SfGlyphCoverage>>()

@Composable
private fun rememberSfGlyphCoverage(typeface: Typeface?): SfGlyphCoverage? = remember(typeface) {
    typeface?.let { font ->
        synchronized(sfGlyphCoverage) {
            sfGlyphCoverage[font]?.get() ?: SfGlyphCoverage(font).also {
                sfGlyphCoverage[font] = WeakReference(it)
            }
        }
    }
}

val LocalSfToolbarSymbols = staticCompositionLocalOf { false }

/** Inherits an animated weight for symbols without an explicit weight. */
@get:RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
val LocalSfIconVariableWeight = compositionLocalOf<Float?> { null }

@get:RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
val LocalOptionTrailingIconInset = staticCompositionLocalOf { 0.dp }

/**
 * Renders an SF symbol with [size] as its layout slot and [fontSize] as its typographic size.
 * [inkHeight] normalizes measured glyph height before optional slot fitting.
 * Disable [fitGlyphToBounds] to preserve native glyph metrics, including ink outside the slot.
 * Toolbar symbols skip slot fitting; vector fallbacks use the layout slot.
 */
@Composable
fun SfIcon(
    symbol: SfSymbol,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalGlasmioIconTint.current(),
    size: Dp = 24.dp,
    fontSize: TextUnit = TextUnit.Unspecified,
    weight: FontWeight? = null,
    mirrored: Boolean = false,
    fontFeatureSettings: String = "'ss16' 1",
    fitGlyphToBounds: Boolean = true,
    inkHeight: Dp? = null,
) {
    SfIconContent(
        symbol.systemName, symbol.codePoint, contentDescription,
        Modifier.offset(x = -LocalOptionTrailingIconInset.current).then(modifier), tint, size, fontSize,
        weight, mirrored && symbol.autoMirrored, fontFeatureSettings, fitGlyphToBounds, inkHeight,
    )
}

/** String-name overload of [SfIcon], with the same layout and glyph-fitting behavior. */
@Composable
fun SfIcon(
    systemName: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalGlasmioIconTint.current(),
    size: Dp = 24.dp,
    fontSize: TextUnit = TextUnit.Unspecified,
    weight: FontWeight? = null,
    mirrored: Boolean = false,
    fontFeatureSettings: String = "'ss16' 1",
    fitGlyphToBounds: Boolean = true,
    inkHeight: Dp? = null,
) {
    val fontCodePoint = LocalGlasmioSymbolTypeface.current?.let { SfSymbolCatalog.codePointOrNull(systemName) }
    SfIconContent(
        systemName, fontCodePoint, contentDescription,
        Modifier.offset(x = -LocalOptionTrailingIconInset.current).then(modifier), tint, size,
        fontSize, weight, mirrored, fontFeatureSettings, fitGlyphToBounds, inkHeight,
    )
}

/** Draws the selection mark with its visible stroke at the start of the icon slot. */
@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
@Composable
fun SfLeadingCheckmark(size: Dp, weight: FontWeight, tint: Color, modifier: Modifier = Modifier) {
    SfIconContent(
        systemName = "checkmark",
        codePoint = SfSymbolCatalog.codePointOrNull("checkmark"),
        contentDescription = null,
        modifier = modifier,
        tint = tint,
        size = size,
        fontSize = TextUnit.Unspecified,
        weight = weight,
        mirrored = false,
        features = "'ss16' 1",
        fitGlyphToBounds = true,
        inkHeight = null,
        alignInkToStart = true,
    )
}

internal fun DrawScope.symbolInkCenterX(inkWidth: Float, alignInkToStart: Boolean): Float = when {
    !alignInkToStart -> center.x
    layoutDirection == LayoutDirection.Ltr -> inkWidth / 2f
    else -> size.width - inkWidth / 2f
}

private fun resolveSymbolFontSize(size: Dp, fontSize: TextUnit, toolbar: Boolean): TextUnit {
    if (!fontSize.isUnspecified) return fontSize
    // UIKit's navigation bar uses Body (17 pt), Medium, Large in its standard icon slot.
    // Scale the point size together with intentionally smaller/larger layout slots.
    return (size.value * if (toolbar) 17f / 24f else 1f).sp
}

@Composable
private fun SfIconContent(
    systemName: String,
    codePoint: Int?,
    contentDescription: String?,
    modifier: Modifier,
    tint: Color,
    size: Dp,
    fontSize: TextUnit,
    weight: FontWeight?,
    mirrored: Boolean,
    features: String,
    fitGlyphToBounds: Boolean,
    inkHeight: Dp?,
    alignInkToStart: Boolean = false,
) {
    val toolbar = LocalSfToolbarSymbols.current
    val mirrorInLayout = mirrored && LocalLayoutDirection.current == LayoutDirection.Rtl
    val variableWeight = if (weight == null) LocalSfIconVariableWeight.current else null
    val iconWeight = weight ?: variableWeight?.let { FontWeight(it.roundToInt()) }
        ?: if (toolbar) FontWeight.Medium else FontWeight.Normal
    val density = LocalDensity.current
    val requestedSize = with(density) { resolveSymbolFontSize(size, fontSize, toolbar).toPx() }
    val slotSize = with(density) { size.toPx() }
    val requestedInkHeight = with(density) { inkHeight?.toPx() }
    val fitToSlot = fitGlyphToBounds && !toolbar
    val baseTypeface = LocalGlasmioSymbolTypeface.current
    val coverage = rememberSfGlyphCoverage(baseTypeface)
    val nativeGlyph = if (baseTypeface != null && codePoint != null && coverage?.hasGlyph(codePoint) == true) {
        rememberSfFontGlyph(
            baseTypeface, codePoint, iconWeight, requestedSize, slotSize, requestedInkHeight,
            features, fitToSlot,
            weightAxis = variableWeight ?: iconWeight.weight.toFloat().takeIf { systemName == "progress.indicator" },
            measureInk = alignInkToStart,
        )
    } else null
    if (nativeGlyph == null) {
        val resolver = LocalGlasmioIconResolver.current
        if (resolver !== MaterialGlasmioIconResolver) {
            resolver.resolve(systemName)?.let { customIcon ->
                GlasmioResolvedIcon(customIcon, contentDescription, modifier, tint, size, mirrorInLayout, alignInkToStart)
                return
            }
        }
    }
    // Keep the font as the renderer throughout a weight animation when it covers the symbol.
    val vector = if (variableWeight != null && nativeGlyph != null) null
    else rememberSfComposeGlyph(systemName, iconWeight, features, keepPreviousWeight = variableWeight != null)
    if (vector == null && nativeGlyph == null) {
        GlasmioResolvedIcon(MaterialGlasmioIconResolver.resolve(systemName), contentDescription, modifier,
            tint, size, mirrorInLayout, alignInkToStart)
        return
    }
    val iconModifier = modifier.size(size).clearAndSetSemantics {
        if (contentDescription != null) this.contentDescription = contentDescription
    }.then(if (mirrorInLayout) Modifier.scale(-1f, 1f) else Modifier)
    if (vector != null) {
        SfComposeIcon(
            vector, iconModifier, tint, size, requestedSize, requestedInkHeight,
            fitToSlot, nativeGlyph?.bounds, alignInkToStart,
        )
    } else if (nativeGlyph != null) {
        Canvas(iconModifier) {
            drawIntoCanvas { canvas ->
                val bounds = nativeGlyph.bounds
                val ink = nativeGlyph.inkBounds
                nativeGlyph.paint.color = tint.toArgb()
                val width = ink?.width() ?: bounds.width().toFloat()
                val x = symbolInkCenterX(width, alignInkToStart) - (ink?.centerX() ?: bounds.exactCenterX())
                val baseline = center.y - bounds.exactCenterY()
                canvas.nativeCanvas.drawText(nativeGlyph.glyph, x, baseline, nativeGlyph.paint)
            }
        }
    }
}

@Composable
private fun rememberSfFontGlyph(
    baseTypeface: Typeface,
    codePoint: Int,
    weight: FontWeight,
    requestedSize: Float,
    iconSize: Float,
    requestedInkHeight: Float?,
    features: String,
    fitToSlot: Boolean,
    weightAxis: Float?,
    measureInk: Boolean,
): SfGlyphDrawCache {
    val glyph = remember(codePoint) { String(Character.toChars(codePoint)) }
    return remember(
        baseTypeface, weight, glyph, requestedSize, iconSize, fitToSlot,
        features, requestedInkHeight, weightAxis, measureInk,
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = baseTypeface
            if (weightAxis == null || !setFontVariationSettings("'wght' $weightAxis")) {
                typeface = Typeface.create(baseTypeface, weight.weight, false)
            }
            textSize = requestedSize
            textAlign = Paint.Align.LEFT
            fontFeatureSettings = features
        }
        val bounds = Rect()
        paint.getTextBounds(glyph, 0, glyph.length, bounds)
        if (requestedInkHeight != null && requestedInkHeight.isFinite() &&
            requestedInkHeight > 0f && bounds.height() > 0
        ) {
            paint.textSize *= requestedInkHeight / bounds.height()
            paint.getTextBounds(glyph, 0, glyph.length, bounds)
        }
        val safeWidth = iconSize * 0.88f
        val safeHeight = iconSize * 0.88f
        val scale = if (fitToSlot) minOf(
            1f,
            safeWidth / bounds.width().coerceAtLeast(1),
            safeHeight / bounds.height().coerceAtLeast(1),
        ) else 1f
        if (scale < 1f) {
            paint.textSize *= scale
            paint.getTextBounds(glyph, 0, glyph.length, bounds)
        }
        val inkBounds = if (measureInk) {
            val path = Path()
            paint.getTextPath(glyph, 0, glyph.length, 0f, 0f, path)
            RectF().apply { path.computeBounds(this, true) }.takeUnless { it.isEmpty }
        } else null
        SfGlyphDrawCache(paint, bounds, glyph, inkBounds)
    }
}

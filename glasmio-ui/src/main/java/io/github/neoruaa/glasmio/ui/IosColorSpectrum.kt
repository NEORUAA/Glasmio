package io.github.neoruaa.glasmio.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces

private val spectrumHueCurve = CubicBezierEasing(.47f, 0f, .68f, 1f)
private val inverseSpectrumHueCurve = CubicBezierEasing(0f, .47f, 1f, .68f)
private val spectrumShadeCurve = CubicBezierEasing(.42f, .1f, .83f, .95f)
private val inverseSpectrumShadeCurve = CubicBezierEasing(.1f, .42f, .95f, .83f)

internal fun spectrumHue(vertical: Float): Color {
    val phase = vertical.coerceIn(0f, 1f) * 6f
    return when (phase.toInt()) {
        0 -> Color(1f, spectrumHueCurve.transform(phase), 0f)
        1 -> Color(spectrumHueCurve.transform(2f - phase), 1f, 0f)
        2 -> Color(0f, 1f, spectrumHueCurve.transform(phase - 2f))
        3 -> Color(0f, spectrumHueCurve.transform(4f - phase), 1f)
        4 -> Color(spectrumHueCurve.transform(phase - 4f), 0f, 1f)
        else -> Color(1f, 0f, maxOf(1f / 255f, spectrumHueCurve.transform(6f - phase)))
    }
}

internal fun spectrumShade(horizontal: Float): Pair<Float, Float> {
    val position = horizontal.coerceIn(0f, 1f) * 2f
    return if (position < 1f) {
        val strength = spectrumShadeCurve.transform(position)
        strength to 1f - strength
    } else {
        (1f - spectrumShadeCurve.transform(position - 1f)) to 0f
    }
}

internal fun spectrumColorAt(position: Offset): Color {
    val hue = spectrumHue(position.y)
    val (scale, bias) = spectrumShade(position.x)
    return Color(hue.red * scale + bias, hue.green * scale + bias, hue.blue * scale + bias)
}

internal fun spectrumPositionOf(color: Color): Offset {
    val rgb = color.convert(ColorSpaces.Srgb)
    val maximum = maxOf(rgb.red, rgb.green, rgb.blue)
    val minimum = minOf(rgb.red, rgb.green, rgb.blue)
    val chroma = maximum - minimum
    fun hueFraction(channel: Float): Float = inverseSpectrumHueCurve.transform(
        ((channel - minimum) / chroma).coerceIn(0f, 1f),
    )
    val phase = when {
        chroma == 0f -> 0f
        maximum == rgb.red -> if (rgb.green >= rgb.blue) hueFraction(rgb.green) else 6f - hueFraction(rgb.blue)
        maximum == rgb.green -> if (rgb.blue >= rgb.red) 2f + hueFraction(rgb.blue) else 2f - hueFraction(rgb.red)
        else -> if (rgb.red >= rgb.green) 4f + hueFraction(rgb.red) else 4f - hueFraction(rgb.green)
    }
    val darkness = 1f - maximum
    val horizontal = if (minimum > darkness) {
        inverseSpectrumShadeCurve.transform(1f - minimum) / 2f
    } else {
        (1f + inverseSpectrumShadeCurve.transform(darkness)) / 2f
    }
    return Offset(horizontal, phase / 6f)
}

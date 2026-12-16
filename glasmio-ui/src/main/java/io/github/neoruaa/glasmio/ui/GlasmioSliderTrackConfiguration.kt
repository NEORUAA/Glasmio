package io.github.neoruaa.glasmio.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.util.lerp
import kotlin.math.abs
import kotlin.math.roundToInt

/** The appearance of a [GlasmioSlider], corresponding to UISlider.Style. */
enum class GlasmioSliderStyle { Default, Thumbless }

/**
 * The scale and selectable region of a [GlasmioSlider]. Positions are fractions of its
 * value range, so 0 and 1 always describe the two ends of the track.
 */
@Immutable
data class GlasmioSliderTrackConfiguration(
    val ticks: List<Tick>,
    val allowsTickValuesOnly: Boolean = true,
    val neutralValue: Float = 0f,
    val enabledRange: ClosedFloatingPointRange<Float> = 0f..1f,
) {
    /** A detent's normalized [position] and optional accessibility [title]. */
    @Immutable
    data class Tick(val position: Float, val title: String? = null) {
        init {
            require(position in 0f..1f) { "Slider tick positions must be in 0..1." }
        }
    }

    constructor(
        numberOfTicks: Int,
        allowsTickValuesOnly: Boolean = true,
        neutralValue: Float = 0f,
        enabledRange: ClosedFloatingPointRange<Float> = 0f..1f,
    ) : this(evenlySpacedTicks(numberOfTicks), allowsTickValuesOnly, neutralValue, enabledRange)

    init {
        require(neutralValue in 0f..1f) { "Slider neutral position must be in 0..1." }
        require(enabledRange.start in 0f..1f && enabledRange.endInclusive in enabledRange.start..1f) {
            "Slider enabled range must have ordered bounds in 0..1."
        }
    }
}

private fun evenlySpacedTicks(count: Int): List<GlasmioSliderTrackConfiguration.Tick> {
    require(count >= 0) { "Slider tick count must be nonnegative." }
    return List(count) { index ->
        GlasmioSliderTrackConfiguration.Tick(index.toFloat() / (count - 1).coerceAtLeast(1))
    }
}

internal class SliderScale(
    private val range: ClosedFloatingPointRange<Float>,
    configuration: GlasmioSliderTrackConfiguration?,
) {
    val enabledRange = configuration?.enabledRange ?: 0f..1f
    val neutral = configuration?.neutralValue ?: 0f
    val ticks = configuration?.ticks.orEmpty().distinctBy { it.position }.sortedBy { it.position }
    private val enabledTicks = ticks.filter { it.position in enabledRange }
    private val detents = if (configuration?.allowsTickValuesOnly == true) enabledTicks else emptyList()
    val snapsToTicks = detents.isNotEmpty()
    private val enabledValueRange = value(enabledRange.start)..value(enabledRange.endInclusive)
    private val selectableValues = if (snapsToTicks) {
        buildList {
            add(enabledValueRange.start)
            detents.forEach { add(value(it.position)) }
            add(enabledValueRange.endInclusive)
        }.distinct()
    } else emptyList()

    // Android accessibility derives each adjustment from the progress range and step count.
    // Index irregular stops so that an increment always reaches the adjacent stop.
    val usesIndexedAccessibility = selectableValues.size == 2 || (selectableValues.size >= 3 &&
        selectableValues.indices.any { index ->
            val fraction = (selectableValues[index] - enabledValueRange.start) /
                (enabledValueRange.endInclusive - enabledValueRange.start)
            abs(fraction - index.toFloat() / selectableValues.lastIndex) > 0.000001f
        })
    val accessibilityRange = if (usesIndexedAccessibility) 0f..selectableValues.lastIndex.toFloat() else enabledValueRange
    val accessibilitySteps = (selectableValues.size - 2).coerceAtLeast(0)

    fun progress(value: Float): Float = (value.coerceIn(range) - range.start) / (range.endInclusive - range.start)
    fun value(progress: Float): Float = lerp(range.start, range.endInclusive, progress.coerceIn(0f, 1f))

    fun resolve(requested: Float): Float {
        val bounded = requested.coerceIn(enabledValueRange)
        if (bounded == enabledValueRange.start || bounded == enabledValueRange.endInclusive) return bounded
        val position = progress(bounded)
        val selection = select(position)
        return if (selection == position) bounded else value(selection)
    }

    fun select(progress: Float): Float {
        val bounded = progress.coerceIn(enabledRange)
        if (bounded == enabledRange.start || bounded == enabledRange.endInclusive) return bounded
        return detents.minByOrNull { abs(it.position - bounded) }?.position ?: bounded
    }

    fun drag(progress: Float, magnetRadius: Float): Float {
        val bounded = select(progress)
        if (snapsToTicks || enabledTicks.isEmpty()) return bounded
        val before = enabledTicks.lastOrNull { it.position <= bounded }
        val after = enabledTicks.firstOrNull { it.position >= bounded }
        val start = before?.position ?: enabledRange.start
        val end = after?.position ?: enabledRange.endInclusive
        if (start == end) return start

        // Reserve a small dwell around a tick while still traversing the entire gap.
        val padding = magnetRadius.coerceAtMost((end - start) / 4f)
        val inputStart = if (before == null) start else start + padding
        val inputEnd = if (after == null) end else end - padding
        return lerp(start, end, ((bounded - inputStart) / (inputEnd - inputStart)).coerceIn(0f, 1f))
    }

    fun tickAt(progress: Float): GlasmioSliderTrackConfiguration.Tick? =
        ticks.firstOrNull { abs(it.position - progress) < 0.000001f }

    fun adjust(progress: Float, increase: Boolean): Float = when {
        !snapsToTicks -> select(progress + if (increase) .05f else -.05f)
        increase -> detents.firstOrNull { it.position > progress + 0.000001f }?.position ?: enabledRange.endInclusive
        else -> detents.lastOrNull { it.position < progress - 0.000001f }?.position ?: enabledRange.start
    }

    fun accessibilityProgress(displayedValue: Float): Float = if (usesIndexedAccessibility) {
        selectableValues.indices.minBy { abs(selectableValues[it] - displayedValue) }.toFloat()
    } else displayedValue

    fun valueForAccessibility(requested: Float, displayedValue: Float): Float {
        if (!usesIndexedAccessibility) return resolve(requested)
        val index = if (selectableValues.size == 2) {
            // With no intermediate steps Android sends a fractional adjustment (0.05 or 0.95).
            val current = accessibilityProgress(displayedValue)
            if (requested == current) return displayedValue
            if (requested > current) 1 else 0
        } else requested.roundToInt().coerceIn(selectableValues.indices)
        return selectableValues[index]
    }
}

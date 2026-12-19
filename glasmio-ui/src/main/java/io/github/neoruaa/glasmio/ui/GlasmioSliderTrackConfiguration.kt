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

private const val TickSnappingDistance = .05f

internal class SliderScale(
    private val range: ClosedFloatingPointRange<Float>,
    configuration: GlasmioSliderTrackConfiguration?,
) {
    val enabledRange = configuration?.enabledRange ?: 0f..1f
    val neutral = configuration?.neutralValue ?: 0f
    val ticks = configuration?.ticks.orEmpty().distinctBy { it.position }.sortedBy { it.position }
    private val enabledTicks = ticks.filter { it.position in enabledRange }
    private val detents = if (configuration?.allowsTickValuesOnly == true && ticks.isNotEmpty()) {
        buildList {
            add(enabledRange.start)
            enabledTicks.forEach { add(it.position) }
            add(enabledRange.endInclusive)
        }.distinct()
    } else emptyList()
    val snapsToTicks = detents.isNotEmpty()
    val hasDragDetents = snapsToTicks || enabledTicks.isNotEmpty()
    private val enabledValueRange = value(enabledRange.start)..value(enabledRange.endInclusive)
    private val selectableValues = detents.map(::value).distinct()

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
        if (!snapsToTicks) return bounded
        return detents[nearestIndex(detents.binarySearch(bounded), detents.size, bounded) { detents[it] }]
    }

    fun drag(progress: Float): Float {
        val bounded = select(progress)
        if (snapsToTicks) return bounded
        return magneticTick(progress)?.coerceIn(enabledRange) ?: bounded
    }

    fun dragPresentation(progress: Float, selection: Float): Float {
        if (!snapsToTicks) {
            val tick = magneticTick(progress) ?: return progress
            return elasticPresentation(progress, tick, TickSnappingDistance)
        }
        // The outer endpoint has no elastic interval on its outward side.
        // Preserve the raw position there for the track's rubber-band stage.
        if (progress !in enabledRange) return progress
        val delta = progress.coerceIn(enabledRange) - selection
        if (delta == 0f) return selection
        val index = detents.binarySearch(selection)
        val neighbor = detents.getOrNull(index + if (delta > 0f) 1 else -1) ?: return selection
        val halfGap = abs(neighbor - selection) / 2f
        return elasticPresentation(selection + delta, selection, halfGap)
    }

    private fun magneticTick(progress: Float): Float? {
        if (enabledTicks.isEmpty()) return null
        val match = enabledTicks.binarySearchBy(progress) { it.position }
        val nearest = enabledTicks[nearestIndex(match, enabledTicks.size, progress) { enabledTicks[it].position }].position
        return nearest.takeIf { abs(it - progress) < TickSnappingDistance }
    }

    private fun elasticPresentation(progress: Float, target: Float, radius: Float): Float {
        val fraction = ((progress - target) / radius).coerceIn(-1f, 1f)
        val square = fraction * fraction
        return target + radius * fraction * square * square
    }

    private inline fun nearestIndex(match: Int, count: Int, position: Float, at: (Int) -> Float): Int {
        if (match >= 0) return match
        val right = -match - 1
        if (right == 0) return 0
        if (right == count) return count - 1
        return if (position - at(right - 1) <= at(right) - position) right - 1 else right
    }

    fun tickAt(progress: Float): GlasmioSliderTrackConfiguration.Tick? {
        if (ticks.isEmpty()) return null
        var low = 0
        var high = ticks.size
        while (low < high) {
            val middle = (low + high) ushr 1
            if (progress - ticks[middle].position >= 0.000001f) low = middle + 1 else high = middle
        }
        return ticks.getOrNull(low)?.takeIf { abs(it.position - progress) < 0.000001f }
    }

    fun adjust(progress: Float, increase: Boolean): Float {
        if (!snapsToTicks) {
            val increment = if (enabledTicks.isEmpty()) .05f else .01f
            return select(progress + if (increase) increment else -increment)
        }
        val match = detents.binarySearch(progress + if (increase) .000001f else -.000001f)
        val next = if (match >= 0) match + 1 else -match - 1
        val previous = if (match >= 0) match - 1 else -match - 2
        return detents[(if (increase) next else previous).coerceIn(detents.indices)]
    }

    fun accessibilityProgress(displayedValue: Float): Float = if (usesIndexedAccessibility) {
        val match = selectableValues.binarySearch(displayedValue)
        if (match >= 0) match.toFloat() else {
            val right = (-match - 1).coerceIn(1, selectableValues.lastIndex)
            if (displayedValue - selectableValues[right - 1] <= selectableValues[right] - displayedValue)
                (right - 1).toFloat() else right.toFloat()
        }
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

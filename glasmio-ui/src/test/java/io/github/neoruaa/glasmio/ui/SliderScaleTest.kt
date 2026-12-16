package io.github.neoruaa.glasmio.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SliderScaleTest {
    @Test fun irregularTicksUseNormalizedPositionsAndRespectNonTickEndpoints() {
        val track = GlasmioSliderTrackConfiguration(
            ticks = listOf(0f, .2f, .4f, .62f, .8f, 1f).map { GlasmioSliderTrackConfiguration.Tick(it) },
            enabledRange = 0.22f..0.78f,
        )
        val scale = SliderScale(10f..20f, track)

        assertEquals(14f, scale.value(scale.select(.5f)), .001f)
        assertEquals(14f, scale.resolve(15f), .001f)
        assertEquals(16.2f, scale.value(scale.adjust(.4f, increase = true)), .001f)
        assertEquals(17.8f, scale.value(scale.select(1.3f)), .001f)
        assertEquals(12.2f, scale.value(scale.select(-.3f)), .001f)
        assertEquals(.78f, scale.adjust(.78f, increase = true), .001f)
        assertEquals(17.8f, scale.resolve(17.8f), .001f)
        assertTrue(scale.usesIndexedAccessibility)
        assertEquals(0f..3f, scale.accessibilityRange)
        assertEquals(2, scale.accessibilitySteps)
        assertEquals(1f, scale.accessibilityProgress(14f), .001f)
        assertEquals(16.2f, scale.valueForAccessibility(2f, 14f), .001f)
    }

    @Test fun continuousTickMagnetLeavesIntermediateValuesReachable() {
        val track = GlasmioSliderTrackConfiguration(numberOfTicks = 5, allowsTickValuesOnly = false)
        val scale = SliderScale(0f..1f, track)

        assertEquals(.5f, scale.drag(.48f, magnetRadius = .03f), .001f)
        assertEquals(.5f, scale.drag(.52f, magnetRadius = .03f), .001f)
        assertEquals(.625f, scale.drag(.625f, magnetRadius = .03f), .001f)
        assertEquals(.52f, scale.select(.52f), .001f)
    }

    @Test fun accessibilityRetainsValueSemanticsForEvenStopsAndAdvancesAcrossTwoStops() {
        val regular = SliderScale(
            10f..20f,
            GlasmioSliderTrackConfiguration(numberOfTicks = 5, enabledRange = 0.25f..0.75f),
        )
        assertFalse(regular.usesIndexedAccessibility)
        assertEquals(12.5f..17.5f, regular.accessibilityRange)
        assertEquals(1, regular.accessibilitySteps)
        assertEquals(17.5f, regular.valueForAccessibility(17.5f, 15f), .001f)

        val twoStops = SliderScale(10f..20f, GlasmioSliderTrackConfiguration(numberOfTicks = 2))
        assertTrue(twoStops.usesIndexedAccessibility)
        assertEquals(20f, twoStops.valueForAccessibility(.05f, 10f), .001f)
        assertEquals(10f, twoStops.valueForAccessibility(.95f, 20f), .001f)
    }
}

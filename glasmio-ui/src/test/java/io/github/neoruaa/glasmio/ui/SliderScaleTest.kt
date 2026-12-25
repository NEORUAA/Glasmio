package io.github.neoruaa.glasmio.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

class SliderScaleTest {
    @Test fun continuousTrackingReportsIntermediatePercentagesAndClampsOnlyOverdrag() {
        for (track in listOf(null, GlasmioSliderTrackConfiguration(5, false))) {
            val scale = SliderScale(0f..1f, track)
            fun tracked(raw: Float): Float {
                val target = scale.drag(raw)
                return scale.trackedProgress(target, scale.dragPresentation(raw, target), 200f, 18.5f)
            }
            assertEquals(0f, tracked(-.025f), 0f)
            assertEquals(1f, tracked(1.025f), 0f)
            val percentages = (0..10000).map { (tracked(it / 10000f) * 100f).roundToInt() }
            assertEquals((0..100).toList(), percentages.distinct())
            for (tick in 0..4) assertEquals(tick / 4f, tracked(tick / 4f), .00001f)
            for (raw in listOf(.01f, .03f, .049f, .951f, .97f, .99f)) {
                val shown = scale.dragPresentation(raw, scale.drag(raw))
                val x = scale.fillPosition(200f, 18.5f, shown, ltr = true)
                val expected = if (track == null) raw else ((x - 18.5f) / 163f).coerceIn(0f, 1f)
                assertEquals(expected, tracked(raw), .00001f)
            }
            assertEquals(if (track == null) .01f else 0f, tracked(.01f), 0f)
            assertEquals(if (track == null) .99f else 1f, tracked(.99f), 0f)
        }
    }

    @Test fun untickedFillReachesThePhysicalTrackEdgesAtTheValueLimits() {
        val scale = SliderScale(0f..1f, null)
        for (ltr in listOf(true, false)) {
            val beforeMinimum = scale.fillPosition(200f, 18.5f, .01f, ltr)
            val beforeMaximum = scale.fillPosition(200f, 18.5f, .99f, ltr)
            assertEquals(if (ltr) 11.065f else 188.935f, beforeMinimum, .0001f)
            assertEquals(if (ltr) 188.935f else 11.065f, beforeMaximum, .0001f)
            assertEquals(if (ltr) 0f else 200f, scale.fillPosition(200f, 18.5f, 0f, ltr), 0f)
            assertEquals(if (ltr) 200f else 0f, scale.fillPosition(200f, 18.5f, 1f, ltr), 0f)
        }
    }

    @Test fun restingAndRegrabbedValuesUseTheSameFillPositionNearBothEnds() {
        for (track in listOf(null, GlasmioSliderTrackConfiguration(5, false))) {
            val scale = SliderScale(0f..1f, track)
            for (value in listOf(.001f, .01f, .02f, .48f, .52f, .98f, .99f, .999f)) {
                val rest = scale.restingFillProgress(value, 200f, 18.5f)
                val raw = scale.dragInputForPresentation(rest)
                val presented = scale.dragPresentation(raw, scale.drag(raw))
                assertEquals(rest, presented, .00001f)
                if (track == null) assertEquals(value, rest, 0f)
                else assertEquals(18.5f + 163f * value, scale.fillPosition(200f, 18.5f, rest, true), .0001f)
                assertEquals(value, scale.trackedProgress(scale.drag(raw), presented, 200f, 18.5f), .00001f)
            }
        }
    }

    @Test fun thumbHitExcludesTrackAndRoundedCorners() {
        assertTrue(sliderThumbHit(18f, 0f, 18.5f, 12f))
        assertFalse(sliderThumbHit(18f, 10f, 18.5f, 12f))
        assertFalse(sliderThumbHit(0f, 13f, 18.5f, 12f))
    }

    @Test fun fillTransitionsContinuouslyAcrossTheOuterTwoPercentWithOrWithoutTicks() {
        for (track in listOf(null, GlasmioSliderTrackConfiguration(5, false), GlasmioSliderTrackConfiguration(5))) {
            val scale = SliderScale(0f..1f, track)
            for ((progress, x) in listOf(0f to 0f, .01f to 11.065f, .02f to 21.76f, .25f to 59.25f)) {
                assertEquals(x, scale.fillPosition(200f, 18.5f, progress, true), .0001f)
                assertEquals(x, scale.fillPosition(200f, 18.5f, 1f - progress, false), .0001f)
            }
            assertEquals(2f, scale.fillPosition(200f, 0f, .01f, true), .0001f)
        }
    }

    @Test fun fillReachesEveryInteriorTickAndBothTrackEnds() {
        for (exact in listOf(true, false)) {
            val scale = SliderScale(0f..1f, GlasmioSliderTrackConfiguration(5, exact))
            listOf(0f, 59.25f, 100f, 140.75f, 200f).forEachIndexed { index, x ->
                assertEquals(x, scale.fillPosition(200f, 18.5f, index / 4f, true), .0001f)
                assertEquals(200f - x, scale.fillPosition(200f, 18.5f, index / 4f, false), .0001f)
            }
        }
    }

    @Test fun symbolsTranslateByTheExactDisplacementOfTheirTrackEdges() {
        val stretch = EndpointStretch()
        val width = 240f
        val gap = 11f
        val extent = 20f
        for (excess in listOf(0f, -30f, 30f)) {
            stretch.drag(excess, extent)
            val leading = stretch.trackEdgeOffset(false, extent)
            val trailing = stretch.trackEdgeOffset(true, extent)
            assertEquals(stretch.trackOffset(0f, width, extent), leading, .0001f)
            assertEquals(stretch.trackOffset(width, width, extent), trailing, .0001f)
            assertEquals(gap, leading - (-gap + leading), .0001f)
            assertEquals(gap, (width + gap + trailing) - (width + trailing), .0001f)
        }
    }

    @Test fun lensCenterFollowsTheStretchedTrackAtBothLimits() {
        val stretch = EndpointStretch()
        val width = 240f
        val inset = 18.5f
        val travel = width - 2f * inset
        val extent = 20f
        assertEquals(inset, stretch.thumbCenter(0f, inset, travel, extent), 0f)
        assertEquals(width - inset, stretch.thumbCenter(1f, inset, travel, extent), 0f)

        stretch.drag(-30f, extent)
        val leading = stretch.thumbCenter(0f, inset, travel, extent)
        assertTrue(leading < inset)
        assertEquals(inset, leading - stretch.trackEdgeOffset(false, extent), .0001f)
        stretch.drag(30f, extent)
        assertEquals(width - leading, stretch.thumbCenter(1f, inset, travel, extent), .0001f)

        stretch.drag(0f, extent)
        assertEquals(width - inset, stretch.thumbCenter(1f, inset, travel, extent), 0f)
    }

    @Test fun onlyEnteringAnActualEndpointBouncesItsSymbol() {
        val range = -1f..1f
        assertEquals(null, sliderEndpoint(1f, 1f, range))
        assertEquals(null, sliderEndpoint(-1f, -.8f, range))
        assertEquals(null, sliderEndpoint(.3f, .8f, range))
        assertEquals(SliderEndpoint.Minimum, sliderEndpoint(.5f, -1f, range))
        assertEquals(SliderEndpoint.Maximum, sliderEndpoint(-1f, 1f, range))
        assertEquals(1f, sliderSymbolScale(0f), .0001f)
        assertEquals(1.25f, sliderSymbolScale(13f / 60f), .0001f)
        assertEquals(.909f, sliderSymbolScale(26f / 60f), .0001f)
        assertEquals(1f, sliderSymbolScale(.7f), .0001f)
    }

    @Test fun overdragExtendsTheTrackItselfAndCompressesItsThickness() {
        val stretch = EndpointStretch()
        assertEquals(280f, stretch.trackWidth(280f, 20f), 0f)
        assertEquals(6f, stretch.trackHeight(6f, 1f), 0f)
        stretch.drag(50f, 20f)
        val length = stretch.trackWidth(280f, 20f)
        val thickness = stretch.trackHeight(6f, 1f)
        val center = stretch.trackShift(20f)
        assertTrue(length > 280f && thickness in 2f..5.99f)
        assertTrue(center + length / 2f > 140f)
        stretch.drag(-50f, 20f)
        assertEquals(-center, stretch.trackShift(20f), 0f)
        assertEquals(length, stretch.trackWidth(280f, 20f), 0f)
        assertTrue(stretch.trackShift(20f) - length / 2f < -140f)
    }

    @Test fun endpointStretchIsSymmetricAndDoesNotChangeTheRestingLens() {
        val stretch = EndpointStretch()
        stretch.drag(0f, 20f)
        assertEquals(1f, stretch.horizontal, 0f)
        assertEquals(1f, stretch.vertical, 0f)
        stretch.drag(-30f, 20f)
        val shift = stretch.trackOffset(140f, 280f, 20f)
        val width = stretch.horizontal
        assertTrue(shift < 0f && width > 1f && stretch.vertical < 1f)
        stretch.drag(30f, 20f)
        assertEquals(-shift, stretch.trackOffset(140f, 280f, 20f), .0001f)
        assertEquals(width, stretch.horizontal, .0001f)
    }

    @Test fun adaptiveThumbPreservesGrabAndReachesBothEndsBeforeOverflow() {
        assertEquals(.5f, adaptiveDragPosition(163f, 13f, 0f, 100f), .0001f)
        assertEquals(0f, adaptiveDragPosition(63f, 13f, 0f, 100f), .0001f)
        assertEquals(1f, adaptiveDragPosition(263f, 13f, 0f, 100f), .0001f)
        assertTrue(adaptiveDragPosition(30f, 13f, 0f, 100f) < 0f)
        assertTrue(adaptiveDragPosition(300f, 13f, 0f, 100f) > 1f)
    }

    @Test fun adaptiveLensCrossesDetentsOnlyTowardVisibleParentModes() {
        val visible = listOf(0, 2, 4)
        assertEquals(AdaptiveDrag(1f, 1.16f, null), adaptiveDrag(1.16f, false, 2, visible))
        assertEquals(AdaptiveDrag(0f, -.16f, null), adaptiveDrag(-.16f, true, 2, visible))
        assertEquals(AdaptiveDrag(1f, 1.25f, 4), adaptiveDrag(1.25f, false, 2, visible))
        assertEquals(AdaptiveDrag(0f, -.25f, 0), adaptiveDrag(-.8f, false, 2, visible))
        assertEquals(AdaptiveDrag(0f, 0f, null), adaptiveDrag(-.5f, false, 0, visible))
        assertEquals(AdaptiveDrag(1f, 1f, null), adaptiveDrag(1.4f, false, 0, listOf(0)))
        assertEquals(AdaptiveDrag(.5f, .5f, null), adaptiveDrag(.6f, true, 2, visible))
    }

    @Test fun denseStopsMatchNearestSelectionAndTieBreakTowardLowerValues() {
        val scale = SliderScale(0f..1f, GlasmioSliderTrackConfiguration(4097))
        for (index in 0..4095) {
            val start = index / 4096f
            assertEquals(start, scale.select(start + .5f / 4096f), 0f)
            assertEquals(start + 1f / 4096f, scale.select(start + .75f / 4096f), 0f)
        }
    }

    @Test fun clippedTracksUseTheSameStopsForTouchKeysAndAccessibility() {
        val scale = SliderScale(0f..1f, GlasmioSliderTrackConfiguration(3, enabledRange = 0.21f..0.39f))
        assertEquals(.39f, scale.drag(.31f), .0001f)
        assertEquals(.39f, scale.adjust(.21f, true), .0001f)
        assertEquals(.39f, scale.valueForAccessibility(.05f, .21f), .0001f)
        val middle = SliderScale(0f..1f, GlasmioSliderTrackConfiguration(3, enabledRange = 0.2f..0.8f))
        assertEquals(.2f, middle.select(.21f), .0001f)
        assertEquals(.8f, middle.select(.79f), .0001f)
    }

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

        assertEquals(.5f, scale.drag(.46f), .001f)
        assertEquals(.5f, scale.drag(.54f), .001f)
        assertEquals(.555f, scale.drag(.555f), .001f)
        assertEquals(.52f, scale.select(.52f), .001f)
        assertEquals(.51f, scale.adjust(.50f, increase = true), .0001f)
        assertEquals(.49f, scale.adjust(.50f, increase = false), .0001f)
    }

    @Test fun magneticFillMovesWithinTheWindowAtMiddleAndEndpointTicks() {
        val scale = SliderScale(0f..1f, GlasmioSliderTrackConfiguration(5, allowsTickValuesOnly = false))
        fun presentation(raw: Float) = scale.dragPresentation(raw, scale.drag(raw))

        assertEquals(.448f, presentation(.448f), .000001f)
        assertEquals(.4984375f, presentation(.475f), .000001f)
        assertEquals(.5f, presentation(.5f), .000001f)
        assertEquals(.5015625f, presentation(.525f), .000001f)
        assertEquals(.552f, presentation(.552f), .000001f)
        assertEquals(.0015625f, presentation(.025f), .000001f)
        assertEquals(.9984375f, presentation(.975f), .000001f)
        assertEquals(-.0015625f, presentation(-.025f), .000001f)
    }

    @Test fun endpointSymbolsFollowBothFluidTrackEdgesOnlyAfterPresentationOverrunsTheTrack() {
        val scale = SliderScale(0f..1f, GlasmioSliderTrackConfiguration(5))
        val stretch = EndpointStretch()
        val length = 200f
        val extent = 50f
        for (raw in listOf(0f, 1f)) {
            stretch.dragSlider(scale.dragPresentation(raw, scale.drag(raw)), scale.enabledRange, length, extent)
            assertEquals(0f, stretch.trackEdgeOffset(false, extent), .0001f)
            assertEquals(0f, stretch.trackEdgeOffset(true, extent), .0001f)
        }

        assertEquals(1f, scale.drag(1.1f), 0f)
        stretch.dragSlider(scale.dragPresentation(1.1f, scale.drag(1.1f)), scale.enabledRange, length, extent)
        val overrun = 50f * (1f - 1f / 1.22f)
        assertEquals(.405f * overrun, stretch.trackEdgeOffset(false, extent), .0001f)
        assertEquals(1.135f * overrun, stretch.trackEdgeOffset(true, extent), .0001f)
        assertEquals(0f, scale.drag(-.1f), 0f)
        stretch.dragSlider(scale.dragPresentation(-.1f, scale.drag(-.1f)), scale.enabledRange, length, extent)
        assertEquals(-1.135f * overrun, stretch.trackEdgeOffset(false, extent), .0001f)
        assertEquals(-.405f * overrun, stretch.trackEdgeOffset(true, extent), .0001f)
    }

    @Test fun discretePresentationMovesInsideTheSelectedStopWithoutChangingTheValue() {
        val scale = SliderScale(0f..1f, GlasmioSliderTrackConfiguration(numberOfTicks = 3))
        assertEquals(.5f, scale.drag(.625f), 0f)
        assertEquals(.5078125f, scale.dragPresentation(.625f, .5f), .00001f)
        assertEquals(.75f, scale.dragPresentation(.75f, .5f), .00001f)
        assertEquals(.75f, scale.dragPresentation(.75f, 1f), .00001f)
    }

    @Test fun barProgressIsContinuousThroughBothOuterSegmentsAndTheMiddleDetent() {
        val scale = SliderScale(0f..1f, GlasmioSliderTrackConfiguration(numberOfTicks = 3))
        fun edge(raw: Float) = sliderBarPosition(200f, scale.dragPresentation(raw, scale.drag(raw)), ltr = true)
        assertEquals(0f, edge(0f), 0f)
        assertTrue(edge(.01f) in 0f..1f)
        assertEquals(50f, edge(.25f), .0001f)
        assertTrue(edge(.249f) < edge(.25f))
        assertTrue(edge(.251f) > edge(.25f))
        assertEquals(100f, edge(.5f), .0001f)
        assertEquals(150f, edge(.75f), .0001f)
        assertTrue(edge(.99f) in 199f..200f)
        assertEquals(200f, edge(1f), 0f)
        assertEquals(150f, sliderBarPosition(200f, .25f, ltr = false), .0001f)
    }

    @Test fun fastReleaseProjectsToANeighboringStopWhileSlowReleaseUsesTheFingerPosition() {
        val scale = SliderScale(0f..1f, GlasmioSliderTrackConfiguration(numberOfTicks = 5))
        assertEquals(.5f, scale.select(sliderReleasePosition(60f, 100f, 10f) / 100f), 0f)
        assertEquals(.75f, scale.select(sliderReleasePosition(60f, 250f, 10f) / 100f), 0f)
        assertEquals(.25f, scale.select(sliderReleasePosition(60f, -250f, 10f) / 100f), 0f)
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

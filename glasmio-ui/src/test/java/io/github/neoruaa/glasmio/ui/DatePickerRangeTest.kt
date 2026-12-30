package io.github.neoruaa.glasmio.ui

import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class DatePickerRangeTest {
    @Test fun eachWheelResistsAtBothEndsAndUnwindsBeforeChangingRows() {
        val hours = WheelBounce()
        val minutes = WheelBounce()
        hours.drag(-100f) { 0f }
        assertEquals(-43.83764f, hours.displacement(216f), .01f)
        assertEquals(0f, minutes.displacement(216f), 0f)
        minutes.drag(120f) { 20f }
        assertEquals(-hours.displacement(216f), minutes.displacement(216f), .001f)
        hours.drag(70f) { error("The wheel must unwind before scrolling") }
        assertTrue(hours.displacement(216f) < 0f)
        hours.drag(45f) { delta ->
            assertEquals(15f, delta, .001f)
            delta
        }
        assertEquals(0f, hours.displacement(216f), 0f)
        assertTrue(minutes.displacement(216f) > 0f)
    }

    @Test fun releasingOneWheelReturnsToItsEdgeWhileTheOtherStaysPulled() {
        val clock = object : MonotonicFrameClock {
            var time = 0L
            override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
                time += 16_666_667L
                check(time < 5_000_000_000L)
                return onFrame(time)
            }
        }
        val first = WheelBounce()
        val second = WheelBounce()
        first.drag(-80f) { 0f }
        second.drag(40f) { 0f }
        val held = second.displacement(216f)
        runBlocking(clock) { first.settle(-900f, 216f) }
        assertTrue(clock.time > 16_666_667L)
        assertEquals(0f, first.displacement(216f), 0f)
        assertEquals(held, second.displacement(216f), 0f)
    }

    @Test fun wheelRubberBandStaysBoundedAndIgnoresSubpixelRounding() {
        val wheel = WheelBounce()
        wheel.drag(15f) { 14.8f }
        assertEquals(0f, wheel.displacement(216f), 0f)
        wheel.drag(1800f) { 0f }
        assertTrue(wheel.displacement(216f) in 0f..216f)
        assertEquals(0f, wheel.displacement(0f), 0f)
    }

    @Test fun minuteIntervalAndBoundsConstrainOnlyTheirEndpointDates() {
        val day = LocalDate.of(2028, 2, 29)
        val followingDay = day.plusDays(1)
        val range = PickerDateRange(day.atTime(21, 11), followingDay.atTime(1, 8))

        val startTimes = range.timesOn(day, 15)
        assertEquals(LocalTime.of(21, 15), startTimes.first())
        assertEquals(LocalTime.of(23, 45), startTimes.last())
        assertEquals(LocalTime.of(22, 15), nearestPickerTime(startTimes, LocalTime.of(22, 17)))
        assertEquals(LocalTime.of(1, 0), range.timesOn(followingDay, 15).last())
        assertEquals(day.atTime(21, 11), range.clamp(day.atTime(20, 0)))
    }

    @Test fun nonAlignedRangeStillOffersOneSelectableTime() {
        val day = LocalDate.of(2028, 2, 29)
        val range = PickerDateRange(day.atTime(9, 3), day.atTime(9, 8))
        assertEquals(listOf(LocalTime.of(9, 3)), range.timesOn(day, 15))
    }

    @Test fun wheelOrderUsesLocalePatternFieldsInsteadOfLiterals() {
        assertEquals(listOf('d', 'M', 'y'), pickerFieldOrder("d 'de' LLLL 'de' y", "yMd"))
        assertEquals(listOf('y', 'M', 'd'), pickerFieldOrder("y年M月d日", "yMd"))
        assertEquals(listOf('a', 'h', 'm'), pickerFieldOrder("a h:mm", "hma"))
    }
}

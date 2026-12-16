package io.github.neoruaa.glasmio.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class DatePickerRangeTest {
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

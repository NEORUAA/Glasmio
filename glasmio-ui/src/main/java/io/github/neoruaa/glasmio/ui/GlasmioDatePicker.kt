package io.github.neoruaa.glasmio.ui

import android.icu.text.DateTimePatternGenerator
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import android.icu.util.ULocale
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import java.text.NumberFormat
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.abs

/** The components selected by a date picker. Countdown uses the duration overload. */
enum class GlasmioDatePickerMode { Date, Time, DateAndTime, CountDownTimer, YearAndMonth }

/** The presentation of a date picker, corresponding to UIKit's preferredDatePickerStyle. */
enum class GlasmioDatePickerStyle { Automatic, Wheels, Compact, Inline }

/**
 * Selects a local date and time. The caller owns time zone conversion and [date]. In [GlasmioDatePickerStyle.Compact]
 * a value pill opens a calendar or time wheel, with a sheet in short windows. [GlasmioDatePickerStyle.Inline] shows those controls in place.
 * Year-and-month selection always uses wheels. The range is inclusive and [minuteInterval] must divide 60.
 */
@Composable
fun GlasmioDatePicker(
    date: LocalDateTime,
    onDateChange: (LocalDateTime) -> Unit,
    modifier: Modifier = Modifier,
    mode: GlasmioDatePickerMode = GlasmioDatePickerMode.DateAndTime,
    style: GlasmioDatePickerStyle = GlasmioDatePickerStyle.Automatic,
    minimumDate: LocalDateTime? = null,
    maximumDate: LocalDateTime? = null,
    minuteInterval: Int = 1,
    locale: Locale = LocalConfiguration.current.locales[0],
    is24Hour: Boolean = DateFormat.is24HourFormat(LocalContext.current),
    enabled: Boolean = true,
) {
    require(mode != GlasmioDatePickerMode.CountDownTimer) { "Use the duration overload for countdown timers." }
    require(minimumDate == null || maximumDate == null || minimumDate <= maximumDate) { "Date picker bounds must be ordered." }
    requireMinuteInterval(minuteInterval)
    val range = remember(minimumDate, maximumDate) { PickerDateRange(minimumDate, maximumDate) }
    val formats = remember(locale, is24Hour) { PickerDateFormats(locale, is24Hour) }
    val hasTime = mode == GlasmioDatePickerMode.Time || mode == GlasmioDatePickerMode.DateAndTime
    val boundedDate = range.clamp(date)
    val selected = if (hasTime) {
        val times = remember(boundedDate.toLocalDate(), range, minuteInterval) {
            range.timesOn(boundedDate.toLocalDate(), minuteInterval)
        }
        boundedDate.with(nearestPickerTime(times, boundedDate.toLocalTime()))
    } else boundedDate
    val presentation = when {
        mode == GlasmioDatePickerMode.YearAndMonth -> GlasmioDatePickerStyle.Wheels
        style == GlasmioDatePickerStyle.Automatic -> GlasmioDatePickerStyle.Compact
        else -> style
    }
    fun select(next: LocalDateTime) {
        if (!enabled) return
        val bounded = range.clamp(next)
        val normalized = if (hasTime) {
            val times = range.timesOn(bounded.toLocalDate(), minuteInterval)
            bounded.with(nearestPickerTime(times, bounded.toLocalTime()))
        } else bounded
        if (normalized != selected) onDateChange(normalized)
    }

    when (presentation) {
        GlasmioDatePickerStyle.Wheels -> DatePickerWheels(
            selected, mode, range, minuteInterval, formats, enabled, ::select, modifier,
        )
        GlasmioDatePickerStyle.Inline -> Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (mode != GlasmioDatePickerMode.Time) {
                GlasmioCalendarView(
                    date = selected.toLocalDate(),
                    onDateChange = { select(selected.with(it)) },
                    minimumDate = minimumDate?.toLocalDate(),
                    maximumDate = maximumDate?.toLocalDate(),
                    locale = locale,
                    enabled = enabled,
                )
            }
            if (hasTime) DatePickerWheels(
                selected, GlasmioDatePickerMode.Time, range, minuteInterval, formats, enabled, ::select,
            )
        }
        GlasmioDatePickerStyle.Compact, GlasmioDatePickerStyle.Automatic -> Row(
            modifier, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (mode != GlasmioDatePickerMode.Time) {
                CompactDatePickerField(selected.format(formats.compactDate), enabled, formats.dayLabel, scrollContent = true) {
                    GlasmioCalendarView(
                        date = selected.toLocalDate(),
                        onDateChange = { select(selected.with(it)) },
                        minimumDate = minimumDate?.toLocalDate(),
                        maximumDate = maximumDate?.toLocalDate(),
                        locale = locale,
                        enabled = enabled,
                    )
                }
            }
            if (hasTime) {
                CompactDatePickerField(selected.format(formats.compactTime), enabled, formats.hourLabel) {
                    DatePickerWheels(
                        selected, GlasmioDatePickerMode.Time, range, minuteInterval, formats, enabled, ::select,
                    )
                }
            }
        }
    }
}

/** Selects a countdown duration from zero to 23 hours and 59 minutes. */
@Composable
fun GlasmioDatePicker(
    countDownDuration: Duration,
    onCountDownDurationChange: (Duration) -> Unit,
    modifier: Modifier = Modifier,
    minuteInterval: Int = 1,
    locale: Locale = LocalConfiguration.current.locales[0],
    enabled: Boolean = true,
) {
    requireMinuteInterval(minuteInterval)
    val formats = remember(locale) { PickerDateFormats(locale, true) }
    val hourFormatter = remember(locale) { MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.WIDE) }
    val minuteFormatter = remember(locale) { MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.SHORT) }
    val hours = remember(formats) { (0..23).map { formats.number(it) } }
    val minutes = remember(formats, minuteInterval) { (0 until 60 step minuteInterval).map { formats.number(it) } }
    val totalMinutes = countDownDuration.toMinutes().coerceIn(0L, 23L * 60 + 59).toInt()
    val hour = totalMinutes / 60
    val minute = totalMinutes % 60 / minuteInterval
    GlasmioPickerView(
        components = listOf(
            GlasmioPickerComponent(hours, hour, formats.hourLabel, unitLabel = remember(hourFormatter, hour) {
                hourFormatter.format(Measure(hour, MeasureUnit.HOUR)).replace(hours[hour], "").trim()
            }),
            GlasmioPickerComponent(minutes, minute, formats.minuteLabel, unitLabel = remember(minuteFormatter, minute, minuteInterval) {
                minuteFormatter.format(Measure(minute * minuteInterval, MeasureUnit.MINUTE)).replace(minutes[minute], "").trim()
            }),
        ),
        onSelectedRowChange = { component, row ->
            val hours = if (component == 0) row else hour
            val minutes = if (component == 1) row else minute
            onCountDownDurationChange(Duration.ofMinutes(hours * 60L + minutes * minuteInterval))
        },
        modifier = modifier.height(216.dp),
        enabled = enabled,
        rowHeight = 32.dp,
        visibleRowCount = 7,
    )
}

@Composable
private fun CompactDatePickerField(
    text: String,
    enabled: Boolean,
    title: String,
    scrollContent: Boolean = false,
    content: @Composable () -> Unit,
) {
    var expanded by remember(enabled) { mutableStateOf(false) }
    val window = LocalWindowInfo.current.containerSize
    val compactHeight = with(LocalDensity.current) { window.height.toDp() < 480.dp }
    GlasmioPopover(
        visible = expanded,
        onDismissRequest = { expanded = false },
        adaptToSheet = compactHeight,
        title = title,
        maxWidth = 354.dp,
        anchor = { GlasmioListValuePill(text, { expanded = true }, enabled = enabled) },
    ) {
        val scrolling = if (scrollContent) Modifier.verticalScroll(rememberScrollState()) else Modifier
        Column(Modifier.fillMaxWidth().then(scrolling)) { content() }
    }
}

@Composable
private fun DatePickerWheels(
    date: LocalDateTime,
    mode: GlasmioDatePickerMode,
    range: PickerDateRange,
    minuteInterval: Int,
    formats: PickerDateFormats,
    enabled: Boolean,
    onDateChange: (LocalDateTime) -> Unit,
    modifier: Modifier = Modifier,
) {
    val day = date.toLocalDate()
    val wheelBounds = remember(range) { range.displayRange(day) }
    val firstDay = minOf(day, wheelBounds.start)
    val lastDay = maxOf(day, wheelBounds.endInclusive)
    val fields = remember(date, mode, firstDay, lastDay, formats, range, minuteInterval) {
        if (mode == GlasmioDatePickerMode.Date || mode == GlasmioDatePickerMode.YearAndMonth) {
            dateWheelFields(day, firstDay, lastDay, formats, showDay = mode == GlasmioDatePickerMode.Date)
        } else {
            val times = range.timesOn(day, minuteInterval)
            val timeFields = timeWheelFields(date, times, formats)
            if (mode == GlasmioDatePickerMode.DateAndTime) {
                val labels = run {
                    val firstEpochDay = firstDay.toEpochDay()
                    val count = (lastDay.toEpochDay() - firstEpochDay + 1).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                    object : AbstractList<String>() {
                        override val size = count
                        override fun get(index: Int): String = firstDay.plusDays(index.toLong()).format(formats.wheelDate)
                    }
                }
                val selectedDay = (day.toEpochDay() - firstDay.toEpochDay()).coerceAtMost((labels.size - 1).toLong()).toInt()
                listOf(DateWheelField(GlasmioPickerComponent(labels, selectedDay, formats.dayLabel, 2.5f)) { row ->
                    date.with(firstDay.plusDays(row.toLong()))
                }) + timeFields
            } else timeFields
        }
    }
    GlasmioPickerView(
        components = fields.map { it.component },
        onSelectedRowChange = { component, row ->
            val field = fields[component]
            val changed = field.select(row)
            onDateChange(if (mode == GlasmioDatePickerMode.Date || mode == GlasmioDatePickerMode.YearAndMonth) {
                changed.with(date.toLocalTime())
            } else changed)
        },
        modifier = modifier,
        enabled = enabled,
    )
}

internal data class DateWheelField(
    val component: GlasmioPickerComponent,
    val select: (row: Int) -> LocalDateTime,
)

internal fun dateWheelFields(
    date: LocalDate,
    firstDay: LocalDate,
    lastDay: LocalDate,
    formats: PickerDateFormats,
    showDay: Boolean,
): List<DateWheelField> {
    val firstYear = firstDay.year
    val lastYear = lastDay.year
    val years = object : AbstractList<String>() {
        override val size = lastYear - firstYear + 1
        override fun get(index: Int): String = formats.number(firstYear + index)
    }
    val year = DateWheelField(GlasmioPickerComponent(years, date.year - firstYear, formats.yearLabel, 1.1f)) {
        date.withYear(firstYear + it).coerceIn(firstDay, lastDay).atStartOfDay()
    }
    val firstMonth = if (date.year == firstYear) firstDay.monthValue else 1
    val lastMonth = if (date.year == lastYear) lastDay.monthValue else 12
    val monthNames = (firstMonth..lastMonth).map { date.withMonth(it).format(formats.month) }
    val month = DateWheelField(GlasmioPickerComponent(monthNames, date.monthValue - firstMonth, formats.monthLabel, 1.8f)) {
        date.withMonth(firstMonth + it).coerceIn(firstDay, lastDay).atStartOfDay()
    }
    val firstDate = if (YearMonth.from(date) == YearMonth.from(firstDay)) firstDay.dayOfMonth else 1
    val lastDate = if (YearMonth.from(date) == YearMonth.from(lastDay)) lastDay.dayOfMonth else date.lengthOfMonth()
    val dateNames = (firstDate..lastDate).map(formats::number)
    val day = DateWheelField(GlasmioPickerComponent(dateNames, date.dayOfMonth - firstDate, formats.dayLabel, .8f)) {
        date.withDayOfMonth(firstDate + it).atStartOfDay()
    }
    val byField = if (showDay) mapOf('y' to year, 'M' to month, 'd' to day) else mapOf('y' to year, 'M' to month)
    val order = if (showDay) formats.dateOrder else formats.yearMonthOrder
    return order.mapNotNull(byField::get)
}

private fun timeWheelFields(
    date: LocalDateTime,
    times: List<LocalTime>,
    formats: PickerDateFormats,
): List<DateWheelField> {
    val time = date.toLocalTime()
    val hours = times.map(LocalTime::getHour).distinct()
    val displayedHours = if (formats.is24Hour) hours else {
        hours.filter { it / 12 == time.hour / 12 }.sortedBy { (it + 11) % 12 }
    }
    val hourNames = displayedHours.map { formats.number(if (formats.is24Hour) it else (it + 11) % 12 + 1) }
    val hour = DateWheelField(GlasmioPickerComponent(hourNames, displayedHours.indexOf(time.hour), formats.hourLabel)) { row ->
        val nextHour = displayedHours[row]
        date.with(nearestPickerTime(times.filter { it.hour == nextHour }, time.withHour(nextHour)))
    }
    val minutes = times.filter { it.hour == time.hour }
    val minute = DateWheelField(
        GlasmioPickerComponent(minutes.map { formats.number(it.minute, minimumDigits = 2) }, minutes.indexOf(time), formats.minuteLabel),
    ) { row -> date.with(minutes[row]) }
    if (formats.is24Hour) return listOf(hour, minute)
    val periods = hours.map { it / 12 }.distinct()
    val period = DateWheelField(
        GlasmioPickerComponent(
            periods.map { LocalTime.of(it * 12, 0).format(formats.amPm) },
            periods.indexOf(time.hour / 12),
            formats.periodLabel,
        ),
    ) { row ->
        val nextPeriod = periods[row]
        val options = times.filter { it.hour / 12 == nextPeriod }
        date.with(nearestPickerTime(options, time.withHour(time.hour % 12 + 12 * nextPeriod)))
    }
    return if (formats.periodFirst) listOf(period, hour, minute) else listOf(hour, minute, period)
}

private fun requireMinuteInterval(interval: Int) {
    require(interval in 1..30 && 60 % interval == 0) { "Minute interval must divide 60 and be in 1..30." }
}

internal class PickerDateFormats(locale: Locale, val is24Hour: Boolean) {
    private val generator = DateTimePatternGenerator.getInstance(ULocale.forLocale(locale))
    private val localizedNumber = NumberFormat.getIntegerInstance(locale).apply { isGroupingUsed = false }
    val compactDate: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
    val compactTime: DateTimeFormatter = DateTimeFormatter.ofPattern(generator.getBestPattern(if (is24Hour) "Hm" else "hm"), locale)
    val wheelDate: DateTimeFormatter = DateTimeFormatter.ofPattern(generator.getBestPattern("MMMEd"), locale)
    val month: DateTimeFormatter = DateTimeFormatter.ofPattern("LLLL", locale)
    val dateOrder = pickerFieldOrder(generator.getBestPattern("yMMMMd"), "yMd")
    val yearMonthOrder = pickerFieldOrder(generator.getBestPattern("yMMMM"), "yM")
    val periodFirst = pickerFieldOrder(generator.getBestPattern("hm"), "hma").firstOrNull() == 'a'
    val amPm: DateTimeFormatter = DateTimeFormatter.ofPattern("a", locale)
    val yearLabel: String = generator.getAppendItemName(DateTimePatternGenerator.YEAR)
    val monthLabel: String = generator.getAppendItemName(DateTimePatternGenerator.MONTH)
    val dayLabel: String = generator.getAppendItemName(DateTimePatternGenerator.DAY)
    val hourLabel: String = generator.getAppendItemName(DateTimePatternGenerator.HOUR)
    val minuteLabel: String = generator.getAppendItemName(DateTimePatternGenerator.MINUTE)
    val periodLabel: String = generator.getAppendItemName(DateTimePatternGenerator.DAYPERIOD)

    fun number(value: Int, minimumDigits: Int = 1): String {
        localizedNumber.minimumIntegerDigits = minimumDigits
        return localizedNumber.format(value)
    }
}

/** ICU patterns may contain quoted literals whose letters are not fields. */
internal fun pickerFieldOrder(pattern: String, fallback: String): List<Char> {
    var quoted = false
    val order = buildList {
        for (character in pattern) {
            if (character == '\'') quoted = !quoted
            if (!quoted) {
                val field = if (character == 'L') 'M' else character
                if (field in fallback && field !in this) add(field)
            }
        }
    }
    return order + fallback.filterNot { it in order }.toList()
}

internal data class PickerDateRange(val minimum: LocalDateTime?, val maximum: LocalDateTime?) {
    fun clamp(value: LocalDateTime): LocalDateTime =
        maxOf(minimum ?: LocalDateTime.MIN, minOf(maximum ?: LocalDateTime.MAX, value))

    fun displayRange(date: LocalDate): ClosedRange<LocalDate> {
        val first = minimum?.toLocalDate() ?: LocalDate.of((date.year.toLong() - 100).coerceAtLeast(LocalDate.MIN.year.toLong()).toInt(), 1, 1)
        val last = maximum?.toLocalDate() ?: LocalDate.of((date.year.toLong() + 100).coerceAtMost(LocalDate.MAX.year.toLong()).toInt(), 12, 31)
        return first..last
    }

    fun timesOn(date: LocalDate, minuteInterval: Int): List<LocalTime> {
        val minimumTime = minimum?.takeIf { it.toLocalDate() == date }?.toLocalTime() ?: LocalTime.MIN
        val maximumTime = maximum?.takeIf { it.toLocalDate() == date }?.toLocalTime() ?: LocalTime.MAX
        val aligned = (0 until 24 * 60 step minuteInterval).mapNotNull { minute ->
            LocalTime.of(minute / 60, minute % 60).takeIf { it in minimumTime..maximumTime }
        }
        return aligned.ifEmpty { listOf(minimumTime) }
    }
}

internal fun nearestPickerTime(times: List<LocalTime>, target: LocalTime): LocalTime =
    times.minBy { abs(it.toNanoOfDay() - target.toNanoOfDay()) }

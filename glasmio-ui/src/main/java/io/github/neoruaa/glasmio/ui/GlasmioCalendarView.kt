package io.github.neoruaa.glasmio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.icons.SfIcon
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

/** A single-selection month calendar with localized weekdays and an inclusive date range. */
@Composable
fun GlasmioCalendarView(
    date: LocalDate,
    onDateChange: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    minimumDate: LocalDate? = null,
    maximumDate: LocalDate? = null,
    locale: Locale = LocalConfiguration.current.locales[0],
    firstDayOfWeek: DayOfWeek = WeekFields.of(locale).firstDayOfWeek,
    enabled: Boolean = true,
) {
    require(minimumDate == null || maximumDate == null || minimumDate <= maximumDate) { "Calendar bounds must be ordered." }
    val first = minimumDate ?: LocalDate.MIN
    val last = maximumDate ?: LocalDate.MAX
    val selected = date.coerceIn(first, last)
    val selectedMonth = YearMonth.from(selected)
    val minimumMonth = YearMonth.from(first)
    val maximumMonth = YearMonth.from(last)
    var month by remember(selectedMonth, minimumMonth, maximumMonth) { mutableStateOf(selectedMonth) }
    var choosingMonth by remember(enabled) { mutableStateOf(false) }
    val today = remember { LocalDate.now() }
    val formats = remember(locale) { PickerDateFormats(locale, true) }
    val titleFormat = remember(locale) {
        DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(locale, "yLLLL"), locale)
    }
    val dayFormat = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale) }
    val colors = GlasmioTheme.colors
    val ltr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val previous = if (month > minimumMonth) month.minusMonths(1) else null
    val next = if (month < maximumMonth) month.plusMonths(1) else null
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).height(44.dp)
                    .clickable(enabled = enabled, role = Role.Button) { choosingMonth = !choosingMonth }
                    .padding(horizontal = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    month.atDay(1).format(titleFormat),
                    color = colors.content,
                    style = IosTypography.headline.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                SfIcon(if (choosingMonth) "chevron.down" else if (ltr) "chevron.right" else "chevron.left", null,
                    size = 12.dp, tint = colors.accent)
            }
            if (!choosingMonth) {
                CalendarMonthButton(if (ltr) "chevron.left" else "chevron.right", previous, titleFormat, enabled) {
                    month = it
                }
                CalendarMonthButton(if (ltr) "chevron.right" else "chevron.left", next, titleFormat, enabled) {
                    month = it
                }
            }
        }

        if (choosingMonth) {
            val nearMonth = month.atDay(1).coerceIn(first, last)
            val wheelRange = remember(minimumDate, maximumDate, selectedMonth) {
                PickerDateRange(minimumDate?.atStartOfDay(), maximumDate?.atStartOfDay()).displayRange(selected)
            }
            val fields = dateWheelFields(nearMonth, minOf(wheelRange.start, nearMonth), maxOf(wheelRange.endInclusive, nearMonth), formats, showDay = false)
            GlasmioPickerView(
                components = fields.map { it.component },
                onSelectedRowChange = { component, row -> month = YearMonth.from(fields[component].select(row)) },
                enabled = enabled,
            )
        } else {
            val start = Math.floorMod(month.atDay(1).dayOfWeek.value - firstDayOfWeek.value, 7)
            val rowCount = (start + month.lengthOfMonth() + 6) / 7
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { column ->
                    val day = firstDayOfWeek.plus(column.toLong())
                    Box(Modifier.weight(1f).height(22.dp), contentAlignment = Alignment.Center) {
                        Text(
                            day.getDisplayName(TextStyle.NARROW_STANDALONE, locale),
                            Modifier.clearAndSetSemantics { },
                            color = colors.secondaryContent,
                            style = IosTypography.footnote,
                            maxLines = 1,
                        )
                    }
                }
            }
            Column(Modifier.selectableGroup()) {
                repeat(rowCount) { row ->
                    Row(Modifier.fillMaxWidth()) {
                        repeat(7) { column ->
                            val dayNumber = row * 7 + column - start + 1
                            val cell = Modifier.weight(1f).height(40.dp)
                            if (dayNumber !in 1..month.lengthOfMonth()) {
                                Box(cell)
                            } else {
                                val day = month.atDay(dayNumber)
                                val available = enabled && day in first..last
                                val checked = day == selected
                                Box(
                                    cell.clip(CircleShape)
                                        .selectable(selected = checked, enabled = available, role = Role.RadioButton) {
                                            onDateChange(day)
                                        }
                                        .semantics { contentDescription = day.format(dayFormat) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        Modifier.size(34.dp).background(
                                            if (checked) colors.accent else Color.Transparent, CircleShape,
                                        ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            formats.number(dayNumber),
                                            Modifier.clearAndSetSemantics { },
                                            color = when {
                                                checked -> Color.White
                                                !available -> colors.tertiaryContent
                                                day == today -> colors.accent
                                                else -> colors.content
                                            },
                                            style = IosTypography.body,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarMonthButton(
    symbol: String,
    month: YearMonth?,
    format: DateTimeFormatter,
    enabled: Boolean,
    onClick: (YearMonth) -> Unit,
) {
    val colors = GlasmioTheme.colors
    val interactive = enabled && month != null
    Box(
        Modifier.size(44.dp).clip(CircleShape).clickable(enabled = interactive, role = Role.Button) {
            if (month != null) onClick(month)
        },
        contentAlignment = Alignment.Center,
    ) {
        SfIcon(symbol, month?.atDay(1)?.format(format), size = 16.dp,
            tint = if (interactive) colors.accent else colors.tertiaryContent)
    }
}

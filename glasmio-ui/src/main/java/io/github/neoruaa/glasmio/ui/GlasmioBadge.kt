package io.github.neoruaa.glasmio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.core.LocalGlassColors
import java.text.NumberFormat

/** A notification indicator, localized count, or string for a bar button or tab item. */
@Immutable
@ConsistentCopyVisibility
data class GlasmioBarButtonItemBadge private constructor(
    internal val count: Int?,
    val stringValue: String?,
    val contentDescription: String?,
    val backgroundColor: Color,
    val foregroundColor: Color,
    val textStyle: TextStyle?,
) {
    companion object {
        /** An indication without visible text. Supply a localized label for assistive technology. */
        fun indicatorBadge(
            contentDescription: String? = null,
            backgroundColor: Color = Color.Unspecified,
        ): GlasmioBarButtonItemBadge =
            GlasmioBarButtonItemBadge(null, null, contentDescription, backgroundColor, Color.Unspecified, null)

        fun badgeWithCount(
            count: Int,
            contentDescription: String? = null,
            backgroundColor: Color = Color.Unspecified,
            foregroundColor: Color = Color.Unspecified,
            textStyle: TextStyle? = null,
        ): GlasmioBarButtonItemBadge {
            require(count >= 0) { "A badge count must be nonnegative." }
            return GlasmioBarButtonItemBadge(count, null, contentDescription, backgroundColor, foregroundColor, textStyle)
        }

        fun badgeWithString(
            stringValue: String,
            contentDescription: String? = null,
            backgroundColor: Color = Color.Unspecified,
            foregroundColor: Color = Color.Unspecified,
            textStyle: TextStyle? = null,
        ): GlasmioBarButtonItemBadge {
            require(stringValue.isNotBlank()) { "Use an indicator badge for an empty value." }
            return GlasmioBarButtonItemBadge(null, stringValue, contentDescription, backgroundColor, foregroundColor, textStyle)
        }
    }
}

@Composable
private fun GlasmioBarButtonItemBadge.displayText(): String? {
    val number = count ?: return stringValue
    val locale = LocalConfiguration.current.locales[0]
    return remember(number, locale) { NumberFormat.getIntegerInstance(locale).format(number) }
}

private val BadgeDotSize = 8.dp
private val BadgeMinWidth = 17.dp
private val BadgeMaxWidth = 56.dp
private val BadgeTextPadding = 4.dp

@Composable
private fun GlasmioBarButtonItemBadge.resolvedTextStyle(): TextStyle =
    textStyle ?: IosTypography.caption2.copy(
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 13.sp,
        letterSpacing = 0.sp,
    )

@Composable
internal fun GlasmioBarButtonItemBadge.badgeWidth(measurer: TextMeasurer): Dp {
    val text = displayText() ?: return BadgeDotSize
    val style = resolvedTextStyle()
    val density = LocalDensity.current
    return remember(text, style, density, measurer) {
        val textWidth = measurer.measure(text, style, softWrap = false, maxLines = 1).size.width
        (with(density) { textWidth.toDp() } + BadgeTextPadding * 2).coerceIn(BadgeMinWidth, BadgeMaxWidth)
    }
}

/** Adds the badge's localized value to a target's existing accessibility semantics. */
@Composable
fun Modifier.glasmioBadgeSemantics(badge: GlasmioBarButtonItemBadge?): Modifier {
    if (badge == null) return this
    val label = badge.contentDescription ?: badge.displayText() ?: return this
    return semantics { stateDescription = label }
}

/** A standalone badge, suitable for the trailing content of a sidebar row. */
@Composable
fun GlasmioBadge(badge: GlasmioBarButtonItemBadge, modifier: Modifier = Modifier) {
    BadgeBody(badge, modifier.glasmioBadgeSemantics(badge))
}

/**
 * Places a badge by the top trailing corner of [content], keeping its measured size
 * and hit target unchanged. [announceBadge] can be disabled when the owning button
 * applies [glasmioBadgeSemantics] separately.
 */
@Composable
fun GlasmioBadgedBox(
    badge: GlasmioBarButtonItemBadge?,
    modifier: Modifier = Modifier,
    announceBadge: Boolean = true,
    content: @Composable () -> Unit,
) {
    if (badge == null) {
        if (modifier == Modifier) content()
        else Box(modifier, propagateMinConstraints = true) { content() }
        return
    }
    val semantics = if (announceBadge) modifier.glasmioBadgeSemantics(badge) else modifier
    Layout(
        modifier = semantics,
        content = {
            Box(propagateMinConstraints = true) { content() }
            BadgeBody(badge, Modifier.clearAndSetSemantics { })
        },
    ) { children, constraints ->
        val anchor = children[0].measure(constraints)
        val indicator = children[1].measure(Constraints(maxWidth = maxOf(anchor.width + 8.dp.roundToPx(), 18.dp.roundToPx())))
        layout(anchor.width, anchor.height) {
            anchor.placeRelative(0, 0)
            indicator.placeRelative(
                x = anchor.width - indicator.width + minOf(indicator.width / 2, 7.dp.roundToPx()),
                y = -3.dp.roundToPx(),
            )
        }
    }
}

@Composable
private fun BadgeBody(badge: GlasmioBarButtonItemBadge, modifier: Modifier) {
    val colors = LocalGlassColors.current
    val fill = badge.backgroundColor.takeOrElse { colors.destructive }
    val text = badge.displayText()
    if (text == null) {
        Box(modifier.size(BadgeDotSize).background(fill, ConvexCapsule))
        return
    }
    Box(
        modifier.widthIn(min = BadgeMinWidth, max = BadgeMaxWidth).heightIn(min = 17.dp)
            .background(fill, ConvexCapsule).padding(horizontal = BadgeTextPadding, vertical = 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            modifier = Modifier.clearAndSetSemantics { },
            color = badge.foregroundColor.takeOrElse { Color.White },
            style = badge.resolvedTextStyle(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

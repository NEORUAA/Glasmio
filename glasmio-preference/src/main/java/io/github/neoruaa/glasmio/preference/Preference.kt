package io.github.neoruaa.glasmio.preference

import io.github.neoruaa.glasmio.ui.*

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.icons.SfIcon
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import kotlin.enums.enumEntries
import kotlin.math.ceil

@Composable
fun GlasmioPreferenceEntry(
    modifier: Modifier = Modifier,
    title: @Composable () -> Unit,
    description: String? = null,
    content: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    isEnabled: Boolean = true,
    showTopSeparator: Boolean = true,
) {
    val colors = LocalGlassColors.current
    val hasSupportingContent = description != null || content != null
    val minimumHeight = if (hasSupportingContent) 68.dp else 52.dp
    val lineHeight = IosTypography.body.lineHeight
    val compactLabelPadding = when {
        hasSupportingContent -> 0.dp
        !lineHeight.isSp -> 12.dp
        else -> with(LocalDensity.current) {
            val freePixels = minimumHeight.roundToPx() - ceil(lineHeight.toPx()).toInt()
            (freePixels / 2).coerceIn(0, 12.dp.roundToPx()).toDp()
        }
    }
    GlasmioOptionRow(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick == null) Modifier else Modifier.clickable(enabled = isEnabled, onClick = onClick)),
        bodySizing = Modifier.heightIn(min = minimumHeight),
        contentAlpha = if (isEnabled) 1f else 0.5f,
        showTopSeparator = showTopSeparator,
        icon = icon,
        // Give wrapped titles room without adding rounded padding to a compact accessory.
        bodyVerticalPadding = if (hasSupportingContent) 12.dp else 0.dp,
        labelVerticalPadding = compactLabelPadding,
        labels = {
            ProvideTextStyle(IosTypography.body) {
                title()
            }

            if (description != null) {
                Text(
                    text = description,
                    style = IosTypography.subheadline,
                    color = colors.secondaryContent,
                )
            }

            content?.invoke()
        },
        trailing = {
            if (trailingContent != null) {
                Spacer(Modifier.width(12.dp))
                trailingContent()
            }
        },
    )
}

@Composable
fun <T> GlasmioListPreference(
    modifier: Modifier = Modifier,
    title: @Composable () -> Unit,
    description: String? = null,
    icon: (@Composable () -> Unit)? = null,
    selectedValue: T,
    values: List<T>,
    valueText: @Composable (T) -> String,
    onValueSelected: (T) -> Unit,
    isEnabled: Boolean = true,
    showTopSeparator: Boolean = true,
) {
    var showDialog by rememberSaveable {
        mutableStateOf(false)
    }
    PreferenceListDialog(
        visible = showDialog,
        title = title,
        onDismiss = { showDialog = false }
    ) {
        itemsIndexed(values) { index, value ->
            val selected = value == selectedValue
            GlasmioListRow(
                title = valueText(value),
                modifier = Modifier.selectable(
                    selected = selected,
                    role = Role.RadioButton,
                    onClick = {
                        if (showDialog) {
                            onValueSelected(value)
                            showDialog = false
                        }
                    },
                ),
                showTopSeparator = index > 0,
                trailing = {
                    if (selected) {
                        SfIcon("checkmark", null, size = 17.dp, tint = LocalGlassColors.current.accent)
                    }
                },
            )
        }
    }

    GlasmioPreferenceEntry(
        modifier = modifier,
        title = title,
        description = description ?: valueText(selectedValue),
        icon = icon,
        onClick = { showDialog = true },
        isEnabled = isEnabled,
        showTopSeparator = showTopSeparator,
    )
}

@Composable
inline fun <reified T : Enum<T>> GlasmioEnumListPreference(
    modifier: Modifier = Modifier,
    noinline title: @Composable () -> Unit,
    noinline icon: (@Composable () -> Unit)?,
    selectedValue: T,
    noinline valueText: @Composable (T) -> String,
    noinline onValueSelected: (T) -> Unit,
    isEnabled: Boolean = true,
    showTopSeparator: Boolean = true,
) {
    GlasmioListPreference(
        modifier = modifier,
        title = title,
        icon = icon,
        selectedValue = selectedValue,
        values = enumEntries<T>(),
        valueText = valueText,
        onValueSelected = onValueSelected,
        isEnabled = isEnabled,
        showTopSeparator = showTopSeparator,
    )
}

@Composable
@Deprecated("Use the switch preference overload with row interaction options.", level = DeprecationLevel.HIDDEN)
fun GlasmioSwitchPreference(
    modifier: Modifier = Modifier,
    title: @Composable () -> Unit,
    description: String? = null,
    icon: (@Composable () -> Unit)? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    isEnabled: Boolean = true,
    showTopSeparator: Boolean = true,
) = GlasmioSwitchPreference(
    modifier, title, description, icon, checked, onCheckedChange, isEnabled, showTopSeparator,
    rowClickable = false,
)

/**
 * By default, the trailing switch handles interaction on its own.
 * Set [rowClickable] to enable whole-row toggling with the standard press feedback.
 * [switchContentDescription] labels the switch for accessibility.
 */
@Composable
fun GlasmioSwitchPreference(
    modifier: Modifier = Modifier,
    title: @Composable () -> Unit,
    description: String? = null,
    icon: (@Composable () -> Unit)? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    isEnabled: Boolean = true,
    showTopSeparator: Boolean = true,
    rowClickable: Boolean = false,
    switchContentDescription: String? = null,
    switchModifier: Modifier = Modifier,
    switchOnTintColor: Color = Color.Unspecified,
) {
    GlasmioPreferenceEntry(
        modifier = modifier,
        title = title,
        description = description,
        icon = icon,
        trailingContent = {
            GlasmioSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = isEnabled,
                modifier = if (switchContentDescription == null) switchModifier
                else switchModifier.semantics { contentDescription = switchContentDescription },
                onTintColor = switchOnTintColor,
            )
        },
        onClick = if (rowClickable) ({ onCheckedChange(!checked) }) else null,
        isEnabled = isEnabled,
        showTopSeparator = showTopSeparator,
    )
}

@Composable
fun GlasmioEditTextPreference(
    modifier: Modifier = Modifier,
    title: @Composable () -> Unit,
    icon: (@Composable () -> Unit)? = null,
    value: String,
    onValueChange: (String) -> Unit,
    singleLine: Boolean = true,
    isInputValid: (String) -> Boolean = { it.isNotEmpty() },
    isEnabled: Boolean = true,
    showTopSeparator: Boolean = true,
) {
    var showDialog by rememberSaveable {
        mutableStateOf(false)
    }

    PreferenceTextFieldDialog(
        visible = showDialog,
        title = title,
        initialTextFieldValue = TextFieldValue(
            text = value,
            selection = TextRange(value.length)
        ),
        singleLine = singleLine,
        isInputValid = isInputValid,
        onDone = onValueChange,
        onDismiss = { showDialog = false }
    )

    GlasmioPreferenceEntry(
        modifier = modifier,
        title = title,
        description = value,
        icon = icon,
        onClick = { showDialog = true },
        isEnabled = isEnabled,
        showTopSeparator = showTopSeparator,
    )
}

@Composable
fun GlasmioPreferenceGroupTitle(
    title: String,
    modifier: Modifier = Modifier,
) {
    GlasmioCardTitle(title, modifier)
}

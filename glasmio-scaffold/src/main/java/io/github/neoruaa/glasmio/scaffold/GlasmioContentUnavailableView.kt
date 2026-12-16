package io.github.neoruaa.glasmio.scaffold

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.ui.GlasmioButton

@Immutable
data class GlasmioContentUnavailableAction(val title: String, val onClick: () -> Unit)

/** Content for an empty, loading, or no-results state. The host supplies localized text. */
@Immutable
data class GlasmioContentUnavailableConfiguration(
    val text: String? = null,
    val secondaryText: String? = null,
    val systemName: String? = null,
    val image: Painter? = null,
    val button: GlasmioContentUnavailableAction? = null,
    val secondaryButton: GlasmioContentUnavailableAction? = null,
    val showsActivityIndicator: Boolean = false,
) {
    companion object {
        fun empty(
            text: String,
            secondaryText: String? = null,
            systemName: String? = null,
        ) = GlasmioContentUnavailableConfiguration(text, secondaryText, systemName)

        fun search(text: String, secondaryText: String? = null) =
            GlasmioContentUnavailableConfiguration(text, secondaryText, systemName = "magnifyingglass")

        fun loading(text: String? = null) =
            GlasmioContentUnavailableConfiguration(text, showsActivityIndicator = true)
    }
}

/** Centers unavailable content in the space assigned by the parent. */
@Composable
fun GlasmioContentUnavailableView(
    configuration: GlasmioContentUnavailableConfiguration,
    modifier: Modifier = Modifier,
) {
    val colors = LocalGlassColors.current
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 440.dp).padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when {
                configuration.showsActivityIndicator ->
                    GlasmioProgressIndicator(color = colors.secondaryContent)
                configuration.image != null ->
                    Image(
                        configuration.image, null, Modifier.size(42.dp),
                        colorFilter = ColorFilter.tint(colors.secondaryContent),
                    )
                configuration.systemName != null ->
                    SfIcon(configuration.systemName, null, size = 42.dp, tint = colors.secondaryContent)
            }
            configuration.text?.let {
                Text(
                    it,
                    modifier = Modifier.semantics { heading() },
                    color = colors.content,
                    textAlign = TextAlign.Center,
                    style = IosTypography.title2,
                )
            }
            configuration.secondaryText?.let {
                Text(it, color = colors.secondaryContent, textAlign = TextAlign.Center, style = IosTypography.subheadline)
            }
            configuration.button?.let { action ->
                GlasmioButton(onClick = action.onClick, emphasis = GlassEmphasis.Prominent) { Text(action.title) }
            }
            configuration.secondaryButton?.let { action ->
                GlasmioButton(onClick = action.onClick) { Text(action.title) }
            }
        }
    }
}

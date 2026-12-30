package io.github.neoruaa.glasmio.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kyant.capsule.ContinuousRoundedRectangle
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.glasmioSafeDrawing
import io.github.neoruaa.glasmio.glass.createAnimatedBlurComposeRenderEffect
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal class ToastMessage(
    val title: String,
    val body: String?,
    val durationMillis: Long,
    val icon: (@Composable () -> Unit)?,
)

/** One transient banner per host. Showing a new message replaces the previous one immediately. */
@Stable
class GlasmioToastHostState {
    internal var current by mutableStateOf<ToastMessage?>(null)
        private set

    fun show(
        title: String,
        body: String? = null,
        durationMillis: Long = 3_000L,
        icon: (@Composable () -> Unit)? = null,
    ) {
        require(durationMillis > 0) { "Toast duration must be positive" }
        current = ToastMessage(title, body, durationMillis, icon)
    }

    fun dismiss() { current = null }

    internal fun dismiss(message: ToastMessage) {
        if (current === message) dismiss()
    }
}

@Composable
fun rememberGlasmioToastHostState(): GlasmioToastHostState = remember { GlasmioToastHostState() }

private val ToastShape = ContinuousRoundedRectangle(13.dp)
// Critical damping with a 0.5 s response, k = (2π / response)².
private val ToastSpring = spring<Float>(dampingRatio = 1f, stiffness = 157.914f, visibilityThreshold = .001f)

/** Place last in a full-window Box. The host reserves no space in the underlying screen. */
@Composable
fun GlasmioToastHost(state: GlasmioToastHostState, modifier: Modifier = Modifier) {
    val message = state.current
    val accessibility = LocalAccessibilityManager.current
    val position = remember { Animatable(0f) }
    val opacity = remember { Animatable(0f) }
    var displayed by remember { mutableStateOf<ToastMessage?>(null) }
    // A replacement resets only the timeout. Reversing an exit keeps the current presentation.
    LaunchedEffect(message != null) {
        if (message == null && displayed == null) return@LaunchedEffect
        val target = if (message == null) 0f else 1f
        coroutineScope {
            launch { position.animateTo(target, ToastSpring) }
            opacity.animateTo(target, tween(500, easing = LinearEasing))
        }
        if (message == null) displayed = null
    }
    LaunchedEffect(state, message, accessibility) {
        if (message == null) return@LaunchedEffect
        displayed = message
        val timeout = accessibility?.calculateRecommendedTimeoutMillis(
            originalTimeoutMillis = message.durationMillis,
            containsIcons = message.icon != null,
            containsText = true,
            containsControls = false,
        ) ?: message.durationMillis
        delay(timeout)
        state.dismiss(message)
    }
    val item = displayed ?: return
    Box(
        modifier.fillMaxWidth()
            .graphicsLayer {
                translationY = (position.value - 1f) * size.height
                alpha = opacity.value
                clip = true
                renderEffect = createAnimatedBlurComposeRenderEffect(30.dp.toPx() * (1f - opacity.value))
            }
            .windowInsetsPadding(WindowInsets.glasmioSafeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 20.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        GlasmioToast(
            title = item.title,
            body = item.body,
            icon = item.icon,
            modifier = Modifier.graphicsLayer {
                scaleX = .8f + .2f * position.value
                scaleY = scaleX
            }.semantics { dismiss { state.dismiss(item); true } },
        )
    }
}

/** Banner content for [GlasmioToastHost] or a caller-managed presentation. */
@Composable
fun GlasmioToast(
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
    icon: (@Composable () -> Unit)? = null,
) {
    val colors = LocalGlassColors.current
    Row(
        modifier.widthIn(max = 480.dp).fillMaxWidth()
            .dropShadow(ToastShape) {
                radius = 10.dp.toPx()
                offset = Offset(0f, 5.dp.toPx())
                color = Color.Black.copy(alpha = .2f)
            }
            .background(colors.elevatedBackground.copy(alpha = 1f), ToastShape)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = 16.dp),
    ) {
        if (icon != null) Box(Modifier.padding(vertical = 16.dp).padding(end = 12.dp)) { icon() }
        Column(Modifier.weight(1f)) {
            val hasBody = !body.isNullOrBlank()
            Text(
                title,
                modifier = Modifier.paddingFromBaseline(top = 28.dp, bottom = if (hasBody) 6.dp else 16.dp),
                style = IosTypography.subheadline,
                fontWeight = FontWeight.SemiBold,
                color = colors.content,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (hasBody) Text(
                body,
                modifier = Modifier.paddingFromBaseline(top = 14.dp, bottom = 16.dp),
                style = IosTypography.footnote,
                color = colors.content,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

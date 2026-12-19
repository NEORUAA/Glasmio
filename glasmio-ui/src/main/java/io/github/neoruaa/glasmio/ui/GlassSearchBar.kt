package io.github.neoruaa.glasmio.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.shapes.Capsule
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.LocalGlassDimensions
import io.github.neoruaa.glasmio.core.segmentedControlBackground
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.GlassSurfaceStyle
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.icons.SfIcon

private const val GlassSearchTransitionMillis = 300

@Composable
fun GlasmioSearchToken(
    label: String,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    removeLabel: String = "Remove",
) {
    val colors = LocalGlassColors.current
    Row(
        modifier.clip(ConvexCapsule).background(colors.accent.copy(alpha = .14f))
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = removeLabel, onClick = onRemove)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.widthIn(max = 120.dp), style = IosTypography.footnote,
            color = colors.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.width(5.dp))
        SfIcon("xmark", null, size = 10.dp, tint = colors.accent)
    }
}

@Composable
fun <T> GlasmioSearchScopeBar(
    items: List<Pair<T, String>>,
    selected: T,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    GlasmioSegmentedControl(items, selected, onSelected, modifier, enabled = enabled)
}

/**
 * iOS-style search control that transitions from the segmented-control track color to the
 * navigation glass used by top-bar buttons. The close button expands from the trailing edge,
 * which makes the input field yield its width instead of jumping between fixed layouts.
 */
@Composable
fun GlasmioSearchBar(
    query: TextFieldValue,
    onQueryChange: (TextFieldValue) -> Unit,
    active: Boolean,
    onActiveChange: (Boolean) -> Unit,
    onClose: () -> Unit,
    placeholder: String,
    closeContentDescription: String,
    modifier: Modifier = Modifier,
    onSearch: (String) -> Unit = {},
    backdrop: Backdrop = LocalGlassBackdrop.current,
    style: GlassSurfaceStyle = GlassSurfaceStyle.Navigation,
    controlHeight: Dp = LocalGlassDimensions.current.iconButtonSize,
    searchIconSize: Dp = 16.dp,
    focusRequester: FocusRequester = remember { FocusRequester() },
    enabled: Boolean = true,
    tokens: (@Composable () -> Unit)? = null,
    clearLabel: String = "Clear",
) {
    val colors = LocalGlassColors.current
    val focusManager = LocalFocusManager.current
    val isActive = active && enabled
    var hasFocus by remember { mutableStateOf(false) }
    val transitionProgress by animateFloatAsState(
        targetValue = if (isActive) 1f else 0f,
        animationSpec = tween(
            durationMillis = GlassSearchTransitionMillis,
            easing = FastOutSlowInEasing,
        ),
        label = "glassSearchMaterial",
    )
    val showGlass by remember { derivedStateOf { transitionProgress > 0f } }

    Row(
        modifier = modifier
            .height(controlHeight)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .weight(1f)
                .height(controlHeight)
                .clickable(
                    enabled = enabled,
                    interactionSource = null,
                    indication = null,
                ) {
                    onActiveChange(true)
                    focusRequester.requestFocus()
                },
        ) {
            val fieldBackdrop = rememberLayerBackdrop()
            Box(Modifier.matchParentSize().then(
                if (hasFocus) Modifier.layerBackdrop(fieldBackdrop, reuseContent = true) else Modifier,
            )) {
                Box(
                    Modifier
                        .matchParentSize()
                        .graphicsLayer { alpha = 1f - transitionProgress }
                        .background(colors.segmentedControlBackground, Capsule()),
                )
                if (showGlass) {
                    GlassSurface(
                        modifier = Modifier
                            .matchParentSize()
                            .graphicsLayer { alpha = transitionProgress },
                        backdrop = backdrop,
                        shape = Capsule(),
                        style = style,
                    ) {}
                }
            }

            Row(
                Modifier
                    .fillMaxSize()
                    .controlLensBackground(Capsule()) { coordinates ->
                        with(fieldBackdrop) { drawBackdrop(this@controlLensBackground, coordinates) }
                    }
                    .padding(start = 11.dp, end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SfIcon(
                    systemName = "magnifyingglass",
                    contentDescription = null,
                    size = searchIconSize,
                    tint = colors.content,
                    weight = FontWeight.Medium,
                    modifier = Modifier.width(searchIconSize + 4.dp),
                )
                Spacer(Modifier.width(4.dp))
                if (tokens != null) {
                    Row(Modifier.widthIn(max = 124.dp).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)) {
                        tokens()
                    }
                    Spacer(Modifier.width(4.dp))
                }
                GlasmioEditableTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    enabled = enabled,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                        .onFocusChanged { state ->
                            hasFocus = state.isFocused
                            if (enabled && state.isFocused && !active) {
                                onActiveChange(true)
                            }
                        },
                    singleLine = true,
                    textStyle = IosTypography.body.copy(
                        color = colors.content,
                        fontWeight = FontWeight.Medium,
                    ),
                    cursorBrush = SolidColor(colors.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        if (enabled) {
                            onSearch(query.text)
                        }
                    }),
                    decorationBox = { innerTextField ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (query.text.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    style = IosTypography.body,
                                    color = colors.tertiaryContent,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            innerTextField()
                        }
                    },
                )
                if (isActive && query.text.isNotEmpty()) {
                    Box(Modifier.size(30.dp).clip(ConvexCapsule).clickable(role = Role.Button) {
                        onQueryChange(TextFieldValue())
                        focusRequester.requestFocus()
                    }, contentAlignment = Alignment.Center) {
                        SfIcon("xmark.circle.fill", clearLabel, size = 17.dp, tint = colors.secondaryContent)
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = isActive,
            enter = expandHorizontally(
                animationSpec = tween(GlassSearchTransitionMillis, easing = FastOutSlowInEasing),
                expandFrom = Alignment.End,
            ) + slideInHorizontally(
                animationSpec = tween(GlassSearchTransitionMillis, easing = FastOutSlowInEasing),
                initialOffsetX = { it },
            ) + fadeIn(animationSpec = tween(GlassSearchTransitionMillis)),
            exit = shrinkHorizontally(
                animationSpec = tween(GlassSearchTransitionMillis, easing = FastOutSlowInEasing),
                shrinkTowards = Alignment.End,
            ) + slideOutHorizontally(
                animationSpec = tween(GlassSearchTransitionMillis, easing = FastOutSlowInEasing),
                targetOffsetX = { it },
            ) + fadeOut(animationSpec = tween(GlassSearchTransitionMillis)),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(12.dp))
                GlasmioIconButton(
                    onClick = onClose,
                    size = controlHeight,
                    backdrop = backdrop,
                    style = style,
                ) {
                    SfIcon(
                        systemName = "xmark",
                        contentDescription = closeContentDescription,
                        size = 20.dp,
                        tint = colors.content,
                        weight = FontWeight.Medium,
                    )
                }
            }
        }
    }

    LaunchedEffect(active, enabled) {
        if (isActive) {
            focusRequester.requestFocus()
        } else if (hasFocus) {
            focusManager.clearFocus()
        }
    }
    BackHandler(
        enabled = isActive,
        onBack = onClose,
    )
}

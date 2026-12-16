package io.github.neoruaa.glasmio.ui

import io.github.neoruaa.glasmio.core.*
import io.github.neoruaa.glasmio.glass.*
import io.github.neoruaa.glasmio.glass.render.ProvideGlassMaterialContext
import io.github.neoruaa.glasmio.glass.render.rememberGlassMaterialContext
import io.github.neoruaa.glasmio.icons.*

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.emptyBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCombinedBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import com.kyant.capsule.ContinuousRoundedRectangle
import com.kyant.shapes.Capsule
import io.github.neoruaa.glasmio.glass.InteractiveHighlight


val GlasmioModalSheetShape = ContinuousRoundedRectangle(
    topStart = 34.dp,
    topEnd = 34.dp,
    bottomStart = 58.dp,
    bottomEnd = 58.dp,
)


@Composable
fun GlasmioModalOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    if (!visible) return
    Box(modifier.fillMaxSize().background(Color(0x3B29293A)), contentAlignment = Alignment.Center, content = content)
}

/** Figma large-sheet surface 10525:1640 in 10525:1632; inner rows remain ordinary content. */
@Composable
fun GlasmioSheetSurface(
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBlurBackdrop.current,
    shape: Shape = ContinuousRoundedRectangle(38.dp),
    interactiveHighlight: InteractiveHighlight? = null,
    applyDragScale: Boolean = true,
    interactive: Boolean = true,
    glassFraction: Float = 1f,
    content: @Composable BoxScope.() -> Unit,
) {
    if (currentSheetLensHost() != null) {
        GlasmioSheetSurface(
            modifier = modifier,
            backdrop = backdrop,
            shapeProvider = { shape },
            interactiveHighlight = interactiveHighlight,
            applyDragScale = applyDragScale,
            interactive = interactive,
            glassFraction = glassFraction,
            content = content,
        )
        return
    }
    val view = LocalView.current
    val lensHost = remember(view) { ControlLensOverlayHost(view) }
    Box(modifier, propagateMinConstraints = true) {
        CompositionLocalProvider(LocalSheetLensHost provides lensHost) {
            GlasmioSheetSurface(
                backdrop = backdrop,
                shapeProvider = { shape },
                interactiveHighlight = interactiveHighlight,
                applyDragScale = applyDragScale,
                interactive = interactive,
                glassFraction = glassFraction,
                content = content,
            )
        }
        with(lensHost) { Render() }
    }
}

@Composable
internal fun GlasmioSheetSurface(
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBlurBackdrop.current,
    shapeProvider: () -> Shape,
    interactiveHighlight: InteractiveHighlight? = null,
    applyDragScale: Boolean = true,
    interactive: Boolean = true,
    glassFraction: Float = 1f,
    glassFractionProvider: (() -> Float)? = null,
    paintsTableBackground: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val materialContext = rememberGlassMaterialContext(inheritLuminance = false)
    val colors = materialContext.colors
    val appearance = LocalGlassAppearance.current
    val opaqueSheet by remember(glassFractionProvider, glassFraction, appearance.usesBackdrop) {
        derivedStateOf {
            !appearance.usesBackdrop || (glassFractionProvider?.invoke() ?: glassFraction) <= 0.001f
        }
    }
    val inheritedMaterial = LocalIosSheetMaterialContext.current
        ?: IosSheetMaterialContext(
            colors.isDark,
            (glassFractionProvider?.invoke() ?: glassFraction).coerceIn(0f, 1f),
            LocalGlasmioSheetGroupedListStyle.current,
        )
    val resolvedDark = if (materialContext.adaptive) materialContext.isDark else inheritedMaterial.isDark
    val contentMaterial = remember(inheritedMaterial, resolvedDark, appearance.usesBackdrop) {
        val resolved = if (inheritedMaterial.isDark == resolvedDark) inheritedMaterial
            else inheritedMaterial.copy(isDark = resolvedDark)
        if (appearance.usesBackdrop) resolved else resolved.opaque()
    }
    val semanticDefaults = defaultGlassColors(materialContext.isDark, colors.accent)
    val secondaryContent = if (colors.secondaryContent == semanticDefaults.secondaryContent)
        contentMaterial.secondaryLabelColor else colors.secondaryContent
    val materialBackdrop = rememberLayerBackdrop()
    val staticGlass = glassFraction.coerceIn(0f, 1f)
    val usesLightSurfaceFill = !materialContext.isDark && !paintsTableBackground
    val systemBackground = when {
        materialContext.isDark -> Color(0xFF1C1C1E)
        usesLightSurfaceFill -> lightSheetTableFill(0f)
        else -> Color.White
    }
    val solidBackdrop = rememberControlLensColorBackdrop(systemBackground)
    val exportsMaterial = contentMaterial.hasVibrancy && !opaqueSheet
    // Provide a Sheet-colored sample beyond the material's rounded outline as lenses lift past it.
    val lensBackdrop = if (exportsMaterial) rememberCombinedBackdrop(solidBackdrop, materialBackdrop) else solidBackdrop
    val innerShadows = rememberNavigationInnerShadows(true)
    val animationScope = rememberCoroutineScope()
    val activeInteractiveHighlight = interactiveHighlight ?: remember(animationScope) {
        InteractiveHighlight(animationScope = animationScope)
    }
    val pressProgress = remember(activeInteractiveHighlight) {
        derivedStateOf { activeInteractiveHighlight.pressProgress }
    }
    val sheetLayerBlock: (GraphicsLayerScope.() -> Unit)? = if (applyDragScale) {
        {
            applyGlassDragScale(
                pressProgress = activeInteractiveHighlight.pressProgress,
                offset = activeInteractiveHighlight.offset,
            )
        }
    } else {
        null
    }
    // Modal sheet surfaces render in a separate dialog window; the shared backdrop
    // lives in the app window, so sample it with window-space coordinates. The library's
    // localPositionOf mapping cannot cross compose owners and silently sampled nothing.
    val sheetRaster = if (appearance.usesBackdrop && backdrop is LayerBackdrop) rememberGraphicsLayer() else null
    val backdropRenderer = if (appearance.usesBackdrop) {
        if (backdrop is LayerBackdrop && sheetRaster != null) {
            remember(backdrop, sheetRaster) { CrossWindowBackdrop(backdrop, sheetRaster, renderScale = 0.5f) }
        } else {
            rememberCrossWindowBackdrop(backdrop)
        }
    } else {
        emptyBackdrop()
    }
    val liveOverlayColor: (() -> Color)? = remember(glassFractionProvider, appearance.usesBackdrop, systemBackground, usesLightSurfaceFill) {
        if (appearance.usesBackdrop && glassFractionProvider != null) {
            {
                val g = glassFractionProvider().coerceIn(0f, 1f)
                if (usesLightSurfaceFill) lightSheetTableFill(g) else systemBackground.copy(alpha = 1f - g)
            }
        } else null
    }
    Box(
        modifier
            .fillMaxWidth()
            .clearLensBackground()
                .navigationGlassBackground(
                    backdrop = backdropRenderer,
                    shape = shapeProvider,
                    containerColor = if (appearance.reduceTransparency || opaqueSheet) systemBackground else colors.container,
                    containerAlphaMultiplier = if (opaqueSheet) 1f else 1.25f,
                    navigationMaterial = true,
                    innerShadows = innerShadows,
                    isDark = colors.isDark,
                    materialContext = materialContext,
                    appearance = appearance,
                    material = NavigationGlassMaterial.RegularLarge,
                    sampleBackdrop = !opaqueSheet,
                    exportedBackdrop = if (exportsMaterial) materialBackdrop else null,
                    pressProgressState = pressProgress,
                    highlightAlphaMultiplier = if (opaqueSheet) 0f else staticGlass,
                    innerShadowAlpha = if (opaqueSheet) 0f else staticGlass,
                    materialPaintAlpha = if (opaqueSheet) 0f else staticGlass,
                    overlayColor = if (appearance.usesBackdrop && !opaqueSheet && glassFractionProvider == null) {
                        if (usesLightSurfaceFill) lightSheetTableFill(staticGlass)
                        else systemBackground.copy(alpha = 1f - staticGlass)
                    } else Color.Transparent,
                    glassFractionProvider = if (!opaqueSheet) glassFractionProvider else null,
                    overlayColorProvider = if (!opaqueSheet) liveOverlayColor else null,
                    layerBlock = sheetLayerBlock,
                )
                .then(if (interactive) activeInteractiveHighlight.modifier else Modifier)
                .then(if (interactive) activeInteractiveHighlight.gestureModifier else Modifier),
            content = {
                ProvideGlassMaterialContext(materialContext) {
                    CompositionLocalProvider(
                        LocalGroupedListBackgroundAlpha provides SheetGroupedListBackgroundAlpha,
                        LocalIosSheetMaterialContext provides contentMaterial,
                        LocalIosSheetBackdrop provides materialBackdrop,
                        LocalControlLensBackdrop provides lensBackdrop,
                        LocalBottomControlContact provides null,
                        LocalIosToolbarActionGroup provides null,
                        LocalToolbarActionSeparation provides null,
                        LocalGlassColors provides colors.copy(
                            groupedBackground = contentMaterial.tableColor,
                            elevatedBackground = contentMaterial.cellColor,
                            separator = contentMaterial.separatorColor,
                            secondaryContent = secondaryContent,
                        ),
                    ) {
                        content()
                    }
                }
            },
    )
}

/** Figma node 754:62559: title, optional message, and a vertically grouped action list. */
@Composable
fun GlasmioActionSheet(
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    backdrop: Backdrop = LocalBlurBackdrop.current,
    shape: Shape = GlasmioModalSheetShape,
    showHandle: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    GlasmioSheetSurface(modifier, backdrop, shape) {
        GlasmioActionSheetContent(
            title = title,
            message = message,
            showHandle = showHandle,
            content = content,
        )
    }
}

@Composable
fun GlasmioActionSheetContent(
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    showHandle: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalGlassColors.current
    CompositionLocalProvider(LocalContentColor provides colors.content) {
        Column(
            modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(
                top = if (showHandle) 4.dp else 18.dp,
                bottom = 18.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (showHandle) {
                Box(Modifier.fillMaxWidth().height(12.dp), contentAlignment = Alignment.TopCenter) {
                    Box(
                        Modifier
                            .size(width = 58.dp, height = 4.dp)
                            .background(LocalGlassColors.current.tertiaryContent.copy(alpha = 0.55f), Capsule()),
                    )
                }
            }
            Column(Modifier.padding(horizontal = 8.dp)) {
                Text(title, style = IosTypography.headline, color = colors.content)
                message?.let {
                    Text(
                        it,
                        style = IosTypography.subheadline,
                        color = LocalGlassColors.current.secondaryContent,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
            }
            GlasmioGroupedList(content = content)
        }
    }
}

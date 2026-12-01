package io.github.neoruaa.glasmio.glass

import androidx.compose.ui.graphics.Color
import io.github.neoruaa.glasmio.core.DefaultGlassDiffusion
import io.github.neoruaa.glasmio.core.GlassAppearance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassDiffusionTest {

    @Test
    fun appearanceNormalizesDiffusionAndDefaultsToHalf() {
        assertEquals(0.5f, DefaultGlassDiffusion, 0f)
        assertEquals(0.5f, GlassAppearance().resolvedGlassDiffusion, 0f)
        assertEquals(0.5f, GlassAppearance(glassDiffusion = Float.NaN).resolvedGlassDiffusion, 0f)
        assertEquals(0.5f, GlassAppearance(glassDiffusion = Float.POSITIVE_INFINITY).resolvedGlassDiffusion, 0f)
        assertEquals(0f, GlassAppearance(glassDiffusion = -0.3f).resolvedGlassDiffusion, 0f)
        assertEquals(1f, GlassAppearance(glassDiffusion = 1.4f).resolvedGlassDiffusion, 0f)
    }

    @Test
    fun regularDiffusionMatchesReverseEngineeredPiecewiseCurves() {
        // Clear limit (d = 0.0)
        val clearLightWeights = regularGlassDiffusionFillWeights(darkFraction = 0f, fillOpacity = 1f, diffusion = 0f)
        assertEquals(0f, clearLightWeights.darken, 1e-6f)
        assertEquals(0.675f, clearLightWeights.lighten, 1e-6f)
        assertEquals(0f, clearLightWeights.normal, 1e-6f)
        assertEquals(0f, regularGlassDiffusionFaceFill(isDark = false, diffusion = 0f).alpha, 1e-6f)

        val clearDarkWeights = regularGlassDiffusionFillWeights(darkFraction = 1f, fillOpacity = 1f, diffusion = 0f)
        assertEquals(0.675f, clearDarkWeights.darken, 1e-6f)
        assertEquals(0f, clearDarkWeights.lighten, 1e-6f)
        assertEquals(0f, clearDarkWeights.normal, 1e-6f)
        // Dark large surface maxLuminance relaxes from 0.35 (rollOff 0.65) to 0.45 (rollOff 0.55).
        assertEquals(0.55f, regularGlassDiffusionRollOff(0.65f, 160f, diffusion = 0f), 1e-6f)
        assertEquals(0.4f, regularGlassDiffusionRollOff(0.4f, 48f, diffusion = 0f), 1e-6f)

        // Default point (d = 0.5)
        val defaultLight = NavigationMaterialRecipe.resolve(false, NavigationGlassMaterial.RegularMedium, glassDiffusion = 0.5f)
        val defaultDark = NavigationMaterialRecipe.resolve(true, NavigationGlassMaterial.RegularMedium, glassDiffusion = 0.5f)
        assertTrue(defaultLight.matches(NavigationMaterialRecipe.resolve(false, NavigationGlassMaterial.RegularMedium)))
        assertTrue(defaultDark.matches(NavigationMaterialRecipe.resolve(true, NavigationGlassMaterial.RegularMedium)))
        assertEquals(0.2f, defaultLight.faceFill.alpha, 1e-6f)
        assertEquals(0f, defaultDark.faceFill.alpha, 1e-6f)
        assertEquals(0.65f, defaultDark.luminanceRollOff, 1e-6f)

        // Tinted limit (d = 1.0)
        val tintedLightWeights = regularGlassDiffusionFillWeights(darkFraction = 0f, fillOpacity = 1f, diffusion = 1f)
        assertEquals(0.9f, tintedLightWeights.lighten, 1e-6f)
        assertEquals(1f, tintedLightWeights.normal, 1e-6f)
        val tintedLight = NavigationMaterialRecipe.resolve(false, NavigationGlassMaterial.RegularMedium, glassDiffusion = 1f)
        assertEquals(Color.White.copy(alpha = 0.5f), tintedLight.faceFill)

        val tintedDark = NavigationMaterialRecipe.resolve(true, NavigationGlassMaterial.RegularMedium, glassDiffusion = 1f)
        assertEquals(Color(red = 0.125f, green = 0.125f, blue = 0.125f, alpha = 0.5f), tintedDark.faceFill)
        assertEquals(0.125f, tintedDark.faceFill.red, 1f / 255f)
        assertEquals(0.5f, tintedDark.faceFill.alpha, 1f / 255f)
        assertEquals(0.65f, tintedDark.luminanceRollOff, 1e-6f)

        // Automatic size-dependent dark Regular maxLuminance mapping at d = 0.0
        val autoClearDark = NavigationMaterialRecipe.resolve(true, null, glassDiffusion = 0f)
        assertEquals(0.4f, autoClearDark.forMinimumDimension(48f).luminanceRollOff, 1e-6f)
        assertEquals(0.475f, autoClearDark.forMinimumDimension(84f).luminanceRollOff, 1e-6f)
        assertEquals(0.55f, autoClearDark.forMinimumDimension(160f).luminanceRollOff, 1e-6f)
    }

    @Test
    fun shaderSourcesContainDiffusionFillUniformAndMultiChannelCheck() {
        assertTrue(
            NativeAtlasMaterialFunctions.contains(
                "nativeAtlasFillWeights.x > 0.0 || nativeAtlasFillWeights.y > 0.0 || nativeAtlasFillWeights.z > 0.0",
            ),
        )
    }

    @Test
    fun clearDiffusionScalesBlurBelowHalfAndActivatesBlurFillAboveHalf() {
        assertEquals(0f, clearGlassDiffusionBlurRadius(2.25f, 0f), 1e-6f)
        assertEquals(1.125f, clearGlassDiffusionBlurRadius(2.25f, 0.25f), 1e-6f)
        assertEquals(2.25f, clearGlassDiffusionBlurRadius(2.25f, 0.5f), 1e-6f)
        assertEquals(2.25f, clearGlassDiffusionBlurRadius(2.25f, 1f), 1e-6f)

        assertEquals(0f, clearGlassDiffusionFillRadius(density = 3f, diffusion = 0f), 1e-6f)
        assertEquals(0f, clearGlassDiffusionFillRadius(density = 3f, diffusion = 0.5f), 1e-6f)
        assertEquals(24f, clearGlassDiffusionFillRadius(density = 3f, diffusion = 0.75f), 1e-6f)

        val midTinted = clearGlassDiffusionFillWeights(fillOpacity = 1f, diffusion = 0.75f)
        assertEquals(0f, midTinted.darken, 1e-6f)
        assertEquals(0f, midTinted.lighten, 1e-6f)
        assertEquals(0.5f, midTinted.normal, 1e-6f)

        val fullTinted = clearGlassDiffusionFillWeights(fillOpacity = 1f, diffusion = 1f)
        assertEquals(1f, fullTinted.normal, 1e-6f)
    }

    @Test
    fun sidebarDiffusionRetainsFloorAndLiftsDarkBlackLevel() {
        val clearSidebar = sidebarGlassDiffusionWeights(isDark = true, diffusion = 0f)
        assertEquals(0.675f, clearSidebar.darken, 1e-6f)
        assertEquals(0.25f, clearSidebar.normal, 1e-6f)
        assertEquals(0.1f, sidebarGlassDiffusionBlack(isDark = true, diffusion = 0f), 1e-6f)
        assertEquals(0.2f, sidebarGlassDiffusionFaceFill(isDark = false, diffusion = 0f).alpha, 1e-6f)
        assertEquals(0f, sidebarGlassDiffusionFaceFill(isDark = true, diffusion = 0f).alpha, 1e-6f)

        val tintedSidebar = sidebarGlassDiffusionWeights(isDark = true, diffusion = 1f)
        assertEquals(0.9f, tintedSidebar.darken, 1e-6f)
        assertEquals(1f, tintedSidebar.normal, 1e-6f)
        assertEquals(0.15f, sidebarGlassDiffusionBlack(isDark = true, diffusion = 1f), 1e-6f)
        assertEquals(0.5f, sidebarGlassDiffusionFaceFill(isDark = false, diffusion = 1f).alpha, 1f / 255f)
        assertEquals(0.5f, sidebarGlassDiffusionFaceFill(isDark = true, diffusion = 1f).alpha, 1f / 255f)
        assertEquals(0f, sidebarGlassDiffusionFaceFill(isDark = true, diffusion = 1f).red, 1e-6f)
    }
}

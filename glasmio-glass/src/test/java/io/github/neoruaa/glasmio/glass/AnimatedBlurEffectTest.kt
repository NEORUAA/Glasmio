package io.github.neoruaa.glasmio.glass

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimatedBlurEffectTest {
    @Test fun thinFilmUsesBarHeightForRadiusAndKeepsTheSafeAreaAtFullStrength() {
        val standard = topBarFilm(height = 101f, inset = 47f, density = 1f)
        assertEquals(2f, standard.radius, .001f)
        assertEquals(47f, standard.rampStart, .001f)
        val tall = topBarFilm(height = 290f, inset = 94f, density = 2f)
        assertEquals(5f, tall.radius, .001f)
        assertEquals(162f, tall.rampStart, .001f)
        assertEquals(2.25f, topBarFilm(76f, 0f, 1f).radius, .001f)
        assertEquals(2f, topBarFilm(30f, 0f, 1f).radius, .001f)
        assertEquals(2.5f, topBarFilm(150f, 0f, 1f).radius, .001f)
    }

    @Test
    fun shaderUsesUnifiedAxisAndBoundsUniforms() {
        assertTrue(AnimatedGaussianBlurShader.contains("uniform float sigma;"))
        assertTrue(AnimatedGaussianBlurShader.contains("uniform float2 axis;"))
        assertTrue(AnimatedGaussianBlurShader.contains("uniform float4 bounds;"))
        assertTrue(AnimatedGaussianBlurShader.contains("for (int k = 0; k < 16; ++k)"))
    }

    @Test
    fun nonPositiveOrNonFiniteRadiusReturnsNull() {
        assertNull(createAnimatedBlurRenderEffect(0f))
        assertNull(createAnimatedBlurRenderEffect(0.005f))
        assertNull(createAnimatedBlurRenderEffect(-4f))
        assertNull(createAnimatedBlurRenderEffect(Float.NaN))
        assertNull(createAnimatedBlurRenderEffect(Float.POSITIVE_INFINITY))
    }
}

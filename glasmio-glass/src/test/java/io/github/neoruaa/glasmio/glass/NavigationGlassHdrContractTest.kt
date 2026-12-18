package io.github.neoruaa.glasmio.glass

import io.github.neoruaa.glasmio.glass.render.NativeGlassLayerHeadroomTracker
import io.github.neoruaa.glasmio.glass.render.RuntimeShaderPool
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationGlassHdrContractTest {

    @Test
    fun outerRefractionUnpremultipliesAndPreservesOpaqueAlpha() {
        assertFalse(NativeAtlasMaterialFunctions.contains("result = mix(result, outer, outerOpacity);"))
        assertTrue(NativeAtlasMaterialFunctions.contains("float outerAlpha = clamp(outer.a, 0.0, 1.0);"))
        assertTrue(NativeAtlasMaterialFunctions.contains("float3 outerColor = nativeAtlasFlush(outer.rgb / outerAlpha);"))
        assertTrue(NativeAtlasMaterialFunctions.contains("result.rgb = mix(result.rgb, outerColor, outerOpacity * outerAlpha);"))
    }

    @Test
    fun morphFieldSeparatesBoundaryHighlightNormalFromOvalRefractionNormal() {
        assertTrue(MorphGlassFieldShader.contains("float3 navigationGlassShapeField(float2 point) { return morphGlassField(point, 0.0); }"))
        assertTrue(MorphGlassFieldShader.contains("float3 navigationGlassField(float2 point) { return morphGlassField(point, shapeNormalMix); }"))
        val wrapped = nativeGlassCompletionFieldFunctions(MorphGlassFieldShader)
        assertTrue(wrapped.contains("return navigationGlassField(point);"))
        assertFalse(wrapped.contains("float3 navigationGlassShapeField(float2 point) { return navigationGlassField(point); }"))
    }

    @Test
    fun retainedManagedCompletionProgramRemainsPoolable() {
        assertNotNull(RuntimeShaderPool.uniformSlots(NativeRetainedCompletionProgramManaged))
        assertNotNull(RuntimeShaderPool.uniformSlots(NativeRetainedCompletionProgram))
    }

    @Test
    fun layerHeadroomTrackerRecreatesAcrossRampAndAvoidsSteadyStateThrash() {
        val tracker = NativeGlassLayerHeadroomTracker()
        // Frame 1 at hdrSdrRatio = 1.0 initializes without redundant recreation.
        assertFalse(tracker.needsLayerRecreation(managed = true, rawHeadroom = 1f))
        // Small noise stays calm.
        assertFalse(tracker.needsLayerRecreation(managed = true, rawHeadroom = 1.08f))

        var recreations = 0
        for (ratio in listOf(1.16f, 1.25f, 1.40f, 1.60f, 1.90f, 2.20f, 3.00f, 4.50f, 5.00f, 6.50f, 8.00f)) {
            if (tracker.needsLayerRecreation(managed = true, rawHeadroom = ratio)) {
                recreations++
                tracker.onLayersAllocated(managed = true, rawHeadroom = ratio)
            }
        }
        assertTrue("Expected bounded ramp recreations (2..3), got $recreations", recreations in 2..3)
        // Fluctuating above sufficient headroom never thrashes.
        assertFalse(tracker.needsLayerRecreation(managed = true, rawHeadroom = 5.0f))
        assertFalse(tracker.needsLayerRecreation(managed = true, rawHeadroom = 3.2f))
        assertFalse(tracker.needsLayerRecreation(managed = true, rawHeadroom = 6.0f))
        assertFalse(tracker.needsLayerRecreation(managed = true, rawHeadroom = 8.0f, settled = true))
    }

    @Test
    fun layerHeadroomTrackerRecoversAfterHeadroomDropOrWindowResume() {
        val tracker = NativeGlassLayerHeadroomTracker()
        tracker.onLayersAllocated(managed = true, rawHeadroom = 5.0f)
        // Going to launcher drops ratio to 1.0; returning ramps back to 5.0.
        assertFalse(tracker.needsLayerRecreation(managed = true, rawHeadroom = 1.0f))
        assertTrue(tracker.needsLayerRecreation(managed = true, rawHeadroom = 1.2f))
        tracker.onLayersAllocated(managed = true, rawHeadroom = 5.0f)
        // Even if display callbacks were throttled while hidden, window resume resets the floor.
        tracker.markWindowResumed()
        assertTrue(tracker.needsLayerRecreation(managed = true, rawHeadroom = 5.0f))
        tracker.onLayersAllocated(managed = true, rawHeadroom = 5.0f)
        assertFalse(tracker.needsLayerRecreation(managed = true, rawHeadroom = 5.0f))
    }

    @Test
    fun layerHeadroomTrackerSettlesForModerateHeadroomPanelsAndSdrToHdrToggle() {
        val tracker = NativeGlassLayerHeadroomTracker()
        // Starts SDR, then toggles HDR on.
        assertFalse(tracker.needsLayerRecreation(managed = false, rawHeadroom = 1f))
        assertTrue(tracker.needsLayerRecreation(managed = true, rawHeadroom = 1f))
        tracker.onLayersAllocated(managed = true, rawHeadroom = 1f)
        // Ramps to 1.20 then settles at 1.45 (below 1.20 * 1.35 = 1.62).
        assertTrue(tracker.needsLayerRecreation(managed = true, rawHeadroom = 1.20f))
        tracker.onLayersAllocated(managed = true, rawHeadroom = 1.20f)
        assertFalse(tracker.needsLayerRecreation(managed = true, rawHeadroom = 1.45f, settled = false))
        assertTrue(tracker.needsLayerRecreation(managed = true, rawHeadroom = 1.45f, settled = true))
        tracker.onLayersAllocated(managed = true, rawHeadroom = 1.45f)
        assertFalse(tracker.needsLayerRecreation(managed = true, rawHeadroom = 1.45f, settled = true))
    }
}

package io.github.neoruaa.glasmio.glass

import android.graphics.BlendMode
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.glass.render.BackdropEffectScope
import io.github.neoruaa.glasmio.glass.render.BackdropEffectScopeImpl
import io.github.neoruaa.glasmio.glass.render.GlassColorSpaceShaderFunctions
import io.github.neoruaa.glasmio.glass.render.asAndroidRuntimeShader
import io.github.neoruaa.glasmio.glass.render.isRuntimeShaderSupported
import io.github.neoruaa.glasmio.glass.render.internal.FilterOutputInset
import io.github.neoruaa.glasmio.glass.render.optics.glassCornerRadii
import io.github.neoruaa.glasmio.glass.render.optics.NativeGlassRefractionFunctions
import io.github.neoruaa.glasmio.glass.render.optics.NativeGlassSpectralFunctions
import io.github.neoruaa.glasmio.glass.render.optics.CustomGlassChromaticFunctions
import java.util.LinkedHashMap
import kotlin.math.ceil
import kotlin.math.max

/**
 * Native face and coverage for an existing control's explicit optical recipe. The optical
 * lambda retains its own blur, track transform, lens and press physics. Its filtered sample
 * and the untouched source occupy separate GPU regions so completion always sees raw L0.
 */
fun BackdropEffectScope.nativeControlGlass(
    isDark: Boolean,
    materialAlpha: Float,
    idleColor: Color = Color.Transparent,
    overlayColor: Color = Color.Transparent,
    material: NavigationGlassMaterial? = null,
    optics: BackdropEffectScope.() -> Unit,
) = nativeControlGlassImpl(isDark, materialAlpha, idleColor, overlayColor, material, optics = optics)

internal fun BackdropEffectScope.nativeControlGlassImpl(
    isDark: Boolean,
    materialAlpha: Float,
    idleColor: Color = Color.Transparent,
    overlayColor: Color = Color.Transparent,
    material: NavigationGlassMaterial? = null,
    completion: NativeGlassCompletion? = null,
    field: NativeGlassFilterField? = null,
    sourcePadding: Float = 24.dp.toPx(),
    optics: BackdropEffectScope.() -> Unit,
) {
    val storage = this as? BackdropEffectScopeImpl
    if (storage == null || !isRuntimeShaderSupported()) { optics(); return }
    // Existing controls use an explicit blur no larger than 8 pt and an inward lens.
    // Reserve its Gaussian source support before the lambda binds its capture origin.
    padding = max(padding, sourcePadding)
    val raw = renderEffect?.asAndroidRenderEffect()
    optics()
    val filtered = renderEffect?.asAndroidRenderEffect()
    val base = IntSize(ceil(size.width + padding * 2f).toInt().coerceAtLeast(1),
        ceil(size.height + padding * 2f).toInt().coerceAtLeast(1))
    fun region(name: String, source: RenderEffect?, y: Float): RenderEffect {
        val shader = obtainRuntimeShader("Glasmio.NativeControl.pack.$name", NativeControlRegionShader).asAndroidRuntimeShader()
        shader.setFloatUniform("regionSize", base.width.toFloat(), base.height.toFloat())
        shader.setFloatUniform("regionOffset", 0f, y)
        val mask = RenderEffect.createRuntimeShaderEffect(shader, "content")
        return source?.let { RenderEffect.createChainEffect(mask, it) } ?: mask
    }
    val producer = RenderEffect.createBlendModeEffect(region("raw", raw, 0f),
        region("filtered", filtered, base.height.toFloat()), BlendMode.PLUS)
    completeNativeFilteredGlass(base, producer, isDark, material, materialAlpha, idleColor, overlayColor,
        field = field, completion = completion)
}

/** Owned SDR menu optics over an already materialized native A plane, in effect pixels. */
internal data class NativeMenuTransitionRefraction(
    val sampleExtent: IntSize,
    val drawingBounds: Rect,
    val center: Offset,
    val halfSize: Size,
    val height: Float,
    val amount: Float,
    val hasSecondary: Boolean,
) {
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun configure(shader: android.graphics.RuntimeShader) {
        shader.setFloatUniform("transitionSampleExtent", sampleExtent.width.toFloat(), sampleExtent.height.toFloat())
        shader.setFloatUniform("transitionDrawingBounds", drawingBounds.left, drawingBounds.top, drawingBounds.right, drawingBounds.bottom)
        shader.setFloatUniform("transitionCenter", center.x, center.y)
        shader.setFloatUniform("transitionHalfSize", halfSize.width, halfSize.height)
        shader.setFloatUniform("transitionLens", height, amount)
        shader.setFloatUniform("transitionHasSecondary", if (hasSecondary) 1f else 0f)
    }
}

private data class NativeControlCompletionSourceKey(
    val functions: String,
    val colorManaged: Boolean,
    val filteredIsNativeRaw: Boolean,
    val topology: NativeGlassCompletionTopology,
    val samplingLayoutKey: String,
)

/** Raw and explicitly filtered regions have identical grids, rather than native mip dimensions. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun BackdropEffectScope.completeNativeFilteredGlass(
    base: IntSize,
    producer: RenderEffect?,
    isDark: Boolean,
    material: NavigationGlassMaterial?,
    alpha: Float,
    idleColor: Color = Color.Transparent,
    overlayColor: Color = Color.Transparent,
    origin: Offset = Offset(padding, padding),
    field: NativeGlassFilterField? = null,
    completion: NativeGlassCompletion? = null,
    filteredIsNativeRaw: Boolean = false,
    opticalRect: IntRect = IntRect(0, base.height, base.width, base.height * 2),
    storageSize: IntSize = IntSize(base.width, base.height * 2),
): RenderEffect {
    val storage = this as BackdropEffectScopeImpl
    val resolvedCompletion = completion ?: NativeGlassCompletion(NavigationMaterialRecipe.resolve(isDark, material), isDark,
        if (material == NavigationGlassMaterial.Clear) 1f else 0f,
        materialAlpha = alpha, edgeAlpha = alpha,
        idleColor = idleColor, overlayColor = overlayColor)
    val topology = resolvedCompletion.programTopology()
    val atlas = NativeGlassMipAtlas(base, storageSize, listOf(
        IntRect(0, 0, base.width, base.height), opticalRect),
        producer, storage.colorManagedNativeGlass,
        allowHardwareLinearSampling = storage.supportsNativeGlassHardwareLinearSampling)
    val retainedPair = Build.VERSION.SDK_INT >= 36 && storage.supportsRetainedOpticalStage &&
        storage.supportsNativeGlassHardwareLinearSampling && !atlas.nativeGammaStorage && filteredIsNativeRaw &&
        field == null && topology == OrdinaryAtlasCompletion
    val functions = field?.shaderFunctions ?: NativeDefaultFieldShader
    val sources = storage.cachedResource("Glasmio.NativeControl.complete.sources") {
        object : LinkedHashMap<NativeControlCompletionSourceKey, String>(8, .75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<NativeControlCompletionSourceKey, String>?): Boolean =
                size > 8
        }
    }
    val source = if (retainedPair) {
        if (atlas.colorManaged) NativeRetainedCompletionProgramManaged else NativeRetainedCompletionProgram
    } else sources.getOrPut(
        NativeControlCompletionSourceKey(functions, atlas.colorManaged, filteredIsNativeRaw, topology,
        samplingLayoutKey = atlas.samplingLayoutKey)) {
        nativeGlassCompletionFieldFunctions(functions, topology.needsRoundedField) +
            atlas.samplingFunctions +
            (if (!atlas.colorManaged && !atlas.nativeGammaStorage && topology.hasPressGlow) GlassColorSpaceShaderFunctions else "") +
            (if (filteredIsNativeRaw) NativeControlFilteredRawFunctions else NativeControlFilteredFunctions) +
            nativeGlassCompletionShader(topology,
                customShadowDistance = functions.contains("navigationGlassShadowDistance("))
    }
    val shader = obtainRuntimeShader("Glasmio.NativeControl.complete.${atlas.colorManaged}.$filteredIsNativeRaw.$retainedPair.${topology.cacheKey}.layout=${atlas.samplingLayoutKey}.${functions.hashCode()}",
        source).asAndroidRuntimeShader()
    atlas.configure(shader)
    if (retainedPair) shader.setFloatUniform("nativeAtlasLastLevel", -1f)
    if (field == null) {
        shader.setFloatUniform("size", size.width, size.height)
        shader.setFloatUniform("cornerRadii", glassCornerRadii(shape, size, layoutDirection, this))
    } else field.configure(shader)
    storage.materializeNativeGlassAtlas(atlas)
    configureNativeGlassCompletion(shader, resolvedCompletion, storage, origin, sharedShadow = retainedPair)
    return RenderEffect.createRuntimeShaderEffect(shader, "content").also { renderEffect = it.asComposeRenderEffect() }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun BackdropEffectScopeImpl.pairedMenuShader(
    field: String,
    topology: NativeGlassCompletionTopology,
): RuntimeShader {
    val key = "Glasmio.NativeControl.pairedMenu.$colorManagedNativeGlass.${topology.cacheKey}.${field.hashCode()}"
    val sources = cachedResource("Glasmio.NativeControl.pairedMenu.sources") {
        mutableMapOf<NativeControlCompletionSourceKey, String>()
    }
    val source = sources.getOrPut(NativeControlCompletionSourceKey(
        field, colorManagedNativeGlass, filteredIsNativeRaw = true, topology, "mip",
    )) {
        val sampling = if (colorManagedNativeGlass) nativeRegularHardwareManagedSampling else nativeRegularHardwareSdrSampling
        nativeGlassCompletionFieldFunctions(field, topology.needsRoundedField) + sampling +
            NativeAtlasMaterialFunctions + NativeMenuTransitionSampling +
            nativeGlassCompletionShader(topology,
                opticalStage = "    coordinate -= float2($FilterOutputInset.0);\n" + NativeAtlasOpticalStage,
                menuTransition = true)
    }
    return obtainRuntimeShader(key, source).asAndroidRuntimeShader()
}

/** Only the owned menu caller supplies A and raw L0; generic control sources remain unchanged. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun BackdropEffectScope.completeNativeMenuFilteredGlass(
    base: IntSize,
    origin: Offset,
    field: NativeGlassFilterField,
    completion: NativeGlassCompletion,
    transitionRefraction: NativeMenuTransitionRefraction?,
    opticalRect: IntRect = IntRect(0, base.height, base.width, base.height * 2),
    storageSize: IntSize = IntSize(base.width, base.height * 2),
    pairedMenu: Boolean = false,
): RenderEffect {
    val storage = this as BackdropEffectScopeImpl
    val topology = completion.programTopology()
    val atlas = NativeGlassMipAtlas(base, storageSize, listOf(
        IntRect(0, 0, base.width, base.height), opticalRect),
        null, storage.colorManagedNativeGlass,
        allowHardwareLinearSampling = storage.supportsNativeGlassHardwareLinearSampling)
    val functions = field.shaderFunctions
    val shader = if (pairedMenu) storage.pairedMenuShader(functions, topology) else {
        val sources = storage.cachedResource("Glasmio.NativeControl.menuComplete.sources") {
            object : LinkedHashMap<NativeControlCompletionSourceKey, String>(8, .75f, true) {
                override fun removeEldestEntry(eldest: MutableMap.MutableEntry<NativeControlCompletionSourceKey, String>?): Boolean =
                    size > 8
            }
        }
        val source = sources.getOrPut(NativeControlCompletionSourceKey(functions, atlas.colorManaged,
            filteredIsNativeRaw = true, topology = topology, samplingLayoutKey = atlas.samplingLayoutKey)) {
            nativeGlassCompletionFieldFunctions(functions, topology.needsRoundedField) +
                atlas.samplingFunctions +
                (if (!atlas.colorManaged && !atlas.nativeGammaStorage && topology.hasPressGlow) GlassColorSpaceShaderFunctions else "") +
                NativeControlFlushFunctions + NativeGlassRefractionFunctions + NativeMenuTransitionSampling +
                nativeGlassCompletionShader(topology,
                    customShadowDistance = functions.contains("navigationGlassShadowDistance("),
                    menuTransition = true)
        }
        obtainRuntimeShader("Glasmio.NativeControl.menuComplete.${atlas.colorManaged}.${topology.cacheKey}.layout=${atlas.samplingLayoutKey}.${functions.hashCode()}",
            source).asAndroidRuntimeShader()
    }
    atlas.configure(shader)
    if (pairedMenu) shader.setFloatUniform("nativeAtlasLastLevel", -1f)
    field.configure(shader)
    if (transitionRefraction != null) transitionRefraction.configure(shader)
    else shader.setFloatUniform("transitionSampleExtent", 0f, 0f)
    storage.materializeNativeGlassAtlas(atlas)
    configureNativeGlassCompletion(shader, completion, storage, origin, setOutputAlpha = true)
    return RenderEffect.createRuntimeShaderEffect(shader, "content").also { renderEffect = it.asComposeRenderEffect() }
}

private const val NativeControlRegionShader = """
uniform shader content;
uniform float2 regionSize;
uniform float2 regionOffset;
half4 main(float2 p) {
    float2 local = p - regionOffset;
    if (local.x < 0.0 || local.y < 0.0 || local.x >= regionSize.x || local.y >= regionSize.y) return half4(0.0);
    return content.eval(local);
}
"""

private const val NativeControlFlushFunctions = """
float3 nativeAtlasFlush(float3 color) {
    return float3(abs(color.r) < .000001 ? 0.0 : color.r,
        abs(color.g) < .000001 ? 0.0 : color.g, abs(color.b) < .000001 ? 0.0 : color.b);
}
"""

private const val NativeControlFilteredFunctions = NativeControlFlushFunctions + """
float4 nativeAtlasFiltered(float2 coordinate, float3 field) {
    float4 sampled = nativeAtlasBilinear(coordinate, 1);
    return float4(nativeAtlasFlush(sampled.rgb / max(sampled.a, .000001)), sampled.a);
}
"""

private const val NativeControlFilteredRawFunctions = NativeControlFlushFunctions + """
float4 nativeAtlasFiltered(float2 coordinate, float3 field) {
    // Native inner/fill/outer already establishes its raw RGB/alpha contract.
    // A native outer sample with alpha below one must not be unpremultiplied here.
    return nativeAtlasBilinear(coordinate, 1);
}
"""

/** B samples A's private SDR texture once per address; raw L0 keeps its existing sampler. */
private const val NativeMenuTransitionSampling = """
uniform float2 transitionSampleExtent;
uniform float4 transitionDrawingBounds;
uniform float2 transitionCenter;
uniform float2 transitionHalfSize;
uniform float2 transitionLens;
uniform float transitionHasSecondary;
half4 nativeMenuTransitionSample(float2 coord) {
    float4 rect = nativeAtlasRect(1);
    return half4(nativeAtlasDecode(float4(content.eval(rect.xy + clamp(coord, float2(0.5), transitionSampleExtent - float2(0.5))))));
}
half4 nativeGlassSample(float2 coord, float blurRadius) { return nativeMenuTransitionSample(coord); }
""" + NativeGlassSpectralFunctions + CustomGlassChromaticFunctions + """
float4 nativeMenuFiltered(float2 coord, float3 liquid) {
    if (transitionSampleExtent.x == 0.0) return nativeAtlasBilinear(coord, 1);
    if (coord.x < transitionDrawingBounds.x || coord.y < transitionDrawingBounds.y ||
        coord.x > transitionDrawingBounds.z || coord.y > transitionDrawingBounds.w) return float4(0.0);
    float2 p = coord - transitionCenter;
    float sd = liquid.x;
    bool activeLens = transitionLens.x > 0.0 && transitionLens.y != 0.0;
    if (activeLens && transitionHasSecondary < 0.5 &&
        (abs(p.x) > transitionHalfSize.x + 1.0 || abs(p.y) > transitionHalfSize.y + 1.0)) return float4(0.0);
    if (!activeLens || -sd >= max(transitionLens.x, 0.0)) return float4(nativeMenuTransitionSample(coord));
    float d = nativeGlassDisplacement(sd, 1.0 / transitionLens.x, transitionLens.y);
    float2 grad = liquid.yz;
    float2 refracted = coord + d * grad;
    return float4(nativeGlassAberrate(refracted,
        customGlassChromaticVector(d * grad, p, transitionHalfSize), 0.0));
}
"""

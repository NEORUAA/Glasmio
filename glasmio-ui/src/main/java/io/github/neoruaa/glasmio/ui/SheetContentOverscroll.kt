package io.github.neoruaa.glasmio.ui

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal class SheetContentOverscroll(private val scope: CoroutineScope, private val extent: Float) {
    private var owner by mutableStateOf<SheetOverscrollEffect?>(null)
    private var offset by mutableFloatStateOf(0f)
    private var pinnedTop by mutableFloatStateOf(Float.NaN)
    private var motion: Job? = null
    private var dispatching: SheetOverscrollEffect? = null

    fun factory(underlying: OverscrollFactory?, frame: () -> IosSheetFrame): OverscrollFactory =
        Factory(this, underlying, frame)

    private data class Factory(
        val overscroll: SheetContentOverscroll,
        val underlying: OverscrollFactory?,
        val frame: () -> IosSheetFrame,
    ) : OverscrollFactory {
        override fun createOverscrollEffect(): OverscrollEffect =
            overscroll.SheetOverscrollEffect(underlying?.createOverscrollEffect(), frame)
    }

    fun pull(delta: Float): Float {
        val effect = dispatching ?: return 0f
        if (pinnedTop.isFinite()) return delta
        motion?.cancel()
        val current = if (owner === effect) offset else 0f
        owner = effect
        offset = IosSheetMotion.rubberBand(IosSheetMotion.unconstrainedExcess(current, extent) + delta, extent)
        return delta
    }

    fun catchUp(
        state: GlasmioSheetState,
        frame: IosSheetFrame,
        naturalOffsetAt: (Float) -> Float,
    ) {
        if (owner == null || pinnedTop.isFinite() || offset <= 0f) return
        state.beginDrag()
        if (!state.isDragging) return
        motion?.cancel()
        // Hold the content in window coordinates as the sheet moves underneath it.
        pinnedTop = frame.visibleTop + offset * frame.scale
        offset = 0f
        val target = naturalOffsetAt(pinnedTop)
        motion = scope.launch {
            AnimationState(state.offset).animateTo(target, IosSheetMotion.materialSpringSpec()) {
                if (!state.isDragging) {
                    cancelAnimation()
                } else {
                    if (value > state.offset) state.dragBy(value - state.offset)
                    if (state.offset >= target) {
                        pinnedTop = Float.NaN
                        owner = null
                        cancelAnimation()
                    }
                }
            }
        }
    }

    fun stopCatchUp() {
        if (pinnedTop.isFinite()) motion?.cancel()
    }

    fun finishCatchUp(frame: IosSheetFrame) {
        if (!pinnedTop.isFinite()) return
        offset = ((pinnedTop - frame.visibleTop) / frame.scale).coerceAtLeast(0f)
        pinnedTop = Float.NaN
        owner?.let { rebound(it, 0f) }
    }

    private fun rebound(effect: SheetOverscrollEffect, velocity: Float) {
        if (pinnedTop.isFinite()) return
        motion?.cancel()
        if (owner !== effect) offset = 0f
        val initialVelocity = velocity.coerceIn(0f, extent * 12f)
        if (offset == 0f && initialVelocity == 0f) {
            owner = null
            return
        }
        owner = effect
        motion = scope.launch {
            AnimationState(offset, initialVelocity).animateTo(0f, IosSheetMotion.materialSpringSpec()) {
                offset = value.coerceAtLeast(0f)
            }
            offset = 0f
            owner = null
        }
    }

    private fun detach(effect: SheetOverscrollEffect) {
        if (owner !== effect) return
        motion?.cancel()
        pinnedTop = Float.NaN
        offset = 0f
        owner = null
    }

    private inner class SheetOverscrollEffect(
        private val underlying: OverscrollEffect?,
        private val frame: () -> IosSheetFrame,
    ) : OverscrollEffect {
        override val isInProgress: Boolean
            get() = owner === this || underlying?.isInProgress == true

        private val underlyingNode = underlying?.node
        override val node: DelegatableNode =
            if (underlyingNode is LayoutModifierNode) {
                // Preserve the native placement modifier for the other edges.
                object : DelegatingNode(), DrawModifierNode {
                    init { delegate(underlyingNode) }

                    override fun ContentDrawScope.draw() {
                        translate(top = contentTranslation()) { this@draw.drawContent() }
                    }

                    override fun onDetach() { detach(this@SheetOverscrollEffect) }
                }
            } else {
                object : DelegatingNode(), LayoutModifierNode {
                    init { underlyingNode?.let { delegate(it) } }

                    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
                        val child = measurable.measure(constraints)
                        return layout(child.width, child.height) {
                            child.placeWithLayer(0, 0) { translationY = contentTranslation() }
                        }
                    }

                    override fun onDetach() { detach(this@SheetOverscrollEffect) }
                }
            }

        private fun contentTranslation(): Float {
            if (owner !== this) return 0f
            if (!pinnedTop.isFinite()) return offset
            val current = frame()
            return ((pinnedTop - current.visibleTop) / current.scale).coerceAtLeast(0f)
        }

        override fun applyToScroll(
            delta: Offset,
            source: NestedScrollSource,
            performScroll: (Offset) -> Offset,
        ): Offset {
            val dispatch: (Offset) -> Offset = { remaining ->
                val previous = dispatching
                dispatching = this
                try {
                    performScroll(remaining)
                } finally {
                    dispatching = previous
                }
            }
            return underlying?.applyToScroll(delta, source, dispatch) ?: dispatch(delta)
        }

        override suspend fun applyToFling(velocity: Velocity, performFling: suspend (Velocity) -> Velocity) {
            val dispatch: suspend (Velocity) -> Velocity = { remaining ->
                val consumed = performFling(remaining)
                val trailing = (remaining.y - consumed.y).coerceIn(0f, remaining.y.coerceAtLeast(0f))
                if (owner === this || trailing > 0f) rebound(this, trailing)
                consumed + Velocity(0f, trailing)
            }
            if (underlying != null) underlying.applyToFling(velocity, dispatch) else dispatch(velocity)
        }
    }
}

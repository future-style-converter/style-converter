package com.styleconverter.runtime.rendering

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.layout.LayoutFacade
import com.styleconverter.runtime.spacing.MarginApplier

/**
 * The room a zoomed box's DECLARED size asks for, in its own unzoomed space.
 *
 * ZoomApplier hands the subtree the parent's room divided by the factor, and
 * Compose's `width` is coerced by that room: a 100px box under `zoom: 5` on a
 * 390px page measured 72px wide (filter-effects/backdrop-filter-clip-radius-
 * zoom). CSS keeps a declared length and lets the box run past its parent
 * (css-viewport-1 `zoom`, css-overflow-3 §2), so the room is never cut below it.
 * Null axis = no absolute declared size: the divided room stays the rule.
 */
data class ZoomDeclaredBox(val width: Dp?, val height: Dp?) {
    companion object {
        fun of(layout: LayoutFacade.LayoutConfig): ZoomDeclaredBox {
            val sizing = layout.sizing
            val margin = MarginApplier.resolvedInsets(config = layout.margin)
            fun outer(v: LengthValue?, inflate: Float, a: Dp, b: Dp): Dp? {
                val px = (v as? LengthValue.Exact)?.px ?: return null
                // Margin box: the content-box frame and the margins sit around the declared size.
                return (px.toFloat() + inflate + maxOf(a.value, 0f) + maxOf(b.value, 0f)).dp
            }
            return ZoomDeclaredBox(
                width = outer(sizing.width ?: sizing.inlineSize, sizing.contentBoxInflateX, margin.left, margin.right),
                height = outer(sizing.height ?: sizing.blockSize, sizing.contentBoxInflateY, margin.top, margin.bottom),
            )
        }
    }
}

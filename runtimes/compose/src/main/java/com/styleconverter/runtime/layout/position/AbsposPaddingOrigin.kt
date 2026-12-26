package com.styleconverter.runtime.layout.position

// Wave 58 (lane L24, U7) — insets count from the PADDING edge.
//
// CSS 2.1 §10.1 (4): the containing block of an absolutely positioned box is
// the padding box of its ancestor. The two native mounts place such a child in
// the ancestor's CONTENT box, because the padding modifier stands outside it.
// So `padding-top: 100px` and a child with `top: 100px` put the child 200px
// down (WPT attachment-local-positioning-3, 3d-rendering-context-and-z-
// ordering-001). This moves the mount out over the padding, one axis at a time:
// an axis whose insets are all `auto` keeps the static position, which is a
// place in the content box (§10.3.7).
//
// Not covered, both without a corpus document today: a percentage size and a
// stretched one (`left` and `right`) still resolve against the content box.

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.layout.flexbox.AbsposStaticPosition
import com.styleconverter.runtime.spacing.PaddingExtractor

internal object AbsposPaddingOrigin {

    /**
     * How far the mount of [child] moves inside the padded [parent]. The caller
     * vouches that [parent] is the containing block. In an rtl parent only the
     * vertical axis moves: the horizontal origin of that slot is
     * PositionedParentRtlOrigin's.
     */
    fun shift(parent: List<IRProperty>, child: List<IRProperty>, parentRtl: Boolean): DpOffset {
        // The cheap way out for almost every pair.
        if (parent.none { it.type.startsWith("Padding") }) return DpOffset.Zero
        val pad = PaddingExtractor.extract(parent.map { it.type to it.data }).resolve(isRtl = parentRtl)
        // The mount's own reading of the insets, so both see the same edge.
        val insets = PositionedAncestorAnchor.anchorGate(child.map { it.type to it.data })
        val x = when {
            parentRtl || !AbsposStaticPosition.hasNonAutoInset(child, vertical = false) -> 0.dp
            // `right` alone: the end edge of the slot is the content's end.
            insets.anchorsFromEndX -> px(pad.right)
            else -> 0.dp - px(pad.left)
        }
        val y = when {
            !AbsposStaticPosition.hasNonAutoInset(child, vertical = true) -> 0.dp
            insets.anchorsFromEndY -> px(pad.bottom)
            else -> 0.dp - px(pad.top)
        }
        return DpOffset(x, y)
    }

    /** [shift] as a layout step outside the mount; no step when it is zero. */
    fun modifier(parent: List<IRProperty>, child: List<IRProperty>, parentRtl: Boolean): Modifier {
        val by = shift(parent, child, parentRtl)
        if (by == DpOffset.Zero) return Modifier
        return Modifier.layout { measurable, constraints ->
            // Same constraints and same size: only the place changes.
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) {
                placeable.place(by.x.roundToPx(), by.y.roundToPx())
            }
        }
    }

    /** A px padding; font-relative and percent ones resolve only while drawing
     *  and keep the content corner (css-writing-modes/available-size-001). */
    private fun px(v: LengthValue?): Dp = when (v) {
        is LengthValue.Exact -> v.px.toFloat().dp
        else -> 0.dp
    }
}

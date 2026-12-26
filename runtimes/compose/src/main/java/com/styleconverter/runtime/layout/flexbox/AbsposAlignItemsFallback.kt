package com.styleconverter.runtime.layout.flexbox

// Wave 58 (lane L24, U1) — two halves of one rule: an absolutely positioned
// child of a flex box without insets stands where it would stand as the only
// item of the line (css-flexbox-1 §4.1).
//
//  1. Its cross position may come from the CONTAINER: `align-self: auto` means
//     the container's `align-items` (css-align-3 §6.1). Row and Column applied
//     that to the reported box, which is cut to the container, so a box larger
//     than its container never moved out over the start edge
//     (flex-abspos-staticpos-margin-003). iOS has the same step in
//     AbsposStaticOffset.withAlignItemsFallback.
//  2. The flex loop needs the REAL size of the box. The canvas-root mount hands
//     it a 0 x 0 box, and the middle of an empty box is not the middle of the
//     box: position-absolute-007 stood 50 px (half its height) too low.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.flexbox.AbsposStaticPosition.AxisSpec
import com.styleconverter.runtime.layout.flexbox.AbsposStaticPosition.StaticPos
import com.styleconverter.runtime.layout.position.CanvasRootHoist
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object AbsposAlignItemsFallback {

    /** [AbsposStaticPosition.resolveStatic] plus the container's `align-items`. */
    fun resolve(container: List<IRProperty>, child: List<IRProperty>): StaticPos {
        val pos = AbsposStaticPosition.resolveStatic(container, child)
        // Positions only; `stretch`, `normal` and `baseline` claim nothing here.
        val base = AbsposStaticAlignment.baseOf(keyword(container, "AlignItems")) ?: return pos
        if (declaresAlignSelf(child)) return pos
        val map = AbsposStaticPosition.axisMap(
            keyword(container, "FlexDirection"), keyword(container, "WritingMode"), keyword(container, "Direction"))
        // A cross axis that runs backwards keeps the Row / Column alignment,
        // which turns with the layout direction by itself.
        if (map.crossReversed) return pos
        // css-position-3 §3.5: an inset owns its axis.
        if (AbsposStaticPosition.hasNonAutoInset(child, vertical = map.mainIsHorizontal)) return pos
        val spec = AxisSpec(base, safe = false, reversed = false)
        return if (map.mainIsHorizontal) pos.copy(y = pos.y ?: spec) else pos.copy(x = pos.x ?: spec)
    }

    /**
     * What `LocalStaticPositionOwner` says around [child]: the child itself when
     * the flex loop places it by its real size ([placed]), else [current]. A box
     * of `auto` width keeps the 0 x 0 mount, which also wraps its text at the
     * width of the slot (CSS 2.1 §10.3.7); the loop measures without a limit. So
     * does a box with an inset, which counts from the corner and not from a line.
     */
    fun owner(child: IRComponent, placed: Boolean, current: IRComponent?): IRComponent? {
        val p = child.properties
        val static = !AbsposStaticPosition.hasNonAutoInset(p, vertical = true) &&
            !AbsposStaticPosition.hasNonAutoInset(p, vertical = false)
        return if (placed && static && CanvasRootHoist.staticPositionShrinkToFit(p) == null) child else current
    }

    /** Does the child say anything but `auto` itself, on either wire channel? */
    private fun declaresAlignSelf(child: List<IRProperty>): Boolean = child.any { p ->
        (p.type == "AlignSelf" && keyword(child, "AlignSelf")?.uppercase() != "AUTO") ||
            (p.type == "Generic" &&
                ((p.data as? JsonObject)?.get("propertyName") as? JsonPrimitive)?.contentOrNull == "align-self")
    }

    private fun keyword(p: List<IRProperty>, type: String): String? =
        p.firstOrNull { it.type == type }?.let { ValueExtractors.extractKeyword(it.data) }
}

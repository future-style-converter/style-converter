// layout — wave 56 (lane L15, unit U4): a lone, empty inline-block still
// stands on a LINE, so its parent is one line box tall.
//
// THE DEFECT. `<div style="background:green; padding:1em"><span style=
// "display:inline-block; width:1em; height:1em"></span></div>` was 48px tall
// (16 + 16 + 16) where Chrome paints 52: CSS 2.1 §10.8.1 puts a "strut" with
// the block's own font metrics on every line, and an empty inline-block sits
// with its bottom edge ON the baseline, so the strut's 4px descent hangs
// below it (selectors/has-style-sharing-001 and -002). InlineAtomFlow already
// models that line, but only for runs of two or more atoms.
//
// THE GATE is narrow on purpose. The missing 4px are only judged by a parent
// that PAINTS its own background; around an unpainted parent the frozen
// stacks were calibrated without the strut. And the strut pins (16/4) hold
// only for the default 16px font and undeclared line-height.
//
// Twin: SoleInlineBlockStrut.swift (same gate, same answers).
package com.styleconverter.runtime.layout

// The decoded component: text, children and declared properties.
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
// Shared readers — one parse per wire shape.
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.types.extractLength
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.floatOrNull

object SoleInlineBlockStrut {

    /** The one-member run the inline-atom layout packs, or null when the
     *  container keeps the plain block loop. */
    fun segments(container: IRComponent): List<InlineAtomFlow.Segment>? =
        spec(container)?.let { listOf(InlineAtomFlow.Segment(listOf(0), isRun = true)) }

    /**
     * The atom geometry of [container]'s only child, or null when the shape
     * is not "a painted auto-height block around one empty inline-block".
     * [container]'s list is the inheritance-merged one (`font-size`,
     * `line-height` and `writing-mode` arrive from ancestors).
     */
    fun spec(container: IRComponent): UAWidgetIntrinsics.AtomSpec? {
        val child = container.children.orEmpty().singleOrNull() ?: return null
        // Own text would share the line and set its own metrics.
        if (!container._text.isNullOrEmpty() || !container.runs.isNullOrEmpty()) return null
        if (!isPaintedAutoHeightBlock(container.properties) || !isEmptyInlineBlock(child)) return null
        // Measured size on both axes (the child's lengths may be in em);
        // descent 0 = an empty inline-block's bottom margin edge IS its
        // baseline (CSS 2.1 §10.8.1).
        return UAWidgetIntrinsics.AtomSpec(fixedWpx = null, fixedHpx = null, descentPx = 0.0)
    }

    /** The parent half of the gate. */
    private fun isPaintedAutoHeightBlock(props: List<IRProperty>): Boolean {
        // Block containers only: a flex/grid parent blockifies the child
        // (css-flexbox-1 §4), so it has no line box at all.
        if (keyword(props, "Display") !in setOf(null, "BLOCK", "FLOW_ROOT")) return false
        // The strut hangs below on the vertical axis only in horizontal flow.
        if (keyword(props, "WritingMode") !in setOf(null, "HORIZONTAL_TB")) return false
        // A declared height hides the line box; `all` resets the metrics.
        if (props.any { it.type in setOf("Height", "BlockSize", "LineHeight", "All") }) return false
        // The 16/4 strut pins are solved for the 16px default font.
        props.lastOrNull { it.type == "FontSize" }?.let {
            if ((extractLength(it.data) as? LengthValue.Exact)?.px != 16.0) return false
        }
        // The parent's own paint is what the missing pixels are judged by.
        val srgb = (props.lastOrNull { it.type == "BackgroundColor" }?.data as? JsonObject)
            ?.get("srgb") as? JsonObject ?: return false
        // A missing alpha channel means opaque (css-color-4 §4.1).
        return ((srgb["a"] as? JsonPrimitive)?.floatOrNull ?: 1f) > 0f
    }

    /** The child half: in flow, declared size, no content, on the baseline. */
    private fun isEmptyInlineBlock(child: IRComponent): Boolean {
        val props = child.properties
        // Content of its own moves the baseline to its last line (§10.8.1).
        if (!child._text.isNullOrEmpty() || !child.runs.isNullOrEmpty() ||
            !child.children.isNullOrEmpty()) return false
        return keyword(props, "Display") == "INLINE_BLOCK" &&
            // Both axes declared: an auto axis of an empty box is 0 ink.
            props.any { it.type == "Width" } && props.any { it.type == "Height" } &&
            // Out-of-flow boxes and floats generate no line (§9.2.2.1).
            keyword(props, "Position") !in setOf("ABSOLUTE", "FIXED") &&
            keyword(props, "Float") in setOf(null, "NONE") &&
            // Any other alignment takes the box off the baseline.
            props.none { it.type == "VerticalAlign" && keyword(props, it.type) != "BASELINE" }
    }

    /** The LAST declaration of [type] as a normalised keyword, or null. */
    private fun keyword(props: List<IRProperty>, type: String): String? =
        ValueExtractors.extractKeyword(props.lastOrNull { it.type == type }?.data)
            ?.uppercase()?.replace('-', '_')
}

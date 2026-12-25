// Wave 56 lane L17 (U4-android-abspos). The width an absolutely positioned
// box sees when its containing block is an auto-width child of a multicol.
package com.styleconverter.runtime.columns

// The channel both facts travel in, from a component to its descendants.
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.variables.ContainingBlock
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull

/**
 * ## The defect
 * css-break abspos-in-offset-relpos: a 100px two-column box holds a
 * `position: relative; height: 75px` child, and that child an abspos box
 * `width: 100%; height: 100px`. The abspos box must be one column (50px)
 * wide. Compose painted nothing: the relative child declares no width, so
 * the width channel answered "unknown", the percentage stayed a percentage,
 * and `fillMaxWidth` does nothing under the unbounded measure every abspos
 * box gets (see ComponentRenderer.resolveOutOfFlowPercentSizes).
 *
 * ## The rule
 * css-multicol-1 §2 makes the COLUMN box the containing block of a multicol
 * child, and CSS 2.1 §10.3.3 lets an auto-width block fill it. So the used
 * column width is that child's width, and — css-position-3 §3.1 — the
 * percentage base of its abspos descendants.
 *
 * The answer travels on [ContainingBlock.absWidthPx], which only the
 * out-of-flow branch reads: in-flow percentages resolve in the layout pass
 * already and must not change. WPT capture only (the caller's gate).
 */
internal object MulticolAbsposWidth {

    /**
     * [block] (what the component publishes for its children) with the two
     * multicol facts added; the same instance when there is nothing to add.
     *
     * @param properties the component's own resolved properties.
     * @param parent the block the component itself was laid out in.
     */
    fun publish(
        block: ContainingBlock,
        properties: List<IRProperty>,
        parent: ContainingBlock
    ): ContainingBlock {
        val column = columnWidthPx(properties, block.widthPx)
            // A plain auto-width block is as wide as its parent, so the
            // column width reaches a box nested deeper (css-break
            // abspos-inside-relpos-inside-monolithic).
            ?: parent.columnWidthPx?.takeIf { block.widthPx == null && fillsParent(properties) }
        val abspos = if (block.widthPx == null) absposWidthPx(properties, parent.columnWidthPx) else null
        if (column == null && abspos == null) return block
        return block.copy(columnWidthPx = column, absWidthPx = abspos)
    }

    /**
     * The used column width of a multicol container, or null when the
     * component is none or a needed value is not a plain px / integer.
     */
    fun columnWidthPx(properties: List<IRProperty>, contentWidthPx: Float?): Float? {
        if (contentWidthPx == null) return null
        // A vertical writing mode stacks its columns downward: no width here.
        if (properties.any { it.type == "WritingMode" }) return null
        // `column-width` needs the full §3.4 fit; no test carries that shape.
        if (properties.any { it.type == "ColumnWidth" }) return null
        val count = (properties.lastOrNull { it.type == "ColumnCount" }?.data as? JsonPrimitive)
            ?.floatOrNull?.toInt() ?: return null
        // One column has no gap: it is the whole content box.
        if (count <= 1) return contentWidthPx
        // `normal` is 1em (css-align-3 §8) but the layout uses a fixed
        // default, so only a declared px gap gives a width both agree on.
        val gap = pxOf(properties, "ColumnGap") ?: return null
        // The very function the layout pass sizes its columns with.
        return MultiColumnApplier.resolveUsedColumns(contentWidthPx.toInt(), count, gap.toInt())
            .widthPx.toFloat()
    }

    /**
     * The used width of a positioned, auto-width box in a multicol whose
     * columns are [parentColumnWidthPx] wide, or null when it is not one.
     */
    fun absposWidthPx(properties: List<IRProperty>, parentColumnWidthPx: Float?): Float? {
        if (parentColumnWidthPx == null) return null
        // CSS 2.1 §10.1: only a positioned box contains abspos descendants;
        // only `relative` keeps it in the column flow.
        if (keyword(properties, "Position") != "RELATIVE") return null
        if (!fillsParent(properties)) return null
        // The runtime slices what a child's own height spans. An auto-height
        // child that holds only abspos boxes has height 0, so their ink
        // would run out below the container instead of into the next column
        // (abspos-in-opacity-002: 500px in a 100px box). Until that is
        // sliced, the box stays unpainted, as before.
        if (pxOf(properties, "Height") == null) return null
        return parentColumnWidthPx
    }

    /**
     * True for a box whose used width is its parent's content width: an
     * auto-width block in the flow (CSS 2.1 §10.3.3).
     */
    private fun fillsParent(properties: List<IRProperty>): Boolean =
        properties.none { it.type in SHAPES_WIDTH } &&
            // An abspos box shrinks to its content instead (§10.3.7).
            keyword(properties, "Position") !in setOf("ABSOLUTE", "FIXED")

    /** Declarations that make the used width something else than the column. */
    private val SHAPES_WIDTH = setOf(
        "Width", "InlineSize", "MinWidth", "MaxWidth", "MinInlineSize", "MaxInlineSize",
        "MarginLeft", "MarginRight", "MarginInlineStart", "MarginInlineEnd",
        "BorderLeftWidth", "BorderRightWidth", "PaddingLeft", "PaddingRight",
        "Display", "Float", "ColumnSpan", "ColumnCount", "ColumnWidth"
    )

    /** The px of a resolved length property, or null. */
    private fun pxOf(properties: List<IRProperty>, type: String): Float? =
        ((properties.lastOrNull { it.type == type }?.data as? JsonObject)?.get("px") as? JsonPrimitive)
            ?.floatOrNull

    /** The upper-case keyword of a bare keyword property, or null. */
    private fun keyword(properties: List<IRProperty>, type: String): String? =
        (properties.lastOrNull { it.type == type }?.data as? JsonPrimitive)?.contentOrNull?.uppercase()
}

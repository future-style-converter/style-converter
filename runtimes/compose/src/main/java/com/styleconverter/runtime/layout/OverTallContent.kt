package com.styleconverter.runtime.layout

// Wave 62 — the content of a box with a height of its own.
//
// CSS 2.1 §10.6.3, §11.1.1: what stands in a box keeps its size and hangs out below. Compose hands the height
// of the box down as the room there is, and a Column gives every child what the ones before it left: in a box
// of 100px a block with 72px of margins had 28px for its two lines, and the second was drawn 6px high.
// So where the content wants more than the box has, it is laid out in the height it wants, and the box
// keeps its own. Content that fits is measured as before.

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.constrainHeight
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.types.LengthUnit
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.types.extractLength
import com.styleconverter.runtime.widgets.ButtonContent

internal object OverTallContent {

    private val HEIGHTS = setOf("Height", "BlockSize", "MaxHeight", "MaxBlockSize")
    private val OWN = setOf("Height", "BlockSize")
    private val STARTS = setOf("Top", "InsetBlockStart")
    private val ENDS = setOf("Bottom", "InsetBlockEnd")
    private val PULLS = setOf("MarginBottom", "MarginBlockEnd")
    private val BLOCKS = setOf(null, "BLOCK", "FLOW_ROOT", "LIST_ITEM", "INLINE_BLOCK")

    /**
     * Does [box] set a height in px, or (wave 64) a share of a height, on a plain stack of blocks or lines? A share of that height in a child counts from the room
     * given, and a negative bottom margin does not pull up a follower without margins yet: it would hang out below the first.
     * An absolute child still here is one AbsoluteLayer left to the older branch: that counts its lower edge and its shares from the room given.
     * A child on a path finds the border of its parent by counting the steps out to it (OffsetPathApplier), and this is one more.
     */
    fun applies(box: IRComponent): Boolean =
        box.properties.any { it.type in HEIGHTS && extractLength(it.data).let { h -> h is LengthValue.Exact || it.type in OWN && isShare(h) } } &&
            word(box, "Display") in BLOCKS && word(box, "WritingMode") in setOf(null, "HORIZONTAL_TB") &&
            box.properties.none { it.type == "ColumnCount" || it.type == "ColumnWidth" } && !ButtonContent.isMarked(box) &&
            (!box._text.isNullOrBlank() || !box.runs.isNullOrEmpty() || !box.children.isNullOrEmpty()) &&
            box.children.orEmpty().none { c -> c.properties.any { it.type == "OffsetPath" } } &&
            box.children.orEmpty().none { c -> ComponentRenderer.isOutOfFlowChild(c.properties) && c.properties.any { it.type in ENDS || it.type in STARTS && extractLength(it.data) !is LengthValue.Exact } ||
                c.properties.any { p -> extractLength(p.data).let {
                p.type in HEIGHTS && it is LengthValue.Relative || p.type in PULLS && it is LengthValue.Exact && it.px < 0 } } }

    /**
     * The height to lay the content out in, given the [room] and what it [wants]; null when nobody can say that.
     * No room in a box that is not [flat] itself is its parent's doing (css-cascade/unset-val-001): that box is not drawn, as before.
     */
    fun height(room: Int, wants: Int?, flat: Boolean): Int = if (room == 0 && !flat) 0 else maxOf(room, wants ?: 0)

    /** `html, body, main { height: 100% }` with a long text in it: the text runs on below `<main>`. */
    private fun isShare(h: LengthValue): Boolean = h is LengthValue.Relative && h.unit == LengthUnit.PERCENT

    private fun isFlat(box: IRComponent): Boolean =
        box.properties.any { p -> p.type in HEIGHTS && (extractLength(p.data) as? LengthValue.Exact)?.px == 0.0 }

    fun modifier(box: IRComponent): Modifier = Modifier.layout { measurable, constraints ->
        val wants = if (!constraints.hasBoundedHeight) null else
            IntrinsicChannel.probe("OverTallContent", "CSS 2.1 §11.1.1: the content of a box that is too low for it stays squeezed.") {
                measurable.minIntrinsicHeight(constraints.maxWidth) }
        val content = measurable.measure(if (wants == null) constraints else constraints.copy(maxHeight = height(constraints.maxHeight, wants, isFlat(box))))
        // The reported size stays in what was given, or Compose would centre the box around it.
        layout(content.width, constraints.constrainHeight(content.height)) { content.place(0, 0) }
    }

    private fun word(c: IRComponent, type: String): String? =
        ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')
}

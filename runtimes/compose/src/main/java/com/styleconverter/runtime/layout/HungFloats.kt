package com.styleconverter.runtime.layout

// Wave 64. A block that is no formatting context of its own is as high as its flow, whatever
// its floats (CSS 2.1 §10.6.3): `<div style="border: 4px solid"><img style="float: left"></div>`
// is a bar 8px high with the picture hanging out of it. Where the block after it asks for these
// floats, FloatFlowLayout hands them on. Here is the rest: nobody asks. Then the block ends with
// its flow, and the room its floats need stands below the outermost such block, outside its
// border, so the formatting context around them still holds them (§10.6.7).
//
// Twin: HungFloats.swift on SwiftUI.

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.HorizontalAlignmentLine
import androidx.compose.ui.layout.layout
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.ir.AnonymousLine

object HungFloats {

    /** What the last pass over the tree found. @property hangs its own floats leave it. @property room it keeps their place. */
    data class Mark(val hangs: Boolean, val room: Boolean)

    /** Where the lowest float ends, from the top of whatever box asks. */
    val End = HorizontalAlignmentLine(::maxOf)

    private val ITEMS = setOf("FLEX", "GRID", "INLINE_FLEX", "INLINE_GRID")
    private val HEIGHTS = setOf("Height", "BlockSize", "MaxHeight", "MaxBlockSize")

    /** The tree below [root] with its marks; everything else keeps its instance. */
    fun marked(root: IRComponent): IRComponent = walk(root, isItem = false, Above.NOTHING)

    /** What the block around a box does with its floats: nothing, asks for them (FloatFlowLayout), or hangs as well and ends with it. */
    private enum class Above { NOTHING, ASKS, PASSES }

    private fun walk(box: IRComponent, isItem: Boolean, above: Above): IRComponent {
        val children = box.children
        if (children.isNullOrEmpty()) return box
        val out = !isItem && above != Above.ASKS && leaves(box)
        val last = children.lastOrNull(::isInFlow)
        val items = AnonymousLine.display(box) in ITEMS
        val walked = children.map { child ->
            walk(child, isItem = items, above = when {
                box.flowsAroundFloats -> if (FloatFlowItems.handsOut(child)) Above.ASKS else Above.NOTHING
                out && child === last -> Above.PASSES
                else -> Above.NOTHING
            })
        }
        val mark = Mark(hangs = FloatFlowItems.handsOut(box), room = above != Above.PASSES).takeIf { out && (it.hangs || it.room) }
        if (mark == null && walked.indices.all { walked[it] === children[it] }) return box
        return box.copy(children = walked, hungFloats = mark)
    }

    /** Do floats leave [box] at its end: its own, or those of the block that ends it? */
    private fun leaves(box: IRComponent): Boolean = box.properties.none { it.type in HEIGHTS || it.type == "WritingMode" } &&
        box._tag?.lowercase() !in CELLS && (FloatFlowItems.handsOut(box) || isPlain(box) && box.children?.lastOrNull(::isInFlow)?.let(::leaves) == true)

    private fun isPlain(box: IRComponent): Boolean = !box.flowsAroundFloats && !box.holdsFloats && box.pseudos.isNullOrEmpty() && box.runs.isNullOrEmpty() && box._text.isNullOrBlank() &&
        AnonymousLine.display(box) in setOf(null, "BLOCK", "LIST_ITEM") && !FloatFlowItems.floats(box) && !FloatFlowItems.isBox(box) &&
        !ComponentRenderer.isOutOfFlowChild(box.properties)

    /** The parts of a table hold their floats, whether `display` is written or not (CSS 2.1 §17.5.3). */
    private val CELLS = setOf("td", "th", "caption", "tr", "tbody", "thead", "tfoot", "table")

    private fun isInFlow(c: IRComponent) = AnonymousLine.display(c) != "NONE" && !ComponentRenderer.isOutOfFlowChild(c.properties)

    /** Does [box], which nobody asks for its floats, end before they do? */
    fun hangs(box: IRComponent): Boolean = box.hungFloats?.hangs == true && FloatFlowItems.handsOut(box)

    /** The room below the block: its margin may lie beside the floats. */
    val room: Modifier = Modifier.layout { measurable, constraints ->
        val box = measurable.measure(constraints)
        val end = box[End]
        // Said once: a box further out must not count it again.
        layout(box.width, maxOf(box.height, end), mapOf(End to AlignmentLine.Unspecified)) { box.place(0, 0) }
    }
}

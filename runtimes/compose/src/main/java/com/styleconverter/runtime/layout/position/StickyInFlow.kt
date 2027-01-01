package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.layout.KnownFloatContext

/**
 * `position: sticky` keeps a box at its normal place until the page is scrolled
 * past it; `top` is how near it may come to the edge, not how far it is moved
 * (css-position-3 §3.4). StickyPage moves it, from what the document says; for the
 * layout it has no insets at all. Without this `top: 48px`, a heading under a fixed header, was
 * read like a relative box's and drew the heading over the paragraph below it.
 *
 * A row or a row group has no box in this runtime, and one with `position` kept the whole table off its tracks: that
 * goes too, unless an absolute box counts from it.
 */
internal object StickyInFlow {
    private val INSETS = setOf(
        "Top", "Right", "Bottom", "Left", "InsetBlockStart", "InsetBlockEnd", "InsetInlineStart", "InsetInlineEnd")

    private val OF_A_BOX = setOf("Position", "ZIndex")

    fun rewrite(roots: List<IRComponent>): List<IRComponent> = if (roots.none(::holds)) roots else roots.map(::settled)

    private fun isSticky(c: IRComponent) =
        KnownFloatContext.keyword(c, "Position") == "STICKY" && c.properties.any { it.type in INSETS }

    private fun holds(c: IRComponent): Boolean = isSticky(c) || c.children.orEmpty().any(::holds)

    private fun settled(c: IRComponent): IRComponent = if (!holds(c)) c else c.copy(
        properties = if (isSticky(c)) c.properties.filterNot { it.type in INSETS || it.type in OF_A_BOX && StickyTable.isTrack(c) && !StickyTable.holdsAbsolute(c) } else c.properties,
        children = c.children?.map(::settled))
}

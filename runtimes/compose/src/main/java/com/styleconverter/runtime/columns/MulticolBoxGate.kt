// Wave 58 lane L4 — the shapes MulticolBoxFlow does not know.
package com.styleconverter.runtime.columns

import com.styleconverter.runtime.columns.MulticolBoxFlow.Box
import com.styleconverter.runtime.columns.MulticolBoxFlow.Columns
import com.styleconverter.runtime.columns.MulticolBoxFlow.Refused

/**
 * Each line is a shape where the plan and Chrome 155 differed on random boxes
 * (mostly: which of two bad breaks a browser takes). None is in the corpus.
 */
internal object MulticolBoxGate {

    /** What the walk needs to know of the boxes around a box. */
    private data class Around(
        val avoid: Boolean = false, val clone: Boolean = false,
        /** An auto-height box that paints: a forced break ends its piece early. */
        val growing: Boolean = false,
        val declared: Boolean = false
    )

    fun check(root: Box, columns: Columns, rowPx: Double?, spanners: Boolean, endsWithSpanner: Boolean) {
        if (spanners && columns.heightPx != null && rowPx != null) throw Refused("a spanner in rows of a definite height")
        if (rowPx != null && endsWithSpanner) throw Refused("rows that end with a spanner")
        root.children.forEach { walk(it, Around(), columns, spanners) }
    }

    private fun walk(box: Box, around: Around, columns: Columns, spanners: Boolean) {
        val overflows = box.height != null && box.contentSize > box.height
        if (overflows && (box.avoid || around.avoid)) throw Refused("overflow in a box that avoids breaks")
        if (overflows && spanners && !box.whole) throw Refused("overflow beside a spanner")
        if (overflows && box.children.any(::stiff)) throw Refused("overflow with a box that must stay whole")
        if (box.clone && (around.clone || !columns.fillAuto || columns.heightPx == null))
            throw Refused("a cloned border in balanced columns or in another one")
        if (box.breakBefore && (around.growing || around.declared && !columns.fillAuto ||
                columns.fillAuto && columns.heightPx == null)) throw Refused("a forced break in this box")
        if (box.children.any(::holdsSpanner) && (box.top + box.bottom > 0 || box.height != null || box.whole ||
                box.avoid || box.clone || box.lineCount > 0)) throw Refused("a spanner in this box")
        val inside = Around(around.avoid || box.avoid, around.clone || box.clone,
            around.growing || box.height == null && box.paints, around.declared || box.height != null)
        box.children.forEach { walk(it, inside, columns, spanners) }
    }

    /** Something at its start or in it cannot be cut. */
    private fun stiff(box: Box): Boolean =
        !box.absolute && (box.whole || box.avoid || box.top > 0 || box.children.any(::stiff))

    fun holdsSpanner(box: Box): Boolean = box.spanner || box.children.any(::holdsSpanner)
}

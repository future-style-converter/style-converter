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
        if ((spanners || rowPx != null || holdsColumns(root)) && holdsOut(root))
            throw Refused("a box out of flow beside spanners, rows or columns")
        root.children.forEach { walk(it, Around(), columns, spanners) }
        if (holdsColumns(root)) nested(root, columns, inColumns = false)
    }

    /** Columns in a column are known for boxes that only have heights. */
    private fun nested(box: Box, columns: Columns, inColumns: Boolean) {
        if (box.avoid || box.whole || box.clone || box.lineCount > 0 || box.absolute || box.spanner ||
            box.breakBefore || box.top + box.bottom > 0) throw Refused("more than heights around columns in a column")
        box.columns?.let { inner ->
            if (inColumns) throw Refused("columns three deep")
            if (box.height != null) throw Refused("columns of a declared height in a column")
            // Which height the outer balancing tries next depends on the inner one's.
            val searched = !columns.fillAuto && (inner.fillAuto || inner.rowHeightPx != null)
            if (searched || inner.fillAuto && inner.rowHeightPx != null && inner.rowGapPx == 0.0)
                throw Refused("unbalanced columns in a column")
        }
        box.children.forEach { nested(it, columns, inColumns || box.columns != null) }
    }

    private fun holdsColumns(box: Box): Boolean = box.columns != null || box.children.any(::holdsColumns)

    private fun holdsOut(box: Box): Boolean = box.insets != null || box.floats || box.children.any(::holdsOut)

    private fun holdsFloat(box: Box): Boolean = box.floats || box.children.any(::holdsFloat)

    /** Forced breaks and cloned borders beside overflow were not compared. */
    private fun breaks(box: Box): Boolean = box.breakBefore || box.clone || box.children.any(::breaks)

    private fun bordered(box: Box): Boolean = box.top + box.bottom > 0 || box.children.any(::bordered)

    private fun walk(box: Box, around: Around, columns: Columns, spanners: Boolean) {
        val overflows = box.height != null && box.contentSize > box.height
        if (overflows && (box.avoid || around.avoid)) throw Refused("overflow in a box that avoids breaks")
        if (overflows && spanners && !box.whole) throw Refused("overflow beside a spanner")
        if (overflows && MulticolBoxPass.firstAvoids(box))
            throw Refused("overflow that starts with a box that avoids breaks")
        if (overflows && (!columns.fillAuto || box.children.any(::breaks)) && box.children.any(::stiff))
            throw Refused("overflow with a box that must stay whole")
        if (!columns.fillAuto && box.bottom > 0 && box.height != null && box.children.any(::stiff))
            throw Refused("a closing border under an uncuttable box in balanced columns")
        if ((box.whole || box.avoid || box.clone) && box.children.any(::holdsOut))
            throw Refused("a box out of flow in a box that is not cut like others")
        if (box.insets != null && box.children.any(::holdsFloat)) throw Refused("a float in an absolute box")
        if (!columns.fillAuto && (box.floats || box.insets != null) && bordered(box))
            throw Refused("borders out of flow in balanced columns")
        if (!columns.fillAuto && box.insets != null && stiff(box))
            throw Refused("an uncuttable box in an absolute one, in balanced columns")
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

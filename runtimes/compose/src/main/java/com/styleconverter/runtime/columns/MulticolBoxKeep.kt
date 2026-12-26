// Wave 58 lane L4 — boxes that `break-before` / `break-after: avoid` hold together.
package com.styleconverter.runtime.columns

import com.styleconverter.runtime.columns.MulticolBoxFlow.Box
import com.styleconverter.runtime.columns.MulticolBoxFlow.Refused

/**
 * css-break-3 §3.1: `avoid` between two siblings forbids the break there. When
 * the siblings cannot be cut either, the run is one box that avoids breaks:
 * the same places in Chrome over 1500 random pages. SwiftUI twin:
 * MulticolBoxKeep.swift, same test rows.
 */
internal object MulticolBoxKeep {
    /** A child with its two `avoid` values. */
    data class Child(val box: Box, val before: Boolean = false, val after: Boolean = false)

    /** The boxes of [children], each held run in a box of its own; [parent] names those. */
    fun joined(children: List<Child>, parent: String): List<Box> {
        // At an outer edge the value belongs to the parent's own edge (css-break-3 §3.1).
        if (children.firstOrNull()?.before == true || children.lastOrNull()?.after == true)
            throw Refused("$parent: avoid at an outer edge")
        val runs = ArrayList<ArrayList<Child>>()
        for (child in children) {
            val last = runs.lastOrNull()?.last()
            if (last != null && (last.after || child.before)) {
                val pair = listOf(last.box, child.box)
                // A run with something cuttable in it needs a real search for the best break.
                if (pair.any { !(it.avoid || it.whole) || it.absolute || it.spanner } || child.box.breakBefore)
                    throw Refused("$parent: avoid beside a box that can be cut")
                runs.last() += child
            } else runs += arrayListOf(child)
        }
        return runs.mapIndexed { i, run ->
            if (run.size == 1) run[0].box
            // It stands for no component, so it paints nothing.
            else Box("$parent/$i", run.map { it.box.copy(breakBefore = false) },
                avoid = true, breakBefore = run[0].box.breakBefore, paints = false)
        }
    }
}

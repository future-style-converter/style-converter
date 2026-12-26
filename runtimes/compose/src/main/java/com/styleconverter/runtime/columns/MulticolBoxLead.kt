// Waves 58 and 59 — what must stay together at the start of a box, for MulticolBoxPass.
package com.styleconverter.runtime.columns

import com.styleconverter.runtime.columns.MulticolBoxFlow.Box
import com.styleconverter.runtime.columns.MulticolBoxFlow.EPS
import kotlin.math.abs

/** SwiftUI twin: MulticolBoxLead.swift. */
internal object MulticolBoxLead {

    /** The first box in [box], at any depth, avoids breaks. */
    fun firstAvoids(box: Box): Boolean = box.inFlow.firstOrNull().let { it != null && (it.avoid || firstAvoids(it)) }

    /**
     * The space in front of the first opening border that does not fit. When it
     * balances, Chrome grows the columns by this, and not by what is missing.
     */
    private fun spaceAtBorder(box: Box, space: Double): Double? {
        if (box.whole || box.avoid || box.clone) return null
        val first = box.inFlow.firstOrNull()
        if (box.blockSize == box.top + box.bottom || first?.blockSize == 0.0) return null
        if (box.top > space + EPS) return space
        if (first == null) return null
        // A first child of borders only.
        if (first.top + first.bottom > 0 && first.blockSize == first.top + first.bottom) return 0.0
        return spaceAtBorder(first, space - box.top)
    }

    /**
     * The lead of [box] ends in a border with cuttable content behind it. No
     * break is allowed between the two, so a border alone at the end of a
     * column moves too, with all boxes that start at it.
     */
    fun leadIsBorder(box: Box, space: Double): Boolean {
        if (box.whole || box.avoid || box.lineCount > 0) return false
        val first = box.inFlow.firstOrNull() ?: return false
        // An empty first box is something to break behind.
        if (first.blockSize <= 0) return false
        val runsOut = box.height != null && box.contentSize > box.height && box.blockSize <= space
        val isLast = runsOut || leadPx(first, space - box.top) == 0.0
        return if (isLast) box.top + (if (box.clone) box.bottom else 0.0) > 0
            else leadIsBorder(first, space - box.top)
    }

    /** What must stay together at the start of [box]. */
    fun leadPx(box: Box, space: Double): Double {
        if (box.absolute || box.insets != null) return 0.0
        if (box.whole || box.avoid) return box.blockSize
        val bands = box.top + if (box.clone) box.bottom else 0.0
        // A box of a declared height that fits is not moved for what runs out of it.
        if (box.height != null && box.contentSize > box.height && box.blockSize <= space) return bands
        if (box.lineCount > 0) return bands + box.linePx
        return bands + (box.inFlow.firstOrNull()?.let { leadPx(it, space - bands) } ?: 0.0)
    }

    /** Notes in [pass] how much taller the column had to be for the start of [box]. */
    fun note(pass: MulticolBoxPass, box: Box, lead: Double, space: Double, isBorder: Boolean, atTop: Boolean) {
        val atBorder = spaceAtBorder(box, space)
        pass.lacks(atBorder ?: (lead - space))
        // How far Chrome grows the columns for a border right at a column's
        // end, or for one taller than a column, is not known.
        if (atBorder != null && (atBorder <= EPS || atTop)) pass.isUnsure = true
        if (isBorder && abs(lead - space) <= EPS) pass.isUnsure = true
    }
}

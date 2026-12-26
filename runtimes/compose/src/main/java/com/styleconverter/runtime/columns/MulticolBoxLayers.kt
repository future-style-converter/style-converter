// Wave 59 lane L2 — paint order and opacity of MulticolBoxFlow's pieces.
package com.styleconverter.runtime.columns

import com.styleconverter.runtime.columns.MulticolBoxFlow.Box
import com.styleconverter.runtime.columns.MulticolBoxFlow.Refused

/**
 * CSS 2.1 Appendix E: a positioned box and a box with `opacity` paint above the
 * plain boxes around them, in tree order; floats stand between the two.
 * SwiftUI twin: MulticolBoxLayers.swift, same test rows.
 */
internal class MulticolBoxLayers {
    /** The opacity of the boxes that declare one, by [Box.id]. */
    private val opacity = HashMap<String, Double>()

    /** The level of every box, and the opacity its paint is drawn with (absent: 1). */
    val level = HashMap<String, Double>()
    val alpha = HashMap<String, Double>()

    private var last = 0.0

    fun add(box: Box, opacity: Double?) {
        if (opacity != null && opacity < 1) this.opacity[box.id] = opacity
    }

    /** Reads the levels once the whole tree is known. */
    fun finish(root: Box) = walk(root, 0.0, 1.0)

    private fun walk(box: Box, around: Double, outer: Double) {
        val value = opacity[box.id]
        val own = when {
            box.absolute || box.relative || box.insets != null || value != null -> { last += 1; last }
            box.floats -> around + 0.5
            else -> around
        }
        // A group of boxes that cover each other is not the sum of its boxes.
        if (value != null && painters(box) > 1) throw Refused("opacity over more than one painted box")
        val used = outer * (value ?: 1.0)
        level[box.id] = own
        if (used < 1) alpha[box.id] = used
        box.children.forEach { walk(it, own, used) }
    }

    /** Text counts as two: its glyphs are drawn by the component itself. */
    private fun painters(box: Box): Int =
        (if (box.lineCount > 0 && box.width != 0.0) 2 else if (box.paints) 1 else 0) + box.children.sumOf(::painters)
}

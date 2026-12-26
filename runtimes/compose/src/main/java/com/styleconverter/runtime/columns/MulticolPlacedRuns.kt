// Wave 59 lane L1 — the runs of columns that absolute boxes stand in.
package com.styleconverter.runtime.columns

/**
 * The spanners split the strip of [MulticolPlacedBoxes] into runs of columns,
 * numbered from 0. An absolute box is known to the pixel when it lies in one run
 * that is laid out with it: from the run its containing block starts in to the
 * run it is written in. Any other one makes the columns before a spanner higher
 * or more (css-multicol-1 §6.1), and the plan does not know how much. SwiftUI
 * twin: MulticolPlacedRuns.swift.
 */
internal class MulticolPlacedRuns {

    /** An absolute box: where it stands in the strip, and the runs it may stand in. */
    private class Hung(val name: String, val start: Double, val end: Double, val runs: IntRange)

    private val hung = ArrayList<Hung>()

    fun hang(name: String, start: Double, end: Double, runs: IntRange) {
        hung += Hung(name, start, end, runs)
    }

    /** [spanners]: where they stand in the strip. */
    fun check(spanners: List<Double>) {
        val edges = listOf(0.0) + spanners + Double.MAX_VALUE
        for (box in hung) {
            val inOne = box.runs.any {
                // At the spanner itself a box still starts in the columns before it.
                val after = if (it == box.runs.first) edges[it] - EPS else edges[it] + EPS
                box.start > after && box.end <= edges[it + 1] + EPS
            }
            // Written after a spanner that splits its containing block, and before another one:
            // a browser counts the box in the height of the columns there.
            val between = box.runs.first < box.runs.last && box.runs.last < spanners.size
            if (!inOne || between) throw MulticolPlacedBoxes.Refused("${box.name}: past a spanner")
        }
    }

    private companion object {
        const val EPS = 1e-6
    }
}

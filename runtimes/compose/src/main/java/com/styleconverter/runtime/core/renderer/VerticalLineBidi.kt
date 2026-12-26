package com.styleconverter.runtime.core.renderer

// Wave 59 (lane L5, U1) — the order of the words of a vertical `direction: rtl`
// line, for [VerticalBoxLine].
//
// The inline base direction of a vertical line runs from the top for `ltr` and
// from the BOTTOM for `rtl` (css-writing-modes-4 §6.2), and the words follow
// the bidi algorithm (UAX #9): Latin words keep their own order, a shape next
// to them does not. So "▸ closed rtl" is "closed rtl" from top to bottom and
// the triangle under it, at the start of the line.
//
// Whole words only. A word whose own signs would be reordered (punctuation at
// its edge, two directions in it) is refused, and its paragraph keeps the flow
// it had. The table is a short one on purpose: the two natives must agree.
// SwiftUI twin: Renderer/VerticalLineBidi.swift.

internal object VerticalLineBidi {

    const val LEFT = 'L'      // Latin and every other left-to-right script
    const val RIGHT = 'R'     // Hebrew, Arabic and their neighbours
    const val NUMBER = 'E'    // digits, which read left to right but have no strong direction
    const val NEUTRAL = 'N'   // signs and shapes

    private fun classOf(codePoint: Int): Char = when (codePoint) {
        // European and extended Arabic-Indic digits. The Arabic-Indic ones (AN)
        // never belong to a Latin run, so in an rtl line they stand like letters.
        in 0x30..0x39, in 0x6F0..0x6F9 -> NUMBER
        in 0x590..0x8FF, in 0xFB1D..0xFDFF, in 0xFE70..0xFEFC -> RIGHT
        // General punctuation, arrows, maths, box drawing, shapes, symbols.
        in 0x2000..0x2BFF -> NEUTRAL
        else -> if (Character.isAlphabetic(codePoint)) LEFT else NEUTRAL
    }

    /** Has [word] a letter that reads from right to left? */
    fun hasRightToLeft(word: String): Boolean = word.codePoints().anyMatch { classOf(it) == RIGHT }

    /** The direction of [word], or null when its signs do not move as one. */
    fun classOf(word: String): Char? {
        val all = word.codePoints().toArray().map(::classOf)
        if (all.isEmpty()) return null
        if (all.all { it == NEUTRAL }) return NEUTRAL
        // A sign at the edge may end up on the other side of the word.
        if (all.first() == NEUTRAL || all.last() == NEUTRAL) return null
        val strong = all.filter { it == LEFT || it == RIGHT }.toSet()
        return when {
            strong.isEmpty() -> NUMBER
            strong.size > 1 -> null
            // "3px": the digits before the first letter are not part of the word's run.
            all.first() == NUMBER || (LEFT !in strong && NUMBER in all) -> null
            else -> strong.first()
        }
    }

    /**
     * The words of an rtl paragraph resolved to [LEFT] or not. A number after a
     * Latin word belongs to it (W7), and so does a neutral between two (N1); at
     * the ends of the paragraph everything else follows the paragraph (N2).
     */
    fun resolve(classes: List<Char>): List<Boolean> {
        var strong = RIGHT
        val left = classes.map { c ->
            if (c == LEFT || c == RIGHT) strong = c
            c == LEFT || (c == NUMBER && strong == LEFT)
        }
        return classes.mapIndexed { i, c ->
            if (c != NEUTRAL) return@mapIndexed left[i]
            val before = (i - 1 downTo 0).firstOrNull { classes[it] != NEUTRAL }
            val after = (i + 1 until classes.size).firstOrNull { classes[it] != NEUTRAL }
            before != null && after != null && left[before] && left[after]
        }
    }

    /** The atoms of one rtl [line] from top to bottom, in groups that keep
     *  their own order: Latin runs, and everything else one by one. */
    fun visual(line: List<Int>, left: List<Boolean>): List<List<Int>> {
        val groups = ArrayList<MutableList<Int>>()
        for (i in line) {
            val last = groups.lastOrNull()
            if (last != null && left[i] && left[last.last()]) last += i else groups += mutableListOf(i)
        }
        return groups.asReversed()
    }
}

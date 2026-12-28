package com.styleconverter.runtime.typography.inline

// Wave 60, round 6 — a preserved tab goes to the next tab stop (css-text-3 §4.2): the
// stops stand every `tab-size` spaces from the start of the line, so a tab after two
// letters is two spaces shorter than one at the start. Compose draws no tab of its own
// width; the runtime writes the spaces. Letters are counted, not measured: exact in the
// monospaced face of code, where tabs are. Twin: TabStops.swift on SwiftUI.

internal object TabStops {

    /** Marks of the fold that take no column. */
    private val NO_COLUMN = setOf(InlineAtomRing.MARKER, MemberSideSpace.JOINER, '\u00AD')

    /** [text] with its tabs as spaces; [before] is what stands in front of it. */
    fun expand(text: String, size: Int, before: CharSequence = ""): String {
        if (text.indexOf('\t') < 0) return text
        var column = 0
        for (c in before) column = after(c, column)
        return buildString(text.length + size) {
            for (c in text) {
                if (c == '\t') {
                    val gap = if (size <= 0) 0 else size - column % size
                    repeat(gap) { append(' ') }
                    column += gap
                } else { append(c); column = after(c, column) }
            }
        }
    }

    private fun after(c: Char, column: Int): Int = if (c == '\n') 0 else if (c in NO_COLUMN) column else column + 1
}

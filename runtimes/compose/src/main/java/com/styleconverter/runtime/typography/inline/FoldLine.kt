package com.styleconverter.runtime.typography.inline

// Wave 60, round 6 — how the fold writes the letters of a line. A host with
// `white-space: normal` drops the space that opens a line or follows another one; one
// that keeps white space (`pre`, `pre-wrap`, `break-spaces`: every block of code) keeps
// each space and line feed, and its tabs go to their stops (css-text-3 §4.1, §4.2).
// Twin: FoldLine.swift on SwiftUI.

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.typography.TextStyleApplier

internal class FoldLine(host: List<IRProperty>) {

    private val keeps = StackedRunText.preservesSpaces(host)
    private val tab = if (keeps) TextStyleApplier.extractTabSize(host).effectiveSpaces else 0

    /** Put [segment] behind what [sb] holds. */
    fun append(sb: StringBuilder, segment: String) {
        if (keeps) { sb.append(TabStops.expand(segment, tab, sb)); return }
        sb.append(if (endsWithSpace(sb)) segment.trimStart(' ') else segment)
    }

    /** A `<br>`: the spaces before it hang and are not painted (css-text-3 §4.1.2). */
    fun breakLine(sb: StringBuilder) {
        while (!keeps && sb.isNotEmpty() && sb.last() == ' ') sb.deleteCharAt(sb.length - 1)
        sb.append('\n')
    }

    /**
     * The line feed at the end of [text] without which it draws the same: it ends the last
     * line and opens none (css-text-3 §5: a forced break ends a line). Compose
     * draws an empty line behind it.
     */
    fun closed(text: String): String =
        if (keeps && text.length > 1 && text.endsWith('\n')) text.dropLast(1) else text

    /**
     * What a nested member inherits: the line's list with [member]'s own values in their
     * place. A relative size stays the line's; the ring composes sizes by itself.
     */
    fun inside(line: List<IRProperty>, member: List<IRProperty>): List<IRProperty> {
        val (relative, own) = member.partition { it.type == "FontSize" && (ClampReads.fontPx(listOf(it), 0f) ?: 0f) == 0f }
        val types = own.mapTo(HashSet()) { it.type }
        return relative + line.filterNot { it.type in types } + own
    }

    private fun endsWithSpace(sb: StringBuilder): Boolean {
        var i = sb.length - 1
        // Atom marks and joiners are no letters: the space before them still counts.
        while (i >= 0 && (sb[i] == InlineAtomRing.MARKER || sb[i] == MemberSideSpace.JOINER)) i--
        return i >= 0 && (sb[i] == ' ' || sb[i] == '\n')
    }
}

package com.styleconverter.runtime.typography.inline

// Wave 58 (lane L11, U4) — the lines of one inline formatting context, for ClampCut. Widths are counted, not measured:
// exact in cells of a monospace font (a box of `63.1ch` holds 63 of them), or an upper bound in px for any other font.
// A question the count cannot answer returns null and the element renders as before.
// Twin of iOS StyleEngine/typography/inline/ClampLines.swift.

internal object ClampLines {

    /** One character: where it stands ([entry], [offset]), its width, and how `white-space` treats it. */
    data class Glyph(
        val ch: Char, val entry: Int, val offset: Int, val width: Float,
        /** A forced break: a `<br>` or a preserved newline. */
        val brk: Boolean = false,
        /** A space that collapses (css-text-3 §4.1.1). */
        val space: Boolean = false,
        /** The line may be broken at this space, or in front of the word this belongs to. */
        val wraps: Boolean = true,
        /** A preserved space that hangs behind the last word of a line (§4.1.3): every one of them counts inside a line. */
        val hangs: Boolean = false,
        /** The line may be broken behind this character (a hyphen between letters). */
        val after: Boolean = false,
    )

    /** A place where the line may end: after unit [end] (exclusive), [width] wide; the next line starts at [next]. */
    data class Opp(val end: Int, val width: Float, val next: Int)

    data class Line(val start: Int, val end: Int, val width: Float, val opps: List<Opp>)

    /** Greedy lines (css-text-3 §5). [exact]: do the cells add up to the real width, or only bound it from above? */
    fun lines(units: List<Glyph>, room: Float, exact: Boolean): List<Line>? {
        val out = ArrayList<Line>()
        var i = 0
        while (i < units.size) {
            val start = i
            var end = i
            var width = 0f
            var gap = 0f
            val opps = ArrayList<Opp>()
            var open = false
            while (i < units.size) {
                val u = units[i]
                if (u.brk) { open = true; i++; break }
                if (u.space) {
                    if (u.hangs && end == start) return null                    // these stay at the start of a line
                    // Spaces at the start of a line vanish; the first one behind a word counts.
                    if (end > start) {
                        if (u.hangs) gap += u.width else if (gap == 0f) gap = u.width
                        if (u.wraps) {
                            if (opps.lastOrNull()?.end == end) opps.removeAt(opps.lastIndex)
                            opps.add(Opp(end, width, i + 1))
                        }
                    }
                    i++
                    continue
                }
                val wider = width + gap + u.width
                if (wider > room && (u.wraps || opps.isNotEmpty())) {
                    if (!exact) return null                                     // only a bound: it may well fit
                    val opp = opps.lastOrNull()
                    if (opp != null) { end = opp.end; width = opp.width; opps.removeAt(opps.lastIndex); i = opp.next; break }
                }
                width = wider; gap = 0f; end = i + 1; open = true
                i++
                if (u.after && u.wraps) opps.add(Opp(end, width, i))
            }
            if (open) out.add(Line(start, end, width, opps))
        }
        return out
    }

    /**
     * How many units stay in front of the marker (css-overflow-4 §4.2): the whole line where the marker fits behind it,
     * else the line up to the last soft wrap opportunity that leaves room, else nothing of this line.
     */
    fun keptBeforeMarker(line: Line, room: Float, marker: Float, exact: Boolean): Int? = when {
        line.width + marker <= room -> line.end
        !exact -> null
        else -> line.opps.lastOrNull { it.width + marker <= room }?.end ?: line.start
    }
}

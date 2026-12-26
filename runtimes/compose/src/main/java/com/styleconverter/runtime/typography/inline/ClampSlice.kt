package com.styleconverter.runtime.typography.inline

// Wave 58 (lane L43) — css-break-3 §5.4 (`box-decoration-break: slice`, the initial value): an inline box that goes on to
// another line has no margin, border or padding at the edge where it is broken. An element that the clamp cuts in its
// middle is such a box: the rest of it stands on a line behind the clamp (css-overflow-4 §5 hides that line, it does not
// close the box). The cut element was drawn with its end edge, and the marker stood behind that edge.
// Twin: ClampSlice.swift.

import com.styleconverter.runtime.core.ir.IRComponent

object ClampSlice {

    /** The end edge of a left-to-right box, physical and logical longhands. */
    private val END_EDGE = setOf(
        "MarginRight", "PaddingRight", "BorderRightWidth", "BorderRightStyle", "BorderRightColor",
        "MarginInlineEnd", "PaddingInlineEnd", "BorderInlineEndWidth", "BorderInlineEndStyle", "BorderInlineEndColor")

    /**
     * [head], the kept part of the inline element [kid] inside the line of [host], without its end edge when [rest] (what
     * the clamp took away from it) holds something that stands on a line: a character that is no space, or a break.
     */
    fun open(head: IRComponent, kid: IRComponent, host: IRComponent, rest: String, breaks: Boolean): IRComponent {
        // Collapsible spaces behind the cut hang or go (css-text-3 §4.1.2): alone they are no second fragment.
        val goesOn = breaks || rest.any { it !in " \t\n\r" }
        // `box-decoration-break: clone` keeps every edge on every fragment.
        val clones = ClampReads.keywordOf(kid.properties, "BoxDecorationBreak") == "clone"
        if (!goesOn || clones) return head
        val kept = head.properties.filterNot { it.type in END_EDGE }
        if (kept.size == head.properties.size) return head
        // In a right-to-left line the broken edge is the left one; the direction may be inherited from above the host,
        // which this file cannot see when neither declares it. Declared: say so and leave the box as it was.
        if (listOf(kid, host).any { ClampReads.keywordOf(it.properties, "Direction") == "rtl" }) {
            runCatching { android.util.Log.i("ClampSlice", "${kid.name}: a cut right-to-left inline box keeps its end edge") }
            return head
        }
        return head.copy(properties = kept)
    }
}

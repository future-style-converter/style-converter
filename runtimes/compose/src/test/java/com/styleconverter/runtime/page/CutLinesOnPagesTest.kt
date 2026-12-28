package com.styleconverter.runtime.page

// Wave 60, round 5: `text-overflow: ellipsis` and `-webkit-line-clamp` on lines with members. Every document is one of Check4Rows;
// each test was seen failing without its rule.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.layout.BoxLine
import com.styleconverter.runtime.typography.inline.LineEllipsis
import org.junit.Assert.assertEquals
import org.junit.Test

class CutLinesOnPagesTest {

    private fun row(doc: String) = PageExcerpts.root(doc)
    private fun first(doc: String) = row(doc).children!!.first()
    private fun word(c: IRComponent, type: String) = c.properties.lastOrNull { it.type == type }?.data?.toString()?.trim('"')

    /** css-overflow-3 §5.1 on a line with a box, and the clamp of one. */
    @Test fun aLineOfPiecesEndsInItsMark() {
        assertEquals(LineEllipsis.Rule(null), LineEllipsis.rule(first(Check4Rows.cutBesideBadge).properties))
        fun box(w: Float) = BoxLine.Box(w, 16f, 12f)
        val letters = floatArrayOf(10f, 20f, 30f, 40f)
        // Room for 50 behind the first box of 30: two letters and the mark of 12.
        assertEquals(LineEllipsis.Cut(2, 20f), LineEllipsis.cut(listOf(box(30f), box(40f)), 0, 2, 0f, 63f, 12f) { if (it == 1) letters else null })
        // No letter fits behind the box: the mark follows the box. The first box always stays.
        assertEquals(LineEllipsis.Cut(1, 30f), LineEllipsis.cut(listOf(box(30f), box(40f)), 0, 2, 0f, 45f, 12f) { if (it == 1) letters else null })
        assertEquals(LineEllipsis.Cut(1, 30f), LineEllipsis.cut(listOf(box(30f), box(40f)), 0, 2, 0f, 20f, 12f) { null })
    }

    /** css-overflow-4: a `-webkit-box` with a clamp is a block of lines, and its link a word. */
    @Test fun aClampedParagraphIsNoFlexBox() {
        val p = first(Check4Rows.clampedLink)
        assertEquals("FLOW_ROOT", word(p, "Display"))
        assertEquals(2, LineEllipsis.rule(p.properties)!!.lines)
    }
}

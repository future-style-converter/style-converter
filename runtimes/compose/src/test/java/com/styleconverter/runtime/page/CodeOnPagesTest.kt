package com.styleconverter.runtime.page

// Wave 60, round 6: a block of code with coloured tokens keeps its lines. Every document is one of
// CodeRows; each test was seen failing without its rule.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.layout.FloatFlowHost
import com.styleconverter.runtime.typography.inline.FoldLine
import com.styleconverter.runtime.typography.inline.InlineRunFold
import com.styleconverter.runtime.typography.inline.TabStops
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeOnPagesTest {

    private fun pre(doc: String): IRComponent = all(PageExcerpts.root(doc)).first { it._tag == "pre" }
    private fun all(c: IRComponent): List<IRComponent> = listOf(c) + c.children.orEmpty().flatMap(::all)

    /** The text of a block of code as one paragraph; `<code>` inherits from `<pre>`. */
    private fun fold(doc: String): InlineRunFold.Outcome.Folded {
        val outer = pre(doc)
        val host = outer.children.orEmpty().firstOrNull { it._tag == "code" } ?: outer
        val properties = ComponentRenderer.mergeInherited(host.properties, FloatFlowHost.inheritable(outer.properties))
        val out = InlineRunFold.fold(InlineRunPlan.resolve(host.runs, host.children)!!.entries, host.children.orEmpty(), properties, host.lang)
        assertTrue(out.toString(), out is InlineRunFold.Outcome.Folded)
        return out as InlineRunFold.Outcome.Folded
    }

    /** A token behind a line feed keeps its own spaces in front. */
    @Test fun tokensStandInTheirLines() {
        val code = fold(CodeRows.tokens)
        assertEquals(TOKENS, code.text)
        assertEquals(3, code.spans.size)
    }

    /** css-text-3 §4.2: a tab goes to its stop, counted from the start of the line. */
    @Test fun tabsGoToTheirStops() {
        val code = fold(CodeRows.tabs).text
        // Wave 61: the tab stays in the line and is measured where it is drawn, in the faces of the line.
        assertEquals(listOf("if x {", "\tgo();", "\t\tdeep", "}"), code.lines())
        val drawn = TabStops.placed(androidx.compose.ui.text.AnnotatedString(code), null, 8, { it.length * 7f })
        assertEquals(listOf("if x {", " go();", "  deep", "}"), drawn.text.lines())
        assertEquals(listOf(8f, 8f, 8f), drawn.spanStyles.map { it.item.textGeometricTransform!!.scaleX })
        assertEquals("ab  c", TabStops.expand("ab\tc", 4))
        assertEquals("x\n    c", TabStops.expand("x\n\tc", 4))
    }

    /** Prism puts tokens into tokens. */
    @Test fun tokensInTokens() {
        val code = fold(CodeRows.prism)
        assertEquals("<div class=\"a\">text\n</div>", code.text)
        // `<` is in three spans; its piece has the innermost colour, and `div` that of the one around it.
        val pieces = code.spans.associateBy { code.text.substring(it.start, it.end) }
        assertTrue(pieces.keys.toString(), pieces.keys.containsAll(listOf("<", "div", "class", "=", ">", "</")))
        assertTrue(pieces.getValue("<").style != pieces.getValue("div").style)
    }

    /** The last line feed ends the last line; a token over two lines has one. */
    @Test fun lineFeeds() {
        assertTrue(!fold(CodeRows.lineFeedAtTheEnd).text.endsWith("\n"))
        val plain = pre(CodeRows.plainLineFeedAtTheEnd)
        val text = all(plain).firstNotNullOf { it._text }
        assertTrue(text.endsWith("\n"))
        val keeps = FoldLine(listOf(com.styleconverter.runtime.core.ir.IRProperty("WhiteSpace", JsonPrimitive("PRE"))))
        assertEquals(text.dropLast(1), keeps.closed(text))
        assertEquals("a\n", FoldLine(emptyList()).closed("a\n"))
        assertTrue("\n" in fold(CodeRows.commentOverTwoLines).text.trimEnd())
    }

    private companion object { const val TOKENS = "// the first line\na();\n/* two\n   lines */" }
}

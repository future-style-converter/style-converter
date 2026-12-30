package com.styleconverter.runtime.typography.inline

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.typography.TextStyleApplier
import java.io.File
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** `tab-size: 39px`: the text behind a tab starts at a multiple of the length (css-text-3 section 4.2). */
class TabStopsTest {

    private fun tabSize(wire: String) = TextStyleApplier.extractTabSize(listOf(IRProperty("TabSize", Json.parseToJsonElement(wire))))

    @Test fun `the wire's pixels are read`() {
        assertEquals(39f, tabSize("""{"type":"length","px":39.0}""").pixels)
        assertEquals(4, tabSize("""{"type":"number","value":4.0}""").effectiveSpaces)
        // Math that nobody could work out keeps the initial value.
        assertEquals(8, tabSize("""{"type":"length","expr":"calc(1px + var(--no))"}""").effectiveSpaces)
    }

    @Test fun `each tab is as wide as its way`() {
        val text = AnnotatedString("a\tbb\tc\n10\t20", listOf(AnnotatedString.Range(SpanStyle(fontWeight = FontWeight.Bold), 0, 1)))
        // Ten a letter, a space of four.
        fun advance(s: AnnotatedString) = s.text.sumOf { if (it == ' ') 4 else 10 }.toFloat()
        fun ways(of: AnnotatedString) = of.spanStyles.filter { it.item.textGeometricTransform != null }.map { it.start to it.item.textGeometricTransform!!.scaleX * 4f }
        val out = TabStops.placed(text, 39f, 8, ::advance)
        assertEquals("a bb c\n10 20", out.text)
        assertEquals(FontWeight.Bold, out.spanStyles.first().item.fontWeight)
        assertEquals(listOf(1 to 29f, 4 to 19f, 9 to 19f), ways(out))
        // Letter spacing is halved at the edge of a line: none is on a tab, also where the text has some.
        assertEquals(setOf(0.sp), out.spanStyles.drop(1).map { it.item.letterSpacing }.toSet())
        val plain = AnnotatedString("no tab")
        assertSame(plain, TabStops.placed(plain, 39f, 8, ::advance))
        // Four spaces of four are a stop every sixteen; one nearer than half a digit is skipped.
        assertEquals(listOf(1 to 6f, 4 to 12f, 9 to 12f), ways(TabStops.placed(text, null, 4, ::advance)))
        // At the start of a line, and one behind the other: whole ways.
        assertEquals(listOf(0 to 16f, 2 to 16f, 3 to 16f), ways(TabStops.placed(AnnotatedString("\t\n\t\tx"), null, 4, ::advance)))
    }

    /** Android's line: half of a letter's spacing on either side of it, and none at the edges of the line. */
    private fun pen(line: AnnotatedString, letter: Float, spacing: Float, at: Int): Float {
        fun of(i: Int) = line.spanStyles.filter { it.start <= i && it.end > i }.map { it.item }
        fun space(i: Int) = of(i).lastOrNull { it.letterSpacing.isSp }?.letterSpacing?.value ?: spacing
        val before = (0 until at).sumOf { i -> (letter * (of(i).firstNotNullOfOrNull { it.textGeometricTransform }?.scaleX ?: 1f) + space(i)).toDouble() }
        return before.toFloat() - space(0) / 2 + if (at < line.length) space(at) / 2 else -space(at - 1) / 2
    }

    @Test fun `a stop is so many spaces with their spacing`() {
        // 16px of a fixed face: 9.6px a letter. Word spacing is a span on the spaces, as the renderer writes it.
        for ((spacing, words) in listOf(0f to 0f, 2f to 0f, 0f to 3f, 2f to 3f, -1f to 0f)) {
            fun run(text: String) = AnnotatedString(text, text.indices.filter { text[it] == ' ' && words != 0f }
                .map { AnnotatedString.Range(SpanStyle(letterSpacing = (spacing + words).sp), it, it + 1) })
            val four = 4 * (9.6f + spacing + words)
            for ((text, stops) in listOf("\tx" to 1, "\t\tx" to 2, "ab\tx" to 1, "\tab\tx" to 2)) {
                val drawn = TabStops.placed(run(text), null, 4, { pen(it, 9.6f, spacing, it.length) }, run("        "))
                assertEquals("$text, $spacing, $words", stops * four, pen(drawn, 9.6f, spacing, drawn.length - 1), 0.01f)
            }
            // Real spaces, where none of them gets a width of its own.
            if (words == 0f) assertEquals(four, pen(run("    x"), 9.6f, spacing, 4), 0.01f)
        }
    }

    /** The unit tests draw nothing: the renderer measures places of letters, and spaces with their spacing. */
    @Test fun `the renderer measures the spaces it draws`() {
        val file = generateSequence(File(System.getProperty("user.dir") ?: ".").absoluteFile) { it.parentFile }
            .map { File(it, "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt") }.first { it.isFile }
        val call = file.readText().substringAfter("val tabbedText = ").substringBefore("        Text(")
        assertTrue(call, "eightSpaces = runAnnotated(" in call && "spaces = eightSpaces" in call && "getHorizontalPosition(line.length, true)" in call && "getLineWidth" !in call)
    }

    @Test fun `a stop at hand is skipped`() {
        assertEquals(78f, TabStops.target(36f, 39f, 10f)); assertEquals(39f, TabStops.target(30f, 39f, 10f)); assertEquals(5f, TabStops.target(5f, 0f, 10f))
    }
}

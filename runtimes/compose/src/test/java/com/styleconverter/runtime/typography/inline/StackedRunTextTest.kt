package com.styleconverter.runtime.typography.inline

// Wave 56, lane L12 (U5) — a stacked text run starts a line, so its leading
// collapsible space is not painted (StackedRunText). Real wire: the opening
// run's IR of css-text-decor/text-decoration-skip-spaces-001 and
// text-decoration-propagation-04, names shortened, nothing else changed.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StackedRunTextTest {

    /** The composed roots of one IR document. */
    private fun roots(json: String): List<IRComponent> =
        SlotComposer.compose(IRDocumentDecoder.decode(json))

    private val skipSpaces = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"r0-237","name":"r0","properties":[],"text":"Test passes if there is an blue underline below orange letters A through F below, but no further. (Note: a small orange line to the left of A and the right of “F” is OK.)","meta":{"sourceTag":"p","lang":"en","runs":[{"text":"Test passes if there is an blue underline below orange letters A through F below, but no further."},{"child":"c0__0"},{"text":" (Note: a small orange line to the left of A and the right of “F” is OK.)"}]}},{"id":"c0__0-238","name":"c0__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"r0-237"},"meta":{"sourceTag":"br","role":"line-break","lang":"en"}},{"id":"r1-239","name":"r1","properties":[{"type":"TextDecorationLine","data":["UNDERLINE"]},{"type":"TextDecorationColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"Color","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"FontSize","data":{"original":{"type":"length","original":{"v":2,"u":"EM"}}}}],"text":"            　   ABCDEF               　","meta":{"lang":"en"}}]}"""

    private val propagation = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"r0-219","name":"r0","properties":[{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginLeft","data":{"px":0}},{"type":"TextDecorationLine","data":["UNDERLINE"]}],"text":"lorem dolor consectetur","meta":{"runs":[{"text":"lorem "},{"child":"c0__0"},{"text":" dolor "},{"child":"c0__1"},{"text":" consectetur"}]}},{"id":"c0__0-220","name":"c0__0","properties":[{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginLeft","data":{"px":0}},{"type":"TextDecorationLine","data":["OVERLINE"]}],"slot":{"parent":"r0-219"},"text":"ipsum","meta":{"role":"ws-after"}},{"id":"c0__1-221","name":"c0__1","properties":[{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginLeft","data":{"px":0}},{"type":"TextDecorationLine","data":["OVERLINE"]}],"slot":{"parent":"r0-219"},"text":"sit amet","meta":{"runs":[{"text":"sit "},{"child":"c0__1__0"},{"text":" amet"}]}},{"id":"c0__1__0-222","name":"c0__1__0","properties":[{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginLeft","data":{"px":0}},{"type":"TextDecorationLine","data":["LINE_THROUGH"]}],"slot":{"parent":"c0__1-221"}},{"id":"r1-223","name":"r1","properties":[],"text":"adipiscing"}]}"""

    /** What each stacked text entry of [host] paints. */
    private fun painted(host: IRComponent): List<String> =
        InlineRunPlan.resolve(host.runs, host.children)!!.entries
            .let { all ->
                all.mapIndexedNotNull { i, e ->
                    (e as? InlineRunPlan.Entry.Text)?.let {
                        StackedRunText.painted(it.text, i, all, host.children!!, host.properties)
                    }
                }
            }

    /** The line after the `<br>` starts at its first glyph. */
    @Test
    fun `skip-spaces-001 the second line has no leading space`() {
        val texts = painted(roots(skipSpaces)[0])
        assertEquals(2, texts.size)
        assertTrue(texts[0], texts[0].startsWith("Test passes"))
        assertTrue(texts[1], texts[1].startsWith("(Note:"))
    }

    /** Trailing spaces stay: they hang and move no ink. */
    @Test
    fun `propagation-04 the words between the blocks start at the edge`() {
        assertEquals(listOf("lorem ", "dolor ", "consectetur"), painted(roots(propagation)[0]))
    }

    /** [text] as the first entry of a host declaring [properties]. */
    private fun first(text: String, vararg properties: IRProperty): String =
        StackedRunText.painted(text, 0, listOf(InlineRunPlan.Entry.Text(text)), emptyList(), properties.toList())

    /** `white-space` that preserves spaces keeps them (css-text-3 §3). */
    @Test
    fun `preserved space is painted`() {
        fun trim(ws: String) = first("  a", IRProperty("WhiteSpace", JsonPrimitive(ws)))
        for (ws in listOf("PRE", "PRE_WRAP", "pre-wrap", "BREAK_SPACES")) assertEquals(ws, "  a", trim(ws))
        for (ws in listOf("NORMAL", "NOWRAP", "PRE_LINE")) assertEquals(ws, "a", trim(ws))
    }

    /** Only U+0020 is collapsible here, and an all-space run is left alone. */
    @Test
    fun `other spaces and blank runs are untouched`() {
        assertEquals("\u3000a", first("\u3000a"))
        assertEquals("\u00a0a", first(" \u00a0a"))
        assertEquals(" ", first(" "))
    }

    /** After an inline member the text continues the line: the space is real. */
    @Test
    fun `text after an inline member keeps its space`() {
        fun after(tag: String?, vararg props: IRProperty): String {
            val br = roots(skipSpaces)[0].children!!.single()
            val member = br.copy(properties = props.toList(), _tag = tag, role = null)
            return StackedRunText.painted(" b", 1,
                listOf(InlineRunPlan.Entry.Child(0), InlineRunPlan.Entry.Text(" b")), listOf(member), emptyList())
        }
        assertEquals(" b", after("span"))
        assertEquals(" b", after(null, IRProperty("Display", JsonPrimitive("INLINE_BLOCK"))))
        // A block member ends the line; an abspos one is not on it at all.
        assertEquals("b", after(null))
        assertEquals("b", after("span", IRProperty("Position", JsonPrimitive("ABSOLUTE"))))
    }

    /** The stacked loop asks for both (source pin: composing needs a device). */
    @Test
    fun `the stacked entry loop trims and hangs its first line only`() {
        val anchor = "runtimes/compose/src/main/java/com/styleconverter/runtime/" +
            "core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, anchor).exists()) dir = dir.parentFile
        val source = File(requireNotNull(dir), anchor).readText()
        val loop = source.substringAfter("is InlineRunPlan.Entry.Text -> PlaceholderContent(").substringBefore("is InlineRunPlan.Entry.Child")
        assertTrue(loop.contains(".StackedRunText.painted(entry.text, position, inlineRunPlan.entries,"))
        // Wave 61: the properties of the entry, not those of the host.
        assertTrue(loop.replace(Regex("\\s+"), "").contains(
            "StackedRunText.withIndent(position,inlineRunPlan.entries,component.children,component.properties)"))
    }

    /** Wave 61: only the first line of a block hangs out, not the text behind a `<br>` (css-text-3 §8.1). */
    @Test
    fun `the line behind a br does not hang`() {
        val host = roots(skipSpaces)[0]
        val plan = InlineRunPlan.resolve(host.runs, host.children)!!.entries
        fun indents(px: Int): List<Boolean> {
            val declared = host.properties + IRProperty("TextIndent", kotlinx.serialization.json.JsonObject(mapOf("px" to JsonPrimitive(px))))
            return listOf(0, 2).map { at ->
                StackedRunText.withIndent(at, plan, host.children!!, declared).any { it.type == "TextIndent" }
            }
        }
        assertEquals(listOf(true, false), indents(-24))
        // A positive one stays as it was.
        assertEquals(listOf(true, true), indents(24))
    }
}

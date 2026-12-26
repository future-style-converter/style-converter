// DecorationPropagationTest.kt — wave 57, lane L3: the line of a box reaches
// the text of its child boxes, in the box's own colour, and stops at floats,
// absolute boxes and atomic inline boxes (css-text-decor-3 §2.1).
//
// The documents are the converter's output for the named WPT tests; [drawn]
// walks them the way RenderComponent does. Twin: DecorationPropagationTests.swift.
package com.styleconverter.runtime.typography

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.typography.DecorationColorOps.DecorationLine
import com.styleconverter.runtime.typography.DecorationColorOps.LineKind
import com.styleconverter.runtime.typography.DecorationColorOps.Rgba
import com.styleconverter.runtime.typography.inline.InlineRunFold
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DecorationPropagationTest {

    private val green = Rgba(0f, 0.5019608f, 0f, 1f)
    private val blue = Rgba(0f, 0f, 1f, 1f)

    private fun root(json: String): IRComponent =
        SlotComposer.compose(IRDocumentDecoder.decode(json)).single()

    /** Every text with the lines that run under it, its own ones last. */
    private fun drawn(
        c: IRComponent, handed: List<DecorationLine> = emptyList(), ink: IRProperty? = null,
    ): Map<String, List<Pair<LineKind, Rgba?>>> {
        val received = if (DecorationPropagation.stops(c._tag, c.properties)) emptyList() else handed
        val color = c.properties.lastOrNull { it.type == "Color" } ?: ink
        val down = DecorationPropagation.handedDown(c, listOfNotNull(color) + c.properties, received)
        val own = c._text?.let { text -> mapOf(text to down.map { it.kind to it.color }) }.orEmpty()
        return c.children.orEmpty().fold(own) { all, kid -> all + drawn(kid, down, color) }
    }

    @Test
    fun `propagation-05 - the line of a block runs under the text of a table cell`() {
        assertEquals(mapOf("This should be underlined" to listOf(LineKind.UNDERLINE to null)), drawn(root(PROPAGATION_05)))
    }

    /** Wave 58: text-decoration-inset-orthogonal-block-001's shape with a green line. */
    @Test
    fun `the colour of a wire line over the whole text goes down with it`() {
        fun u(range: String) = drawn(root("""{"irVersion":2,"minReaderVersion":2,"components":[
            {"id":"u","name":"u","properties":[],"text":"ab","meta":{"sourceTag":"u",
             "decorations":[{"line":"underline","color":"green"$range}],"runs":[{"text":"ab"},{"child":"d"}]}},
            {"id":"d","name":"d","properties":[],"slot":{"parent":"u"},"text":"kid"}]}"""))["kid"]
        assertEquals(listOf(LineKind.UNDERLINE to green), u(""))
        // A line over a part of the text says nothing about the child's colour.
        assertEquals(listOf(LineKind.UNDERLINE to null), u(""","start":0,"end":1"""))
    }

    @Test
    fun `propagation-02 - no line enters an inline-flex box`() {
        assertEquals(mapOf("This text must not be underlined." to emptyList<Any>()), drawn(root(PROPAGATION_02)))
    }

    @Test
    fun `text-decoration-color - a child adds its own line to the parent's green one`() {
        val gray = Rgba(0.5019608f, 0.5019608f, 0.5019608f, 1f)
        assertEquals(
            mapOf(
                "subscript text" to listOf(LineKind.LINE_THROUGH to green, LineKind.OVERLINE to gray),
                "superscript text" to listOf(LineKind.LINE_THROUGH to green, LineKind.UNDERLINE to blue),
            ),
            drawn(root(COLOR)),
        )
    }

    @Test
    fun `subelements-003 - the p folds and draws the blue line under all of it, the green one under the sup`() {
        val div = root(SUBELEMENTS_003)
        val p = div.children!!.single()
        val folded = InlineRunFold.fold(InlineRunPlan.resolve(p.runs, p.children)!!.entries, p.children!!, p.properties, p.lang)
            as InlineRunFold.Outcome.Folded
        assertEquals("All this text should be underlined.", folded.text)
        val all = DecorationPropagation.handedDown(div, div.properties, emptyList()) + folded.lines
        assertEquals(listOf(blue, green), all.map { it.color })
        assertEquals(listOf(null, 24), all.map { it.extent?.start })
        assertEquals(listOf(null, 34), all.map { it.extent?.end })
    }

    @Test
    fun `the line keeps the parent's text colour under a child with another one`() {
        val red = """{"srgb":{"r":1,"g":0,"b":0},"original":"red"}"""
        // propagation-05 with a colour on the outer box, the first list.
        val a = root(PROPAGATION_05.replaceFirst("\"properties\":[", "\"properties\":[{\"type\":\"Color\",\"data\":$red},"))
        assertEquals(listOf(LineKind.UNDERLINE to Rgba(1f, 0f, 0f, 1f)), drawn(a).values.single())
    }

    @Test
    fun `floats, absolute boxes and atomic inline boxes stop the lines, other boxes do not`() {
        fun p(type: String, keyword: String) = listOf(IRProperty(type, JsonPrimitive(keyword)))
        for (stop in listOf(p("Position", "ABSOLUTE"), p("Position", "FIXED"), p("Float", "LEFT"),
            p("Display", "INLINE_BLOCK"), p("Display", "INLINE_GRID"), p("Display", "INLINE_TABLE"))) {
            assertTrue("$stop", DecorationPropagation.stops("div", stop))
        }
        for (pass in listOf(p("Position", "RELATIVE"), p("Float", "NONE"), p("Display", "INLINE"), p("Display", "FLEX"), emptyList())) {
            assertFalse("$pass", DecorationPropagation.stops("div", pass))
        }
        // UA display, and an author's own that replaces it.
        assertTrue(DecorationPropagation.stops("button", emptyList()))
        assertFalse(DecorationPropagation.stops("button", p("Display", "BLOCK")))
    }

    @Test
    fun `text-decoration-color - an overline alone keeps its declared colour`() {
        val sub = root(COLOR).children!!.single().children!!.first()
        val config = TextStyleApplier.extractTextDecorationConfig(sub.properties)
        assertEquals(androidx.compose.ui.graphics.Color(0.5019608f, 0.5019608f, 0.5019608f), config?.color)
    }

    @Test
    fun `decorating-box-001 - an unfolded u brings its UA line, unless the author or the wire says otherwise`() {
        val u = root(DECORATING_BOX_001).children!!.single()
        assertEquals(listOf(LineKind.UNDERLINE), DecorationPropagation.uaLine(u).map { it.kind })
        val none = IRProperty("TextDecorationLine", JsonPrimitive("NONE"))
        assertEquals(emptyList<DecorationLine>(), DecorationPropagation.uaLine(u.copy(properties = listOf(none))))
        assertEquals(emptyList<DecorationLine>(), DecorationPropagation.uaLine(root(PROPAGATION_05)))
    }

    /** RenderComponent cannot run in this JVM suite, so its three call sites
     *  are pinned in the source (the UAElementFontRuleSeamWiringTest precedent). */
    @Test
    fun `the renderer filters, publishes and draws the lines`() {
        val path = "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
        val source = File(requireNotNull(dir) { "repo root not found" }, path).readText().replace(Regex("\\s+"), " ")
        for (needle in listOf(
            "if (stops(component._tag, component.properties)) emptyList() else LocalHandedDown.current",
            ".handedDown(component, effectiveProperties + inheritableForChildren, receivedDecorations)",
            "val decorationRequests = com.styleconverter.runtime.typography.DecorationPropagation.LocalReceived.current +",
        )) assertEquals(needle, 2, source.split(needle).size)
    }

    internal companion object {
        const val DECORATING_BOX_001 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text-decor__text-decoration-decorating-box-001__0-039","name":"wpt__css-text-decor__text-decoration-decorating-box-001__0","properties":[],"text":"abc","meta":{"runs":[{"text":"abc "},{"child":"text-decoration-decorating-box-001__0__0"}]}},{"id":"text-decoration-decorating-box-001__0__0-040","name":"text-decoration-decorating-box-001__0__0","properties":[],"slot":{"parent":"wpt__css-text-decor__text-decoration-decorating-box-001__0-039"},"text":"def","meta":{"sourceTag":"u","runs":[{"child":"text-decoration-decorating-box-001__0__0__0"},{"text":" def"}]}},{"id":"text-decoration-decorating-box-001__0__0__0-041","name":"text-decoration-decorating-box-001__0__0__0","properties":[{"type":"VerticalAlign","data":{"type":"length","px":-10}},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}}],"slot":{"parent":"text-decoration-decorating-box-001__0__0-040"},"text":"x","meta":{"sourceTag":"span"}}]}"""
        const val SUBELEMENTS_003 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text-decor__text-decoration-subelements-003__1-265","name":"wpt__css-text-decor__text-decoration-subelements-003__1","properties":[{"type":"FontSize","data":{"original":{"type":"length","original":{"v":2,"u":"EM"}}}},{"type":"TextDecorationColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"TextDecorationLine","data":["UNDERLINE"]}]},{"id":"text-decoration-subelements-003__1__0-266","name":"text-decoration-subelements-003__1__0","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"PaddingRight","data":{"original":{"v":1,"u":"EM"}}},{"type":"PaddingBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"PaddingLeft","data":{"original":{"v":1,"u":"EM"}}}],"slot":{"parent":"wpt__css-text-decor__text-decoration-subelements-003__1-265"},"text":"All this text should be .","meta":{"sourceTag":"p","runs":[{"text":"All this text should be "},{"child":"text-decoration-subelements-003__1__0__0"},{"text":"."}]}},{"id":"text-decoration-subelements-003__1__0__0-267","name":"text-decoration-subelements-003__1__0__0","properties":[{"type":"TextDecorationColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"TextDecorationLine","data":["UNDERLINE"]}],"slot":{"parent":"text-decoration-subelements-003__1__0-266"},"text":"underlined","meta":{"sourceTag":"sup"}}]}"""
        const val PROPAGATION_02 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text-decor__text-decoration-propagation-02__0-215","name":"wpt__css-text-decor__text-decoration-propagation-02__0","properties":[{"type":"TextDecorationLine","data":["UNDERLINE"]}],"meta":{"sourceTag":"span"}},{"id":"text-decoration-propagation-02__0__0-216","name":"text-decoration-propagation-02__0__0","properties":[{"type":"Display","data":"INLINE_FLEX"}],"slot":{"parent":"wpt__css-text-decor__text-decoration-propagation-02__0-215"},"text":"This text must not be underlined."}]}"""
        const val PROPAGATION_05 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text-decor__text-decoration-propagation-05__0-224","name":"wpt__css-text-decor__text-decoration-propagation-05__0","properties":[{"type":"TextDecorationLine","data":["UNDERLINE"]}]},{"id":"text-decoration-propagation-05__0__0-225","name":"text-decoration-propagation-05__0__0","properties":[],"slot":{"parent":"wpt__css-text-decor__text-decoration-propagation-05__0-224"},"meta":{"sourceTag":"table"}},{"id":"text-decoration-propagation-05__0__0__0-226","name":"text-decoration-propagation-05__0__0__0","properties":[],"slot":{"parent":"text-decoration-propagation-05__0__0-225"},"meta":{"sourceTag":"tr"}},{"id":"text-decoration-propagation-05__0__0__0__0-227","name":"text-decoration-propagation-05__0__0__0__0","properties":[{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"text-decoration-propagation-05__0__0__0-226"},"text":"This should be underlined","meta":{"sourceTag":"td"}}]}"""
        const val COLOR = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text-decor__text-decoration-color__9-030","name":"wpt__css-text-decor__text-decoration-color__9","properties":[]},{"id":"text-decoration-color__9__0-031","name":"text-decoration-color__9__0","properties":[{"type":"TextDecorationLine","data":["LINE_THROUGH"]},{"type":"TextDecorationColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-text-decor__text-decoration-color__9-030"},"meta":{"sourceTag":"span"}},{"id":"text-decoration-color__9__0__0-032","name":"text-decoration-color__9__0__0","properties":[{"type":"TextDecorationLine","data":["OVERLINE"]},{"type":"TextDecorationColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"gray"}}],"slot":{"parent":"text-decoration-color__9__0-031"},"text":"subscript text","meta":{"sourceTag":"sub","role":"ws-after"}},{"id":"text-decoration-color__9__0__1-033","name":"text-decoration-color__9__0__1","properties":[{"type":"TextDecorationLine","data":["UNDERLINE"]},{"type":"TextDecorationColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}],"slot":{"parent":"text-decoration-color__9__0-031"},"text":"superscript text","meta":{"sourceTag":"sup"}}]}"""
    }
}

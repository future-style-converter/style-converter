package com.styleconverter.runtime.core.renderer

// Wave 61: `ch`, `ex`, `cap`, `ic`, `lh` and the root's five are pixels of the font that is painted. The JVM measures no
// face but the bundled Inter, whose numbers are written down. Twin: FontUnitsTests.swift, with Chrome's numbers for Arial
// and Georgia.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRFontFace
import com.styleconverter.runtime.core.ir.IRDocument
import com.styleconverter.runtime.core.ir.IRMedia
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRSlot
import com.styleconverter.runtime.core.variables.DynamicValueResolver
import com.styleconverter.runtime.spacing.ChUnitMetrics
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.double
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FontUnitsTest {

    private val page = FontUnits.Host(isPage = true)
    private val ch = 20 * 1292 / 2048.0

    private fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private fun box(own: List<IRProperty>, children: List<IRComponent>? = null, media: List<IRMedia> = emptyList(), pseudos: JsonObject? = null) =
        IRComponent(id = "a", name = "a", properties = own, children = children, media = media, pseudos = pseudos)
    private fun unit(v: Double, u: String) = p("Width", """{"original":{"v":$v,"u":"$u"}}""")
    private fun px(p: IRProperty?): Double? = ((p?.data as? JsonObject)?.get("px") as? JsonPrimitive)?.double
    private fun width(box: IRComponent?, type: String = "Width") = px(box?.properties?.last { it.type == type })
    private val twenty = listOf(p("FontSize", """{"px":20}"""))
    private fun mono(px: Int) = listOf(p("FontSize", """{"px":$px}"""), p("FontFamily", """["monospace"]"""))

    @Test
    fun `units are those of the painted face`() {
        for ((u, px) in mapOf("CH" to ch, "EX" to 20 * 1118 / 2048.0, "CAP" to 20 * 1490 / 2048.0, "IC" to 20.0))
            assertEquals(u, px, width(ComputedLengths.resolved(box(twenty + unit(1.0, u)), page))!!, 0.0001)
        val bold = ComputedLengths.resolved(box(twenty + p("FontWeight", """{"weight":700}""") + unit(1.0, "CH")), page)
        assertEquals(20 * 1381 / 2048.0, width(bold)!!, 0.0001)
        // A face that cannot be measured: half an em (css-values-4 §6.1.1).
        assertEquals(10.0, width(ComputedLengths.resolved(box(mono(20) + unit(1.0, "CH")), page))!!, 0.0)
        assertEquals(10.0, width(ComputedLengths.resolved(box(mono(20) + unit(1.0, "EX")), page))!!, 0.0)
    }

    @Test
    fun `root units are the browser's own font`() {
        for ((u, px) in mapOf("RCH" to 8.0, "REX" to 7.1796875, "RCAP" to 10.5859375, "RIC" to 16.0, "RLH" to 18.0, "REM" to 16.0))
            assertEquals(u, 2 * px, width(ComputedLengths.resolved(box(mono(20) + unit(2.0, u)), page))!!, 0.00001)
    }

    @Test
    fun `math takes the same units`() {
        for ((text, px) in mapOf("calc(3ch + 2px)" to 3 * ch + 2, "max(2ch, 1em)" to 2 * ch, "clamp(1rlh, 1ch, 4rch)" to 18.0)) {
            val out = ComputedLengths.resolved(box(twenty + p("Width", """{"type":"expression","expr":"$text"}""")), page)
            assertEquals(text, px, width(out)!!, 0.001)
        }
        val rest = ComputedLengths.resolved(box(twenty + p("PaddingLeft", """{"expr":"calc(10% + 2lh)"}""") + p("LineHeight", NUMBER)), page)
        assertEquals("calc(10% + 60px)", ((rest.properties[1].data as JsonObject)["expr"] as JsonPrimitive).content)
    }

    /** The line of the box; on `line-height` itself the parent's. */
    @Test
    fun `lh is the line of the box`() {
        fun lines(line: String?, host: FontUnits.Host = page) =
            width(ComputedLengths.resolved(box(twenty + listOfNotNull(line?.let { p("LineHeight", it) }) + unit(2.0, "LH")), host))
        assertEquals(60.0, lines(NUMBER)!!, 0.0)
        assertEquals(48.0, lines("""{"original":{"type":"length","px":24}}""")!!, 0.0)
        assertEquals(48.0, lines("""{"original":{"type":"expression","expr":"calc(100% + 4px)"}}""")!!, 0.0)
        assertEquals(60.0, lines("""{"original":{"type":"expression","expr":"calc(1 + 0.5)"}}""")!!, 0.0)
        assertEquals("Inter at 20px: 19 up and 5 down", 48.0, lines("""{"multiplier":1.2,"original":"normal"}""")!!, 0.0)
        assertEquals("the page's own line", 50.0, lines(null)!!, 0.0)
        assertEquals(48.0, lines(null, FontUnits.Host(isPage = false))!!, 0.0)
        // Nobody said whether it is a page: the unit waits for LateLengths, which knows.
        assertNull(lines(null, FontUnits.Host()))
        val late = DynamicValueResolver.resolve(twenty + unit(2.0, "LH"), emptyMap(), DynamicValueResolver.Context(isPage = true)).properties
        assertEquals(50.0, px(late.last())!!, 0.0)

        // Inherited: a number stays one, a per cent is the pixels it came to.
        for ((line, px) in listOf(NUMBER to 60.0, """{"multiplier":1.5,"original":{"type":"percentage","value":150}}""" to 30.0)) {
            val out = ComputedLengths.resolved(box(twenty + p("LineHeight", line), listOf(box(listOf(p("FontSize", """{"px":40}"""), unit(1.0, "LH"))))), page)
            assertEquals(line, px, width(out.children?.first())!!, 0.0)
        }
        val kid = box(listOf(p("LineHeight", """{"original":{"type":"length","original":{"v":2,"u":"LH"}}}"""), unit(1.0, "LH")))
        val out = ComputedLengths.resolved(box(twenty + p("LineHeight", """{"original":{"type":"length","px":30}}"""), listOf(kid)), page)
        assertEquals(60.0, width(out.children?.first())!!, 0.0)
    }

    /** `font-size: 2ch` counts from the font of the parent. */
    @Test
    fun `a font size counts from the parent's font`() {
        val kid = box(listOf(p("FontSize", """{"original":{"type":"length","original":{"v":2,"u":"CH"}}}"""), unit(1.0, "EM")))
        val out = ComputedLengths.resolved(box(twenty, listOf(kid)), page).children!!.first()
        assertEquals(2 * ch, width(out)!!, 0.0001)
        assertEquals(2 * ch, width(out, "FontSize")!!, 0.0001)
    }

    /** A font file of the document is read later: the unit waits for it, and not when an installed family comes first. */
    @Test
    fun `a font file of the document is waited for`() {
        val doc = { families: String ->
            IRDocument(components = listOf(box(emptyList()).copy(id = "top"),
                box(listOf(p("FontFamily", families), unit(2.0, "CH"), p("Height", """{"original":{"v":2,"u":"IC"}}"""))).copy(slot = IRSlot("top"))),
                fontFaces = listOf(IRFontFace("Mine", "mine.ttf")))
        }
        val waiting = SlotComposer.compose(doc("""["Mine","monospace"]"""), isPage = true).first().children!!.first()
        assertNull(width(waiting))
        assertEquals(32.0, width(waiting, "Height")!!, 0.0)
        assertNotNull(width(SlotComposer.compose(doc("""["monospace","Mine"]"""), isPage = true).first().children!!.first()))
        // Drawn, the unit is known: the file is there, or the next family stands in.
        val drawn = DynamicValueResolver.resolve(waiting.properties, emptyMap(), DynamicValueResolver.Context(isPage = true)).properties
        assertEquals(16.0, px(drawn.single { it.type == "Width" })!!, 0.0)
    }

    @Test
    fun `blocks and generated boxes count from their own font`() {
        val block = IRMedia("(min-width: 1px)", listOf(p("FontFamily", """["monospace"]""")))
        val pseudos = Json.parseToJsonElement("""{"after":{"properties":{"font":"20px/2 monospace","width":"3ch","height":"1lh"}},"before":{"properties":{"font-size":"2ch","width":"1em"}}}""") as JsonObject
        val out = ComputedLengths.resolved(box(twenty + unit(2.0, "CH"), media = listOf(block), pseudos = pseudos), page)
        assertEquals(2 * ch, width(out)!!, 0.0001)
        assertEquals(20.0, px(out.media.first().properties.first { it.type == "Width" })!!, 0.0)
        fun text(role: String, name: String) = (((out.pseudos!![role] as JsonObject)["properties"] as JsonObject)[name] as JsonPrimitive).content
        assertEquals("30px", text("after", "width"))
        assertEquals("40px", text("after", "height"))
        assertEquals(2 * ch, text("before", "width").dropLast(2).toDouble(), 0.0001)
    }

    /** The numbers of the bundled faces, read from the files. */
    @Test
    fun `Inter in numbers is Inter in the file`() {
        var dir: java.io.File? = java.io.File(System.getProperty("user.dir") ?: ".").absoluteFile
        val rel = "runtimes/compose/src/main/res/font"
        while (dir != null && !java.io.File(dir, rel).exists()) dir = dir.parentFile
        for ((name, weight) in mapOf("regular" to 400, "medium" to 500, "bold" to 700, "black" to 900)) {
            val file = java.nio.ByteBuffer.wrap(java.io.File(requireNotNull(dir), "$rel/inter_$name.ttf").readBytes())
            val tables = (0 until file.getShort(4)).associate { i ->
                String(ByteArray(4) { file.get(12 + 16 * i + it) }) to file.getInt(12 + 16 * i + 8)
            }
            val em = file.getShort(tables.getValue("head") + 18).toDouble()
            assertEquals(ChUnitMetrics.Inter.X_HEIGHT, file.getShort(tables.getValue("OS/2") + 86) / em, 0.0)
            assertEquals(ChUnitMetrics.Inter.CAP_HEIGHT, file.getShort(tables.getValue("OS/2") + 88) / em, 0.0)
            val up = file.getShort(tables.getValue("hhea") + 4) / em
            val down = -file.getShort(tables.getValue("hhea") + 6) / em
            assertEquals((Math.round(20 * up) + Math.round(20 * down)).toDouble(), ChUnitMetrics.Inter.line(20.0), 0.0)
            val wide = file.getShort(tables.getValue("hhea") + 34).toInt()
            val widths = (0 until wide).map { file.getShort(tables.getValue("hmtx") + 4 * it) / em }
            assertEquals(name, true, ChUnitMetrics.Inter.zero(weight) in widths)
        }
    }

    private companion object { const val NUMBER = """{"multiplier":1.5,"original":{"type":"number","value":1.5}}""" }
}

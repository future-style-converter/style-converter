package com.styleconverter.runtime.core.renderer

// Wave 61 — a size in em, rem or calc() is the size in px for every property.
// Twin: RelativeLengthsTests.swift; both read fixtures/relative-lengths/units.json.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRSelector
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RelativeLengthsTest {

    private fun json(text: String) = Json.parseToJsonElement(text)
    private fun p(type: String, data: String) = IRProperty(type, json(data))
    private fun box(tag: String?, vararg own: IRProperty, children: List<IRComponent>? = null) =
        IRComponent(id = "a", name = "a", _text = "x", _tag = tag, properties = own.toList(), children = children)
    private fun px(c: IRComponent, type: String) = (c.properties.last { it.type == type }.data as? JsonObject)?.get("px")?.jsonPrimitive?.doubleOrNull
    private val twenty = p("FontSize", """{"px":20,"original":{"type":"length","px":20}}""")

    // ── Every property ──

    /** Numbers as numbers, and a colour by its channels: `original` is only the author's word. */
    private fun plain(value: JsonElement): JsonElement = when (value) {
        is JsonArray -> JsonArray(value.map(::plain))
        is JsonObject -> JsonObject((if ("srgb" in value) value - "original" else value).mapValues { plain(it.value) })
        is JsonPrimitive -> value.takeIf { !it.isString }?.doubleOrNull?.let { JsonPrimitive(Math.round(it * 10_000) / 10_000.0) } ?: value
    }

    @Test fun everyPropertyIsWhatItIsInPx() {
        val file = generateSequence(File(System.getProperty("user.dir") ?: ".").absoluteFile) { it.parentFile }
            .map { File(it, "fixtures/relative-lengths/units.json") }.first { it.isFile }
        val rows = json(file.readText()).jsonObject.getValue("rows").jsonArray.map { it.jsonArray }
        assertTrue(rows.size > 250)
        fun after(list: JsonElement) = ComputedLengths.resolved(box(null, twenty, *list.jsonArray.map {
            IRProperty(it.jsonArray[0].jsonPrimitive.content, it.jsonArray[1])
        }.toTypedArray())).properties.drop(1).map { it.type to plain(it.data ?: JsonNull) }
        val wrong = rows.flatMap { row ->
            val expected = after(row[1])
            listOf("em", "rem", "calc").filterIndexed { i, _ -> row[i + 2] !is JsonNull && after(row[i + 2]) != expected }
                .map { "${row[0].jsonPrimitive.content} in $it" }
        }
        assertEquals(emptyList<String>(), wrong)
    }

    // ── What em counts from ──

    @Test fun tagsWhoseSizeIsTheSheets() {
        fun em(tag: String, parent: IRProperty? = null, own: String? = null): Double? {
            val kid = box(tag, *listOfNotNull(own?.let { p("FontSize", it) }, p("Width", """{"original":{"v":3,"u":"EM"}}""")).toTypedArray())
            return px(ComputedLengths.resolved(box("div", *listOfNotNull(parent).toTypedArray(), children = listOf(kid))).children!![0], "Width")
        }
        assertEquals(120.0, em("h1", twenty)!!, 0.0)
        assertEquals(50.0, em("small", twenty)!!, 1e-6)
        assertEquals(50.0, em("sub", twenty)!!, 1e-6)
        // Monospace steps from 16 to 13, but not a size the page wrote.
        assertEquals(39.0, em("code")!!, 0.0)
        assertEquals(60.0, em("code", twenty)!!, 0.0)
        // A control has its own size whatever is around it.
        assertEquals(40.0, em("button", twenty)!!, 0.0)
        assertEquals(60.0, em("button", twenty, """{"original":"inherit"}""")!!, 0.0)
        assertEquals(30.0, em("p", twenty, """{"original":{"type":"percentage","value":50}}""")!!, 1e-6)
        assertEquals(72.0, em("p", twenty, """{"original":{"type":"expression","expr":"calc(1em + 4px)"}}""")!!, 0.0)
    }

    @Test fun withoutAKnownSizeEmStaysAndRemDoesNot() {
        val own = arrayOf(p("FontSize", """{"original":{"type":"expression","expr":"calc(1vw + 4px)"}}"""),
            p("Width", """{"original":{"v":3,"u":"EM"}}"""), p("Height", """{"original":{"v":3,"u":"REM"}}"""), p("MarginTop", """{"expr":"calc(1em + 1rem)"}"""))
        val out = ComputedLengths.resolved(box("div", *own))
        assertSame(own[1], out.properties[1])
        assertEquals(48.0, px(out, "Height")!!, 0.0)
        assertEquals("calc(1em + 16px)", (out.properties[3].data as JsonObject)["expr"]!!.jsonPrimitive.content)
    }

    // ── Text ──

    @Test fun onlyLengthsAreRewritten() {
        fun text(s: String) = LengthText.inPixels(s, LengthText.Bases(20.0))
        assertEquals("[top-2em] 40px [mid] 24px", text("[top-2em] 2em [mid] 1.5rem"))
        assertEquals("""url(a/2em.png) "1em" 'calc(1em)' #1e3em 10px -200px""", text("""url(a/2em.png) "1em" 'calc(1em)' #1e3em .5em -1e1em"""))
        assertEquals("calc(100% - 60px)", text("calc(100% - 3em)"))
        assertEquals("calc(100% - 22px * 2)", text("calc(100% - calc(1em + 2px) * 2)"))
        assertEquals("max(20px, var(--w, 40px))", text("max(1em, var(--w, 2em))"))
        assertEquals("inset(3px round 30px)", text("inset(0.15em round min(2em, 30px))"))
    }

    /** `right 10px` is what the converter writes for `calc(100% - 10px)` (css-backgrounds-3 §2.6). */
    @Test fun aPlaceFromTheFarEdge() {
        fun place(type: String, expr: String) = plain(ComputedLengths.resolved(box("div", twenty, p(type, """{"expr":"$expr"}"""))).properties.last().data)
        assertEquals(plain(json("""{"type":"edge-offset","edge":"RIGHT","offset":{"px":10}}""")), place("BackgroundPositionX", "calc(100% - 0.5em)"))
        assertEquals(plain(json("""{"type":"edge-offset","edge":"BOTTOM","offset":{"px":-10}}""")), place("BackgroundPositionY", "calc(100% + 0.5em)"))
        assertEquals(plain(json("""{"expr":"calc(50% - 10px)"}""")), place("BackgroundPositionX", "calc(50% - 0.5em)"))
    }

    /** A part of the box beside pixels stays for the reader that knows the box; var() is not known yet. */
    @Test fun aTransformWithAShare() {
        fun made(expr: String) = plain(ComputedLengths.resolved(box("div", twenty, p("Transform", """{"type":"expression","expr":"$expr"}"""))).properties.last().data)
        assertEquals(plain(json("""{"type":"functions","list":[{"fn":"translate","x":{"expr":"calc(50% + 20px)"},"y":{"px":10}}]}""")),
            made("translate(calc(50% + 1em), 0.5em)"))
        assertEquals(plain(json("""{"type":"functions","list":[{"fn":"translateY","y":{"expr":"calc(50% - 8px)"}}]}""")), made("translateY(calc(50% - 8px))"))
        assertEquals(plain(json("""{"type":"functions","list":[{"fn":"translateX","x":{"expr":"min(50%, 40px)"}}]}""")), made("translateX(min(50%, 2em))"))
        val kept = "translateX(calc(50% + var(--a)))"
        assertEquals(plain(json("""{"type":"expression","expr":"$kept"}""")), made(kept))
    }

    /** css-text-4 section 8.1: a percentage of these is one of the font size. */
    @Test fun aPercentageOfTheFont() {
        fun made(type: String, wire: String) =
            (ComputedLengths.resolved(box("div", twenty, p(type, wire))).properties.last().data as kotlinx.serialization.json.JsonObject)["px"]?.toString()?.toDouble()
        assertEquals(10.0, made("WordSpacing", """{"px":0,"original":{"type":"length","original":{"v":50,"u":"PERCENT"}}}""")!!, 0.0)
        assertEquals(2.0, made("LetterSpacing", """{"px":0,"original":{"type":"length","expr":"calc(5% + 1px)"}}""")!!, 0.0)
        assertEquals(6.0, made("TextUnderlineOffset", """{"type":"length","expr":"calc(10% + 4px)"}""")!!, 0.0)
        assertEquals(null, made("PaddingLeft", """{"expr":"calc(10% + 4px)"}"""))
    }

    @Test fun mathOfLengths() {
        fun value(s: String) = LengthText.pixels(s, LengthText.Bases(20.0))
        assertEquals(23.5, value("calc(1em + 2px * 3 - 10px / 4)")!!, 0.0)
        assertEquals(66.0, value("calc((1em + 2px) * 3)")!!, 0.0)
        assertEquals(30.0, value("clamp(1rem, 2 * 1em, min(3em, 30px))")!!, 0.0)
        assertEquals(25.0, value("round(up, 1.1em, 5px)")!!, 0.0)
        assertEquals(1.0, value("mod(-1em, 7px)")!!, 0.0)
        assertEquals(10.0, value("max(-.5em, 1e1px)")!!, 0.0)
        // A length and a number, a product of lengths, a share of nothing, a page nobody measured.
        for (refused in listOf("calc(1em + 2)", "calc(1em * 2px)", "calc(1em / 0)", "calc(1em + 1%)", "min(1em, 1vw)", "calc(2 * 3)", "calc(1em)x", "1em"))
            assertNull(refused, value(refused))
    }

    // ── What is not the base style ──

    @Test fun statesGeneratedBoxesAndCustomProperties() {
        val margin = p("MarginTop", """{"original":{"v":2,"u":"EM"}}""")
        val pseudos = json("""{"before":{"_text":"1em","properties":{"content":"\"1em\"","font-size":"0.5em","margin-right":"2em","width":"calc(1em + 1px)"}}}""").jsonObject
        val out = ComputedLengths.resolved(box("div", twenty).copy(variables = mapOf("--gap" to "1em"), pseudos = pseudos,
            selectors = listOf(IRSelector(":hover", listOf(margin)))))
        assertEquals(40.0, (out.selectors[0].properties[0].data as JsonObject)["px"]!!.jsonPrimitive.doubleOrNull!!, 0.0)
        val made = out.pseudos!!.getValue("before").jsonObject.getValue("properties").jsonObject.mapValues { it.value.jsonPrimitive.content }
        assertEquals("20px", made["margin-right"])
        assertEquals("11px", made["width"])
        assertEquals("0.5em", made["font-size"])
        assertEquals("\"1em\"", made["content"])
        // Its em is the size of whoever uses it.
        assertEquals(mapOf("--gap" to "1em"), out.variables)
        // A state that changes the size counts from its own.
        val grown = ComputedLengths.resolved(box("div", twenty).copy(selectors = listOf(IRSelector(":hover", listOf(twenty, margin)))))
        assertEquals(40.0, (grown.selectors[0].properties[1].data as JsonObject)["px"]!!.jsonPrimitive.doubleOrNull!!, 0.0)
    }
}

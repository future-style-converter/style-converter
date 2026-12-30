package com.styleconverter.runtime.core.renderer

// Wave 61 — what the pass over all lengths must leave alone, and the sizes that count from
// somewhere else: states, generated boxes. Twin: RelativeLengthsEdgeTests.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRMedia
import com.styleconverter.runtime.core.expressions.TypedCalc
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RelativeLengthsEdgeTest {

    private fun json(text: String) = Json.parseToJsonElement(text)
    private fun p(type: String, data: String) = IRProperty(type, json(data))
    private fun box(vararg own: IRProperty, media: List<IRMedia> = emptyList(), pseudos: JsonObject? = null, children: List<IRComponent>? = null) =
        IRComponent(id = "a", name = "a", properties = own.toList(), media = media, pseudos = pseudos, children = children)
    private val twenty = p("FontSize", """{"px":20}""")

    private fun after(type: String, data: String): JsonElement? = ComputedLengths.resolved(box(twenty, p(type, data))).properties.last().data

    private fun numbers(value: JsonElement?): JsonElement? = when (value) {
        is JsonPrimitive -> if (value.isString) value else value.doubleOrNull?.let { JsonPrimitive(it) } ?: value
        is JsonObject -> JsonObject(value.mapValues { numbers(it.value)!! })
        else -> value
    }

    @Test fun aLengthWithoutAnEndIsTheLongest() {
        val bases = LengthText.Bases(20.0)
        assertEquals("calc(100% - 8190px) 40px", LengthText.inPixels("calc(100% - 1e400em) 2em", bases))
        assertEquals(-8190.0, LengthText.pixels("calc(-1e400em)", bases))
        assertEquals(80.0, LengthText.pixels("min(1e400em, 80px)", bases))
        // One that is no number is 0; an endless number or angle has no use.
        assertEquals(0.0, LengthText.pixels("calc(1e400px - 1e400px)", bases))
        assertNull(LengthText.pixels("calc(1e400)", bases))
        // The same by name, and the two numbers with one (css-values-4 §10.7).
        for ((text, wanted) in listOf("calc(NaN * 1px)" to 0.0, "calc(nan * 1em)" to 0.0, "calc(infinity * 1px)" to 8190.0, "calc(-infinity * 1em)" to -8190.0,
            "min(infinity * 1px, 80px)" to 80.0)) assertEquals(text, wanted, LengthText.pixels(text, bases))
        assertEquals(31.416, LengthText.pixels("calc(pi * 10px)", bases)!!, 0.001)
        assertEquals(27.183, LengthText.pixels("calc(10px * e)", bases)!!, 0.001)
        assertNull(LengthText.pixels("calc(pie * 1px)", bases))
        assertNull(TypedCalc.result("calc(1e400deg)"))
        assertEquals(8190.0, bases.pixels(1e308, "rem"))
        for ((type, data, wanted) in listOf(Triple("Width", """{"expr":"calc(100% - 1e400em)"}""", """{"expr":"calc(100% - 8190px)"}"""),
            Triple("Height", """{"original":{"v":1e308,"u":"EM"}}""", """{"px":8190}""")))
            assertEquals(type, numbers(json(wanted)), numbers(after(type, data)))
    }

    @Test fun addressesAndShownWordsAreNotLengths() {
        for ((type, data) in listOf(
            "BackgroundImage" to """["img/2em.png","a 2em.png"]""", "MaskImage" to """["2em.svg#a"]""",
            "BackgroundImage" to """[{"type":"cross-fade","args":[{"weight":30,"image":"2em.png"},{"image":"a 3em.png"}]},{"type":"image","srcs":["2em.png"]}]""", "ClipPath" to "\"2em.svg#a\"",
            "MarkerStart" to "\"2em.svg#a\"", "MaskBorderSource" to "\"a 2em.png\"",
            "TextOverflow" to """{"type":"app.TextOverflowValue.CustomString","value":"2em"}""",
            "TextEmphasis" to """{"style":{"type":"custom","character":"2em"},"color":{"original":"currentColor"}}""",
            "FontLanguageOverride" to """{"type":"language-tag","tag":"2em"}""",
            "GridTemplateAreas" to """{"type":"areas","rows":[["a","2em"]]}""")) assertEquals(type, json(data), after(type, data))
        // Beside an address the lengths are lengths.
        assertEquals("""["2em.png",{"type":"linear-gradient","stops":[{"positionLength":{"px":40.0}}]}]""",
            after("BackgroundImage", """["2em.png",{"type":"linear-gradient","stops":[{"positionLength":{"original":{"v":2,"u":"EM"}}}]}]""").toString())
    }

    /** `font-size: 0` of a generated box is known, and one below 0 is none. */
    @Test fun aGeneratedBoxOfSizeZero() {
        fun width(size: String): String? {
            val pseudos = json("""{"before":{"properties":{"font-size":"$size","width":"calc(1em + 2px)"}}}""") as JsonObject
            return ComputedLengths.resolved(box(twenty, pseudos = pseudos)).pseudos!!["before"]!!.jsonObject["properties"]!!.jsonObject["width"]!!.jsonPrimitive.content
        }
        assertEquals("2px", width("0"))
        assertEquals("22px", width("-1em"))
    }

    private fun px(property: IRProperty) = property.data!!.jsonObject["px"]?.jsonPrimitive?.doubleOrNull

    @Test fun aFontSizeIsNeverBelowZeroAndZeroIsKnown() {
        fun wide(size: String) = px(ComputedLengths.resolved(box(twenty,
            children = listOf(box(p("FontSize", size), p("Width", """{"original":{"v":3,"u":"EM"}}"""))))).children!!.single().properties.last())
        assertEquals(0.0, wide("""{"original":{"type":"expression","expr":"calc(1em - 50px)"}}"""))
        assertEquals(0.0, wide("""{"px":0,"original":{"type":"length","px":0}}"""))
    }

    /** Chrome: 13px for `monospace` alone, 16px as soon as a second family stands behind it. */
    @Test fun onlyMonospaceAloneHasTheSmallSize() {
        fun wide(family: String) = px(ComputedLengths.resolved(box(p("FontFamily", family), p("Width", """{"original":{"v":10,"u":"EM"}}"""))).properties.last())
        assertEquals(130.0, wide("""["monospace"]"""))
        assertEquals(160.0, wide("""["monospace","monospace"]"""))
        assertEquals(160.0, wide("""["ui-monospace"]"""))
    }

    @Test fun aBlockWithAFontSizeCountsFromIt() {
        val small = IRMedia("(max-width: 100px)", listOf(p("FontSize", """{"px":14}"""), p("Width", """{"expr":"calc(1em + 2px)"}""")))
        val out = ComputedLengths.resolved(box(twenty, p("PaddingLeft", """{"original":{"v":1,"u":"EM"}}"""), p("MarginTop", """{"original":{"v":1,"u":"REM"}}"""),
            media = listOf(small), children = listOf(box(p("Height", """{"original":{"v":2,"u":"EM"}}""")))))
        assertEquals(20.0, px(out.properties[1]))
        assertEquals(40.0, px(out.children!!.single().properties.single()))
        // The padding of the base style is one em of the block's size while it holds; the margin does not change.
        val block = out.media.single().properties
        assertEquals(listOf("PaddingLeft", "FontSize", "Width"), block.map { it.type })
        assertEquals(listOf(14.0, 14.0, 16.0), block.map(::px))
        // Nothing is left for a second pass.
        assertEquals(block, ComputedLengths.resolved(out).media.single().properties)
    }

    @Test fun aGeneratedBoxCountsFromTheSizeInFont() {
        fun padding(declared: String) = ComputedLengths.resolved(box(twenty, pseudos = json("""{"after":{"properties":{$declared,"padding-left":"1em"}}}""").jsonObject))
            .pseudos!!["after"]!!.jsonObject["properties"]!!.jsonObject["padding-left"]!!.jsonPrimitive.content
        assertEquals("40px", padding("\"font\":\"italic 700 2em/1.5 serif\""))
        assertEquals("10px", padding("\"font\":\"calc(1em / 2)/2 serif\""))
        assertEquals("1em", padding("\"font\":\"caption\""))
        assertEquals("24px", padding("\"font-size\":\"x-large\""))
    }

    @Test fun aShadowWithAModernColour() {
        fun ink(color: String) = (after("BoxShadow", "\"0 calc(1em + 2px) 4px $color\"") as? kotlinx.serialization.json.JsonArray)?.jsonArray?.get(0)?.jsonObject?.get("c")?.jsonObject
        // The numbers are the converter's for the same shadow in px.
        for ((text, want) in listOf("oklch(0.5 0.1 120)" to listOf(0.36122, 0.420356, 0.128559, 1.0), "oklab(50% 0.1 -0.1 / 50%)" to listOf(0.505008, 0.272475, 0.602129, 0.5),
            "lab(50 20 30)" to listOf(0.630067, 0.412549, 0.268933, 1.0), "lch(50% 40 0.5turn)" to listOf(0.0, 0.534818, 0.460831, 1.0),
            "hwb(120 10% 20%)" to listOf(0.1, 0.8, 0.1, 1.0), "hsl(0.5turn 50% 50%)" to listOf(0.25, 0.75, 0.75, 1.0))) {
            val srgb = ink(text)?.get("srgb")?.jsonObject
            listOf("r", "g", "b", "a").zip(want).forEach { (key, v) ->
                assertEquals("$text $key", v, srgb?.get(key)?.jsonPrimitive?.doubleOrNull ?: if (key == "a") 1.0 else -1.0, 1e-4)
            }
        }
        assertEquals(numbers(json("""{"original":{"type":"color-mix","colorSpace":"srgb","color1":"red","percent1":30.0,"color2":"blue"}}""")),
            numbers(ink("color-mix(in srgb, red 30%, blue)")))
    }
}

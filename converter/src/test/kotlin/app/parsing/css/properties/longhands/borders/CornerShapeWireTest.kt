package app.parsing.css.properties.longhands.borders

// Wire pins for css-borders-4 `corner-shape`. Before wave 58 it was one keyword for the whole box:
// the longhands, the two-to-four-value form and `superellipse()` were dropped before a parser saw
// them, so filter-effects/backdrop-filter-corner-shape-change (four computed longhands) stayed round.

import app.irmodels.IRWireV2
import app.parsing.IRFlattener
import app.parsing.css.cssParsing
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class CornerShapeWireTest {

    /** The REAL pipeline on a set of components: name → its declarations. */
    private fun document(components: Map<String, String>): JsonObject {
        val body = components.entries.joinToString(",") { (name, css) -> """"$name":{"properties":{$css}}""" }
        return IRWireV2.encodeDocument(IRFlattener.flatten(cssParsing(Json.parseToJsonElement("""{"components":{$body}}""").jsonObject)))
    }

    /** Property type → data, as text, for one component. */
    private fun emit(css: String): Map<String, String> =
        document(mapOf("C" to css))["components"]!!.jsonArray[0].jsonObject["properties"]!!.jsonArray.associate { p ->
            p.jsonObject["type"]!!.jsonPrimitive.content to p.jsonObject["data"].toString()
        }

    /** The four physical corners in `border-radius` order, for one `corner-shape` value. */
    private fun corners(value: String): List<String?> = emit(""""corner-shape":"$value"""").let { w ->
        listOf("TopLeft", "TopRight", "BottomRight", "BottomLeft").map { w["Corner${it}Shape"]?.trim('"') }
    }

    /** What the extractor writes for the two boxes of backdrop-filter-corner-shape-change: computed longhands. */
    private val scoopBox = listOf("top-left", "top-right", "bottom-right", "bottom-left").joinToString(",") {
        """"border-$it-radius":"150px","corner-$it-shape":"superellipse(-1)""""
    }

    @Test
    fun `the computed longhands of backdrop-filter-corner-shape-change arrive`() {
        val wire = emit(scoopBox)
        for (corner in listOf("TopLeft", "TopRight", "BottomRight", "BottomLeft")) {
            assertEquals("\"SCOOP\"", wire["Corner${corner}Shape"], corner)
        }
    }

    @Test
    fun `corner-shape takes one to four values in the order of border-radius`() {
        assertEquals(listOf("SCOOP", "SCOOP", "SCOOP", "SCOOP"), corners("scoop"))
        assertEquals(listOf("ROUND", "SCOOP", "ROUND", "SCOOP"), corners("round scoop"))
        assertEquals(listOf("BEVEL", "NOTCH", "SQUARE", "NOTCH"), corners("bevel notch square"))
        assertEquals(listOf("BEVEL", "NOTCH", "SQUARE", "SQUIRCLE"), corners("Bevel  notch square squircle"))
    }

    @Test
    fun `superellipse is a number, or the keyword that means it`() {
        // The two spellings compute to one value; Chromium reads every keyword back as its superellipse.
        for ((css, wire) in listOf(
            "superellipse(1)" to "ROUND", "superellipse( 0)" to "BEVEL", "superellipse(-0)" to "BEVEL",
            "superellipse( -1)" to "SCOOP", "superellipse(2 )" to "SQUIRCLE",
            "superellipse(infinity)" to "SQUARE", "superellipse(-infinity)" to "NOTCH",
            "superellipse(calc(0.5 * 4))" to "SQUIRCLE",
            "superellipse(.5)" to "0.5", "superellipse(-1.5)" to "-1.5", "superellipse(7)" to "7.0",
        )) assertEquals(wire, corners(css)[0], css)
    }

    @Test
    fun `one bad value drops the whole declaration`() {
        // corner-shape-invalid.html, and `angle`, which only an early draft had.
        for (bad in listOf("angle", "scoop angle", "round 5px", "round round round round round",
            "superellipse", "superellipse()", "superellipse(1px)", "superellipse(0x1)", "superellipse(1 2)")) {
            assertEquals(listOf(null, null, null, null), corners(bad), bad)
        }
    }

    @Test
    fun `each side shorthand sets its two corners`() {
        for ((side, first, second) in listOf(
            Triple("top", "TopLeft", "TopRight"), Triple("right", "TopRight", "BottomRight"),
            Triple("bottom", "BottomLeft", "BottomRight"), Triple("left", "TopLeft", "BottomLeft"),
            Triple("block-start", "StartStart", "StartEnd"), Triple("block-end", "EndStart", "EndEnd"),
            Triple("inline-start", "StartStart", "EndStart"), Triple("inline-end", "StartEnd", "EndEnd"),
        )) assertEquals(
            mapOf("Corner${first}Shape" to "\"SCOOP\"", "Corner${second}Shape" to "\"BEVEL\""),
            emit(""""corner-$side-shape":"scoop bevel""""), side)
    }

    @Test
    fun `a flow-relative corner and its physical twin are one property and the later one wins`() {
        assertEquals(mapOf("CornerStartStartShape" to "\"NOTCH\""),
            emit(""""corner-top-left-shape":"scoop","corner-start-start-shape":"notch""""))
        assertEquals(mapOf("CornerTopRightShape" to "\"SCOOP\""),
            emit(""""corner-start-end-shape":"notch","corner-top-right-shape":"scoop""""))
    }

    @Test
    fun `the golden is what the converter writes`() {
        // The three runtimes read schema/conformance/fixtures/v2/corner-shapes.json in their own suites.
        var root = File(System.getProperty("user.dir"))
        while (!File(root, "schema/ir-v2.schema.json").exists()) root = root.parentFile ?: error("repo root not found")
        val golden = File(root, "schema/conformance/fixtures/v2/corner-shapes.json")
        val size = """"width":"300px","height":"200px""""
        val document = document(linkedMapOf(
            "Scoop" to """"width":"300px","height":"300px",$scoopBox""",
            "Mixed" to """$size,"border-radius":"40px","corner-shape":"notch superellipse(-1.5) square bevel"""",
            "Logical" to """$size,"border-radius":"40px","corner-start-start-shape":"squircle","corner-end-end-shape":"superellipse(0.5)"""",
        ))
        assertEquals(Json.parseToJsonElement(golden.readText()), document)
    }
}

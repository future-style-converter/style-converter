package app.parsing.css.properties.longhands.columns

// Wire pins for css-multicol-2 `column-height` / `column-wrap`. Before wave 57 the validator did
// not know either name, so every declaration below was dropped before a parser saw it and
// css-multicol/column-height-001 to -013 reached the runtimes without their rows of columns.

import app.irmodels.IRWireV2
import app.parsing.IRFlattener
import app.parsing.css.cssParsing
import app.parsing.css.properties.shorthands.ColumnsExpander
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ColumnRowsWireTest {

    /** The REAL pipeline on one component: its wire document. */
    private fun document(name: String, css: String): JsonObject {
        val input = """{"components":{"$name":{"properties":{$css}}}}"""
        return IRWireV2.encodeDocument(IRFlattener.flatten(cssParsing(Json.parseToJsonElement(input).jsonObject)))
    }

    /** Property type → data, as text, for one component. */
    private fun emit(css: String): Map<String, String> =
        document("C", css)["components"]!!.jsonArray[0].jsonObject["properties"]!!.jsonArray.associate { p ->
            p.jsonObject["type"]!!.jsonPrimitive.content to p.jsonObject["data"].toString()
        }

    /** The declarations of the column box in css-multicol/column-height-005, as the extractor writes them. */
    private val columnHeight005 =
        """"columns":"2","column-fill":"auto","column-height":"100px","column-wrap":"nowrap",""" +
            """"width":"50px","height":"400px","gap":"20px 0""""

    @Test
    fun `column-height-005 keeps its column height and its single row`() {
        val wire = emit(columnHeight005)
        // The bare length object, like column-width (no `type` tag).
        assertEquals("""{"px":100.0}""", wire["ColumnHeight"])
        assertEquals("\"NOWRAP\"", wire["ColumnWrap"])
    }

    @Test
    fun `column-height reads auto and lengths in the shape of column-width`() {
        for (value in listOf("auto", "AUTO", "0", "45px", "1.5em", "2in")) {
            val wire = emit(""""column-height":"$value","column-width":"$value"""")
            // The runtimes decode both with the same helper.
            assertEquals(wire["ColumnWidth"], wire["ColumnHeight"], value)
        }
    }

    @Test
    fun `values Chrome rejects never become a column height`() {
        for (value in listOf("50%", "-1px", "-2em", "none", "max-content", "1fr")) {
            assertNull(ColumnHeightPropertyParser.parse(value), value)
        }
        // …and minus zero is zero.
        assertEquals("column-height", ColumnHeightPropertyParser.parse("-0px")?.propertyName)
    }

    @Test
    fun `column-wrap reads its three keywords and nothing else`() {
        for ((css, wire) in listOf("auto" to "AUTO", "nowrap" to "NOWRAP", "Wrap" to "WRAP")) {
            assertEquals("\"$wire\"", emit(""""column-wrap":"$css"""")["ColumnWrap"], css)
        }
        assertNull(ColumnWrapPropertyParser.parse("balance"))
    }

    @Test
    fun `the columns shorthand takes a height after the slash`() {
        assertEquals(mapOf("column-count" to "2", "column-height" to "10px"), ColumnsExpander.expand("2 / 10px"))
        assertEquals(
            mapOf("column-width" to "100px", "column-count" to "2", "column-height" to "3em"),
            ColumnsExpander.expand("100px 2/3em"))
        assertEquals(
            mapOf("column-width" to "auto", "column-count" to "auto", "column-height" to "10px"),
            ColumnsExpander.expand("auto / 10px"))
        // Without a slash nothing changes on the wire.
        assertEquals(mapOf("column-count" to "2"), ColumnsExpander.expand("2"))
        // Invalid in Chrome 155, so nothing is set.
        for (bad in listOf("/ 10px", "2 /", "2 / 1px / 1px")) assertEquals(emptyMap(), ColumnsExpander.expand(bad), bad)
    }

    @Test
    fun `a slash inside a function divides and does not start the height`() {
        // calc() is no width this expander reads, so nothing is set, as before the height was known;
        // cut at that slash it became `column-height: 2)`.
        assertEquals(emptyMap(), ColumnsExpander.expand("calc(100px/2)"))
        // The separator is still found beside such a division.
        assertEquals(
            mapOf("column-count" to "2", "column-height" to "calc(100px/2)"),
            ColumnsExpander.expand("2/calc(100px/2)"))
    }

    @Test
    fun `the golden is what the converter writes`() {
        // The three runtimes decode schema/conformance/fixtures/v2/column-rows.json in their own suites.
        var root = File(System.getProperty("user.dir"))
        while (!File(root, "schema/ir-v2.schema.json").exists()) root = root.parentFile ?: error("repo root not found")
        val golden = File(root, "schema/conformance/fixtures/v2/column-rows.json")
        assertEquals(Json.parseToJsonElement(golden.readText()), document("ColumnRows", columnHeight005))
    }
}

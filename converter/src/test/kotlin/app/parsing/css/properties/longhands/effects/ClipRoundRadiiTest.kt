package app.parsing.css.properties.longhands.effects

// Wave 56 (L9 U4) — multi-value `round` tails of inset() / rect() / xywh().
// The first value is WPT css-masking/clip-path/clip-path-inset-round-rendering
// verbatim; it used to reach the wire with no radius at all.

import app.irmodels.properties.effects.ClipPathProperty
import app.irmodels.properties.effects.ClipPathShapeSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class ClipRoundRadiiTest {

    private fun shape(css: String): ClipPathProperty.Shape =
        (ClipPathPropertyParser.parse(css)!!.value as ClipPathProperty.ClipPath.BasicShape).shape

    private fun wire(css: String): JsonObject =
        Json.encodeToJsonElement(ClipPathShapeSerializer, shape(css)).jsonObject

    /** The `h` or `v` list of `roundCorners` as compact text, null when absent. */
    private fun axis(css: String, key: String): String? =
        (wire(css)["roundCorners"]?.jsonObject?.get(key) as? JsonArray)?.joinToString(" ")

    private fun px(vararg v: Int) = v.joinToString(" ") { """{"px":$it.0}""" }

    @Test
    fun `the corpus value keeps its four percent radii`() {
        val css = "inset(11.2923% round 50% 50% 0 0)"
        val half = """{"original":{"v":50.0,"u":"PERCENT"}}"""
        assertEquals("$half $half ${px(0, 0)}", axis(css, "h"))
        // No slash: no `v`, and never the one-value field beside it.
        assertNull(axis(css, "v"))
        assertFalse("round" in wire(css))
        // The wire reads back to the same model.
        val back = Json.decodeFromJsonElement(ClipPathShapeSerializer, wire(css))
        assertEquals(shape(css), back)
    }

    @Test
    fun `values expand by the border-radius rule and slash splits the axes`() {
        assertEquals(px(1, 2, 1, 2), axis("inset(0 round 1px 2px)", "h"))
        assertEquals(px(1, 2, 3, 2), axis("inset(0 round 1px 2px 3px)", "h"))
        assertEquals(px(10, 20, 10, 20), axis("rect(0 9px 9px 0 round 10px 20px / 5px 6px)", "h"))
        assertEquals(px(5, 6, 5, 6), axis("rect(0 9px 9px 0 round 10px 20px / 5px 6px)", "v"))
        // One value per axis is still a two-axis radius.
        assertEquals(px(5, 5, 5, 5), axis("xywh(0 0 9px 9px round 10px/5px)", "v"))
    }

    @Test
    fun `one value keeps its old bytes and nonsense keeps no radius`() {
        assertEquals("""{"type":"inset","t":{"px":0.0},"r":{"px":0.0},"b":{"px":0.0},"l":{"px":0.0},"round":{"px":8.0}}""",
            wire("inset(0 round 8px)").toString())
        for (bad in listOf("1px 2px 3px 4px 5px", "1px banana", "1px / 2px / 3px")) {
            assertFalse("roundCorners" in wire("inset(0 round $bad)"), bad)
        }
    }
}

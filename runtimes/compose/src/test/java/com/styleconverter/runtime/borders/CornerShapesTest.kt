package com.styleconverter.runtime.borders

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.styleconverter.runtime.borders.radius.BorderRadiusApplier
import com.styleconverter.runtime.borders.radius.BorderRadiusConfig
import com.styleconverter.runtime.borders.radius.BorderRadiusExtractor
import com.styleconverter.runtime.borders.radius.CornerShapeCurve
import com.styleconverter.runtime.borders.radius.CornerShapeOutline
import com.styleconverter.runtime.borders.radius.CornerShapedBox
import com.styleconverter.runtime.borders.radius.CornerShapes
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * css-borders-4 corner shapes on the wire golden the three runtimes share. Its `Scoop` box carries
 * the declarations of WPT filter-effects/backdrop-filter-corner-shape-change after its script ran.
 * Twin: CornerShapesTests.swift.
 */
class CornerShapesTest {

    private val golden = run {
        var root = File(System.getProperty("user.dir")!!)
        while (!File(root, "schema/ir-v2.schema.json").exists()) root = root.parentFile ?: error("repo root not found")
        Json.parseToJsonElement(File(root, "schema/conformance/fixtures/v2/corner-shapes.json").readText())
            .jsonObject["components"]!!.jsonArray.associate { c ->
                c.jsonObject["name"]!!.jsonPrimitive.content to c.jsonObject["properties"]!!.jsonArray.map {
                    it.jsonObject["type"]!!.jsonPrimitive.content to it.jsonObject["data"]
                }
            }
    }

    private fun config(name: String): BorderRadiusConfig =
        BorderRadiusExtractor.extractRadiusConfig(golden.getValue(name))

    private fun outline(name: String, size: Size, inset: Float = 0f): List<Offset> {
        val c = config(name)
        val radii = listOf(c.topStart, c.topEnd, c.bottomEnd, c.bottomStart).map { CornerRadius(it.first.value, it.second.value) }
        return CornerShapeOutline.points(size, radii, with(c.shapes) { listOf(topStart, topEnd, bottomEnd, bottomStart) }, inset)
    }

    /** Even-odd point membership. */
    private fun List<Offset>.has(x: Float, y: Float): Boolean = indices.count { i ->
        val a = this[i]
        val b = this[(i + 1) % size]
        (a.y > y) != (b.y > y) && x < a.x + (b.x - a.x) * (y - a.y) / (b.y - a.y)
    } % 2 == 1

    @Test
    fun `every corner of the golden keeps its own shape`() {
        assertEquals(CornerShapes(-1f, -1f, -1f, -1f), config("Scoop").shapes)
        assertEquals(CornerShapes(Float.NEGATIVE_INFINITY, -1.5f, Float.POSITIVE_INFINITY, 0f), config("Mixed").shapes)
        assertEquals(CornerShapes(2f, 1f, 0.5f, 1f), config("Logical").shapes)
    }

    @Test
    fun `a shaped box paints and clips with its own outline, a round one as before`() {
        assertTrue(BorderRadiusApplier.shapeFor(config("Scoop")) is CornerShapedBox)
        val round = BorderRadiusExtractor.extractRadiusConfig(golden.getValue("Scoop").filterNot { it.first.startsWith("Corner") })
        assertFalse(BorderRadiusApplier.shapeFor(round) is CornerShapedBox)
        // Without a radius there is no corner to bend (css-borders-4 "corner-shape").
        val square = BorderRadiusExtractor.extractRadiusConfig(golden.getValue("Scoop").filterNot { it.first.endsWith("Radius") })
        assertFalse(square.isShaped)
    }

    @Test
    fun `the 300 px box with four 150 px scoops is a four-point star`() {
        val star = outline("Scoop", Size(300f, 300f))
        assertTrue(star.has(150f, 150f) && star.has(150f, 5f) && star.has(5f, 150f))
        // 45 degrees into the first corner: the cut ends 150 px from the box corner.
        assertFalse(star.has(105f, 105f))
        assertTrue(star.has(107f, 107f))
    }

    @Test
    fun `notch, square and bevel corners cut what they should`() {
        val box = outline("Mixed", Size(300f, 200f))
        assertFalse("notch", box.has(39f, 39f))
        assertTrue("notch", box.has(41f, 5f) && box.has(5f, 41f))
        assertTrue("square", box.has(299f, 199f))
        assertFalse("bevel", box.has(19f, 181f))
        assertTrue("bevel", box.has(21f, 179f))
        // The inner edge of a 10 px border follows the notch at 10 px.
        val inner = outline("Mixed", Size(300f, 200f), inset = 10f)
        assertFalse(inner.has(49f, 49f))
        assertTrue(inner.has(51f, 51f))
    }

    @Test
    fun `one corner runs through the points of the Chrome-checked reference`() {
        fun check(a: Double, b: Double, inset: Double, k: Double, count: Int, vararg expected: Pair<Double, Double>) {
            val line = CornerShapeCurve(a, b, inset, inset, k).points()
            assertEquals(count, line.size)
            listOf(0, count / 4, count / 2, count - 1).forEachIndexed { i, at ->
                assertEquals(expected[i].first, line[at].first, 0.002)
                assertEquals(expected[i].second, line[at].second, 0.002)
            }
        }
        check(150.0, 150.0, 0.0, -1.0, 51, 150.0 to 0.0, 140.386 to 52.838, 106.066 to 106.066, 0.0 to 150.0)
        check(20.0, 40.0, 10.0, 2.0, 51, 20.0 to 10.0, 14.065 to 10.977, 11.591 to 14.773, 10.0 to 40.0)
        check(40.0, 40.0, -10.0, 0.5, 51, 38.552 to -10.0, 27.451 to -5.658, 8.812 to 8.812, -10.0 to 38.552)
        check(40.0, 40.0, 12.0, -0.5, 37, 48.102 to 12.0, 41.947 to 22.2, 32.869 to 32.869, 12.0 to 48.102)
    }

    @Test
    fun `two scoops that fill a side meet in a point inside the border`() {
        // Four 50% scoops with a 10 px border: neighbouring inner curves cross before the inner edge.
        val inner = outline("Scoop", Size(300f, 300f), inset = 10f)
        assertTrue(inner.has(150f, 150f))
        assertFalse(inner.has(150f, 12f))
        assertEquals("no loop: the topmost point is on the axis", 150f, inner.minByOrNull { it.y }!!.x, 0.5f)
    }

    /** The outline of a [size] box with these radii (top left, top right, bottom right, bottom left), all of shape [k]. */
    private fun shaped(size: Size, k: Float, inset: Float, vararg radii: Float) =
        CornerShapeOutline.points(size, radii.map { CornerRadius(it, it) }, List(4) { k }, inset)

    @Test
    fun `one scooped corner beside square ones is drawn, not a crash`() {
        // border-top-left-radius: 20px; corner-shape: scoop. maxOf threw on the pair without a radius.
        val one = shaped(Size(120f, 80f), -1f, 0f, 20f, 0f, 0f, 0f)
        assertFalse(one.has(13f, 13f))
        assertTrue(one.has(15f, 15f) && one.has(119f, 1f) && one.has(1f, 79f))
        // border-radius: 40px 0; corner-shape: notch.
        val two = shaped(Size(120f, 80f), Float.NEGATIVE_INFINITY, 0f, 40f, 0f, 40f, 0f)
        assertFalse(two.has(39f, 39f) || two.has(81f, 41f))
        assertTrue(two.has(41f, 41f) && two.has(119f, 1f))
    }

    @Test
    fun `the spread around a box without a height or width has an outline`() {
        // height: 0; border-radius: 20px; corner-shape: bevel; box-shadow: 0 0 0 10px. It was 0 / 0.
        val flat = shaped(Size(200f, 0f), 0f, -10f, 20f, 20f, 20f, 20f)
        assertTrue(flat.isNotEmpty() && flat.all { it.x.isFinite() && it.y.isFinite() })
        assertTrue(flat.has(-9f, -9f) && flat.has(209f, 9f))
        val thin = shaped(Size(0f, 200f), 0f, -10f, 20f, 20f, 20f, 20f)
        assertTrue(thin.has(-9f, -9f) && thin.has(9f, 209f))
    }

    @Test
    fun `an unknown shape leaves its corner round`() {
        val radius: Pair<String, JsonElement?> = golden.getValue("Scoop").first { it.first == "BorderTopLeftRadius" }
        val shapes = listOf("CornerTopLeftShape" to JsonPrimitive("ANGLE"), "CornerTopRightShape" to JsonPrimitive("BEVEL"))
        assertEquals(CornerShapes(topEnd = 0f), BorderRadiusExtractor.extractRadiusConfig(shapes + radius).shapes)
    }
}

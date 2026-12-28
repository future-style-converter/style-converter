package com.styleconverter.runtime.layout

// Wave 60 (floats, S3) — the calculator against numbers measured in Chrome.
// fixtures/float-flow/vectors.json is the shared test data of both phones. The text of a
// vector goes through the lines this runtime really draws (BoxLine.place with a band).

import com.styleconverter.runtime.CorpusRun
import kotlinx.serialization.json.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.io.File

class FloatFlowVectorsTest {

    /** The file has two decimals and lengths are cut to 1/64 px, so a length can fall one unit lower. */
    private val tolerance = 0.01 + 1.0 / 64

    private fun vectors(kind: String): List<JsonObject> =
        Json.parseToJsonElement(File(CorpusRun.repoRoot, "fixtures/float-flow/vectors.json").readText())
            .jsonObject["vectors"]!!.jsonArray.map { it.jsonObject }.filter { it.word("kind") == kind }

    private fun JsonObject.word(key: String) = this[key]?.jsonPrimitive?.contentOrNull
    private fun JsonObject.num(key: String) = this[key]?.jsonPrimitive?.doubleOrNull
    private fun JsonObject.list(key: String) = this[key]?.jsonArray.orEmpty().map { it.jsonObject }
    private fun JsonObject.edges(key: String) = this[key]?.jsonArray?.map { it.jsonPrimitive.double }
        ?.let { FloatFlowEdges(it[0], it[1], it[2], it[3]) } ?: FloatFlowEdges()

    private data class Drawn(val text: String?, val x: Double, val y: Double)

    /** The lines of a face whose letters are all [advance] wide, or [count] lines of an unknown face. */
    private fun lines(text: String?, count: Int?, advance: Float, height: Double, band: FloatBand): Pair<List<Drawn>, Double> {
        val words = if (count != null) List(count) { "" } else text.orEmpty().split(' ').filter { it.isNotEmpty() }
        val boxes = words.mapIndexed { i, word ->
            val space = if (count == null && i < words.lastIndex) advance else 0f
            BoxLine.Box(word.length * advance + space, FloatBand.units(height).toFloat(), height.toFloat(), hang = space, breaks = count != null)
        }
        if (boxes.isEmpty()) return emptyList<Drawn>() to 0.0
        val placed = BoxLine.place(boxes, band, BoxLine.Strut(height.toFloat(), 0f, advance, 5f), anchor = 0f)
        var from = 0
        return placed.lines.map { line ->
            val out = Drawn(words.subList(from, line.end).joinToString(" "), placed.x[from].toDouble(), placed.y[from].toDouble())
            from = line.end
            out
        } to placed.height.toDouble()
    }

    /** The measured pieces, line by line. */
    private fun check(got: List<Drawn>, want: List<JsonObject>, line: Double, words: Boolean, dx: Double, dy: Double, name: String) {
        val lines = want.flatMap { piece ->
            val texts = piece["lines"]?.jsonArray?.map { it.jsonPrimitive.content }
                ?: List(piece.num("lineCount")?.toInt() ?: Math.round((piece.num("height") ?: line) / line).toInt()) { "" }
            texts.mapIndexed { i, text -> Drawn(text, piece.num("x")!!, piece.num("y")!! + i * FloatBand.units(line)) }
        }
        assertEquals("$name: lines", lines.size, got.size)
        got.zip(lines).forEach { (g, w) ->
            assertEquals("$name x", w.x, g.x + dx, tolerance)
            // Float sums of the lines above it.
            assertEquals("$name y", w.y, g.y + dy, tolerance + 0.01)
            if (words) assertEquals(name, w.text, g.text)
        }
    }

    @Test
    fun `lines stand where the browser puts them`() {
        for (vector in vectors("pieces")) {
            val name = vector.word("name")!!
            val input = vector["input"]!!.jsonObject
            val expected = vector["expected"]!!.jsonObject
            val seen = input["band"]!!.jsonObject
            val band = FloatBand(seen.num("width")!!, seen.list("rects").map {
                FloatBand.Rect(if (it.word("edge") == "left") FloatEdge.LEFT else FloatEdge.RIGHT, it.num("x0")!!, it.num("y0")!!, it.num("x1")!!, it.num("y1")!!)
            })
            val count = input.num("lineCount")?.toInt()
            val height = input.num("lineHeight")!!
            val (got, whole) = lines(input.word("text"), count, (input.num("advancePx") ?: 0.0).toFloat(), height, band)
            check(got, expected.list("pieces"), height, count == null, 0.0, 0.0, name)
            assertEquals("$name height", expected.num("height")!!, whole, tolerance + 0.01)
        }
    }

    private class Walked(val placed: MutableMap<String, FloatFlowWalk.Placed> = mutableMapOf(), val texts: MutableMap<String, List<Drawn>> = mutableMapOf())

    @Test
    fun `boxes stand where the browser puts them`() {
        for (vector in vectors("walk")) {
            val name = vector.word("name")!!
            val input = vector["input"]!!.jsonObject
            val expected = vector["expected"]!!.jsonObject
            val out = Walked()
            val result = walk(input, input.num("width")!!, null, 0.0, 0.0, out)
            val want = expected.list("placed")
            // The example pages give y from the top of the page's host, with blocks before the first item.
            val base = if (name.startsWith("example")) want[0].num("y")!! - out.placed[want[0].word("id")]!!.y else 0.0
            for (w in want) {
                val got = out.placed[w.word("id")]
                assertNotNull("$name ${w.word("id")}", got)
                val id = "$name ${w.word("id")}"
                assertEquals("$id x", w.num("x")!!, got!!.x, tolerance)
                assertEquals("$id y", w.num("y")!!, got.y + base, tolerance)
                assertEquals("$id width", w.num("width")!!, got.width, tolerance)
                assertEquals("$id height", w.num("height")!!, got.height, tolerance)
            }
            for (text in expected.list("texts")) {
                val id = text.word("id")!!
                val item = find(input.list("items"), id)!!
                check(out.texts[id].orEmpty(), text.list("pieces"), item.num("lineHeight") ?: 20.0, item["lineCount"] == null, 0.0, base, "$name $id")
            }
            expected.num("height")?.let { assertEquals("$name height", it, result.height, tolerance) }
        }
    }

    private fun find(items: List<JsonObject>, id: String): JsonObject? =
        items.firstNotNullOfOrNull { if (it.word("id") == id) it else find(it.list("children"), id) }

    /** One level of blocks; nested ones walk with the band they are given, as the layouts do. */
    private fun walk(level: JsonObject, width: Double, band: FloatBand?, left: Double, top: Double, out: Walked): FloatFlowWalk.Result {
        val raw = level.list("items").associateBy { it.word("id")!! }
        val items = raw.map { (id, r) ->
            val border = r.edges("border")
            val pad = r.edges("padding")
            FloatItem(id, when (r.word("type")) {
                "float" -> FloatItem.Kind.Float(if (r.word("edge") == "left") FloatEdge.LEFT else FloatEdge.RIGHT)
                "box" -> FloatItem.Kind.Box
                else -> FloatItem.Kind.Block
            }, r.edges("margins"), FloatFlowEdges(border.top + pad.top, border.right + pad.right, border.bottom + pad.bottom, border.left + pad.left),
                if (r["clear"] == null) FloatClear.NONE else FloatClear.BOTH, r.num("width"))
        }
        val plan = FloatFlowPlan("host", items, level["topIsOpen"]?.jsonPrimitive?.booleanOrNull == true, level.num("heldMarginBefore") ?: 0.0)
        val texts = mutableMapOf<String, List<Drawn>>()
        val result = FloatFlowWalk.walk(plan, band ?: FloatBand(width)) { item, offered, seen ->
            val r = raw[item.id]!!
            val outer = item.width ?: offered ?: 0.0
            val inner = outer - item.insets.across
            val height = r.num("height")
            val kids = r.list("children")
            if (height != null) FloatFlowWalk.Size(outer, height)
            else if (kids.isNotEmpty()) FloatFlowWalk.Size(outer, walk(JsonObject(mapOf("items" to r["children"]!!)), inner, seen, 0.0, 0.0, Walked()).height + item.insets.down)
            else {
                val own = if (item.kind == FloatItem.Kind.Block && seen != null) seen else FloatBand(inner)
                val (drawn, tall) = lines(r.word("text"), r.num("lineCount")?.toInt(), 10f, r.num("lineHeight") ?: 20.0, own)
                texts[item.id] = drawn
                FloatFlowWalk.Size(outer, tall + item.insets.down)
            }
        }
        for (p in result.placed) {
            val here = p.copy(x = p.x + left, y = p.y + top)
            out.placed[p.id] = here
            val insets = items.first { it.id == p.id }.insets
            val (x, y) = here.x + insets.left to here.y + insets.top
            texts[p.id]?.let { drawn -> out.texts[p.id] = drawn.map { it.copy(x = it.x + x, y = it.y + y) } }
            raw[p.id]!!["children"]?.let { walk(JsonObject(mapOf("items" to it)), p.width - insets.across, p.band, x, y, out) }
        }
        return result
    }
}

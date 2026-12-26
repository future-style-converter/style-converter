package com.styleconverter.runtime.columns

import com.styleconverter.runtime.columns.MulticolBoxFlow.Box
import com.styleconverter.runtime.columns.MulticolBoxFlow.Columns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * Wave 58 lane L4. Every row is a random page that Chrome 155 laid out; the
 * numbers are its `getClientRects()`. The same rows stand in
 * MulticolBoxFlowTests.swift.
 *
 * `width count gap height column-height rows|- row-gap fill | boxes | pieces of
 * each box, in tree order | container height`. A box is `(height [t|b|l|r]band
 * words children)`; a piece is `x,y,width,height`.
 */
class MulticolBoxFlowTest {

    private val chrome = """
        40 2 0 - 45 rows 5 balance | (10 t5 b5 l2 r3 whole) | 0,0,20,20 | 45
        20 1 0 - - - 0 auto | (20) (60 t15 b10) | 0,0,20,20; 0,20,20,85 | 105
        40 2 0 120 - - 0 auto | (50) (60 b5 clone) | 0,0,20,50; 0,50,20,65 | 120
        110 4 10 - 80 rows 0 auto | (auto (40 avoid)) | 0,0,20,40; 0,0,20,40 | 80
        20 1 10 105 - - 0 auto | (auto t5 clone (80)) | 0,0,20,85; 0,5,20,80 | 105
        60 3 0 - 75 rows 0 balance | (auto (50 whole)) | 0,0,20,50; 0,0,20,50 | 75
        80 4 0 - 60 rows 5 balance | (10 t5 b15 l2 r3 avoid whole) | 0,0,20,30 | 60
        50 2 10 - 25 rows 0 auto | (25 whole) (15 avoid) | 0,0,20,25; 30,0,20,15 | 25
        80 3 10 - 50 rows 0 auto | (20 t10 l2 r3 avoid) (15) | 0,0,20,30; 0,30,20,15 | 50
        20 1 10 95 - rows 0 auto | (auto l2 r3 avoid (40 whole)) | 0,0,20,40; 2,0,15,40 | 95
        80 3 10 40 - - 0 balance | (75 t5) (45 t10) | 0,0,20,40 30,0,20,40; 60,0,20,40 90,0,20,15 | 40
        20 1 0 65 - rows 5 balance | (5 (5)) (auto (15)) | 0,0,20,5; 0,0,20,5; 0,5,20,15; 0,5,20,15 | 65
        20 1 0 - 60 rows 5 balance | (75) (5 span) (40) | 0,0,20,60 0,65,20,15; 0,80,20,5; 0,85,20,40 | 125
        80 4 0 100 65 rows 5 auto | (80 t5 b5 l2 r3 clone) (60) | 0,0,20,65 20,0,20,35; 20,35,20,30 40,0,20,30 | 100
        110 4 10 - 75 rows 10 balance | (60 t10 b5 l2 r3) | 0,0,20,18.75 30,0,20,18.75 60,0,20,18.75 90,0,20,18.75 | 75
        20 1 0 20 80 rows 5 auto | (55 b5 l2 r3 avoid whole) (80 t5 b5 l2 r3 clone) | 0,0,20,60; 0,60,20,20 0,85,20,80 | 20
        80 4 0 65 - rows 0 auto | (auto t5 l2 r3 clone (15)) (25 t5 b5 whole clone) | 0,0,20,20; 2,5,15,15; 0,20,20,35 | 65
        40 2 0 - 35 rows 0 auto | (70) (30 span) (40) | 0,0,20,35 20,0,20,35; 0,35,40,30; 0,65,20,5 20,65,20,5 0,70,20,30 | 105
        110 4 10 35 - - 0 balance | (5 t5 b5) (55) (20) | 0,0,20,15; 0,15,20,7.5 30,0,20,22.5 60,0,20,22.5 90,0,20,2.5; 90,2.5,20,20 | 35
        80 4 0 - 35 rows 0 balance | (auto (10)) (55) | 0,0,20,10; 0,0,20,10; 0,10,20,6.25 20,0,20,16.25 40,0,20,16.25 60,0,20,16.25 | 35
        110 4 10 75 - rows 5 auto | (20 l2 r3) (35 t5 whole clone break) (80 t5 l2 r3) | 0,0,20,20; 30,0,20,40; 30,40,20,35 60,0,20,50 | 75
        40 2 0 50 - rows 0 balance | (auto (25)) (5) (80) | 0,0,20,25; 0,0,20,25; 0,25,20,5; 0,30,20,20 20,0,20,50 0,50,20,5 20,50,20,5 | 50
        110 4 10 - 45 rows 10 auto | (50) (15 span) (5) | 0,0,20,12.5 30,0,20,12.5 60,0,20,12.5 90,0,20,12.5; 0,12.5,110,15; 0,27.5,20,5 | 45
        50 2 10 45 - rows 10 auto | (10) (20 t15 b10 l2 r3 avoid) (80 t10 b10 clone) | 0,0,20,10; 30,0,20,45; 0,55,20,45 30,55,20,45 0,110,20,45 30,110,20,25 | 45
        50 2 10 110 - rows 10 balance | (auto (auto (25) (20)) (auto l2 r3 (10))) (40 whole break) | 0,0,20,55; 0,0,20,45; 0,0,20,25; 0,25,20,20; 0,45,20,10; 2,45,15,10; 30,0,20,40 | 110
        60 3 0 - 55 rows 5 balance | (20) (60 (85 (75) (75)) (20) (55)) (65) | 0,0,20,20; 0,20,20,35 20,0,20,25; 0,20,20,35 20,0,20,50; 0,20,20,35 20,0,20,40; 20,40,20,15 40,0,20,55 0,60,20,5; 20,50,20,5 40,0,20,15; 40,15,20,40 0,60,20,5 20,60,20,5 40,60,20,5; 20,25,20,30 40,0,20,35 | 115
        20 1 10 - 40 rows 5 balance | (auto (auto (10))) (25 span) (35) (30 span) (80) | 0,0,20,10; 0,0,20,10; 0,0,20,10; 0,10,20,25; 0,35,20,5 0,45,20,30; 0,90,20,30; 0,120,20,10 0,135,20,40 0,180,20,30 | 220
    """.trimIndent().lines()

    /** Reads `(height words (child) ...)`; ids count in tree order from 1. */
    private class Reader(text: String) {
        private val tokens = text.replace("(", " ( ").replace(")", " ) ").trim().split(Regex(" +"))
        private var at = 0
        private var ids = 0

        fun boxes(): List<Box> {
            val out = ArrayList<Box>()
            while (at < tokens.size && tokens[at] == "(") {
                at++
                var box = Box(id = (++ids).toString(), height = tokens[at++].toDoubleOrNull())
                while (tokens[at] != ")") {
                    if (tokens[at] == "(") { box = box.copy(children = boxes()); continue }
                    val word = tokens[at++]
                    box = when (word) {
                        "avoid" -> box.copy(avoid = true)
                        "whole" -> box.copy(whole = true)
                        "clone" -> box.copy(clone = true)
                        "span" -> box.copy(spanner = true)
                        "break" -> box.copy(breakBefore = true)
                        else -> word.drop(1).toDouble().let { px ->
                            when (word[0]) {
                                't' -> box.copy(top = px)
                                'b' -> box.copy(bottom = px)
                                'l' -> box.copy(left = px)
                                else -> box.copy(right = px)
                            }
                        }
                    }
                }
                at++
                out += box
            }
            return out
        }
    }

    private fun columns(text: String): Columns = text.split(" ").let { v ->
        Columns(v[0].toDouble(), v[1].toInt(), v[2].toDouble(), v[3].toDoubleOrNull(), v[4].toDoubleOrNull(),
            v[5] == "rows", v[6].toDouble(), v[7] == "auto")
    }

    @Test
    fun `B1 every row is laid out as Chrome does it`() {
        assertEquals(ROWS, chrome.size)
        for (row in chrome) {
            val (container, boxes, wanted, height) = row.split(" | ")
            val plan = MulticolBoxFlow.plan(Box("root", Reader(boxes).boxes()), columns(container))
            assertEquals(row, height.toDouble(), plan.heightPx, TOLERANCE)
            wanted.split(";").forEachIndexed { i, pieces ->
                val expected = pieces.trim().split(" ").filter { it.isNotEmpty() }.map { p -> p.split(",").map { it.toDouble() } }
                val actual = plan.pieces.filter { it.id == "${i + 1}" && it.height > 0.02 }
                    .map { listOf(it.x, it.y, it.width, it.height) }
                assertEquals("$row: pieces of box ${i + 1}: $actual", expected.size, actual.size)
                expected.zip(actual).forEach { (e, a) ->
                    e.indices.forEach { k -> assertEquals("$row: box ${i + 1}: $actual", e[k], a[k], TOLERANCE) }
                }
            }
        }
    }

    @Test
    fun `B2 a line of text is never cut`() {
        val text = Box("text", lineCount = 5, linePx = 20.0)
        val plan = MulticolBoxFlow.plan(Box("root", listOf(text)),
            Columns(100.0, 2, heightPx = 50.0, fillAuto = true))
        // Two whole lines per 50px column; the third column overflows sideways.
        assertEquals(listOf(0.0 to 50.0, 50.0 to 50.0, 100.0 to 20.0), plan.pieces.map { it.x to it.height })
        assertEquals(listOf(3), plan.rows.map { it.filled })
    }

    @Test
    fun `B3 shapes that nobody compared with a browser are refused`() {
        fun refused(columns: Columns, vararg boxes: Box) {
            assertThrows(MulticolBoxFlow.Refused::class.java) { MulticolBoxFlow.plan(Box("root", boxes.toList()), columns) }
        }
        val auto = Columns(100.0, 2, heightPx = 50.0, fillAuto = true)
        refused(auto, Box("1", height = 60.0, whole = true))                      // taller than a column
        refused(auto, Box("1", height = 45.0, bottom = 10.0))                     // an edge in the closing border
        refused(auto.copy(fillAuto = false), Box("1", height = 20.0, top = 5.0, clone = true))
        refused(auto, Box("1", listOf(Box("2", height = 9.0, spanner = true)), top = 5.0))
    }

    private companion object {
        const val ROWS = 27
        /** Chrome reports 64ths, and the rows are written with two digits. */
        const val TOLERANCE = 0.05
    }
}

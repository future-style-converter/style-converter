package com.styleconverter.runtime.page

// Wave 60, round 8 (lane android): columns with a height, rows of columns, forced breaks.
// Every document is a sample of the property gallery as the converter writes it; each test was seen failing without its rule.

import com.styleconverter.runtime.columns.MulticolLinesDown
import com.styleconverter.runtime.columns.MulticolLinesDown.Box
import com.styleconverter.runtime.columns.MulticolLinesDown.Measured
import com.styleconverter.runtime.columns.MulticolLinesDown.Room
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SampleColumnsTest {

    private fun root(doc: String) = PageExcerpts.root(doc)

    private val text = listOf(Box(isText = true))

    /** css-multicol-1 §7.1: `column-fill: auto` fills one column of the container's height after the other. */
    @Test fun aHeightIsFilled() {
        val flow = MulticolLinesDown.flow(root(filled))!!
        assertTrue(flow.room!!.fills)
        assertNull(flow.room!!.rowGap)
        // Five lines of 16px in columns of 64px: four, then one more, were it not for the widows.
        assertEquals(listOf(0 until 48, 48 until 80), MulticolLinesDown.plan(text, listOf(Measured(80, 12, 76)), 2, room = Room(64f, true)).columns)
    }

    /** css-multicol-2 §5: `column-height` with `column-wrap` goes on in a next row of columns. */
    @Test fun columnsGoOnInANextRow() {
        val room = MulticolLinesDown.flow(root(rows))!!.room!!
        assertNotNull(room.rowGap)
        assertNull(MulticolLinesDown.flow(root(beside))!!.room!!.rowGap)
    }

    /** css-break-3 §3.1: `break-before: column` starts a column, however much room is left. */
    @Test fun aForcedBreak() {
        assertTrue(MulticolLinesDown.flow(root(forced))!!.boxes.any { it.breakBefore })
        val plan = MulticolLinesDown.plan(listOf(Box(isText = true), Box(isText = true, breakBefore = true)), List(2) { Measured(16, 12, 12) }, 2)
        assertEquals(listOf(0 until 16, 16 until 32), plan.columns)
    }

    /** css-break-3 §3.3: `orphans: 1; widows: 1` lets a single line stand alone, `widows: 4` keeps four together. */
    @Test fun linesThatStayTogether() {
        assertEquals(4, MulticolLinesDown.flow(root(widows))!!.boxes.maxOf { it.widows })
        assertEquals(listOf(0 until 32, 32 until 48), MulticolLinesDown.plan(listOf(Box(isText = true, orphans = 1, widows = 1)), listOf(Measured(48, 12, 44)), 2).columns)
        assertEquals(listOf(0 until 32, 32 until 96), MulticolLinesDown.plan(listOf(Box(isText = true, widows = 4)), listOf(Measured(96, 12, 92)), 2).columns)
    }

    /** css-multicol-1 §6: a spanning heading over the text, which has columns of its own; without `column-span` the heading is in them. */
    @Test fun aHeadingOverTheColumns() {
        val box = root(spanned)
        assertTrue(box.properties.none { it.type == "ColumnCount" })
        val (heading, row) = box.children!!
        assertEquals("Harbor notes", heading._text)
        assertTrue(row.properties.any { it.type == "ColumnCount" })
        assertEquals(1, MulticolLinesDown.flow(row)!!.boxes.size)
        val both = MulticolLinesDown.flow(root(unspanned))!!.boxes
        assertEquals(listOf(true, true), both.map { it.isText })
    }

    /** css-break-3 §3.2: a box with `break-inside: avoid` stays whole. Text in columns of a known height is cut between its lines (round 9). */
    @Test fun aBoxThatStaysWhole() {
        val flow = MulticolLinesDown.flow(root(whole))!!
        assertTrue(flow.decides)
        assertEquals(listOf(0 until 48, 48 until 96), MulticolLinesDown.plan(flow.boxes, List(2) { Measured(48, 12, 44) }, 2, room = flow.room).columns)
        assertTrue(MulticolLinesDown.flow(root(rows))!!.decides)
        assertTrue(MulticolLinesDown.flow(root(filled))!!.decides)
    }

    /** A sentence with line breaks beside no block is one paragraph of the columns, not a box for each line. */
    @Test fun linesWithBreaksAreOneParagraph() {
        assertEquals("OneTwoThreeFourFiveSix", root(rows).children!!.single()._text)
    }

    private val whole = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-30-with__0__8__0-3097","name":"gallery-30-with__0__8__0","properties":[{"type":"Width","data":{"type":"length","px":150}},{"type":"Height","data":{"type":"length","px":64}},{"type":"ColumnCount","data":2},{"type":"ColumnFill","data":"AUTO"},{"type":"ColumnGap","data":{"type":"length","px":14}},{"type":"Orphans","data":1},{"type":"Widows","data":1},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}]},
{"id":"gallery-30-with__0__8__0__0-3098","name":"gallery-30-with__0__8__0__0","properties":[],"slot":{"parent":"gallery-30-with__0__8__0-3097"},"text":"OneTwoThree","meta":{"runs":[{"text":"One"},{"child":"gallery-30-with__0__8__0__0__0"},{"text":"Two"},{"child":"gallery-30-with__0__8__0__0__1"},{"text":"Three"}]}},
{"id":"gallery-30-with__0__8__0__0__0-3099","name":"gallery-30-with__0__8__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-30-with__0__8__0__0-3098"},"meta":{"sourceTag":"br","role":"line-break"}},
{"id":"gallery-30-with__0__8__0__0__1-3100","name":"gallery-30-with__0__8__0__0__1","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-30-with__0__8__0__0-3098"},"meta":{"sourceTag":"br","role":"line-break"}},
{"id":"gallery-30-with__0__8__0__1-3101","name":"gallery-30-with__0__8__0__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.9921568627450981,"g":0.9019607843137255,"b":0.5411764705882353},"original":"#fde68a"}},{"type":"BreakInside","data":"AVOID"}],"slot":{"parent":"gallery-30-with__0__8__0-3097"},"text":"CharlieDeltaEcho","meta":{"runs":[{"text":"Charlie"},{"child":"gallery-30-with__0__8__0__1__0"},{"text":"Delta"},{"child":"gallery-30-with__0__8__0__1__1"},{"text":"Echo"}]}},
{"id":"gallery-30-with__0__8__0__1__0-3102","name":"gallery-30-with__0__8__0__1__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-30-with__0__8__0__1-3101"},"meta":{"sourceTag":"br","role":"line-break"}},
{"id":"gallery-30-with__0__8__0__1__1-3103","name":"gallery-30-with__0__8__0__1__1","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-30-with__0__8__0__1-3101"},"meta":{"sourceTag":"br","role":"line-break"}}]}
"""
    private val spanned = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-28-with__0__1__0-2626","name":"gallery-28-with__0__1__0","properties":[{"type":"Width","data":{"type":"length","px":150}},{"type":"ColumnCount","data":2},{"type":"ColumnGap","data":{"type":"length","px":14}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"text":"Small boats rest in the quiet harbor while gulls circle above the old stone pier.","meta":{"runs":[{"child":"gallery-28-with__0__1__0__0"},{"text":"Small boats rest in the quiet harbor while gulls circle above the old stone pier."}]}},
{"id":"gallery-28-with__0__1__0__0-2627","name":"gallery-28-with__0__1__0__0","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9921568627450981,"g":0.9019607843137255,"b":0.5411764705882353},"original":"#fde68a"}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"ColumnSpan","data":"ALL"}],"slot":{"parent":"gallery-28-with__0__1__0-2626"},"text":"Harbor notes","meta":{"sourceTag":"h4"}}]}
"""
    private val unspanned = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-28-bare__0__1__0-2487","name":"gallery-28-bare__0__1__0","properties":[{"type":"Width","data":{"type":"length","px":150}},{"type":"ColumnCount","data":2},{"type":"ColumnGap","data":{"type":"length","px":14}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"text":"Small boats rest in the quiet harbor while gulls circle above the old stone pier.","meta":{"runs":[{"child":"gallery-28-bare__0__1__0__0"},{"text":"Small boats rest in the quiet harbor while gulls circle above the old stone pier."}]}},
{"id":"gallery-28-bare__0__1__0__0-2488","name":"gallery-28-bare__0__1__0__0","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9921568627450981,"g":0.9019607843137255,"b":0.5411764705882353},"original":"#fde68a"}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}}],"slot":{"parent":"gallery-28-bare__0__1__0-2487"},"text":"Harbor notes","meta":{"sourceTag":"h4"}}]}
"""
    private val filled = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-27-with__0__8__0-2461","name":"gallery-27-with__0__8__0","properties":[{"type":"Width","data":{"type":"length","px":150}},{"type":"Height","data":{"type":"length","px":112}},{"type":"ColumnCount","data":2},{"type":"ColumnGap","data":{"type":"length","px":14}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"ColumnFill","data":"AUTO"}],"text":"Small boats rest in the quiet harbor while gulls circle above."}]}
"""
    private val rows = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-27-with__0__9__0-2463","name":"gallery-27-with__0__9__0","properties":[{"type":"Width","data":{"type":"length","px":150}},{"type":"ColumnCount","data":2},{"type":"ColumnGap","data":{"type":"length","px":14}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"ColumnHeight","data":{"px":32}}],"text":"OneTwoThreeFourFiveSix","meta":{"runs":[{"text":"One"},{"child":"gallery-27-with__0__9__0__0"},{"text":"Two"},{"child":"gallery-27-with__0__9__0__1"},{"text":"Three"},{"child":"gallery-27-with__0__9__0__2"},{"text":"Four"},{"child":"gallery-27-with__0__9__0__3"},{"text":"Five"},{"child":"gallery-27-with__0__9__0__4"},{"text":"Six"}]}},
{"id":"gallery-27-with__0__9__0__0-2464","name":"gallery-27-with__0__9__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-27-with__0__9__0-2463"},"meta":{"sourceTag":"br","role":"line-break"}},
{"id":"gallery-27-with__0__9__0__1-2465","name":"gallery-27-with__0__9__0__1","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-27-with__0__9__0-2463"},"meta":{"sourceTag":"br","role":"line-break"}},
{"id":"gallery-27-with__0__9__0__2-2466","name":"gallery-27-with__0__9__0__2","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-27-with__0__9__0-2463"},"meta":{"sourceTag":"br","role":"line-break"}},
{"id":"gallery-27-with__0__9__0__3-2467","name":"gallery-27-with__0__9__0__3","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-27-with__0__9__0-2463"},"meta":{"sourceTag":"br","role":"line-break"}},
{"id":"gallery-27-with__0__9__0__4-2468","name":"gallery-27-with__0__9__0__4","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-27-with__0__9__0-2463"},"meta":{"sourceTag":"br","role":"line-break"}}]}
"""
    private val beside = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-27-with__0__10__0-2470","name":"gallery-27-with__0__10__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"ColumnCount","data":2},{"type":"ColumnGap","data":{"type":"length","px":8}},{"type":"ColumnHeight","data":{"px":32}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"ColumnWrap","data":"NOWRAP"}],"text":"OneTwoThreeFourFiveSix","meta":{"runs":[{"text":"One"},{"child":"gallery-27-with__0__10__0__0"},{"text":"Two"},{"child":"gallery-27-with__0__10__0__1"},{"text":"Three"},{"child":"gallery-27-with__0__10__0__2"},{"text":"Four"},{"child":"gallery-27-with__0__10__0__3"},{"text":"Five"},{"child":"gallery-27-with__0__10__0__4"},{"text":"Six"}]}},
{"id":"gallery-27-with__0__10__0__0-2471","name":"gallery-27-with__0__10__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-27-with__0__10__0-2470"},"meta":{"sourceTag":"br","role":"line-break"}},
{"id":"gallery-27-with__0__10__0__1-2472","name":"gallery-27-with__0__10__0__1","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-27-with__0__10__0-2470"},"meta":{"sourceTag":"br","role":"line-break"}},
{"id":"gallery-27-with__0__10__0__2-2473","name":"gallery-27-with__0__10__0__2","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-27-with__0__10__0-2470"},"meta":{"sourceTag":"br","role":"line-break"}},
{"id":"gallery-27-with__0__10__0__3-2474","name":"gallery-27-with__0__10__0__3","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-27-with__0__10__0-2470"},"meta":{"sourceTag":"br","role":"line-break"}},
{"id":"gallery-27-with__0__10__0__4-2475","name":"gallery-27-with__0__10__0__4","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-27-with__0__10__0-2470"},"meta":{"sourceTag":"br","role":"line-break"}}]}
"""
    private val forced = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-30-with__0__6__0-3077","name":"gallery-30-with__0__6__0","properties":[{"type":"Width","data":{"type":"length","px":150}},{"type":"ColumnCount","data":2},{"type":"ColumnGap","data":{"type":"length","px":14}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}]},
{"id":"gallery-30-with__0__6__0__0-3078","name":"gallery-30-with__0__6__0__0","properties":[],"slot":{"parent":"gallery-30-with__0__6__0-3077"},"text":"AlphaBravo","meta":{"runs":[{"text":"Alpha"},{"child":"gallery-30-with__0__6__0__0__0"},{"text":"Bravo"}]}},
{"id":"gallery-30-with__0__6__0__0__0-3079","name":"gallery-30-with__0__6__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-30-with__0__6__0__0-3078"},"meta":{"sourceTag":"br","role":"line-break"}},
{"id":"gallery-30-with__0__6__0__1-3080","name":"gallery-30-with__0__6__0__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.9921568627450981,"g":0.9019607843137255,"b":0.5411764705882353},"original":"#fde68a"}},{"type":"BreakBefore","data":"COLUMN"}],"slot":{"parent":"gallery-30-with__0__6__0-3077"},"text":"CharlieDelta","meta":{"runs":[{"text":"Charlie"},{"child":"gallery-30-with__0__6__0__1__0"},{"text":"Delta"}]}},
{"id":"gallery-30-with__0__6__0__1__0-3081","name":"gallery-30-with__0__6__0__1__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-30-with__0__6__0__1-3080"},"meta":{"sourceTag":"br","role":"line-break"}},
{"id":"gallery-30-with__0__6__0__2-3082","name":"gallery-30-with__0__6__0__2","properties":[],"slot":{"parent":"gallery-30-with__0__6__0-3077"},"text":"EchoFoxtrotGolfHotel","meta":{"runs":[{"text":"Echo"},{"child":"gallery-30-with__0__6__0__2__0"},{"text":"Foxtrot"},{"child":"gallery-30-with__0__6__0__2__1"},{"text":"Golf"},{"child":"gallery-30-with__0__6__0__2__2"},{"text":"Hotel"}]}},
{"id":"gallery-30-with__0__6__0__2__0-3083","name":"gallery-30-with__0__6__0__2__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-30-with__0__6__0__2-3082"},"meta":{"sourceTag":"br","role":"line-break"}},
{"id":"gallery-30-with__0__6__0__2__1-3084","name":"gallery-30-with__0__6__0__2__1","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-30-with__0__6__0__2-3082"},"meta":{"sourceTag":"br","role":"line-break"}},
{"id":"gallery-30-with__0__6__0__2__2-3085","name":"gallery-30-with__0__6__0__2__2","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-30-with__0__6__0__2-3082"},"meta":{"sourceTag":"br","role":"line-break"}}]}
"""
    private val widows = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-26-with__0__13__0-2395","name":"gallery-26-with__0__13__0","properties":[{"type":"Width","data":{"type":"length","px":150}},{"type":"Height","data":{"type":"length","px":72}},{"type":"ColumnCount","data":2},{"type":"ColumnGap","data":{"type":"length","px":10}},{"type":"ColumnFill","data":"AUTO"},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":18}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}]},
{"id":"gallery-26-with__0__13__0__0-2396","name":"gallery-26-with__0__13__0__0","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"Widows","data":4}],"slot":{"parent":"gallery-26-with__0__13__0-2395"},"text":"OneTwoThreeFourFiveSix","meta":{"sourceTag":"p","runs":[{"text":"One"},{"child":"gallery-26-with__0__13__0__0__0"},{"text":"Two"},{"child":"gallery-26-with__0__13__0__0__1"},{"text":"Three"},{"child":"gallery-26-with__0__13__0__0__2"},{"text":"Four"},{"child":"gallery-26-with__0__13__0__0__3"},{"text":"Five"},{"child":"gallery-26-with__0__13__0__0__4"},{"text":"Six"}]}},
{"id":"gallery-26-with__0__13__0__0__0-2397","name":"gallery-26-with__0__13__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-26-with__0__13__0__0-2396"},"meta":{"sourceTag":"br","role":"line-break"}},
{"id":"gallery-26-with__0__13__0__0__1-2398","name":"gallery-26-with__0__13__0__0__1","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-26-with__0__13__0__0-2396"},"meta":{"sourceTag":"br","role":"line-break"}},
{"id":"gallery-26-with__0__13__0__0__2-2399","name":"gallery-26-with__0__13__0__0__2","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-26-with__0__13__0__0-2396"},"meta":{"sourceTag":"br","role":"line-break"}},
{"id":"gallery-26-with__0__13__0__0__3-2400","name":"gallery-26-with__0__13__0__0__3","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-26-with__0__13__0__0-2396"},"meta":{"sourceTag":"br","role":"line-break"}},
{"id":"gallery-26-with__0__13__0__0__4-2401","name":"gallery-26-with__0__13__0__0__4","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-26-with__0__13__0__0-2396"},"meta":{"sourceTag":"br","role":"line-break"}}]}
"""
}

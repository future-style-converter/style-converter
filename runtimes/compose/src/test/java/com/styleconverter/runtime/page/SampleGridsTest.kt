package com.styleconverter.runtime.page

// Wave 60, round 8 (lane android): lines in the gaps of a grid, and items that fill the columns first.
// Every document is a sample of the property gallery as the converter writes it; each test was seen failing without its rule.

import com.styleconverter.runtime.columns.GapDecorationExtractor
import com.styleconverter.runtime.columns.GapInterval
import com.styleconverter.runtime.columns.GridGapRules
import com.styleconverter.runtime.layout.grid.GridColumnFlow
import com.styleconverter.runtime.layout.grid.GridRenderer.GridPlacementSpec
import com.styleconverter.runtime.layout.grid.GridRenderer.PlacedItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SampleGridsTest {

    private fun root(doc: String) = PageExcerpts.root(doc)

    private val cells = List(9) { PlacedItem(it, row = it / 3, col = it % 3, colSpan = 1, rowSpan = 1) }
    private val tracks = List(3) { GapInterval(it * 50f, it * 50f + 40f) }
    private fun lines(doc: String, cells: List<PlacedItem> = this.cells) =
        GridGapRules.segments(GapDecorationExtractor.extract(root(doc).properties.map { it.type to it.data }), tracks, tracks, cells)

    /** css-gaps-1 §4: one line in the middle of every gap, along the whole grid; `intersection` cuts it at each crossing. */
    @Test fun aLineInEveryGap() {
        assertNotNull(GridGapRules.of(root(rowRules)))
        assertEquals(2, lines(rowRules).size)
        assertTrue(lines(rowRules).any { it.rect.left == 0f && it.rect.right == 140f })
        // The two column lines fall into three parts each.
        assertEquals(8, lines(broken).size)
    }

    /** css-gaps-1 §4.1: an item that spans over a gap has no line under it. */
    @Test fun noLineUnderASpan() {
        val wide = listOf(PlacedItem(0, 0, 0, 3, 1)) + cells.drop(3)
        assertTrue(lines(rowRules, wide).filter { it.rect.right - it.rect.left < it.rect.bottom - it.rect.top }.all { it.rect.top >= 40f })
    }

    /** css-grid-1 §8.5: `grid-auto-flow: column` fills the written rows of a column, then begins the next. */
    @Test fun itemsFillTheColumns() {
        assertTrue(root(columnFlow).properties.any { it.type == "GridAutoFlow" })
        val spec = GridPlacementSpec(null, null, null, null, 1, 1)
        assertEquals(listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1), GridColumnFlow.place(List(4) { spec }, 2, false).sortedBy { it.childIndex }.map { it.row to it.col })
        assertFalse(GridColumnFlow.flows(com.styleconverter.runtime.layout.grid.GridRenderer.GridAutoFlow.ROW))
    }

    private val rowRules = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-28-with__0__2__0-2629","name":"gallery-28-with__0__2__0","properties":[{"type":"Display","data":"GRID"},{"type":"GridTemplateColumns","data":[{"repeat":3,"tracks":[{"px":36}]}]},{"type":"GridAutoRows","data":[{"px":24}]},{"type":"RowGap","data":{"type":"length","px":16}},{"type":"ColumnGap","data":{"type":"length","px":16}},{"type":"Width","data":{"type":"length","px":140}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"RowRuleWidth","data":{"type":"length","px":12}},{"type":"RowRuleStyle","data":"SOLID"},{"type":"RowRuleColor","data":{"srgb":{"r":0.1450980392156863,"g":0.38823529411764707,"b":0.9215686274509803},"original":"#2563eb"}}]},
{"id":"gallery-28-with__0__2__0__0-2630","name":"gallery-28-with__0__2__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8980392156862745,"g":0.9058823529411765,"b":0.9215686274509803},"original":"#e5e7eb"}},{"type":"TextAlign","data":"CENTER"},{"type":"FontStyle","data":"normal"}],"slot":{"parent":"gallery-28-with__0__2__0-2629"},"text":"1","meta":{"sourceTag":"i"}},
{"id":"gallery-28-with__0__2__0__1-2631","name":"gallery-28-with__0__2__0__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8980392156862745,"g":0.9058823529411765,"b":0.9215686274509803},"original":"#e5e7eb"}},{"type":"TextAlign","data":"CENTER"},{"type":"FontStyle","data":"normal"}],"slot":{"parent":"gallery-28-with__0__2__0-2629"},"text":"2","meta":{"sourceTag":"i"}},
{"id":"gallery-28-with__0__2__0__2-2632","name":"gallery-28-with__0__2__0__2","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8980392156862745,"g":0.9058823529411765,"b":0.9215686274509803},"original":"#e5e7eb"}},{"type":"TextAlign","data":"CENTER"},{"type":"FontStyle","data":"normal"}],"slot":{"parent":"gallery-28-with__0__2__0-2629"},"text":"3","meta":{"sourceTag":"i"}},
{"id":"gallery-28-with__0__2__0__3-2633","name":"gallery-28-with__0__2__0__3","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8980392156862745,"g":0.9058823529411765,"b":0.9215686274509803},"original":"#e5e7eb"}},{"type":"TextAlign","data":"CENTER"},{"type":"FontStyle","data":"normal"}],"slot":{"parent":"gallery-28-with__0__2__0-2629"},"text":"4","meta":{"sourceTag":"i"}},
{"id":"gallery-28-with__0__2__0__4-2634","name":"gallery-28-with__0__2__0__4","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8980392156862745,"g":0.9058823529411765,"b":0.9215686274509803},"original":"#e5e7eb"}},{"type":"TextAlign","data":"CENTER"},{"type":"FontStyle","data":"normal"}],"slot":{"parent":"gallery-28-with__0__2__0-2629"},"text":"5","meta":{"sourceTag":"i"}},
{"id":"gallery-28-with__0__2__0__5-2635","name":"gallery-28-with__0__2__0__5","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8980392156862745,"g":0.9058823529411765,"b":0.9215686274509803},"original":"#e5e7eb"}},{"type":"TextAlign","data":"CENTER"},{"type":"FontStyle","data":"normal"}],"slot":{"parent":"gallery-28-with__0__2__0-2629"},"text":"6","meta":{"sourceTag":"i"}},
{"id":"gallery-28-with__0__2__0__6-2636","name":"gallery-28-with__0__2__0__6","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8980392156862745,"g":0.9058823529411765,"b":0.9215686274509803},"original":"#e5e7eb"}},{"type":"TextAlign","data":"CENTER"},{"type":"FontStyle","data":"normal"}],"slot":{"parent":"gallery-28-with__0__2__0-2629"},"text":"7","meta":{"sourceTag":"i"}},
{"id":"gallery-28-with__0__2__0__7-2637","name":"gallery-28-with__0__2__0__7","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8980392156862745,"g":0.9058823529411765,"b":0.9215686274509803},"original":"#e5e7eb"}},{"type":"TextAlign","data":"CENTER"},{"type":"FontStyle","data":"normal"}],"slot":{"parent":"gallery-28-with__0__2__0-2629"},"text":"8","meta":{"sourceTag":"i"}},
{"id":"gallery-28-with__0__2__0__8-2638","name":"gallery-28-with__0__2__0__8","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8980392156862745,"g":0.9058823529411765,"b":0.9215686274509803},"original":"#e5e7eb"}},{"type":"TextAlign","data":"CENTER"},{"type":"FontStyle","data":"normal"}],"slot":{"parent":"gallery-28-with__0__2__0-2629"},"text":"9","meta":{"sourceTag":"i"}}]}
"""
    private val broken = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-28-with__0__5__0-2662","name":"gallery-28-with__0__5__0","properties":[{"type":"Display","data":"GRID"},{"type":"GridTemplateColumns","data":[{"repeat":3,"tracks":[{"px":36}]}]},{"type":"GridAutoRows","data":[{"px":24}]},{"type":"RowGap","data":{"type":"length","px":16}},{"type":"ColumnGap","data":{"type":"length","px":16}},{"type":"Width","data":{"type":"length","px":140}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"RowRuleWidth","data":{"type":"length","px":4}},{"type":"RowRuleStyle","data":"SOLID"},{"type":"RowRuleColor","data":{"srgb":{"r":0.1450980392156863,"g":0.38823529411764707,"b":0.9215686274509803},"original":"#2563eb"}},{"type":"ColumnRuleWidth","data":{"type":"length","px":4}},{"type":"ColumnRuleStyle","data":"SOLID"},{"type":"ColumnRuleColor","data":{"srgb":{"r":0.8666666666666667,"g":0.2,"b":0.2},"original":"#d33"}},{"type":"ColumnRuleBreak","data":"INTERSECTION"}]},
{"id":"gallery-28-with__0__5__0__0-2663","name":"gallery-28-with__0__5__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8980392156862745,"g":0.9058823529411765,"b":0.9215686274509803},"original":"#e5e7eb"}},{"type":"TextAlign","data":"CENTER"},{"type":"FontStyle","data":"normal"}],"slot":{"parent":"gallery-28-with__0__5__0-2662"},"text":"1","meta":{"sourceTag":"i"}},
{"id":"gallery-28-with__0__5__0__1-2664","name":"gallery-28-with__0__5__0__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8980392156862745,"g":0.9058823529411765,"b":0.9215686274509803},"original":"#e5e7eb"}},{"type":"TextAlign","data":"CENTER"},{"type":"FontStyle","data":"normal"}],"slot":{"parent":"gallery-28-with__0__5__0-2662"},"text":"2","meta":{"sourceTag":"i"}},
{"id":"gallery-28-with__0__5__0__2-2665","name":"gallery-28-with__0__5__0__2","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8980392156862745,"g":0.9058823529411765,"b":0.9215686274509803},"original":"#e5e7eb"}},{"type":"TextAlign","data":"CENTER"},{"type":"FontStyle","data":"normal"}],"slot":{"parent":"gallery-28-with__0__5__0-2662"},"text":"3","meta":{"sourceTag":"i"}},
{"id":"gallery-28-with__0__5__0__3-2666","name":"gallery-28-with__0__5__0__3","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8980392156862745,"g":0.9058823529411765,"b":0.9215686274509803},"original":"#e5e7eb"}},{"type":"TextAlign","data":"CENTER"},{"type":"FontStyle","data":"normal"}],"slot":{"parent":"gallery-28-with__0__5__0-2662"},"text":"4","meta":{"sourceTag":"i"}},
{"id":"gallery-28-with__0__5__0__4-2667","name":"gallery-28-with__0__5__0__4","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8980392156862745,"g":0.9058823529411765,"b":0.9215686274509803},"original":"#e5e7eb"}},{"type":"TextAlign","data":"CENTER"},{"type":"FontStyle","data":"normal"}],"slot":{"parent":"gallery-28-with__0__5__0-2662"},"text":"5","meta":{"sourceTag":"i"}},
{"id":"gallery-28-with__0__5__0__5-2668","name":"gallery-28-with__0__5__0__5","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8980392156862745,"g":0.9058823529411765,"b":0.9215686274509803},"original":"#e5e7eb"}},{"type":"TextAlign","data":"CENTER"},{"type":"FontStyle","data":"normal"}],"slot":{"parent":"gallery-28-with__0__5__0-2662"},"text":"6","meta":{"sourceTag":"i"}},
{"id":"gallery-28-with__0__5__0__6-2669","name":"gallery-28-with__0__5__0__6","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8980392156862745,"g":0.9058823529411765,"b":0.9215686274509803},"original":"#e5e7eb"}},{"type":"TextAlign","data":"CENTER"},{"type":"FontStyle","data":"normal"}],"slot":{"parent":"gallery-28-with__0__5__0-2662"},"text":"7","meta":{"sourceTag":"i"}},
{"id":"gallery-28-with__0__5__0__7-2670","name":"gallery-28-with__0__5__0__7","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8980392156862745,"g":0.9058823529411765,"b":0.9215686274509803},"original":"#e5e7eb"}},{"type":"TextAlign","data":"CENTER"},{"type":"FontStyle","data":"normal"}],"slot":{"parent":"gallery-28-with__0__5__0-2662"},"text":"8","meta":{"sourceTag":"i"}},
{"id":"gallery-28-with__0__5__0__8-2671","name":"gallery-28-with__0__5__0__8","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8980392156862745,"g":0.9058823529411765,"b":0.9215686274509803},"original":"#e5e7eb"}},{"type":"TextAlign","data":"CENTER"},{"type":"FontStyle","data":"normal"}],"slot":{"parent":"gallery-28-with__0__5__0-2662"},"text":"9","meta":{"sourceTag":"i"}}]}
"""
    private val columnFlow = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-04-with__0__7__0-657","name":"gallery-04-with__0__7__0","properties":[{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"Color","data":{"srgb":{"r":0.13333333333333333,"g":0.13333333333333333,"b":0.13333333333333333},"original":"#222"}},{"type":"Width","data":{"type":"length","px":150}},{"type":"Display","data":"GRID"},{"type":"RowGap","data":{"type":"length","px":3}},{"type":"ColumnGap","data":{"type":"length","px":3}},{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.3333333333333333,"g":0.3333333333333333,"b":0.3333333333333333},"original":"#555"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.3333333333333333,"g":0.3333333333333333,"b":0.3333333333333333},"original":"#555"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.3333333333333333,"g":0.3333333333333333,"b":0.3333333333333333},"original":"#555"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.3333333333333333,"g":0.3333333333333333,"b":0.3333333333333333},"original":"#555"}},{"type":"GridTemplateRows","data":[{"px":26},{"px":26}]},{"type":"GridAutoFlow","data":"COLUMN"}]},
{"id":"gallery-04-with__0__7__0__0-658","name":"gallery-04-with__0__7__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.23137254901960785,"g":0.5098039215686274,"b":0.7686274509803922},"original":"#3b82c4"}},{"type":"Color","data":{"srgb":{"r":1,"g":1,"b":1},"original":"#fff"}},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":4}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":4}}],"slot":{"parent":"gallery-04-with__0__7__0-657"},"text":"1"},
{"id":"gallery-04-with__0__7__0__1-659","name":"gallery-04-with__0__7__0__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.23137254901960785,"g":0.5098039215686274,"b":0.7686274509803922},"original":"#3b82c4"}},{"type":"Color","data":{"srgb":{"r":1,"g":1,"b":1},"original":"#fff"}},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":4}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":4}}],"slot":{"parent":"gallery-04-with__0__7__0-657"},"text":"2"},
{"id":"gallery-04-with__0__7__0__2-660","name":"gallery-04-with__0__7__0__2","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.23137254901960785,"g":0.5098039215686274,"b":0.7686274509803922},"original":"#3b82c4"}},{"type":"Color","data":{"srgb":{"r":1,"g":1,"b":1},"original":"#fff"}},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":4}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":4}}],"slot":{"parent":"gallery-04-with__0__7__0-657"},"text":"3"},
{"id":"gallery-04-with__0__7__0__3-661","name":"gallery-04-with__0__7__0__3","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.23137254901960785,"g":0.5098039215686274,"b":0.7686274509803922},"original":"#3b82c4"}},{"type":"Color","data":{"srgb":{"r":1,"g":1,"b":1},"original":"#fff"}},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":4}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":4}}],"slot":{"parent":"gallery-04-with__0__7__0-657"},"text":"4"},
{"id":"gallery-04-with__0__7__0__4-662","name":"gallery-04-with__0__7__0__4","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.23137254901960785,"g":0.5098039215686274,"b":0.7686274509803922},"original":"#3b82c4"}},{"type":"Color","data":{"srgb":{"r":1,"g":1,"b":1},"original":"#fff"}},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":4}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":4}}],"slot":{"parent":"gallery-04-with__0__7__0-657"},"text":"5"}]}
"""
}

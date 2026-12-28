package com.styleconverter.runtime.page

// Wave 60, round 7: rows of tables, generated boxes, and boxes that are painted under others or not at all.
// Every document is one of PageRowsSeven; each test was seen failing without its rule.

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRRun
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.layout.FloatEdge
import com.styleconverter.runtime.layout.FloatFlowHost
import com.styleconverter.runtime.layout.FloatFlowItems
import com.styleconverter.runtime.layout.FloatItem
import com.styleconverter.runtime.layout.NoBox
import com.styleconverter.runtime.layout.position.AbsoluteLayer
import com.styleconverter.runtime.lists.ListMarkerOwnStyle
import com.styleconverter.runtime.spacing.TextAmongBlocks
import com.styleconverter.runtime.table.CollapsedBorderConflict
import com.styleconverter.runtime.table.TableSpanGrid
import com.styleconverter.runtime.typography.wrapping.UnbrokenWidth
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BoxesOnPagesTest {

    private fun root(doc: String) = PageExcerpts.root(doc)
    private fun table(doc: String) = root(doc).children!!.first()
    private fun word(c: IRComponent, type: String) = c.properties.lastOrNull { it.type == type }?.data?.toString()?.trim('"')
    private fun all(c: IRComponent): List<IRComponent> = listOf(c) + c.children.orEmpty().flatMap(::all)

    /** A row one can click, or that counts, keeps its cells in the shared columns (CSS 2.1 §17.5). */
    @Test fun aRowThatPaintsNothingKeepsTheColumns() {
        for (doc in listOf(PageRowsSeven.clickableRow, PageRowsSeven.countingRow)) {
            assertEquals(2, TableSpanGrid.of(CollapsedBorderConflict.resolve(table(doc)))!!.cols)
        }
    }

    /** css-counter-styles-3: the number of `td:first-child::before` stands in the line of the cell. */
    @Test fun aCounterIsInsideItsCell() {
        val cell = all(table(PageRowsSeven.countingCell)).first { it._tag == "td" }
        assertNull(cell.pseudos)
        assertEquals("1. first", cell._text)
    }

    /** CSS 2.1 §12.1: `::before { float: left }` is a float of the paragraph. */
    @Test fun aFloatedBeforeIsAFloat() {
        val text = root(PageRowsSeven.floatedSquare).children!!.first()
        val square = text.children!!.first()
        assertTrue(FloatFlowItems.floats(square))
        assertEquals(12.0, PageExcerpts.px(square, "Width")!!, 0.0)
        assertTrue(text.flowsAroundFloats)
    }

    /** CSS 2.1 §17.5.2.1: `table-layout: fixed` counts only with a width. */
    @Test fun aFixedTableWithoutAWidthIsNotFixed() {
        assertNull(word(table(PageRowsSeven.fixedWithoutWidth), "TableLayout"))
        assertNotNull(TableSpanGrid.of(CollapsedBorderConflict.resolve(table(PageRowsSeven.fixedWithoutWidth))))
    }

    /** CSS 2.1 §17.5.2: a column hands its width to its cells, in px and in per cent. */
    @Test fun columnsHaveWidths() {
        val cells = all(table(PageRowsSeven.columns)).filter { it._tag == "td" }
        assertEquals(50.0, PageExcerpts.px(cells[0], "Width")!!, 0.0)
        assertNull(word(cells[1], "Width"))
        assertEquals(25.0, TableSpanGrid.percentage(cells[2].properties.last { it.type == "Width" })!!, 0.0)
    }

    /** css-display-3 §2.5: a hidden box is not there; the page's own roots stay. */
    @Test fun aHiddenBoxMakesNoLine() {
        val row = root(PageRowsSeven.hiddenThird)
        val kept = NoBox.pruned(listOf(row)).single()
        assertEquals(row.children!!.size - 1, kept.children!!.size)
        assertTrue(kept.children!!.none { it._text == "hidden small" })
        val hidden = listOf(row.children!!.single { it._text == "hidden small" })
        assertTrue(NoBox.pruned(hidden) === hidden)
    }

    /** css-lists-3 §3.1.1. */
    @Test fun aMarkerHasItsOwnLetters() {
        val item = root(PageRowsSeven.colouredNumbers).children!!.first()
        val style = ListMarkerOwnStyle.applied(TextStyle(color = Color.Black), item)
        assertEquals(FontWeight.Bold, style.fontWeight)
        assertTrue(style.color.blue > 0.8f && style.color.red < 0.2f)
    }

    /** CSS 2.2 appendix E: the shade over the picture is painted before the positioned words behind it. */
    @Test fun theShadeIsUnderTheWords() {
        val split = AbsoluteLayer.split(root(PageRowsSeven.shadedHero))
        assertNotNull(split)
        assertTrue(split!!.above.all { it.under })
    }

    /** CSS 2.1 §17.2.1, §17.5.3: a cell without a row and a table gets them, and the height of the table. */
    @Test fun aWordInTheMiddleOfATable() {
        val cell = all(table(PageRowsSeven.middleTable)).single { it._text == "middle" }
        assertEquals(64.0, PageExcerpts.px(cell, "Height")!!, 0.0)
        assertNull(word(table(PageRowsSeven.middleTable), "Height"))
        val lone = table(PageRowsSeven.middleCell)
        assertEquals(listOf("TABLE", "TABLE_ROW", "TABLE_CELL"), all(lone).map { word(it, "Display") })
    }

    /** css-sizing-3 §2.1: a clamped text wants the width of its whole line, not that of the shortened one. */
    @Test fun aClampedTextWantsItsWholeLine() {
        val whole = "The quick brown fox"
        val width = UnbrokenWidth.of(whole, cut = true, clamped = true) { it.length * 10f }
        assertEquals(UnbrokenWidth(190), width)
        assertNull(UnbrokenWidth.of(whole, cut = false, clamped = true) { 1f })
        assertNull(UnbrokenWidth.of(whole, cut = true, clamped = false) { 1f })
    }

    /** h7-soup: a `<noscript>` and a `<template>` between two paragraphs leave one blank, not three lines (css-text-3 §4.1.1). */
    @Test fun theBlanksRoundHiddenBoxesAreOne() {
        fun box(id: String, tag: String, vararg p: IRProperty) = IRComponent(id = id, name = id, _tag = tag, properties = p.toList())
        val none = IRProperty("Display", JsonPrimitive("NONE"))
        val item = IRComponent(id = "li", name = "li", _tag = "li",
            children = listOf(box("a", "p"), box("b", "noscript", none), box("c", "template", none), box("d", "p")),
            runs = listOf(IRRun(child = "a"), IRRun(" "), IRRun(child = "b"), IRRun(" "), IRRun(child = "c"), IRRun(" "), IRRun(child = "d")))
        assertEquals(listOf(IRRun(child = "a"), IRRun(" "), IRRun(child = "d")), NoBox.pruned(listOf(item)).single().runs)
    }

    /** CSS 2.1 §9.5.1: `float: right` is the right side, where the lines of a right-to-left block start. */
    @Test fun aRightToLeftBlockHasFloats() {
        for ((doc, edge) in listOf(PageRowsSeven.floatAtTheRight to FloatEdge.LEFT, PageRowsSeven.floatAtTheLeft to FloatEdge.RIGHT)) {
            val host = root(doc).children!!.single()
            assertTrue(host.flowsAroundFloats)
            val (float, line) = host.children!!.map { FloatFlowItems.kind(it, host, host.properties) }
            assertEquals(FloatItem.Kind.Float(edge), float)
            assertEquals(FloatItem.Kind.Block, line)
        }
    }

    /** Lines with kept spaces go around a float too (css-text-3 §3). */
    @Test fun keptSpacesFlowBesideAFloat() {
        val host = root(PageRowsSeven.floatBesidePreWrap).children!!.single()
        assertEquals(FloatItem.Kind.Block, FloatFlowItems.kind(host.children!!.last(), host, FloatFlowHost.inheritable(host.properties)))
    }

    /** h7-soup: `<h4>`, a blank, `<textarea>`, a blank, `<p>`. The blanks begin and end the line of the field (css-text-3 §4.1.2). */
    @Test fun aBlankBesideABlockMakesNoLine() {
        val kids = listOf("h4", "textarea", "p", "b", "i").map { IRComponent(id = it, name = it, _tag = it) }
        fun runs(vararg names: String) = names.flatMap { listOf(IRRun(" "), IRRun(child = it)) }.drop(1)
        fun kept(host: IRComponent) = TextAmongBlocks.withoutBlockGaps(InlineRunPlan.resolve(host.runs, host.children)!!, host).entries
        val item = IRComponent(id = "li", name = "li", _tag = "li", children = kids, runs = runs("h4", "textarea", "p", "b", "i"))
        assertEquals(listOf(0, 1, 2, 3, null, 4), kept(item).map { (it as? InlineRunPlan.Entry.Child)?.index })
    }
}

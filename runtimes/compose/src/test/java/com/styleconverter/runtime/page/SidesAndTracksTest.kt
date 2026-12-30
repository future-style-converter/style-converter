package com.styleconverter.runtime.page

// Wave 60, round 6: tables in tables, pictures in cells, and boxes and tables of right-to-left text.
// Documents are rows of PageRowsSix; every test was seen failing without its rule.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.table.CollapsedBorderConflict
import com.styleconverter.runtime.table.ShrinkingPictures
import com.styleconverter.runtime.table.TableSpanGrid
import com.styleconverter.runtime.table.PageTableSizes
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SidesAndTracksTest {

    private fun all(c: IRComponent): List<IRComponent> = listOf(c) + c.children.orEmpty().flatMap(::all)
    private fun boxes(doc: String) = all(PageExcerpts.root(doc))
    private fun word(c: IRComponent, type: String) = ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == type }?.data)?.uppercase()

    /** The browser's sheet gives every table its own `border-spacing: 2px`; the outer table's 0 stays outside. */
    @Test fun aTableInACellHasItsOwnSpacing() {
        val inner = boxes(PageRowsSix.nestedTables).first { it._tag == "table" }
        val zero = JsonObject(mapOf("type" to JsonPrimitive("single"), "px" to JsonPrimitive(0)))
        val outer = IRComponent(id = "o", name = "o", _tag = "table", properties = listOf(IRProperty("BorderSpacing", zero)), children = listOf(
            IRComponent(id = "r", name = "r", _tag = "tr", children = listOf(IRComponent(id = "c", name = "c", _tag = "td", children = listOf(inner))))))
        val within = all(PageTableSizes.applied(outer)).filter { it._tag == "table" }[1]
        assertEquals(2.0, PageExcerpts.px(within, "BorderSpacing"))
        // Alone it keeps its list.
        assertNull(PageExcerpts.px(inner, "BorderSpacing"))
    }

    /** An empty `<colgroup width>` is one column (CSS 2.1 §17.2.1): its width goes to the cell. */
    @Test fun anEmptyColumnGroupIsOneColumn() {
        val wide = IRProperty("Width", JsonObject(mapOf("type" to JsonPrimitive("length"), "px" to JsonPrimitive(120))))
        val table = IRComponent(id = "t", name = "t", _tag = "table", children = listOf(
            IRComponent(id = "g", name = "g", _tag = "colgroup", properties = listOf(wide)),
            IRComponent(id = "r", name = "r", _tag = "tr", children = listOf(IRComponent(id = "c", name = "c", _tag = "td", _text = "x")))))
        assertEquals(120.0, PageExcerpts.px(all(PageTableSizes.applied(table)).single { it._tag == "td" }, "Width"))
    }

    /** `th { text-align: -internal-center }` under the `start` that a table resets to. */
    @Test fun headersStandInTheMiddle() {
        val heads = boxes(PageRowsSix.nestedTables).filter { it._tag == "th" }
        assertEquals(List(3) { "CENTER" }, heads.map { word(it, "TextAlign") })
    }

    /** `td img { max-width: 100% }`: the wish is 300px each, the least is the padding. */
    @Test fun picturesInCellsShrinkTogether() {
        val cells = boxes(PageRowsSix.pictures).filter { it._tag == "td" }
        assertEquals(listOf(300.0, 300.0), cells.map(ShrinkingPictures::widest))
        val table = boxes(PageRowsSix.pictures).first { it._tag == "table" }
        assertNotNull(TableSpanGrid.of(CollapsedBorderConflict.resolve(table)))
    }

    /** css-logical-1 §4.3: the inline start of right-to-left text is the right side. */
    @Test fun theStartIsTheRightSide() {
        val tree = boxes(PageRowsSix.rtlSides)
        val lifted = tree.single { word(it, "Position") == "ABSOLUTE" }
        assertEquals(20.0, PageExcerpts.px(lifted, "Right"))
        assertTrue(lifted.properties.none { it.type == "InsetInlineStart" })
        assertEquals("RIGHT", word(tree.single { it._text == "float" }, "Float"))
    }

    /** `table { direction: rtl; border-collapse: collapse }`: shared borders, and both columns on the tracks. */
    @Test fun aRightToLeftTableKeepsItsColumns() {
        val table = boxes(PageRowsSix.rtlTable).first { it._tag == "table" }
        val resolved = CollapsedBorderConflict.resolve(table)
        assertTrue(CollapsedBorderConflict.isResolved(resolved))
        assertEquals("RTL", word(resolved, "Direction"))
        assertEquals(2, TableSpanGrid.of(resolved)!!.cols)
        // The line between the columns is the left border of the first one, which stands at the right.
        val first = all(resolved).first { it._tag == "th" }
        val second = all(resolved).filter { it._tag == "th" }[1]
        assertEquals(1.0, PageExcerpts.px(first, "BorderLeftWidth"))
        assertNull(PageExcerpts.px(second, "BorderRightWidth"))
    }
}

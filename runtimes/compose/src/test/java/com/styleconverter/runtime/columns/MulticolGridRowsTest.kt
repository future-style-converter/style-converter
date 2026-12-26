package com.styleconverter.runtime.columns

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Wave 58 lane L4: a grid in balanced columns. Same rows in MulticolGridRowsTests.swift. */
class MulticolGridRowsTest {

    /** wpt css-multicol/balance-grid-container, verbatim. */
    private val document = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-multicol__balance-grid-container__0-081","name":"wpt__css-multicol__balance-grid-container__0","properties":[{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"LineHeight","data":{"multiplier":1.25,"original":{"type":"number","value":1.25}}},{"type":"FontFamily","data":["sans-serif"]}],"meta":{"role":"body-root"}},{"id":"wpt__css-multicol__balance-grid-container__1-082","name":"wpt__css-multicol__balance-grid-container__1","properties":[{"type":"ColumnCount","data":2},{"type":"Width","data":{"type":"length","px":550}},{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["sans-serif"]},{"type":"LineHeight","data":{"multiplier":1.25,"original":{"type":"number","value":1.25}}}],"meta":{"role":"ws-after"}},{"id":"balance-grid-container__0__0-083","name":"balance-grid-container__0__0","properties":[{"type":"Display","data":"GRID"},{"type":"GridTemplateColumns","data":[{"fr":1},{"fr":1}]},{"type":"GridAutoRows","data":["auto"]}],"slot":{"parent":"wpt__css-multicol__balance-grid-container__1-082"}},{"id":"balance-grid-container__0__0__0-084","name":"balance-grid-container__0__0__0","properties":[{"type":"GridColumnStart","data":{"type":"number","number":1}}],"slot":{"parent":"balance-grid-container__0__0-083"},"text":"ID Number","meta":{"role":"ws-after"}},{"id":"balance-grid-container__0__0__1-085","name":"balance-grid-container__0__0__1","properties":[{"type":"GridColumnStart","data":{"type":"number","number":2}}],"slot":{"parent":"balance-grid-container__0__0-083"},"text":"01234567890","meta":{"role":"ws-after"}},{"id":"balance-grid-container__0__0__2-086","name":"balance-grid-container__0__0__2","properties":[{"type":"GridColumnStart","data":{"type":"number","number":1}}],"slot":{"parent":"balance-grid-container__0__0-083"},"text":"Address","meta":{"role":"ws-after"}},{"id":"balance-grid-container__0__0__3-087","name":"balance-grid-container__0__0__3","properties":[{"type":"GridColumnStart","data":{"type":"number","number":2}}],"slot":{"parent":"balance-grid-container__0__0-083"},"meta":{"role":"ws-after"}},{"id":"balance-grid-container__0__0__3__0-088","name":"balance-grid-container__0__0__3__0","properties":[{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"balance-grid-container__0__0__3-087"},"text":"123 Fake Street London NW1 1AA UK","meta":{"runs":[{"text":"123 Fake Street"},{"child":"balance-grid-container__0__0__3__0__0"},{"text":" London"},{"child":"balance-grid-container__0__0__3__0__1"},{"text":" NW1 1AA"},{"child":"balance-grid-container__0__0__3__0__2"},{"text":" UK"}]}},{"id":"balance-grid-container__0__0__3__0__0-089","name":"balance-grid-container__0__0__3__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"balance-grid-container__0__0__3__0-088"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"balance-grid-container__0__0__3__0__1-090","name":"balance-grid-container__0__0__3__0__1","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"balance-grid-container__0__0__3__0-088"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"balance-grid-container__0__0__3__0__2-091","name":"balance-grid-container__0__0__3__0__2","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"balance-grid-container__0__0__3__0-088"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"balance-grid-container__0__0__4-092","name":"balance-grid-container__0__0__4","properties":[{"type":"GridColumnStart","data":{"type":"number","number":1}}],"slot":{"parent":"balance-grid-container__0__0-083"},"text":"Relevant Countries","meta":{"role":"ws-after"}},{"id":"balance-grid-container__0__0__5-093","name":"balance-grid-container__0__0__5","properties":[{"type":"GridColumnStart","data":{"type":"number","number":2}}],"slot":{"parent":"balance-grid-container__0__0-083"},"text":"Ireland United Kingdom","meta":{"runs":[{"text":"Ireland"},{"child":"balance-grid-container__0__0__5__0"},{"text":" United Kingdom"}]}},{"id":"balance-grid-container__0__0__5__0-094","name":"balance-grid-container__0__0__5__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"balance-grid-container__0__0__5-093"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"wpt__css-multicol__balance-grid-container__2-095","name":"wpt__css-multicol__balance-grid-container__2","properties":[{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["sans-serif"]},{"type":"LineHeight","data":{"multiplier":1.25,"original":{"type":"number","value":1.25}}}],"text":"Some content underneath the details."}]}"""

    private val container: IRComponent
        get() = SlotComposer.compose(IRDocumentDecoder.decode(document))
            .first { box -> box.properties.any { it.type == "ColumnCount" } }

    private fun rows(box: IRComponent) = MulticolGridRows.of(box, ComponentRenderer.INHERITED_PROPERTY_TYPES)

    @Test
    fun `G1 the grid becomes three grids of one row`() {
        val rows = rows(container)!!
        assertEquals(listOf("ID Number", "Address", "Relevant Countries"), rows.map { it.children!!.first()._text })
        assertEquals(listOf(2, 2, 2), rows.map { it.children!!.size })
        assertEquals(3, rows.map { it.id }.toSet().size)
        // Every row fills the column, so their `1fr` tracks are equal.
        assertEquals(true, rows.all { ComponentRenderer.hasDefiniteSize(it.properties, widthAxis = true) })
    }

    @Test
    fun `G2 the rows stay whole and in order, the third stands in the second column`() {
        // Rows of one, four and two 20px lines, as Chrome lays the page out.
        assertEquals(listOf(0 to 0.0, 0 to 20.0, 1 to 0.0) to 100.0, MulticolGridRows.slots(listOf(20.0, 80.0, 40.0), 2))
        // The tallest row sets the height when the rest fits beside it.
        assertEquals(listOf(0 to 0.0, 1 to 0.0, 1 to 20.0) to 80.0, MulticolGridRows.slots(listOf(80.0, 20.0, 40.0), 2))
        assertEquals(listOf(0 to 0.0, 0 to 30.0, 1 to 0.0, 1 to 30.0) to 60.0,
            MulticolGridRows.slots(List(4) { 30.0 }, 2))
    }

    @Test
    fun `G3 other grids keep the old path`() {
        val box = container
        fun grid(vararg extra: Pair<String, String>) = box.copy(children = box.children!!.map { g ->
            g.copy(properties = g.properties + extra.map { IRProperty(it.first, JsonPrimitive(it.second)) })
        })
        assertNull(rows(grid("GridTemplateRows" to "none")))
        assertNull(rows(grid("GridAutoFlow" to "COLUMN")))
        assertNull(rows(box.copy(properties = box.properties + IRProperty("ColumnFill", JsonPrimitive("AUTO")))))
        assertNull(rows(box.copy(properties = box.properties.filter { it.type != "ColumnCount" })))
    }
}

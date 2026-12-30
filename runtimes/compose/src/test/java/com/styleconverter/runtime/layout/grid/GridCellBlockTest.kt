package com.styleconverter.runtime.layout.grid

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.variables.ContainingBlock
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Wave 61: percentages of a grid item count from its area (css-grid-1 §9). */
class GridCellBlockTest {

    private fun grid(tracks: String) = IRComponent(id = "g", name = "g",
        properties = listOf(IRProperty("GridTemplateColumns", Json.parseToJsonElement(tracks))))

    private fun columns(tracks: String) = GridCellBlock.columns(grid(tracks), 150f, 10f)

    @Test fun theColumnsThatNeedNoMeasuring() {
        assertEquals(listOf(60f, 80f), columns("""[{"px":60},{"px":80}]"""))
        assertEquals(listOf(70f, 70f), columns("""[{"fr":1},{"fr":1}]"""))
        assertEquals(listOf(75f, 65f), columns("""[50.0,{"fr":1}]"""))
        assertNull(columns("""[{"px":60},"auto"]"""))
        assertNull(GridCellBlock.columns(grid("\"none\"").copy(properties = emptyList()), 150f, 0f))
    }

    @Test fun anItemCountsFromItsArea() {
        val widths = listOf(60f, 80f)
        fun cell(col: Int, span: Int) = GridRenderer.PlacedItem(childIndex = 0, row = 0, col = col, colSpan = span)
        val declared = ContainingBlock(widthPx = 150f, heightPx = 40f)
        assertEquals(ContainingBlock(widthPx = 80f, heightPx = 40f), GridCellBlock.of(declared, widths, cell(1, 1), 10f))
        // Two columns and the gutter between them.
        assertEquals(150f, GridCellBlock.of(declared, widths, cell(0, 2), 10f).widthPx)
        assertEquals(60f, GridCellBlock.of(ContainingBlock(lineWidthPx = 150f), widths, cell(0, 1), 10f).lineWidthPx)
        // An implicit column, and columns nobody knows: as before.
        assertEquals(declared, GridCellBlock.of(declared, widths, cell(2, 1), 10f))
        assertEquals(declared, GridCellBlock.of(declared, null, cell(0, 1), 10f))
    }
}

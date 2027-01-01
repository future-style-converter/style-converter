package com.styleconverter.runtime.table

// The two forms of a cell on the tracks of TableSpanLayout: its content over a box that is painted behind it, and the
// cell as one layer. Taken out of TableSpanGrid.kt in wave 63. Twin: TableSpanGrid.contentLayer on SwiftUI.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

object TableCellContent {

    /** `transparent`, in the converter's own shape. */
    private val TRANSPARENT = buildJsonObject {
        putJsonObject("srgb") { put("r", 0); put("g", 0); put("b", 0); put("a", 0) }
        put("original", "transparent")
    }

    /**
     * The cell as its content layer: a cell is as high as its row (§17.5.3), but
     * its content is measured before the row height is known. So the background
     * and the borders are painted by a box behind it that gets the final size,
     * and the content keeps only their room. [tracksKnowHeights]: the rows count the declared height
     * themselves; the table whose lines run down measures its cells with it (VerticalTableLayout).
     */
    fun contentLayer(source: IRComponent, tracksKnowHeights: Boolean = true): IRComponent = contentOf(
        if (!tracksKnowHeights || TableSpanGrid.leastHeight(source) == null) source else source.copy(properties = source.properties.filterNot { it.type == "Height" }))

    /** Wave 63: the cell as one layer that gets the final size (CellAsOneBox). [isColourOnly]: the lines round it are the table's. */
    internal fun wholeLayer(cell: IRComponent, isColourOnly: Boolean): IRComponent {
        val free = if (TableSpanGrid.leastHeight(cell) == null) cell else cell.copy(properties = cell.properties.filterNot { it.type == "Height" })
        return withRoom(free, painted = true, hidesBorders = isColourOnly)
    }

    private fun contentOf(cell: IRComponent): IRComponent = withRoom(cell, painted = false, hidesBorders = true)

    private fun withRoom(cell: IRComponent, painted: Boolean, hidesBorders: Boolean): IRComponent = cell.copy(
        // Wave 58: an inset shadow lies on the background too (css-backgrounds-3 §6.1).
        properties = cell.properties.filterNot {
            // A percentage of the table is the column's width already (wave 59).
            ((it.type == "Width" || it.type == "InlineSize") && TableSpanGrid.percentage(it) != null) ||
            !painted && (it.type == "BackgroundColor" || it.type == "BoxShadow") || hidesBorders && BORDER_COLOR.matches(it.type) } +
            (if (!hidesBorders) emptyList() else listOf("Top", "Right", "Bottom", "Left"))
                .filter { side -> cell.properties.any { it.type == "Border${side}Style" } }
                .map { IRProperty("Border${it}Color", TRANSPARENT) } + ownWidth(cell)
    )

    /**
     * Wave 59 (L9): a cell's own text is laid out in the width of its column. Only a box with a width
     * gives its text the whole line (placeholderFillsParentWidth), so a centred `<th>` stood at the left.
     * That width is the border box, so a cell with a height of its own, which it would change too, is left out.
     */
    private fun ownWidth(cell: IRComponent): List<IRProperty> {
        val sized = cell.properties.any { it.type in SIZES && ("Height" in it.type || it.type == "BlockSize" || TableSpanGrid.percentage(it) == null) }
        return if (sized || cell._text.isNullOrBlank()) emptyList()
        else listOf(IRProperty("Width", FULL), IRProperty("BoxSizing", JsonPrimitive("BORDER_BOX")))
    }

    private val SIZES = setOf("Width", "InlineSize", "Height", "BlockSize", "MinHeight", "MaxHeight")

    internal val FULL = buildJsonObject {
        put("type", JsonPrimitive("percentage"))
        put("value", JsonPrimitive(100))
    }

    /** One side's border colour. */
    private val BORDER_COLOR = Regex("^Border(Top|Right|Bottom|Left)Color$")
}

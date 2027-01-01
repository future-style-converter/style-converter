package com.styleconverter.runtime.table

// Wave 63 — a cell is painted as two layers, its box and over it a content as high as the text (TableCellContent.contentLayer).
// That is wrong where something is done to the cell as one box: it fades, turns, throws a shadow, stands beside its place, has
// an outline, or holds an absolute box, which counts from the edges of the cell (css-position-3 §2.1). `th::after` with
// `bottom: 0` stood under the letters. Such a cell is one layer here, as high as its row. Only in a table with sticky parts
// (StickyCells), for the cells that are painted by themselves there. Twin: StickyTableParts.isWhole and .whole on SwiftUI.

import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.KnownFloatContext
import com.styleconverter.runtime.layout.position.StackingContext
import com.styleconverter.runtime.layout.position.StickyTable
import kotlin.math.roundToInt
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

/** The content of such a cell: [share] of the free room of the row is above it (`vertical-align`, CSS 2.1 §17.5.3). */
internal data class CellAsOneBox(private val share: Float) : LayoutModifier {

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val content = measurable.measure(constraints.copy(minHeight = 0))
        val height = maxOf(content.height, constraints.minHeight)
        return layout(content.width, height) { content.place(0, ((height - content.height) * share).roundToInt()) }
    }

    // The row asks how high the content is, before it knows how high the cell will be.
    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int = measurable.minIntrinsicWidth(height)
    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int = measurable.maxIntrinsicWidth(height)
    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int): Int = measurable.minIntrinsicHeight(width)
    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int): Int = measurable.maxIntrinsicHeight(width)

    companion object {
        /** A declaration of this runtime, no document has it. */
        private const val TYPE = "RuntimeCellShare"
        private val PLACED = setOf("RELATIVE", "STICKY")
        private val INSETS = setOf("Top", "Right", "Bottom", "Left", "InsetBlockStart", "InsetBlockEnd", "InsetInlineStart", "InsetInlineEnd")
        private val OF_ITS_LEVEL = setOf("Position", "ZIndex")

        /** Is something done to [cell] as a whole? What a state or a media block may do to it counts: one layer is right at any time. */
        fun isOne(cell: IRComponent): Boolean {
            val lists = listOf(cell.properties) + cell.media.map { it.properties } + cell.selectors.map { it.properties }
            if (lists.any { list -> StackingContext.isRoot(list.filterNot { it.type in OF_ITS_LEVEL }) }) return true
            val said = lists.flatten()
            if (said.any { it.type.startsWith("Outline") || it.type == "AnimationName" }) return true
            val position = KnownFloatContext.keyword(cell, "Position")
            if (position == "RELATIVE" && said.any { it.type in INSETS }) return true
            return position in PLACED && StickyTable.holdsAbsolute(cell)
        }

        /** [cell] as that layer. In a collapsed table the lines are the table's, so they are only room here, and its colour ends at them. */
        fun of(cell: IRComponent, resolved: Boolean): IRComponent {
            val sized = TableCellContent.wholeLayer(cell, isColourOnly = resolved)
            return sized.copy(properties = sized.properties + listOfNotNull(
                IRProperty("BackgroundClip", JsonArray(listOf(JsonPrimitive("PADDING_BOX")))).takeIf { resolved },
                IRProperty(TYPE, JsonPrimitive(TableCellLayers.share(cell)))))
        }

        fun isMarked(box: IRComponent): Boolean = box.properties.any { it.type == TYPE }
        fun unmarked(box: IRComponent): IRComponent = box.copy(properties = box.properties.filterNot { it.type == TYPE })

        /** The step for the content of a marked [box]. */
        fun around(box: IRComponent) = CellAsOneBox(ValueExtractors.extractFloat(box.properties.lastOrNull { it.type == TYPE }?.data) ?: 0f)
    }
}

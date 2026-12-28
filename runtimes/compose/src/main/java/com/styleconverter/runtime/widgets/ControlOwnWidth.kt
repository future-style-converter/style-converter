package com.styleconverter.runtime.widgets

// Wave 60, round 3. A field with `width: 100%` in a table cell or beside a label. Its share
// is one of a width that is not known yet, so who asks for its content width gets the
// browser's own width of the field, and 0 for the least one: the share can always get
// smaller (css-sizing-3 §5.2.2). The runtime answered with the width of the text in it, and the
// column of a form's labels became the wider one. StyledControl leaves the mark; it is a
// declaration of this runtime, no document has it.

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.table.TableSpanGrid
import com.styleconverter.runtime.widgets.DevolvedSelect.length
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.roundToInt

internal data class ControlOwnWidth(private val px: Double, private val least: Double = 0.0) : LayoutModifier {

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int = least.dp.toPx().roundToInt()
    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int = px.dp.toPx().roundToInt()

    companion object {
        private const val TYPE = "RuntimeOwnWidth"

        /** The mark for a field with [declarations] of its author, drawn with [all]; null when its width is no share. */
        fun mark(declarations: List<IRProperty>, sheet: List<IRProperty>, all: List<IRProperty>): IRProperty? {
            val own = StyledControl.px(sheet, "Width") ?: return null
            if (TableSpanGrid.percentage(declarations.lastOrNull { it.type == "Width" }) == null) return null
            return IRProperty(TYPE, length(own + edges(all)))
        }

        /** The mark for a control that its flex box stretches: [content] is the width of the browser's sheet, which stays its least one. */
        fun mark(content: Double?, all: List<IRProperty>): IRProperty? {
            if (content == null) return null
            val outer = content + if (isBorderBox(all)) 0.0 else edges(all)
            return IRProperty(TYPE, JsonObject(mapOf("px" to JsonPrimitive(outer), "least" to JsonPrimitive(outer))))
        }

        private fun isBorderBox(all: List<IRProperty>) =
            ValueExtractors.extractKeyword(all.lastOrNull { it.type == "BoxSizing" }?.data)?.uppercase()?.replace('-', '_') == "BORDER_BOX"

        private fun edges(all: List<IRProperty>) = listOf("PaddingLeft", "PaddingRight", "BorderLeftWidth", "BorderRightWidth").sumOf { StyledControl.px(all, it) ?: 0.0 }

        /** What a box with [properties] starts with. */
        fun start(properties: List<IRProperty>): Modifier =
            StyledControl.px(properties, TYPE)?.let { ControlOwnWidth(it,
                (properties.last { p -> p.type == TYPE }.data as? JsonObject)?.get("least")?.let { l -> (l as JsonPrimitive).content.toDouble() } ?: 0.0) } ?: Modifier
    }
}

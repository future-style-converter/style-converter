package com.styleconverter.runtime.layout

// Wave 60, round 7. A page that was read after it was laid out carries the size of every box as the browser had
// it (core/renderer/BakedLayoutSignature). Those are the sizes of ITS letters; the phone's are wider or narrower:
//  - "December 2026" in a box of 105.6px broke in two, and the second line lay over the next row;
//  - the line under "Continue reading" was longer than the words.
// So a text that is one line in the document's own measure stays one line, and a box that was as wide as its words
// (an inline-block, an item of a flex row) is as wide as the phone's words. A box whose width has another
// reason is told by its words: they fill less than three quarters of it, or do not fit by a quarter.

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.ir.AnonymousLine
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.spacing.InlineLevel
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlin.math.abs
import kotlin.math.roundToInt

internal data class MeasuredLine(private val px: Double) : LayoutModifier {

    private fun used(m: IntrinsicMeasurable, measured: Float): Int {
        val words = IntrinsicChannel.probe("MeasuredLine", "the words cannot say how wide they are, the box keeps the browser's width.") {
            m.maxIntrinsicWidth(Constraints.Infinity) } ?: return measured.roundToInt()
        return if (abs(words - measured) <= measured / 4) words else measured.roundToInt()
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val width = if (constraints.hasFixedWidth) constraints.maxWidth else maxOf(used(measurable, px.dp.toPx()), constraints.minWidth)
        val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
        return layout(constraints.constrainWidth(placeable.width), placeable.height) { placeable.place(0, 0) }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int = used(measurable, px.dp.toPx())
    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int = used(measurable, px.dp.toPx())

    companion object {
        private const val TYPE = "RuntimeMeasuredLine"

        /** What a box with [properties] starts with. */
        fun start(properties: List<IRProperty>): Modifier =
            px(properties, TYPE)?.let(::MeasuredLine) ?: Modifier

        fun applied(roots: List<IRComponent>): List<IRComponent> {
            val out = roots.map { walk(it, isItem = null, font = 16.0, line = null) }
            return if (out.indices.all { out[it] === roots[it] }) roots else out
        }

        /** @param isItem of a flex row: may it be as wide as its words? null for any other box. @param line the line height above, as a multiple of the font (first) or in px (second); null: `normal`. */
        private fun walk(box: IRComponent, isItem: Boolean?, font: Double, line: Pair<Double?, Double?>?): IRComponent {
            val size = px(box.properties, "FontSize") ?: font
            val high = box.properties.lastOrNull { it.type == "LineHeight" }?.let(::lineHeight) ?: line
            val display = AnonymousLine.display(box)
            val row = display in setOf("FLEX", "INLINE_FLEX") && word(box.properties, "FlexDirection") in setOf(null, "ROW", "ROW_REVERSE")
            // Beside an item that fills the rest of the row every other one keeps its measured width.
            val hugs = if (row) box.children.orEmpty().none(::grows) else null
            val kids = box.children?.map { walk(it, hugs, size, high) }
            val own = if (kids == null || kids.indices.all { kids[it] === box.children[it] }) box else box.copy(children = kids)
            return if (isOneLine(own, high?.second ?: (high?.first ?: 1.15) * size)) kept(own, isItem ?: (display == "INLINE_BLOCK")) else own
        }

        private fun grows(c: IRComponent) = c.properties.any {
            it.type == "FlexGrow" && ((it.data as? JsonObject)?.get("normalizedValue") as? JsonPrimitive)?.doubleOrNull != 0.0 }

        private fun isOneLine(box: IRComponent, line: Double): Boolean {
            val p = box.properties
            if (box._text.isNullOrBlank() || !isMeasured(p) || AnonymousLine.display(box) !in setOf(null, "BLOCK", "INLINE_BLOCK")) return false
            if (box.children.orEmpty().any { !InlineLevel.holds(it) || it._tag?.lowercase() == "br" } || word(p, "WhiteSpace") !in setOf(null, "NORMAL")) return false
            if (word(p, "WritingMode") !in setOf(null, "HORIZONTAL_TB") || word(p, "BoxSizing") != "BORDER_BOX") return false
            val height = (px(p, "Height") ?: return false) - around(p, "Top", "Bottom")
            return height > 0 && height < line * 1.9
        }

        /**
         * All that is written on a box whose size was measured. BakedLayoutSignature asks for four of these, which a button of
         * `width: 24px` has as well once StyledControl made a box of it: it became as wide as its label and its padding.
         */
        private val MEASURED = setOf("Width", "Height", "BoxSizing", "Position", "OverflowX", "OverflowY", "BackgroundColor") +
            listOf("Top", "Right", "Bottom", "Left").flatMap { listOf("Margin$it", "Padding$it", "Border${it}Width", "Border${it}Style", "Border${it}Color") }

        private fun isMeasured(p: List<IRProperty>) = p.mapTo(HashSet(p.size)) { it.type }.containsAll(MEASURED)

        private fun kept(box: IRComponent, hugs: Boolean): IRComponent {
            var own = box.properties.filter { it.type != "WhiteSpace" } + IRProperty("WhiteSpace", JsonPrimitive("NOWRAP"))
            val width = px(own, "Width")
            if (hugs && width != null) {
                val outer = width + (px(own, "MarginLeft") ?: 0.0) + (px(own, "MarginRight") ?: 0.0)
                own = own.filter { it.type != "Width" } + IRProperty(TYPE, JsonObject(mapOf("px" to JsonPrimitive(outer))))
            }
            return box.copy(properties = own)
        }

        private fun around(p: List<IRProperty>, vararg sides: String) =
            sides.sumOf { s -> (px(p, "Padding$s") ?: 0.0) + (px(p, "Border${s}Width") ?: 0.0) }

        private fun lineHeight(p: IRProperty): Pair<Double?, Double?>? {
            val o = p.data as? JsonObject ?: return null
            (o["px"] as? JsonPrimitive)?.doubleOrNull?.let { return null to it }
            if (o["original"] == JsonPrimitive("normal")) return null
            return (o["multiplier"] as? JsonPrimitive)?.doubleOrNull?.let { it to null }
                ?: ((o["original"] as? JsonObject)?.get("px") as? JsonPrimitive)?.doubleOrNull?.let { null to it }
        }

        private fun px(p: List<IRProperty>, type: String): Double? =
            ((p.lastOrNull { it.type == type }?.data as? JsonObject)?.get("px") as? JsonPrimitive)?.doubleOrNull

        private fun word(p: List<IRProperty>, type: String): String? =
            ValueExtractors.extractKeyword(p.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')
    }
}

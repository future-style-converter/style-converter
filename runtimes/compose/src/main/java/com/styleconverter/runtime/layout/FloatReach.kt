package com.styleconverter.runtime.layout

// Wave 60, round 6. Which blocks behind a float are likely to stand beside it. A block beside a float
// draws its lines piece by piece, one node for each word, and the layout tells it so only when it has
// measured what comes before. On a page of sixty paragraphs and twenty floats every paragraph was built
// word by word first and once more as a plain text. The guess here only picks what is built first: a
// wrong one costs that second build, the layout has the last word (FloatBandSlot.beside).

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.widgets.StyledControl
import kotlin.math.ceil
import kotlinx.serialization.json.JsonObject

internal object FloatReach {

    /** For each of [children]: is a float likely beside it? [handsOut]: which of them let a float out. */
    fun beside(children: List<FloatFlowChild>, handsOut: List<Boolean>): List<Boolean> {
        var left = 0.0
        return children.mapIndexed { i, child ->
            val box = child.component
            if (child.kind is FloatItem.Kind.Float) {
                // One without a height in px may reach anywhere.
                val tall = StyledControl.px(box.properties, "Height") ?: Double.POSITIVE_INFINITY
                left = maxOf(left, tall + (StyledControl.px(box.properties, "MarginTop") ?: 0.0) + (StyledControl.px(box.properties, "MarginBottom") ?: 0.0))
                false
            } else {
                if (FloatClear.extract(box.properties) != FloatClear.NONE) left = 0.0
                val stands = left > 0.0
                left -= least(box)
                if (handsOut[i]) left = Double.POSITIVE_INFINITY
                stands
            }
        }
    }

    /** What [box] is high at least, in px: the lines of its own words on a phone. */
    private fun least(box: IRComponent): Double {
        val letters = (box.runs?.sumOf { it.text?.length ?: 0 } ?: box._text?.length ?: 0)
        if (letters == 0) return 0.0
        val size = StyledControl.px(box.properties, "FontSize") ?: SIZE
        return ceil(letters * size * LETTER / PHONE) * maxOf(lineHeight(box.properties) ?: 0.0, size)
    }

    private fun lineHeight(properties: List<IRProperty>): Double? = ((properties.lastOrNull { it.type == "LineHeight" }?.data as? JsonObject)
        ?.get("original") as? JsonObject)?.let { StyledControl.px(listOf(IRProperty("Height", it)), "Height") }

    private const val SIZE = 16.0
    /** The width of a letter in em, and of a page in px. */
    private const val LETTER = 0.42
    private const val PHONE = 360.0
}

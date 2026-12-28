package com.styleconverter.runtime.widgets

// Wave 60, round 10. The two rules of button layout in the HTML standard (Rendering, "Button layout") for a button that is
// drawn as an ordinary box (StyledControl):
//   - its content is centred in its height, whoever gives that height: the row that stretches it, `height`, `min-height`;
//   - with `width: auto` it is as wide as its content, also as a block or a flex box.
// With `display: flex` or `grid` its content is placed as in any such box, so only the second rule holds there.
//
// Twin: StyleEngine/widgets/ButtonContent.swift on SwiftUI.

import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.ir.AnonymousLine
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.widgets.DevolvedSelect.length
import kotlin.math.roundToInt
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** @param size the font size in css px when the lines are of `line-height: normal`, otherwise 0. */
internal data class ButtonContent(private val size: Float) : LayoutModifier {

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val content = measurable.measure(constraints.copy(minHeight = 0))
        val height = maxOf(content.height, constraints.minHeight)
        val top = if (height == content.height) 0 else top(height, content.height, content[FirstBaseline])
        return layout(content.width, height) { content.place(0, top) }
    }

    /**
     * Blink's normal line is the ascent, the descent and the gap, each rounded (Arial: 0.905, 0.212 and 0.033 em); the wire says
     * 1.2 em. The letters go where Blink's stand: that is up to a px beside the middle of the higher line.
     */
    private fun Density.top(height: Int, content: Int, baseline: Int): Int {
        val middle = (height - content) / 2f
        if (size == 0f || baseline == AlignmentLine.Unspecified) return middle.toInt()
        val ascent = (size * 0.905f).roundToInt()
        val line = ascent + (size * 0.212f).roundToInt() + (size * 0.033f).roundToInt()
        return (middle + (size * 1.2f - line).dp.toPx() / 2 + ascent.dp.toPx() - baseline).roundToInt().coerceIn(0, height - content)
    }

    // The height is asked of the content alone.
    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int = measurable.minIntrinsicWidth(height)
    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int = measurable.maxIntrinsicWidth(height)
    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int): Int = measurable.minIntrinsicHeight(width)
    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int): Int = measurable.maxIntrinsicHeight(width)

    companion object {

        /** Two declarations of this runtime, no document has them. */
        private const val TYPE = "RuntimeButtonContent"
        private const val HUGS = "RuntimeButtonWidth"
        private val ITEMS = setOf("FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID")

        private fun word(c: IRComponent, type: String) =
            ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')

        private fun isButton(control: IRComponent): Boolean = control._tag?.lowercase().orEmpty().let {
            it == "button" || NativeFrame.isPush(it, control.attrs?.type?.lowercase().orEmpty()) }

        /** Is [control] a button whose content is centred in its height? */
        fun centres(control: IRComponent): Boolean = isButton(control) && AnonymousLine.display(control) !in ITEMS

        /** [box], made of a button, with the mark for its content. */
        fun centred(box: IRComponent): IRComponent = when {
            AnonymousLine.display(box) !in ITEMS -> box.copy(properties = box.properties + IRProperty(TYPE, length(normalSize(box.properties))))
            // Bare text in a flex row is an item as wide as itself, at the start of the row (css-flexbox-1 §4): `text-align` does not reach it.
            word(box, "Display")!!.endsWith("FLEX") && word(box, "JustifyContent") == null && word(box, "FlexDirection")?.startsWith("COLUMN") != true &&
                box.children.isNullOrEmpty() -> box.copy(properties = box.properties.filter { it.type != "TextAlign" } + IRProperty("TextAlign", JsonPrimitive("START")))
            else -> box
        }

        /** [box], made of [control] in [parent], as wide as its content where nothing else says how wide it is. */
        fun fitted(box: IRComponent, control: IRComponent, parent: IRComponent?): IRComponent {
            if (!isButton(control)) return box
            // An inline box, a float and an absolute box shrink by themselves; an item has the width its row, column or cell gives it.
            if (AnonymousLine.display(box) !in setOf("BLOCK", "FLEX", "GRID", "FLOW_ROOT") || parent != null && AnonymousLine.display(parent) in ITEMS ||
                word(box, "Position") in setOf("ABSOLUTE", "FIXED") || word(box, "Float") !in setOf(null, "NONE") ||
                box.properties.any { (it.type == "Width" || it.type == "InlineSize") && ValueExtractors.extractKeyword(it.data)?.uppercase() != "AUTO" }) return box
            return box.copy(properties = box.properties.filterNot { it.type == "Width" || it.type == "InlineSize" } + IRProperty(HUGS, JsonPrimitive("FIT_CONTENT")))
        }

        /** The font size of a box whose lines are `normal`, otherwise 0. */
        private fun normalSize(p: List<IRProperty>): Double {
            val line = p.lastOrNull { it.type == "LineHeight" }?.data as? JsonObject
            return StyledControl.px(p, "FontSize")?.takeIf { (line?.get("original") as? JsonPrimitive)?.contentOrNull == "normal" } ?: 0.0
        }

        /** Is the box a block-level button as wide as its content (KnownWidth)? */
        fun hugs(properties: List<IRProperty>): Boolean = properties.any { it.type == HUGS }

        /** The step for the content of a marked [box]. */
        fun around(box: IRComponent) = ButtonContent((StyledControl.px(box.properties, TYPE) ?: 0.0).toFloat())
        fun isMarked(box: IRComponent): Boolean = box.properties.any { it.type == TYPE }
        fun unmarked(box: IRComponent): IRComponent = box.copy(properties = box.properties.filterNot { it.type == TYPE })
    }
}

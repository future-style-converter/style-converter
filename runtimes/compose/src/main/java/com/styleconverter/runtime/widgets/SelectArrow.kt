package com.styleconverter.runtime.widgets

// Wave 60, round 3. The arrow of a drop-down with an author background or border: Chrome keeps
// it (css-ui-4 §7.2 takes the frame away, not the arrow) and draws it at the end of the box, in
// the text's colour, over the padding. StyledControl marks the box; the mark is a declaration of
// this runtime, no document has it. Twin: StyleEngine/widgets/SelectArrow.swift.

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.constrainWidth
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.roundToInt

internal object SelectArrow {

    /** Room in front of the text, and behind it with the arrow, in css px. */
    const val BEFORE = 4.0
    const val ROOM = 11.0

    private const val TYPE = "RuntimeSelectArrow"
    /** The mark of a drop-down with these [options]. */
    fun mark(options: List<String>) = IRProperty(TYPE, JsonArray(options.map(::JsonPrimitive)))
    fun isMarked(c: IRComponent) = c.properties.any { it.type == TYPE }

    /**
     * A drop-down is as wide as its widest option, whichever of them it shows. Goes on the shown text, whose
     * letters are [style]; [declared] is the list of its box. Nothing for any other text.
     */
    @Composable
    fun width(declared: List<Pair<String, JsonElement?>>, style: TextStyle): Modifier {
        val options = declared.lastOrNull { it.first == TYPE }?.second as? JsonArray ?: return Modifier
        val measurer = rememberTextMeasurer()
        val widest = remember(options, style) {
            options.maxOfOrNull { measurer.measure(it.jsonPrimitive.content, style, softWrap = false).size.width } ?: 0 }
        return Modifier.layout { measurable, constraints ->
            val least = constraints.constrainWidth(widest)
            val text = measurable.measure(constraints.copy(minWidth = least))
            layout(maxOf(text.width, least), text.height) { text.place(0, 0) }
        }
    }

    /**
     * [select] with the line its own font gives it, whatever `line-height` the author sets, and 1px above and below
     * (measured in Chrome from 11 to 20px). With a declared height the line stands in the middle of that.
     */
    fun lined(select: IRComponent): IRComponent {
        if (select.properties.any { it.type == "Height" }) return select
        val size = StyledControl.px(select.properties, "FontSize") ?: return select
        val line = (size * 0.905).roundToInt() + (size * 0.212).roundToInt() + 2.0
        return select.copy(properties = select.properties.filter { it.type != "LineHeight" } +
            IRProperty("LineHeight", JsonObject(mapOf("original" to DevolvedSelect.length(line)))))
    }

    /** The colour of the arrow, or null for a box without the mark. */
    fun ink(properties: List<IRProperty>): Color? = if (properties.none { it.type == TYPE }) null else
        properties.lastOrNull { it.type == "Color" }?.let { ValueExtractors.extractColor(it.data) } ?: Color.Black

    fun draw(modifier: Modifier, ink: Color): Modifier =
        modifier.drawWithContent {
            drawContent()
            // A stroke of 2 px, 8 wide and 4 high, 3 px from the edge.
            val end = size.width - 3f * density
            val middle = size.height / 2f
            val path = Path().apply {
                moveTo(end - 8f * density, middle - 2f * density)
                lineTo(end - 4f * density, middle + 2f * density)
                lineTo(end, middle - 2f * density)
            }
            drawPath(path, ink, style = Stroke(width = 2f * density))
        }
}

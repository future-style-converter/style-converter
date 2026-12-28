package com.styleconverter.runtime.widgets

// Wave 60, round 3. A control without an author background or border keeps the native look
// (css-ui-4 §7.2), but its size and padding are the author's: `width: 75px`, `padding: 6px 20px`,
// `rows="3"`. The painted replica (UAWidgets) has one size. Such a control becomes a plain box
// like a styled one, in the frame Chrome paints: a 1px line with round corners. The browser's
// own border is 2px wide, so the pixel that is missing goes into the padding and the box keeps
// its size.
//
// The document of a page writes a control's computed style: the browser's own `2px inset` border
// and white ground arrive as declarations. [without] takes them away again.
//
// Twin: StyleEngine/widgets/NativeFrame.swift on SwiftUI.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.widgets.DevolvedSelect.gray
import com.styleconverter.runtime.widgets.DevolvedSelect.length
import com.styleconverter.runtime.widgets.StyledControl.SIDES
import com.styleconverter.runtime.widgets.StyledControl.px
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.abs

internal object NativeFrame {

    private val TEXT_TYPES = setOf("", "text", "search", "number", "email", "tel", "url", "password")
    private val SIZES = setOf("Width", "Height", "InlineSize", "BlockSize", "MinHeight", "FlexBasis", "FlexGrow")

    /** The painted replica writes in the browser's own letters. */
    private val LETTERS = setOf("FontWeight", "FontStyle", "FontSize", "FontFamily", "LetterSpacing", "TextTransform", "Color")

    private val ROUND = listOf("TopLeft", "TopRight", "BottomRight", "BottomLeft").map { IRProperty("Border${it}Radius", length(2.0)) }

    val BUTTON = StyledControl.sheet(1.0, "OUTSET", 2.0, 7.0, 239.0 / 255, listOf(IRProperty("TextAlign", JsonPrimitive("CENTER")))).map(::solid) + ROUND
    val FIELD = StyledControl.sheet(1.0, "SOLID", 2.0, 3.0, 1.0, StyledControl.FIELD_MORE) + ROUND
    /** 19px round the text of a drop-down: the line, the room of SelectArrow, and 2px behind the arrow. */
    val SELECT = StyledControl.sheet(1.0, "SOLID", 0.0, 0.0, 1.0, StyledControl.FIELD_MORE)
        .map { if (it.type == "PaddingRight") IRProperty(it.type, length(2.0)) else it } + ROUND
    val AREA = StyledControl.mono(StyledControl.sheet(1.0, "SOLID", 2.0, 2.0, 1.0, StyledControl.AREA_MORE)) + ROUND

    private fun solid(p: IRProperty) = if (p.type.startsWith("Border") && p.type.endsWith("Style")) IRProperty(p.type, JsonPrimitive("SOLID")) else p

    /** A size of its own; the replica fills a box between insets without one (UAControlStretch). */
    private fun sizes(c: IRComponent) = c.properties.any { it.type.startsWith("Padding") ||
        it.type in SIZES && ValueExtractors.extractKeyword(it.data)?.uppercase() != "AUTO" }

    private fun word(p: List<IRProperty>, type: String) = ValueExtractors.extractKeyword(p.lastOrNull { it.type == type }?.data)?.uppercase()

    /** Are the border (2px, inset or outset) and the ground the browser's own? With another ground the look is the author's. */
    private fun isBrowsers(p: List<IRProperty>): Boolean = SIDES.all { side ->
        px(p, "Border${side}Width") == 2.0 && word(p, "Border${side}Style") in setOf("INSET", "OUTSET") } &&
        p.lastOrNull { it.type == "BackgroundColor" }?.let { g -> ValueExtractors.extractColor(g.data)?.let { c -> GROUNDS.any { abs(c.red - it) < 0.002f && c.red == c.green && c.green == c.blue } } } != false

    private val GROUNDS = listOf(1f, 239f / 255f)

    /** [control] without the frame and the ground that are the browser's own. */
    fun without(control: IRComponent): IRComponent = if (!isBrowsers(control.properties)) control else
        control.copy(properties = control.properties.filterNot { p -> p.type.startsWith("Border") && !p.type.endsWith("Radius") || p.type == "BackgroundColor" })

    /** An `<input>` that is a push button (HTML §4.10.5.1). */
    fun isPush(tag: String, type: String) = tag == "input" && type in setOf("button", "submit", "reset")

    /** Does the author, or the state, ask for something the painted replica has not? */
    fun needsBox(c: IRComponent, tag: String, type: String): Boolean = when {
        // `field-sizing: content`: the replica has the size of the browser's sheet only.
        StyledControl.isContentSized(c) && (tag == "textarea" || tag == "input" && type in TEXT_TYPES || tag == "select" && !DevolvedSelect.isList(c.attrs)) -> true
        // Bold words, an icon or a picture in the label: the painted replica draws bare text only.
        tag == "button" && !c.children.isNullOrEmpty() -> true
        tag == "button" || isPush(tag, type) -> c.attrs?.disabled == true || sizes(c) || c.properties.any { StyledControl.declaredName(it) in LETTERS }
        tag == "textarea" -> c.attrs?.rows != null || c.attrs?.cols != null || sizes(c)
        tag == "input" && type in TEXT_TYPES -> c.attrs?.disabled == true || FieldLetters.count(c) != null || sizes(c)
        // Its own size or letters; the browser's padding of a list box is another.
        tag == "select" && !DevolvedSelect.isList(c.attrs) -> sizes(c) || c.properties.any { StyledControl.declaredName(it) in LETTERS }
        else -> false
    }

    /** [box] with the author's padding made one pixel larger, the pixel the drawn line is thinner; a text area's own line is 1px. */
    fun drawn(box: IRComponent, control: IRComponent): IRComponent {
        if (control._tag?.lowercase() == "textarea") return box
        val own = control.properties.filter { it.type.startsWith("Padding") }.mapTo(HashSet()) { it.type }
        return box.copy(properties = box.properties.map { p ->
            if (p.type !in own) p else px(box.properties, p.type)?.let { IRProperty(p.type, length(it + 1.0)) } ?: p })
    }

    private fun faded(c: Double, alpha: Double): JsonElement = JsonObject(mapOf("srgb" to JsonObject(
        mapOf("r" to JsonPrimitive(c), "g" to JsonPrimitive(c), "b" to JsonPrimitive(c), "a" to JsonPrimitive(alpha)))))

    /** The browser's colours of a disabled control (HTML §15.5): the text gray, and the frame and ground nearly gone. */
    fun dimmed(sheet: List<IRProperty>, tag: String?): List<IRProperty> {
        val isField = tag?.lowercase() == "input" || tag?.lowercase() == "textarea"
        return sheet.map { p -> when {
            p.type == "Color" -> IRProperty(p.type, if (isField) gray(84.0 / 255) else faded(16.0 / 255, if (tag?.lowercase() == "select") 0.5 else 0.3))
            p.type == "BackgroundColor" -> IRProperty(p.type, faded(239.0 / 255, 0.3))
            p.type.startsWith("Border") && p.type.endsWith("Color") -> IRProperty(p.type, faded(118.0 / 255, 0.3))
            else -> p
        } } + if (tag?.lowercase() == "select") listOf(IRProperty("Opacity", JsonObject(mapOf("alpha" to JsonPrimitive(0.7))))) else emptyList()
    }
}

package com.styleconverter.runtime.widgets

// Wave 60, round 7. A control that its flex box or grid stretches: a field, a drop-down, a button
// or a text area without a size of its own. The browser's own size of it is no declaration, so
// `align-items: normal` stretches it like any box (css-flexbox-1 §9.4 step 11, css-grid-2 §6.2). The painted replica
// (UAWidgets) has one size; the control becomes the plain box of NativeFrame, without the
// width of the browser's sheet, and the layout gives it one.
//
// In a row of known height it gets that height, so that its line stands in the middle.

import com.styleconverter.runtime.core.ir.AnonymousLine
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.images.PagePictures
import com.styleconverter.runtime.widgets.DevolvedSelect.length
import com.styleconverter.runtime.widgets.StyledControl.px
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** @property wide the layout gives the width. @property tall the height of the margin box, px. */
internal class ControlAsItem private constructor(private val wide: Boolean, private val tall: Double?) {

    fun needsBox(control: IRComponent, tag: String, type: String): Boolean = (wide || tall != null) && isBoxed(control, tag, type)

    /** [box], made of [control], with what the layout decides. */
    fun stretched(box: IRComponent, control: IRComponent): IRComponent {
        if (box._tag != "div" || !wide && tall == null) return box
        var list = box.properties
        // Who asks how wide the box wants to be still hears the browser's own width.
        if (wide) list = list.filter { it.type != "Width" } + listOfNotNull(ControlOwnWidth.mark(px(list, "Width"), list))
        if (tall != null && tall > 0) {
            val around = MARGINS.sumOf { px(control.properties, it) ?: 0.0 }
            val bands = if (word(list, "BoxSizing") == "BORDER_BOX") 0.0 else BANDS.sumOf { px(list, it) ?: 0.0 }
            list = list + IRProperty("Height", length((tall - around - bands).coerceAtLeast(0.0)))
            // The one line of a field stands in the middle of its height; a button has ButtonContent.
            if (control._tag?.lowercase() != "textarea" && !ButtonContent.centres(control) && box.children.isNullOrEmpty()) StyledControl.innerHeight(list)?.let { line ->
                list = list.filter { it.type != "LineHeight" } + IRProperty("LineHeight", JsonObject(mapOf("original" to length(line)))) }
        }
        return box.copy(properties = list)
    }

    companion object {
        val NONE = ControlAsItem(false, null)
        private val MARGINS = listOf("MarginTop", "MarginBottom")
        private val BANDS = listOf("PaddingTop", "PaddingBottom", "BorderTopWidth", "BorderBottomWidth")
        private val WIDTHS = setOf("Width", "InlineSize", "FlexBasis")
        private val HEIGHTS = setOf("Height", "BlockSize")

        private fun word(p: List<IRProperty>, type: String) =
            ValueExtractors.extractKeyword(p.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')

        private fun isBoxed(c: IRComponent, tag: String, type: String): Boolean = when (tag) {
            "button", "textarea" -> true
            "select" -> !DevolvedSelect.isList(c.attrs)
            else -> tag == "input" && (type in StyledControl.FIELD_TYPES || NativeFrame.isPush(tag, type))
        }

        private val STRETCH = setOf(null, "NORMAL", "STRETCH", "AUTO")

        private fun declares(c: IRComponent, names: Set<String>) = c.properties.any { it.type in names && word(listOf(it), it.type) != "AUTO" }

        /** How [parent] stretches its child [c]. */
        fun of(c: IRComponent, parent: IRComponent): ControlAsItem {
            val display = AnonymousLine.display(parent)
            if (display !in setOf("FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID") || !isBoxed(c, c._tag?.lowercase() ?: return NONE, c.attrs?.type?.lowercase() ?: "")) return NONE
            if (word(c.properties, "Position") in setOf("ABSOLUTE", "FIXED") || (word(parent.properties, "WritingMode") ?: "HORIZONTAL_TB") != "HORIZONTAL_TB") return NONE
            fun stretches(self: String, items: String, side: String) =
                (word(c.properties, self).takeIf { it != "AUTO" } ?: word(parent.properties, items)) in STRETCH &&
                    c.properties.none { it.type.startsWith("Margin$side") && word(listOf(it), it.type) == "AUTO" }
            fun side(a: String, b: String) = c.properties.none { (it.type == a || it.type == b) && word(listOf(it), it.type) == "AUTO" }
            if (display == "GRID" || display == "INLINE_GRID") return ControlAsItem(
                stretches("JustifySelf", "JustifyItems", "Inline") && side("MarginLeft", "MarginRight") && !declares(c, WIDTHS), null)
            val direction = word(parent.properties, "FlexDirection") ?: "ROW"
            if (!stretches("AlignSelf", "AlignItems", "Block")) return NONE
            if (direction.startsWith("COLUMN")) return ControlAsItem(
                word(parent.properties, "FlexWrap") in setOf(null, "NOWRAP") && side("MarginLeft", "MarginRight") && !declares(c, setOf("Width", "InlineSize")), null)
            val room = if (word(parent.properties, "FlexWrap") in setOf(null, "NOWRAP")) PagePictures.innerHeight(parent) else null
            return ControlAsItem(false, room.takeIf { side("MarginTop", "MarginBottom") && !declares(c, HEIGHTS) })
        }
    }
}

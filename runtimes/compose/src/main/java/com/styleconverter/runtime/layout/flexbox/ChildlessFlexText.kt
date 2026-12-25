// layout/flexbox — wave 56 (lane L15, unit U5): the cross-axis place of the
// text a flex container holds DIRECTLY.
//
// THE DEFECT. `<div style="display:flex; align-items:center; height:50px">
// rgb() contains none</div>` has no element children, so the renderer took
// the "empty container" path and put the text at the top. That path exists
// for the harness's own placeholder label, which is not CSS content; real
// text is: css-flexbox-1 §4 wraps each run of text directly inside a flex
// container in an anonymous flex ITEM, and §8.3 `align-items` places it
// (css-images/gradient/gradient-analogous-missing-components-004, where the
// reference centres the line in each of five 50px boxes).
//
// SCOPE. WPT capture only: on the dark stage the web harness itself demotes
// a childless flex box to `display: block` with its text at the top
// (fixtures/visual-test-controls Flex_AlignCenter), and parity there wins.
// Row direction only, where the cross axis is the vertical one, and only
// with a definite height — an auto-height line has no free space to hand out.
//
// Twin: ChildlessFlexText.swift (same gate, same answers).
package com.styleconverter.runtime.layout.flexbox

// The decoded component: text, children and declared properties.
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
// Shared readers — keyword and length wire shapes are parsed in one place.
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.types.extractLength

object ChildlessFlexText {

    /** Where the anonymous text item goes on the cross (vertical) axis. */
    enum class CrossPlace { CENTER, END }

    /**
     * The cross-axis place of [component]'s own text, or null when the box
     * keeps the frozen top-left placement (every start-like alignment, every
     * box this unit does not model).
     *
     * @param effective the inheritance-merged list (`writing-mode` inherits).
     */
    fun crossPlace(component: IRComponent, effective: List<IRProperty>): CrossPlace? {
        // Text, and nothing but text: element children are real flex items
        // and already go through the flex layout.
        if (component._text.isNullOrEmpty() || !component.children.isNullOrEmpty()) return null
        // Last declaration wins, the order the cascade leaves in the list.
        fun last(type: String) = effective.lastOrNull { it.type == type }?.data
        fun keyword(type: String) = ValueExtractors.extractKeyword(last(type))?.uppercase()?.replace('-', '_')
        // Vertical flows swap the flex axes (css-flexbox-1 §5.1): not modelled.
        if (keyword("WritingMode") !in setOf(null, "HORIZONTAL_TB")) return null
        if (keyword("Display") !in setOf("FLEX", "INLINE_FLEX")) return null
        // A column's cross axis is horizontal — not this unit's axis.
        if (keyword("FlexDirection") !in setOf(null, "ROW", "ROW_REVERSE")) return null
        // A wrapping container spreads its lines by align-content first (§8.4).
        if (keyword("FlexWrap") !in setOf(null, "NOWRAP")) return null
        // §8.3 needs free space on the line: a definite height.
        if (extractLength(last("Height")) !is LengthValue.Exact) return null
        return when (keyword("AlignItems")) {
            "CENTER" -> CrossPlace.CENTER
            "FLEX_END", "END", "SELF_END" -> CrossPlace.END
            // start / stretch / baseline put a single line at the top.
            else -> null
        }
    }
}

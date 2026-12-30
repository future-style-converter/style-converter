package com.styleconverter.runtime.layout.position

// Wave 60, round 6. In right-to-left text the inline start is the right side (css-logical-1 §4.3,
// css-writing-modes-4 §2.1). Three readers knew only the other answer: the insets of an absolute box, the
// corners of `border-start-start-radius` and `float: inline-start`. They get the physical name here, in
// the place of the logical one, so the later of the two still wins. A relative box has
// RelativeInsetPlacement, margins and paddings have their own readers.
// Wave 61: the insets of an absolute box get it in left-to-right text too: the layer that places such a box while it
// measures (AbsoluteMount) knows the four sides only, and `inset-inline-end: calc(100% - 70px)` stood at the left.
// Twin: InlineSides.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonPrimitive

internal object InlineSides {

    private val FROM_RIGHT = mapOf("InsetInlineStart" to "Right", "InsetInlineEnd" to "Left")
    private val FROM_LEFT = mapOf("InsetInlineStart" to "Left", "InsetInlineEnd" to "Right")
    private val CORNERS = mapOf("BorderStartStartRadius" to "BorderTopRightRadius", "BorderStartEndRadius" to "BorderTopLeftRadius",
        "BorderEndStartRadius" to "BorderBottomRightRadius", "BorderEndEndRadius" to "BorderBottomLeftRadius")
    private val FLOATS = mapOf("INLINE_START" to "RIGHT", "INLINE_END" to "LEFT")

    fun applied(root: IRComponent): IRComponent = applied(root, rtl = false)

    private fun applied(box: IRComponent, rtl: Boolean): IRComponent {
        val here = when (word(box, "Direction")) { "RTL" -> true; "LTR" -> false; else -> rtl }
        // Lines that run down have their start at the top: not modelled here, and neither is anything in them.
        if (word(box, "WritingMode").let { it != null && it != "HORIZONTAL_TB" }) return box
        val kids = box.children?.map { applied(it, here) }
        val own = physical(box, here)
        val same = kids == null || kids.indices.all { kids[it] === box.children[it] }
        return if (same && own === box.properties) box else box.copy(properties = own, children = if (same) box.children else kids)
    }

    private fun physical(box: IRComponent, rtl: Boolean): List<IRProperty> {
        val lifted = word(box, "Position") in setOf("ABSOLUTE", "FIXED")
        val sides = if (rtl) FROM_RIGHT else FROM_LEFT
        fun name(p: IRProperty): IRProperty? = when {
            lifted && p.type in sides -> p.copy(type = sides.getValue(p.type))
            // Every reader takes the start for the left by itself.
            !rtl -> null
            p.type in CORNERS -> p.copy(type = CORNERS.getValue(p.type))
            p.type == "Float" -> FLOATS[ValueExtractors.extractKeyword(p.data)?.uppercase()?.replace('-', '_')]?.let { p.copy(data = JsonPrimitive(it)) }
            else -> null
        }
        if (box.properties.none { name(it) != null }) return box.properties
        val named = box.properties.map { name(it) ?: it }
        // One declaration for each side is left: the last.
        return named.filterIndexed { i, p -> named.indexOfLast { it.type == p.type } == i }
    }

    private fun word(c: IRComponent, type: String) =
        ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')
}

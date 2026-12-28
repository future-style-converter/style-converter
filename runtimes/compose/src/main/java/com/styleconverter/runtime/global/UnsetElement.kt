package com.styleconverter.runtime.global

// Wave 60, round 6. `button { all: unset }`: the reset of a page's own buttons and links. It takes the
// browser's sheet away too (css-cascade-4 §7.3.3): no frame, no colour of a link, no size of a heading,
// and `display: inline`. All of that hangs on the tag, so the element becomes a plain span with what is
// declared after the reset; AllReset has already dropped what comes before it. Twin: UnsetElement.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonPrimitive

internal object UnsetElement {

    /** What draws its content whatever the sheet says: fields and pictures. */
    private val REPLACED = setOf("input", "select", "textarea", "meter", "progress", "img", "video", "canvas", "svg",
        "object", "embed", "iframe", "br", "hr", "option")

    fun applied(root: IRComponent): IRComponent {
        val kids = root.children?.map(::applied)
        val box = if (kids == null || kids.indices.all { kids[it] === root.children!![it] }) root else root.copy(children = kids)
        val tag = box._tag?.lowercase() ?: return box
        val at = box.properties.indexOfLast(::isUnset)
        if (at < 0 || tag == "span" || tag in REPLACED) return box
        val kept = box.properties.filterIndexed { i, p -> i > at || p.type in AllReset.EXEMPT_TYPES }
        // A button is laid out as a block inside whatever its `display` says (HTML §15.5.2): its padding makes the line higher.
        val block = if (tag == "button" && kept.none { it.type == "Display" }) listOf(IRProperty("Display", JsonPrimitive("INLINE_BLOCK"))) else emptyList()
        return box.copy(_tag = "span", properties = kept + block)
    }

    private fun isUnset(p: IRProperty) = p.type == "All" && ValueExtractors.extractKeyword(p.data)?.uppercase() == "UNSET"
}

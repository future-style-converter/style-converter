package com.styleconverter.runtime.widgets

// Wave 58 (lane L29, U2) — the line space of a lone control that carries its
// used size.
//
// A lone control stands on a line box (UAWidgetBlockLine). The mount hook adds
// that space as padding INSIDE the control's box, which a declared height leaves
// no room for, so css-ui/appearance-progress-bar-002 (a <progress> baked with
// `width 160px; height 16px`) sat 3px too high. The space belongs outside the box
// and outside its margins, which the parent has already collapsed.
//
// Only a control at its NATURAL height, since the line metrics are those of the
// natural box, and only one that is inline-level on the wire: a flex or grid
// item is blockified (css-display-3 §2.7) and stands on no line.
// Twin: UADeclaredControlLead.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.types.extractLength
import com.styleconverter.runtime.layout.UAWidgetBlockLine

object UADeclaredControlLead {

    /** The space to put around [component], or null when it stands on no line. */
    fun of(component: IRComponent): UAWidgetBlockLine.Lead? {
        val height = px(component, "Height") ?: return null
        val spec = UAWidgetsResolve.resolve(component) ?: return null
        // A label's width does not change the height, so no font is needed.
        if (height != UAWidgetsGeometry.intrinsicSize(spec) { 0f }.second.toDouble()) return null
        if (keyword(component, "BoxSizing") != "BORDER_BOX") return null
        if (keyword(component, "Display")?.startsWith("INLINE") != true) return null
        if (keyword(component, "Position") in setOf("ABSOLUTE", "FIXED")) return null
        if (keyword(component, "Float").let { it != null && it != "NONE" }) return null
        if (component.properties.any { it.type == "VerticalAlign" }) return null
        return UAWidgetsResolve.blockLead(component, heightIsNatural = true)
    }

    private fun px(c: IRComponent, type: String): Double? =
        c.properties.lastOrNull { it.type == type }?.data
            ?.let { (extractLength(it) as? LengthValue.Exact)?.px }

    private fun keyword(c: IRComponent, type: String): String? =
        c.properties.lastOrNull { it.type == type }?.data
            ?.let { ValueExtractors.extractKeyword(it)?.uppercase()?.replace('-', '_') }
}

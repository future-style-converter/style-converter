package com.styleconverter.runtime.widgets

// Wave 60, round 6. `input[type=checkbox] { width: 30px; height: 30px }`: Chrome draws a check box or
// a radio button as large as its box, by the shorter side, in the middle (css-ui-4 §7.2). The picture
// of the runtime is 13px. Twin: CheckSize.swift.

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors

internal object CheckSize {

    private const val PICTURE = 13f

    /** How much larger than its 13px the mark is, or null when it is no mark or has no width and height of its own. */
    fun scale(kind: UAWidgetsGeometry.Kind, properties: List<IRProperty>): Float? {
        if (kind != UAWidgetsGeometry.Kind.CHECKBOX && kind != UAWidgetsGeometry.Kind.RADIO) return null
        fun px(type: String) = ValueExtractors.extractDp(properties.lastOrNull { it.type == type }?.data)?.value
        val side = minOf(px("Width") ?: return null, px("Height") ?: return null)
        return (side / PICTURE).takeIf { side > 0f && side != PICTURE }
    }
}

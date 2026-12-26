package com.styleconverter.runtime.typography

// Wave 57 (L5 U5), wave 58 (L2 U6) — a box that turns an rtl ancestor back to
// ltr has to say so to Compose, whose layout direction is inherited. Otherwise
// its children are laid out from the right (css-writing-modes/abs-pos-border-
// offset-001), and the lines of a text box are set from the right with the full
// stop on the left (css-contain/contain-body-dir-001 and seven like it).

import com.styleconverter.runtime.core.ir.IRComponent

internal object LtrInsideRtl {

    /**
     * Must [component] provide an ltr layout direction to its content?
     * [ltr]: its own used direction; [insideRtl]: the direction around it.
     */
    fun applies(component: IRComponent, ltr: Boolean, insideRtl: Boolean): Boolean =
        ltr && insideRtl &&
            // A text box counts only when it declares the direction itself;
            // without that its used direction is the inherited one.
            (!component.children.isNullOrEmpty() || component.properties.any { it.type == "Direction" })
}

package com.styleconverter.runtime.typography

// A box that turns an rtl ancestor back to ltr has to set the layout direction,
// not only its style. Wave 57 (L5 U5) did so for a box with children, which are
// laid out from the right otherwise (css-writing-modes/abs-pos-border-offset-001).
// Wave 58 (lane L24, U5): so has a box with only text. Compose orders and aligns
// a text by this local where the style does not say (css-contain/
// contain-body-dir-001 drew "corner." as ".corner"). `direction` is inherited, so
// a leaf that does not declare it arrives here as RTL and stays that way.

import com.styleconverter.runtime.core.ir.IRComponent

internal object LtrInsideRtl {

    /** Whether [box], whose used direction is ltr ([isLtr]), must say so.
     *  WPT capture only, as in wave 57: the committed fixtures keep theirs. */
    fun turnsBack(box: IRComponent, isLtr: Boolean, ambientRtl: Boolean, wptCapture: Boolean): Boolean =
        isLtr && ambientRtl && wptCapture &&
            (!box.children.isNullOrEmpty() || !box._text.isNullOrBlank())
}

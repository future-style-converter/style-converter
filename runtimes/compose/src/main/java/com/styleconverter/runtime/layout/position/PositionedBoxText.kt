package com.styleconverter.runtime.layout.position

// Wave 57 — where the own text of a `position: relative` box stands when all its
// child elements are absolutely positioned.
//
// ComponentRenderer drew such a box as a column: first the text, then a Box with
// the positioned children. Their containing block (CSS 2.1 §10.1: the padding
// box) therefore began BELOW the text, and `top: 0` meant "under the first line":
// css-values/ch-unit-001 left a red strip as high as one line, and
// css-tables/abspos-container-change-dynamic-001 left the letter B uncovered.
//
// Out-of-flow boxes take no room (§9.3.1), so the text and the children share
// one origin: the text becomes the first content of that same Box. Appendix E
// keeps the text (step 7) under the children (step 8) by their order.
//
// NOT for a child without `top` and `bottom`: its static position (§10.6.4) is
// where it would stand in the flow, i.e. after the text, which the column gives.
//
// The SwiftUI twin needs nothing: it overlays positioned children on the content.

import com.styleconverter.runtime.core.ir.IRComponent

internal object PositionedBoxText {

    /** Does the text belong inside the Box that holds [children]? */
    fun sharesOrigin(children: List<IRComponent>?): Boolean =
        // No child: the text is the whole content and has no Box to go to.
        !children.isNullOrEmpty() && children.all(::placedByItsInsets)

    /** Out of flow, with a block-axis inset that places it. */
    private fun placedByItsInsets(child: IRComponent): Boolean {
        // The extractor the child's own offset is read with, so both agree on
        // what counts as declared (`auto` and unresolved calc() are null).
        val config = PositionExtractor.extractPositionConfig(child.properties.map { it.type to it.data })
        return config.isAbsolutelyPositioned && (config.resolvedTop != null || config.resolvedBottom != null)
    }
}

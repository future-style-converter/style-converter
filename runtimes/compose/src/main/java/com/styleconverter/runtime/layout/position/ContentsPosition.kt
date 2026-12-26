package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.renderer.ContentsUnboxing

/**
 * `position` on a `display: contents` element does nothing: css-display-3 §2.7
 * blockifies an absolute or fixed box but exempts the display types that make
 * no box (none, contents). css-display/display-contents-oof-001 and -002 were
 * sent to the page corner as a red box instead of leaving the word in the flow.
 *
 * The declarations are dropped before anything classifies the document, so the
 * lift, the positioned-ancestor chain and ContentsUnboxing all see one answer.
 * Twin: SwiftUI ContentsPosition.swift.
 */
object ContentsPosition {
    /** What only a positioned box reads (`z-index` too: it applies to positioned boxes). */
    private val POSITIONING = setOf("Position", "Top", "Right", "Bottom", "Left", "InsetBlockStart",
        "InsetBlockEnd", "InsetInlineStart", "InsetInlineEnd", "ZIndex")

    /** The composed canvas's roots; the same instances where nothing is dropped. */
    fun rewrite(roots: List<IRComponent>): List<IRComponent> = roots.map(::deep)

    private fun deep(c: IRComponent): IRComponent {
        val kids = c.children?.map(::deep)
        val same = kids == null || kids.indices.all { kids[it] === c.children[it] }
        // A state or media bucket could change `display` later: leave such a box alone.
        val drop = ContentsUnboxing.isDisplayContents(c.properties) &&
            c.selectors.isEmpty() && c.media.isEmpty() && c.properties.any { it.type in POSITIONING }
        if (same && !drop) return c
        val own = if (drop) c.properties.filterNot { it.type in POSITIONING } else c.properties
        return c.copy(properties = own, children = kids)
    }
}

package com.styleconverter.runtime.content

// Wave 60, round 6. `::before { content: "72"; display: grid; place-items: center }`, the number
// in a ring: the text of a flex or grid container is an anonymous item (css-flexbox-1 §4,
// css-grid-1 §6), and only an item is placed by `align-items` and its kin. A generated box is the
// one container whose text no other rewrite makes into an item.
// Twin: PseudoItems.swift on SwiftUI.

import com.styleconverter.runtime.core.ir.AnonymousLine
import com.styleconverter.runtime.core.ir.IRComponent

internal object PseudoItems {

    private val CONTAINERS = setOf("FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID")
    private val PLACES = setOf("AlignItems", "JustifyItems", "AlignContent")

    /** [box] with its text as an item, when something in it places items. [justified]: `justify-content` alone is enough,
     *  which PseudoBoxFold leaves as it was (css-pseudo/before-as-flex-container). */
    fun placed(box: IRComponent, justified: Boolean = false): IRComponent {
        if (box._text.isNullOrBlank() || !box.children.isNullOrEmpty() || AnonymousLine.display(box) !in CONTAINERS) return box
        if (box.properties.none { it.type in PLACES || justified && it.type == "JustifyContent" }) return box
        return box.copy(_text = null, children = listOf(AnonymousLine.line(box, null, box._text, null, box.lang)))
    }
}

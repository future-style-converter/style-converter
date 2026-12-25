package com.styleconverter.runtime.core.renderer

import com.styleconverter.runtime.core.ir.IRComponent

/**
 * Wave 56 — which children of a vertical container are bare text on ONE line,
 * and so must not be stacked as blocks: the per-child half of the
 * text-only-leaves guard of the vertical block-flow seam.
 *
 * SwiftUI twin: Renderer/VerticalInlineLeaf.swift, rule for rule.
 */
internal object VerticalInlineLeaf {
    /**
     * True for a childless text box the document gives no `display`: the
     * producer writes an inline text box that way (the options of a
     * select-appearance-none-vertical list).
     */
    fun isInline(child: IRComponent): Boolean {
        // A box with children is a container, not a run.
        if (!child.children.isNullOrEmpty() || child._text.isNullOrEmpty()) return false
        // The UA sheet makes an `<li>` a `list-item`, which is block-level
        // (HTML §15.3.7, css-display-3 §2.1), so a vertical list puts its items
        // side by side (css-writing-modes-4 §6). Taken for inline text, each
        // item went one box height further down, out of its box.
        if (child._tag?.lowercase() == "li") return false
        // An authored display is judged by the caller's own keyword test.
        return child.properties.none { it.type == "Display" }
    }
}

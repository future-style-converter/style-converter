package com.styleconverter.runtime.spacing

// ── Wave 60 — is a child inline-level? ───────────────────────────────────
// By its `display`, else by the tag's own (HTML §15.3). The lines of boxes
// (layout/BoxLine) and the margin walk (BlockMarginRun) ask here, so both cut a
// container at the same places. Twin: BlockMarginRun.isInline on SwiftUI.

import com.styleconverter.runtime.core.ir.AnonymousLine
import com.styleconverter.runtime.core.ir.IRComponent

internal object InlineLevel {

    private val DISPLAYS = setOf("INLINE", "INLINE_BLOCK", "INLINE_FLEX", "INLINE_GRID", "INLINE_TABLE", "CONTENTS")

    /** Tags that are inline-level while they declare no `display`. */
    private val TAGS = setOf(
        "a", "abbr", "b", "bdi", "bdo", "br", "cite", "code", "data", "del", "dfn", "em", "i", "img", "ins", "kbd",
        "label", "mark", "q", "ruby", "s", "samp", "small", "span", "strong", "sub", "sup", "time", "tt", "u", "var",
        "button", "input", "select", "textarea", "meter", "progress", "video", "canvas", "svg", "object", "embed", "iframe",
    )

    fun holds(child: IRComponent): Boolean =
        AnonymousLine.display(child)?.let { it in DISPLAYS } ?: (child._tag?.lowercase() in TAGS)
}

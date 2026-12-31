package com.styleconverter.runtime.layout

// Wave 62 — `display: inline-block` with blocks in it.
//
// Outside it is an atom on a line, inside it is a block container (css-display-3 §2.4): two paragraphs stand below
// each other. The renderer sorts it with `inline`, whose children it lays in a row, so the second paragraph stood
// beside the first, and the place of a menu below a button was looked for there too.
// Twin: StyleEngine/layout/InlineBlockFlow.swift.

import com.styleconverter.runtime.core.ir.AnonymousLine
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.spacing.InlineLevel

internal object InlineBlockFlow {

    /** Is [box] an inline-block with a block-level child in its flow, in horizontal lines? */
    fun stacks(box: IRComponent): Boolean = AnonymousLine.display(box) == "INLINE_BLOCK" && horizontal(box) &&
        // A child with vertical lines has no baseline for the line around the box (css-align-3 9.1); a column would give it one.
        box.children.orEmpty().all(::horizontal) &&
        box.children.orEmpty().any { child ->
            !ComponentRenderer.isOutOfFlowChild(child.properties) && AnonymousLine.display(child) != "NONE" &&
                // A float is taken out of the lines, and has a rule of its own.
                (keyword(child, "Float") ?: "NONE") == "NONE" && !InlineLevel.holds(child)
        }

    private fun horizontal(box: IRComponent): Boolean = (keyword(box, "WritingMode") ?: "HORIZONTAL_TB") == "HORIZONTAL_TB"

    private fun keyword(box: IRComponent, type: String): String? =
        ValueExtractors.extractKeyword(box.properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')
}

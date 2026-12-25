package com.styleconverter.runtime.core.renderer

// Wave 56 — wires: css-counter-styles/counter-style-at-rule/disclosure-styles
// and css-writing-modes/forms/select-appearance-none-vertical-lr. Swift twin:
// VerticalRtlFlowTests.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VerticalInlineLeafTest {

    private fun prop(type: String, keyword: String) = IRProperty(type, JsonPrimitive(keyword))

    @Test
    fun `list items are blocks and bare text is not`() {
        fun child(tag: String, vararg own: IRProperty) =
            IRComponent("c", "c", own.toList(), _text = "x", _tag = tag)
        assertFalse(VerticalInlineLeaf.isInline(child("li", prop("ListStyleType", "disclosure-open2"))))
        // select-appearance-none-vertical-lr/-rl: must keep their one line.
        assertTrue(VerticalInlineLeaf.isInline(child("option")))
        assertFalse(VerticalInlineLeaf.isInline(child("p", prop("Display", "BLOCK"))))
    }
}

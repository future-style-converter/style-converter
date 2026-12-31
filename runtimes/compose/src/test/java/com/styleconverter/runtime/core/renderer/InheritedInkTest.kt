package com.styleconverter.runtime.core.renderer

// Wave 57 (lane L5, U4) — a text leaf paints the colour it inherited.
// Wire: css-tables/absolute-tables-008 (a `color: transparent` table, the text
// in a `td` without a colour). Swift twin: InheritedInkTests.swift, which also
// draws it; the web half is ComponentRenderer.wptInk.test.tsx.

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InheritedInkTest {

    @Test
    fun `an inherited colour is painted in WPT capture`() {
        assertFalse(InheritedInk.withheld(inheritedOnly = true, wptCapture = true, sourceTag = "td"))
        assertFalse(InheritedInk.withheld(inheritedOnly = true, wptCapture = true, sourceTag = null))
    }

    @Test
    fun `the fixture stage keeps its contrast colour`() {
        assertTrue(InheritedInk.withheld(inheritedOnly = true, wptCapture = false, sourceTag = "td"))
    }

    @Test
    fun `an own or absent colour is never withheld`() {
        assertFalse(InheritedInk.withheld(inheritedOnly = false, wptCapture = true, sourceTag = "a"))
        assertFalse(InheritedInk.withheld(inheritedOnly = false, wptCapture = false, sourceTag = null))
    }

    @Test
    fun `tags the UA colours itself do not take the parent colour`() {
        for (tag in listOf("mark", "MARK", "button", "input", "select", "option", "textarea")) {
            assertTrue(tag, InheritedInk.withheld(inheritedOnly = true, wptCapture = true, sourceTag = tag))
        }
    }

    /** Wave 62: `<nav style="color: #fff"><a>Account</a>` is white. A link (`:link`) brings its blue as its own colour. */
    @Test
    fun `an anchor takes the parent colour`() {
        assertFalse(InheritedInk.withheld(inheritedOnly = true, wptCapture = true, sourceTag = "a"))
    }

    @Test
    fun `the renderer asks this rule and the leaf reads its answer`() {
        // The call site needs a device to run; its wiring is pinned in source.
        val source = File("src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt").readText()
        assertTrue(source.contains("val colorIsInheritedOnly = InheritedInk.withheld("))
        assertTrue(source.contains("LocalColorIsInheritedOnly provides colorIsInheritedOnly"))
    }
}

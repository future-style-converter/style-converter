package com.styleconverter.runtime.page

// Wave 60, round 5: `inherit` on ordinary pages. The document is one of Check4Rows; the test was seen
// failing without its rule.

import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.renderer.InheritKeyword
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InheritOnPagesTest {

    /** css-cascade-4 §7.3: the parent's value, for every inherited property and not the colour alone. */
    @Test fun inheritTakesTheParentsValue() {
        val row = PageExcerpts.root(Check4Rows.inheritedFont)
        val link = row.children!!.first()
        assertEquals(setOf("FontFamily", "FontSize", "LineHeight", "FontStretch", "LetterSpacing"),
            link.properties.filter { it.type != "Generic" }.map { it.type }.toSet())
        assertTrue(link.properties.filter { it.type == "FontSize" || it.type == "LineHeight" }.all(InheritKeyword::takes))
        assertFalse(row.properties.any(InheritKeyword::takes))
        val merged = ComponentRenderer.mergeInherited(row.properties, link.properties)
        listOf("FontSize", "LineHeight").forEach { type ->
            assertEquals(row.properties.last { it.type == type }.data, merged.last { it.type == type }.data) }
    }
}

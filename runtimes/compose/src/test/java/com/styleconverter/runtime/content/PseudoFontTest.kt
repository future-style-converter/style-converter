package com.styleconverter.runtime.content

import com.styleconverter.runtime.page.PlacedRows.all
import com.styleconverter.runtime.page.PlacedRows.box
import com.styleconverter.runtime.page.PlacedRows.pseudo
import com.styleconverter.runtime.page.PlacedRows.tree
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wave 62 — the `font` shorthand on generated content (css-fonts-4 §2.7). */
class PseudoFontTest {

    private fun written(font: String) = PseudoFont.longhands(font)?.values?.joinToString(" | ")

    @Test fun `the shorthand is its five longhands`() {
        assertEquals("normal | bold | 48px | 48px | Arial", written("bold 48px/48px Arial"))
        assertEquals("italic | 600 | 1.5em | 1.2 | 'Open Sans', serif", written("600 italic 1.5em / 1.2 'Open Sans', serif"))
        assertEquals("normal | normal | 18px | normal | Arial", written("normal large Arial !important"))
    }

    @Test fun `words that stand for all of it`() {
        assertEquals(emptyMap<String, String>(), PseudoFont.longhands("inherit"))
        // A font of the system, and what is no `font` at all: a size without a family.
        assertNull(written("caption"))
        assertNull(written("bold 12px"))
    }

    @Test fun `the box is drawn with it, and what follows the shorthand holds`() {
        fun quote(css: String) = all(tree(box("q", null, """Position="RELATIVE"""", pseudo("before", "position:absolute;left:4px;$css", "x") + ""","text":"Less"""")))
            .first { it.id == "q::before" }.properties.associate { it.type to it.data }
        val drawn = quote("font-weight:300;font:bold 48px/48px Arial;font-size:40px")
        assertEquals("700", drawn["FontWeight"].toString())
        assertEquals("40.0", (drawn["FontSize"] as JsonObject)["px"].toString())
        assertTrue(drawn["LineHeight"].toString(), "48" in drawn["LineHeight"].toString())
        assertTrue(quote("font-weight:300;font:inherit").keys.none { it.startsWith("Font") })
    }
}

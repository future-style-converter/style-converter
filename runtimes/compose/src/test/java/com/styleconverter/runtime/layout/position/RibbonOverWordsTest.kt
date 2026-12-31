package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.page.PlacedRows.box
import com.styleconverter.runtime.page.PlacedRows.pseudo
import com.styleconverter.runtime.page.PlacedRows.tree
import org.junit.Assert.assertEquals
import org.junit.Test

/** Wave 62 — an absolute box without an inset covers the words behind it (CSS 2.2 appendix E, step 8). */
class RibbonOverWordsTest {

    private fun covers(css: String, words: String = "", text: String = """"meta":{"sourceTag":"p"},"text":"Deal"""") = tree(
        box("slot", null, "", pseudo("before", "position:absolute;background:#909$css", "New")), box("w", "slot", words, text))
        .let { slot -> StaticPlace.coversTheRest(slot.children!!.first { it.id == "slot::before" }, slot) }

    @Test fun `it does, unless something else has a say in the order`() {
        assertEquals(true, covers(""))
        assertEquals(false, covers(";z-index:0"))
        assertEquals(false, covers("", words = """Position="RELATIVE""""))
        assertEquals(false, covers("", words = """Opacity={"alpha":0.5}"""))
    }
}

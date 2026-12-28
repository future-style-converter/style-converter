package com.styleconverter.runtime.page

// Wave 60, round 5: generated boxes. Every document is one of Check4Rows;
// each test was seen failing without its rule.

import com.styleconverter.runtime.core.ir.IRComponent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeneratedOnPagesTest {

    private fun row(doc: String) = PageExcerpts.root(doc)
    private fun first(doc: String) = row(doc).children!!.first()

    /** css-text-3 §4.1.1, CSS 2.1 §9.4.2: a clearfix with `content: " "` makes no line. */
    @Test fun aClearfixWithASpaceMakesNoLine() {
        val box = first(Check4Rows.clearfix)
        assertEquals(listOf("inner block"), box.children!!.map { it._text })
        assertTrue(box.pseudos.orEmpty().values.none { "\"_text\":\" \"" in it.toString() })
    }

    /** `order` places a generated box like any item (css-flexbox-1 §5.4). */
    @Test fun aGeneratedBoxHasItsOrder() {
        val items = com.styleconverter.runtime.core.renderer.ComponentRenderer.sortByOrder(first(Check4Rows.orderedPseudo).children!!)
        assertEquals(listOf("one", "B", "three"), items.map { it._text })
    }
}

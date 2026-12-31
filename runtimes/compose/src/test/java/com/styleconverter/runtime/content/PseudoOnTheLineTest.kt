package com.styleconverter.runtime.content

import com.styleconverter.runtime.layout.position.AncestorLift
import com.styleconverter.runtime.page.PlacedRows.all
import com.styleconverter.runtime.page.PlacedRows.box
import com.styleconverter.runtime.page.PlacedRows.pseudo
import com.styleconverter.runtime.page.PlacedRows.tree
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Wave 62 — an absolute `::after` without a `top` stands on the line of the words (CSS 2.1 §10.6.4). */
class PseudoOnTheLineTest {

    private fun crumb(css: String) = tree(box("li", null, """Position="RELATIVE""""),
        box("a", "li", "", """"text":"Home","meta":{"sourceTag":"a"},""" + pseudo("after", "position:absolute;$css", "/"))).children!!.single()

    @Test fun `it is a member of the line`() {
        val a = crumb("right:4px")
        assertEquals(listOf("Home", null), a.runs!!.map { it.text })
        assertEquals("a::after", a.runs!![1].child)
        val li = tree(box("li", null, """Position="RELATIVE"""")).copy(children = listOf(a))
        val whole = AncestorLift.resolve(li)
        assertEquals("a::after", whole.children!!.last().id)
        // What asks for the place stands among the words, without a size and not as a block below them.
        assertEquals("a::after" + AncestorLift.PLACE, all(whole.children!!.first()).last().id)
        assertEquals("a::after" + AncestorLift.PLACE, whole.children!!.first().runs!![1].child)
    }

    /** Neither inset: `CPU <em class=flag>HOT</em>` stands behind the words, and so does the generated box. */
    @Test fun `without any inset it asks for both`() {
        val whole = AncestorLift.resolve(tree(box("li", null, """Position="RELATIVE"""")).copy(children = listOf(crumb("color:red"))))
        val place = whole.children!!.last().staticPlace!!
        assertEquals("a::after" to (true to true), whole.children!!.last().id to (place.x to place.y))
    }

    /** `display: block` is a line of its own; a box with both insets asks nobody. */
    @Test fun `any other stays as it was`() {
        assertNull(crumb("right:4px;display:block").runs)
        assertNull(crumb("right:4px;top:0").runs)
    }
}

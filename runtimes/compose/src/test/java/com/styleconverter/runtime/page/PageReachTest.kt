package com.styleconverter.runtime.page

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wave 64: the boxes that can hang below the page, and the body's margin that meets its first block's. Twin: PageReachTests.swift. */
class PageReachTest {
    private fun roots(vararg components: String): List<IRComponent> = SlotComposer.compose(
        IRDocumentDecoder.decode("""{"irVersion":2,"minReaderVersion":2,"components":[${components.joinToString()}]}"""))

    private fun box(id: String, properties: String = "", parent: String? = null, role: String? = null) =
        """{"id":"$id","name":"$id",${role?.let { "\"meta\":{\"role\":\"$it\"}," } ?: ""}"properties":[$properties]${parent?.let { ",\"slot\":{\"parent\":\"$it\"}" } ?: ""}}"""

    private fun p(type: String, word: String) = """{"type":"$type","data":"$word"}"""
    private val high = """{"type":"Height","data":{"type":"length","original":{"v":100,"u":"VH"}}}"""
    private val auto = """{"type":"Height","data":{"type":"auto"}}"""

    @Test
    fun `what stands in a box with a height can hang out of it`() {
        assertEquals(setOf("text", "more"), PageReach.boxes(roots(box("body", high), box("text", "", "body"), box("more", "", "body"), box("in", "", "text"))))
        assertEquals(emptySet<String>(), PageReach.boxes(roots(box("body", auto), box("text", "", "body"))))
        assertEquals(emptySet<String>(), PageReach.boxes(roots(box("body"), box("text", "", "body"))))
        assertNull(PageReach.of(roots(box("body"), box("text", "", "body"))))
    }

    @Test
    fun `an item of a row takes its height and gives it on`() {
        assertEquals(setOf("nav", "link"), PageReach.boxes(roots(box("body", "$high,${p("Display", "FLEX")}"), box("nav", "", "body"), box("link", "", "nav"))))
    }

    @Test
    fun `absolute boxes count, fixed and hidden ones do not, and a clip ends it`() {
        assertEquals(setOf("a"), PageReach.boxes(roots(box("a", p("Position", "ABSOLUTE")), box("f", p("Position", "FIXED")), box("n", p("Display", "NONE")), box("x", p("Position", "ABSOLUTE"), "n"))))
        for (cut in listOf(p("OverflowY", "AUTO"), p("OverflowX", "HIDDEN") + "," + p("OverflowY", "HIDDEN"), p("Contain", "STRICT"), """{"type":"Contain","data":["LAYOUT","PAINT"]}"""))
            assertEquals(cut, emptySet<String>(), PageReach.boxes(roots(box("w", "$high,$cut"), box("t", "", "w"))))
        assertTrue("t" in PageReach.boxes(roots(box("w", "$high,${p("OverflowY", "VISIBLE")}"), box("t", "", "w"))))
        // What is in a sticky box moves while the page scrolls: the box alone says where it ends.
        assertEquals(setOf("s"), PageReach.boxes(roots(box("w", high), box("s", high + "," + p("Position", "STICKY"), "w"), box("t", p("Position", "ABSOLUTE"), "s"))))
    }

    /** A side menu that is `fixed` on a wide screen only, as the last block of a page one screen high: a phone could not scroll to its end. */
    @Test
    fun `a media block that does not hold here leaves no box out`() {
        fun media(box: String, query: String, said: String) = box.dropLast(1) + ""","media":[{"query":"$query","properties":[$said]}]}"""
        fun reach(wide: Float, vararg all: String) = PageReach.boxes(com.styleconverter.runtime.layout.position.PlacedInForce.page(roots(*all), wide, false))
        val menu = arrayOf(box("body", high), media(box("nav", "", "body"), "(min-width: 900px)", p("Position", "FIXED")))
        assertEquals(setOf("nav"), reach(390f, *menu))
        assertEquals(emptySet<String>(), reach(1000f, *menu))
        val hidden = arrayOf(box("body", high), media(box("nav", p("Display", "NONE"), "body"), "(max-width: 600px)", p("Display", "BLOCK")))
        assertEquals(setOf("nav"), reach(390f, *hidden))
        assertEquals(emptySet<String>(), reach(1000f, *hidden))
    }

    @Test
    fun `the empty box of the body lets the margins through`() {
        val flow = roots(box("body", role = "body-root"), box("h1"))
        val plans = listOf(RootStackMargin(0f, 0f, stripDeclared = false), RootStackMargin(21f, 21f, stripDeclared = false))
        val meeting = MeetingMargins(above = 20f)
        assertEquals(listOf(0f, 1f, 21f), collapsedRootStackGapsPx(PageBodyMargin.letThrough(plans, flow, meeting), meeting))
        assertEquals("a test picture keeps its plans", plans, PageBodyMargin.letThrough(plans, flow, MeetingMargins()))
    }

    private fun meeting(body: String, first: String, last: String = "", framed: Boolean = false, min: Boolean = false): Pair<Float, Float> {
        val r = roots(box("body", body, role = "body-root"), box("a", first), box("z", last))
        return PageBodyMargin.meeting(r, r.first(), top = 20f, bottom = 12f, framedTop = framed, framedBottom = framed, hasMinHeight = min).let { it.above to it.below }
    }

    @Test
    fun `the margins of a plain body meet those of its blocks`() {
        assertEquals(20f to 12f, meeting("", ""))
        assertEquals(20f to 12f, meeting(p("Display", "BLOCK"), p("Display", "FLEX")))
        assertEquals("a frame stands between them", 0f to 0f, meeting("", "", framed = true))
        assertEquals("a minimum height ends the body lower", 20f to 0f, meeting("", "", min = true))
        assertEquals("a button is on a line", 0f to 12f, meeting("", p("Display", "INLINE_BLOCK")))
        assertEquals("a float is not in the flow", 20f to 12f, meeting("", "", last = p("Float", "LEFT")))
        // `<a class="skip" style="position: absolute">` before the title, and a fixed button behind the last block.
        val placed = roots(box("body", role = "body-root"), box("a", p("Position", "ABSOLUTE") + "," + p("Display", "INLINE_BLOCK")), box("b"), box("z", p("Position", "FIXED") + "," + p("Display", "INLINE_FLEX")))
        assertEquals("nor is a placed box", MeetingMargins(20f, 12f), PageBodyMargin.meeting(placed, placed.first(), 20f, 12f, false, false, false))
        val picture = roots(box("body", role = "body-root"), box("a").replace("\"properties\"", "\"meta\":{\"sourceTag\":\"img\"},\"properties\""))
        assertEquals("a picture is on a line by its tag", MeetingMargins(), PageBodyMargin.meeting(picture, picture.first(), 20f, 12f, false, false, false))
        for (closed in listOf(p("Display", "FLOW_ROOT"), p("Display", "FLEX"), p("Position", "ABSOLUTE"), p("Contain", "LAYOUT"), p("Float", "LEFT")))
            assertEquals(closed, 0f to 0f, meeting(closed, ""))
        assertEquals(MeetingMargins(), PageBodyMargin.meeting(roots(box("a")), null, 20f, 20f, false, false, false))
    }

    @Test
    fun `only what goes beyond the body's margin is left for the gap`() {
        fun gaps(above: Float, top: Float, bottom: Float = 0f, below: Float = 0f) =
            collapsedRootStackGapsPx(listOf(RootStackMargin(top, bottom, stripDeclared = false)), MeetingMargins(above, below))
        assertEquals(listOf(1f, 0f), gaps(above = 20f, top = 21f))
        assertEquals(listOf(0f, 0f), gaps(above = 40f, top = 21f))
        assertEquals(listOf(-10f, 0f), gaps(above = 20f, top = -10f))
        assertEquals("5 px less than 20 stand there, -5 are drawn", listOf(20f, 0f), gaps(above = -5f, top = 20f))
        assertEquals(listOf(21f, 16f), gaps(above = 0f, top = 21f, bottom = 16f))
        assertEquals(listOf(0f, 4f), gaps(above = 0f, top = 0f, bottom = 16f, below = 12f))
        assertEquals(listOf(0f, 0f), gaps(above = 0f, top = 0f, bottom = 10f, below = 12f))
    }
}

package com.styleconverter.runtime.page

// Wave 60, round 3 (lane android), unit 1: ::before and ::after of ordinary pages.
// Every document is CheckerRows' or the test's own words; each test was seen failing without its rule.

import com.styleconverter.runtime.content.PseudoDeclarations
import com.styleconverter.runtime.core.ir.IRComponent
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PagePseudoRoundTest {

    private fun all(c: IRComponent): List<IRComponent> = listOf(c) + c.children.orEmpty().flatMap(::all)
    private fun pseudo(doc: String, end: String = "::before") = all(PageExcerpts.root(doc)).first { it.id.endsWith(end) }

    /** css-syntax-3 §9: a declaration nobody reads is lost alone; the others stay. */
    @Test fun oneUnknownDeclarationIsLostAlone() {
        val typed = PseudoDeclarations.typed(JsonObject(mapOf("font-weight" to JsonPrimitive("bold"),
            "shape-margin" to JsonPrimitive("3px"), "padding" to JsonPrimitive("2px 6px"))), "before")
        assertEquals(setOf("FontWeight", "PaddingTop", "PaddingRight", "PaddingBottom", "PaddingLeft"), typed.map { it.type }.toSet())
    }

    /** `.new::before { content: "New"; font-weight: bold }`: the text has the box. */
    @Test fun boldTextBefore() {
        val before = pseudo(CheckerRows.boldBefore)
        assertTrue(!before._text.isNullOrBlank())
        assertTrue(before.properties.any { it.type == "FontWeight" })
    }

    /** An empty box with a width, a height and a ground. */
    @Test fun emptyBoxWithASize() {
        val before = pseudo(CheckerRows.sizedBefore)
        assertTrue(PageExcerpts.px(before, "Width")!! > 0 && PageExcerpts.px(before, "Height")!! > 0)
        assertTrue(before.properties.any { it.type == "BackgroundColor" })
    }

    /** css-content-3 §2: `content: url()` is a picture. */
    @Test fun pictureAsContent() {
        val picture = all(PageExcerpts.root(CheckerRows.pictureContent)).first { it._tag == "img" }
        assertTrue(picture.attrs!!.src!!.startsWith("data:image/png"))
    }

    /** A line feed in `content` under `white-space: pre` ends the line. */
    @Test fun twoLinesOfContent() =
        assertTrue(all(PageExcerpts.root(CheckerRows.twoLineContent)).any { it._tag == "br" })

    /** A gradient over a picture is a picture layer, not a colour. */
    @Test fun gradientGround() {
        val shade = pseudo(CheckerRows.gradientOverlay)
        assertTrue(shade.properties.any { it.type == "BackgroundImage" })
        assertNull(shade.properties.firstOrNull { it.type == "BackgroundColor" })
    }

    /** `h3::after { display: block; border-top }`: a box of its own behind the heading's text. */
    @Test fun ruleUnderAHeading() {
        val heading = all(PageExcerpts.root(CheckerRows.headingRule)).first { c -> c.children.orEmpty().any { it.id.endsWith("::after") } }
        assertTrue(heading.children!!.last().id.endsWith("::after"))
    }
}

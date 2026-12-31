package com.styleconverter.runtime.layout

import com.styleconverter.runtime.page.PlacedRows.box
import com.styleconverter.runtime.page.PlacedRows.tree
import org.junit.Assert.assertSame
import org.junit.Test

/** Wave 62 — only a box whose size was measured is as wide as its words. */
class MeasuredLineTest {

    private val size = """Width={"type":"length","px":24};Height={"type":"length","px":24}"""

    /** `button { width: 24px; height: 24px; border: 0 }`: 24px, not its label and the padding of the browser's sheet. */
    @Test fun aButtonKeepsTheWidthItsAuthorGave() {
        val page = listOf(tree(box("b", null, """$size;BorderTopWidth={"px":0};BackgroundColor={"srgb":{"r":1,"g":0,"b":0}}""", """"text":"x","meta":{"sourceTag":"button"}""")))
        assertSame(page, MeasuredLine.applied(page))
    }

    /** `* { margin: 0; padding: 0; box-sizing: border-box }` over a round letter is an author's rule too. */
    @Test fun soDoesABoxOfTheAuthor() {
        val page = listOf(tree(box("b", null, """$size;Display="INLINE_BLOCK";BoxSizing="BORDER_BOX";PaddingTop={"px":0};PaddingRight={"px":0};PaddingBottom={"px":0};PaddingLeft={"px":0}""", """"text":"x"""")))
        assertSame(page, MeasuredLine.applied(page))
    }
}

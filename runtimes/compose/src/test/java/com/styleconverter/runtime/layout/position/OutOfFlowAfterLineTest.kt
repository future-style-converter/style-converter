package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.types.ValueExtractors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** Wave 59 (lane L8, U1): out-of-flow boxes after the text of a page-level box. Twin: SwiftUI OutOfFlowAfterLineTests.swift. */
class OutOfFlowAfterLineTest {

    private fun roots(doc: String): List<IRComponent> = SlotComposer.compose(IRDocumentDecoder.decode(doc))

    private fun px(c: IRComponent, type: String) = ValueExtractors.extractDp(c.properties.last { it.type == type }.data)?.value

    private val floatAndText = """
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__css2__abspos__between-float-and-text__0-001","name":"wpt__CSS2__abspos__between-float-and-text__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after","textStyles":[{"start":50,"end":56,"fontWeight":"bolder"}]}},
        {"id":"wpt__css2__abspos__between-float-and-text__1-002","name":"wpt__CSS2__abspos__between-float-and-text__1","properties":[{"type":"LineHeight","data":{"original":{"type":"length","px":20}}},{"type":"MarginTop","data":{"px":-20}}],"text":"\u00a0","meta":{"runs":[{"text":"\u00a0 "},{"child":"abspos__between-float-and-text__1__0"},{"text":" "},{"child":"abspos__between-float-and-text__1__1"}]}},
        {"id":"abspos__between-float-and-text__1__0-003","name":"abspos__between-float-and-text__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":200}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css2__abspos__between-float-and-text__1-002"},"meta":{"role":"ws-after"}},
        {"id":"abspos__between-float-and-text__1__1-004","name":"abspos__between-float-and-text__1__1","properties":[{"type":"Float","data":"LEFT"},{"type":"MarginTop","data":{"px":20}},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":200}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"wpt__css2__abspos__between-float-and-text__1-002"}}
        ]}
    """.trimIndent()

    private val secondLine = """
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__css2__abspos__hypothetical-inline-alone-on-second-line__0-005","name":"wpt__CSS2__abspos__hypothetical-inline-alone-on-second-line__0","properties":[],"text":"The second line should be just below the first line.","meta":{"sourceTag":"p","role":"ws-after"}},
        {"id":"wpt__css2__abspos__hypothetical-inline-alone-on-second-line__1-006","name":"wpt__CSS2__abspos__hypothetical-inline-alone-on-second-line__1","properties":[{"type":"PaddingLeft","data":{"px":100}}],"text":"Line 1","meta":{"sourceTag":"span","runs":[{"text":"Line 1"},{"child":"abspos__hypothetical-inline-alone-on-second-line__1__0"},{"text":" "},{"child":"abspos__hypothetical-inline-alone-on-second-line__1__1"}]}},
        {"id":"abspos__hypothetical-inline-alone-on-second-line__1__0-007","name":"abspos__hypothetical-inline-alone-on-second-line__1__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"wpt__css2__abspos__hypothetical-inline-alone-on-second-line__1-006"},"meta":{"sourceTag":"br","role":"line-break"}},
        {"id":"abspos__hypothetical-inline-alone-on-second-line__1__1-008","name":"abspos__hypothetical-inline-alone-on-second-line__1__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"PaddingLeft","data":{"px":100}}],"slot":{"parent":"wpt__css2__abspos__hypothetical-inline-alone-on-second-line__1-006"},"text":"Line 2","meta":{"sourceTag":"span"}}
        ]}
    """.trimIndent()

    @Test
    fun `the float starts at the top of the line, the absolute box below it and above the float`() {
        val after = PagePlacement.rewrite(roots(floatAndText))
        assertEquals(listOf("0-001", "1__1-004", "1-002", "1__0-003"), after.map { it.id.substringAfterLast("text__") })
        val (red, line, green) = after.drop(1)
        // The -20 of the block and the 20 of the float itself: on the green box, which is painted later.
        assertEquals(0f, px(red, "MarginTop"))
        assertEquals(0f, px(green, "MarginTop"))
        assertEquals("\u00a0", line._text)
        assertEquals(null, line.children)
        assertEquals(null, line.runs)
        // The line is shortened by the float.
        assertEquals(200f, px(line, "TextIndent"))
    }

    @Test
    fun `an inline box after a break starts the next line without the padding of the first`() {
        val before = roots(secondLine)
        val after = PagePlacement.rewrite(before)
        assertEquals(before.size + 1, after.size)
        assertEquals("Line 1", after[1]._text)
        assertEquals(null, after[1].children)
        assertEquals(100f, px(after[1], "PaddingLeft"))
        assertEquals("Line 2", after[2]._text)
        assertEquals(0f, px(after[2], "MarginLeft"))
        assertEquals(100f, px(after[2], "PaddingLeft"))
    }

    @Test
    fun `without the break the place of an inline box is not known and nothing moves`() {
        val broken = secondLine.lines().filterNot { "\"sourceTag\":\"br\"" in it }.joinToString("\n")
            .replace("""{"child":"abspos__hypothetical-inline-alone-on-second-line__1__0"},""", "")
        val before = roots(broken)
        assertSame(before[1], OutOfFlowAfterLine.rewrite(before)[1])
    }

    @Test
    fun `a float that does not fit beside the text on every page stays`() {
        val before = roots(floatAndText.replace("\"px\":200", "\"px\":310"))
        assertSame(before[1], OutOfFlowAfterLine.rewrite(before)[1])
    }
}

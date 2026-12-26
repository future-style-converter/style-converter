package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Test

/** Wave 58 (lane L1): a block box after the start edge of an inline box stands one line lower. Twin: SwiftUI StaticAfterInlineStartTests.swift. */
class StaticAfterInlineStartTest {

    private fun roots(doc: String): List<IRComponent> = SlotComposer.compose(IRDocumentDecoder.decode(doc))

    private val inline002 = """
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__css2__abspos__static-inside-inline-002__0-024","name":"wpt__CSS2__abspos__static-inside-inline-002__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},
        {"id":"wpt__css2__abspos__static-inside-inline-002__1-025","name":"wpt__CSS2__abspos__static-inside-inline-002__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"meta":{"role":"ws-after"}},
        {"id":"wpt__css2__abspos__static-inside-inline-002__2-026","name":"wpt__CSS2__abspos__static-inside-inline-002__2","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"MarginTop","data":{"px":-100}}]},
        {"id":"abspos__static-inside-inline-002__2__0-027","name":"abspos__static-inside-inline-002__2__0","properties":[{"type":"LineHeight","data":{"original":{"type":"length","px":100}}},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}},{"type":"BorderLeftWidth","data":{"px":100}},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}},{"type":"MarginLeft","data":{"px":-100}}],"slot":{"parent":"wpt__css2__abspos__static-inside-inline-002__2-026"},"text":"X","meta":{"sourceTag":"span","runs":[{"child":"abspos__static-inside-inline-002__2__0__0"},{"text":" X"}]}},
        {"id":"abspos__static-inside-inline-002__2__0__0-028","name":"abspos__static-inside-inline-002__2__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"abspos__static-inside-inline-002__2__0-027"}}
        ]}
    """.trimIndent()

    private val inline001 = """
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__css2__abspos__static-inside-inline-001__0-019","name":"wpt__CSS2__abspos__static-inside-inline-001__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},
        {"id":"wpt__css2__abspos__static-inside-inline-001__1-020","name":"wpt__CSS2__abspos__static-inside-inline-001__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"meta":{"role":"ws-after"}},
        {"id":"wpt__css2__abspos__static-inside-inline-001__2-021","name":"wpt__CSS2__abspos__static-inside-inline-001__2","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}}]},
        {"id":"abspos__static-inside-inline-001__2__0-022","name":"abspos__static-inside-inline-001__2__0","properties":[{"type":"LineHeight","data":{"original":{"type":"length","px":100}}},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}}],"slot":{"parent":"wpt__css2__abspos__static-inside-inline-001__2-021"},"text":"X","meta":{"sourceTag":"span","runs":[{"child":"abspos__static-inside-inline-001__2__0__0"},{"text":" X"}]}},
        {"id":"abspos__static-inside-inline-001__2__0__0-023","name":"abspos__static-inside-inline-001__2__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"abspos__static-inside-inline-001__2__0-022"}}
        ]}
    """.trimIndent()

    private fun px(c: IRComponent, type: String) = c.properties.last { it.type == type }.data.toString()

    @Test
    fun `behind the border of the inline box the box stands one line lower`() {
        val before = roots(inline002)
        val after = PagePlacement.rewrite(before)
        assertEquals(before.size + 1, after.size)
        val (green, block) = after.drop(2)
        // The block's -100 and the 100 px line; in front of the block, so outside its clip.
        assertEquals("""{"px":0.0}""", px(green, "MarginTop"))
        assertEquals("""{"px":0.0}""", px(green, "MarginLeft"))
        assertEquals(before[2].properties, block.properties)
        // The text stays, the run of the moved box is gone with it.
        val span = block.children!!.single()
        assertEquals(null, span.children)
        assertEquals(listOf(null), span.runs!!.map { it.child })
    }

    @Test
    fun `an inline box with no start edge has no line before the box`() {
        val before = roots(inline001)
        assertEquals(before, StaticAfterInlineStart.rewrite(before))
    }
}

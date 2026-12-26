package com.styleconverter.runtime.layout

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.layout.position.PagePlacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** Wave 59 (lane L8, U4): a formatting context of px boxes, laid out once. Twin: SwiftUI KnownFloatContextTests.swift. */
class KnownFloatContextTest {

    /** CSS2/floats-clear/adjoining-float-nested-forced-clearance-003 as converted (names shortened). */
    private val clearance = """
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__css2__clearance-003__0-189","name":"wpt__CSS2__clearance-003__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after","textStyles":[{"start":50,"end":56,"fontWeight":"bolder"}]}},
        {"id":"wpt__css2__clearance-003__1-190","name":"wpt__CSS2__clearance-003__1","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Position","data":"RELATIVE"}]},
        {"id":"clearance-003__1__0-191","name":"clearance-003__1__0","properties":[{"type":"Float","data":"LEFT"},{"type":"Height","data":{"type":"length","px":50}},{"type":"Width","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css2__clearance-003__1-190"},"meta":{"role":"ws-after"}},
        {"id":"clearance-003__1__1-192","name":"clearance-003__1__1","properties":[{"type":"Height","data":{"type":"length","px":40}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css2__clearance-003__1-190"},"meta":{"role":"ws-after"}},
        {"id":"clearance-003__1__2-193","name":"clearance-003__1__2","properties":[{"type":"MarginTop","data":{"px":15}},{"type":"Clear","data":"BOTH"}],"slot":{"parent":"wpt__css2__clearance-003__1-190"}},
        {"id":"clearance-003__1__2__0-194","name":"clearance-003__1__2__0","properties":[{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Float","data":"LEFT"}],"slot":{"parent":"clearance-003__1__2-193"},"meta":{"role":"ws-after"}},
        {"id":"clearance-003__1__2__1-195","name":"clearance-003__1__2__1","properties":[{"type":"MarginTop","data":{"px":-10}}],"slot":{"parent":"clearance-003__1__2-193"},"meta":{"role":"ws-after"}},
        {"id":"clearance-003__1__2__1__0-196","name":"clearance-003__1__2__1__0","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":40}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"clearance-003__1__2__1-195"},"meta":{"sourceTag":"span"}},
        {"id":"clearance-003__1__2__2-197","name":"clearance-003__1__2__2","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":10}},{"type":"Right","data":{"px":0}},{"type":"Top","data":{"px":40}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"clearance-003__1__2-193"},"meta":{"role":"ws-after"}},
        {"id":"clearance-003__1__2__3-198","name":"clearance-003__1__2__3","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":10}},{"type":"Right","data":{"px":0}},{"type":"Bottom","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"clearance-003__1__2-193"}}
        ]}
    """.trimIndent()

    private fun roots(doc: String): List<IRComponent> = SlotComposer.compose(IRDocumentDecoder.decode(doc))

    private fun rect(c: IRComponent) = listOf("Left", "Top", "Width", "Height").map { KnownFloatContext.px(c, it) }

    @Test
    fun `the context encloses its lowest float and every box stands where the floats leave it`() {
        val box = PagePlacement.rewrite(roots(clearance)).last()
        // §10.6.7: 50 px of float below a clear line of 50; the line in there ends at 90.
        assertEquals(100f, KnownFloatContext.px(box, "Height"))
        assertEquals(listOf(
            listOf(0f, 0f, 100f, 40f),                          // the block before the clearing one
            listOf(0f, 0f, 50f, 50f), listOf(0f, 50f, 50f, 50f), // the floats
            listOf(50f, 50f, 50f, 40f),                         // the line, shortened by the second float
            listOf(50f, 40f, 50f, 10f), listOf(50f, 90f, 50f, 10f), // `top: 40px` and `bottom: 0`
        ), box.children.orEmpty().map(::rect))
    }

    @Test
    fun `an unknown size, a text or a case of FloatClearance leaves the box as it is`() {
        fun same(doc: String) = roots(doc).let { before -> assertSame(before.last(), KnownFloatContext.rewrite(before).last()) }
        same(clearance.replace("\"Width\",\"data\":{\"type\":\"length\",\"px\":100}", "\"Width\",\"data\":{\"type\":\"percentage\",\"value\":50}"))
        // A later block would have to know the height of the line before it.
        same(clearance.replace("{\"type\":\"Position\",\"data\":\"ABSOLUTE\"},", ""))
        // 42 px of float: now the line decides the height, and its depth depends on the font.
        same(clearance.replace("\"Height\",\"data\":{\"type\":\"length\",\"px\":50}", "\"Height\",\"data\":{\"type\":\"length\",\"px\":42}"))
        same(clearance.replace("\"HIDDEN\"", "\"VISIBLE\""))
    }
}

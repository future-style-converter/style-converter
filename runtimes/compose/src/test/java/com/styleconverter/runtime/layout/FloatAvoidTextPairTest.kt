package com.styleconverter.runtime.layout

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 57 lane L10 (U2) — pins for [FloatAvoidTextPair] on verbatim wave57-open
 * documents. The Swift twin (FloatAvoidTextPairTests) also draws the pair.
 */
class FloatAvoidTextPairTest {

    private fun roots(doc: String): List<IRComponent> = SlotComposer.compose(IRDocumentDecoder.decode(doc))

    @Test
    fun `contain-content-001 - the float and the contained box get one parent`() {
        val before = roots(CONTENT_001)
        val after = RootFloatForest.rewrite(before)
        assertEquals(2, after.size)
        assertSame(before[0], after[0])
        assertTrue(FloatAvoidTextPair.isPair(after[1]))
        assertEquals(before.drop(1), after[1].children)
        assertTrue(after[1].properties.isEmpty())
    }

    @Test
    fun `the contained box stands 128 px in, beside the float`() {
        val shape = FloatAvoidPlan.shape(RootFloatForest.rewrite(roots(CONTENT_001))[1])!!
        assertEquals(listOf(128.0), shape.floatWidthsPx)                // 8 + 8 + 6em + 8 + 8
        assertEquals(208.0, shape.bfcInlineSizePx, 0.0)                 // 8 + 12em + 8
        // The measured heights of the reference: the blue margin box 92, the orange box 116.
        val placed = FloatAvoidPlan.place(shape, listOf(128.0), listOf(92.0), incomingWidth = 358.0, bfcHeight = 116.0)
        assertEquals(listOf(0.0, 128.0), placed.x)
        assertEquals(listOf(0.0, 0.0), placed.y)
        assertEquals(116.0, placed.height, 0.0)
        // No room for 208 px beside it: below the float, as before.
        val narrow = FloatAvoidPlan.place(shape, listOf(128.0), listOf(92.0), incomingWidth = 300.0, bfcHeight = 116.0)
        assertEquals(listOf(0.0, 92.0), narrow.y)
    }

    @Test
    fun `a box without a formatting context, with a margin, or with a successor stays stacked`() {
        val (p, float, box) = roots(CONTENT_001)
        fun same(list: List<IRComponent>) = assertSame(list, RootFloatForest.rewrite(list))
        same(listOf(p, float, box.copy(properties = box.properties.filterNot { it.type == "Contain" })))
        same(listOf(p, float, box.copy(properties = box.properties + float.properties.filter { it.type == "MarginTop" })))
        same(listOf(p, float, box, p))
        same(roots(NESTED_004))
        // The role alone opens the arm: the same children under an ordinary block keep the frozen path.
        assertNull(FloatAvoidPlan.shape(p.copy(_text = null, _tag = "div", children = listOf(float, box))))
    }

    private companion object {
        /** css-contain/contain-content-001, verbatim from wave57-open. */
        const val CONTENT_001 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-contain__contain-content-001__0-036","name":"wpt__css-contain__contain-content-001__0","properties":[],"text":"Test passes if the orange rectangle and blue rectangle do not overlap.","meta":{"sourceTag":"p"}},{"id":"wpt__css-contain__contain-content-001__1-037","name":"wpt__css-contain__contain-content-001__1","properties":[{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}},{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"PaddingTop","data":{"px":8}},{"type":"PaddingRight","data":{"px":8}},{"type":"PaddingBottom","data":{"px":8}},{"type":"PaddingLeft","data":{"px":8}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"Float","data":"LEFT"},{"type":"MarginTop","data":{"px":8}},{"type":"MarginRight","data":{"px":8}},{"type":"MarginBottom","data":{"px":8}},{"type":"MarginLeft","data":{"px":8}},{"type":"Width","data":{"type":"length","original":{"v":6,"u":"EM"}}}],"text":"Some text in a blue rectangle.","meta":{"role":"ws-after"}},{"id":"wpt__css-contain__contain-content-001__2-038","name":"wpt__css-contain__contain-content-001__2","properties":[{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}},{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"PaddingTop","data":{"px":8}},{"type":"PaddingRight","data":{"px":8}},{"type":"PaddingBottom","data":{"px":8}},{"type":"PaddingLeft","data":{"px":8}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"Width","data":{"type":"length","original":{"v":12,"u":"EM"}}},{"type":"Contain","data":["CONTENT"]}],"text":"Some text in an orange rectangle. Some text in an orange rectangle. Some text in an orange rectangle."}]}"""
        /** adjoining-float-nested-forced-clearance-004: a lone float the page keeps (passes today). */
        const val NESTED_004 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css2__floats-clear__adjoining-float-nested-forced-clearance-004__0-198","name":"wpt__CSS2__floats-clear__adjoining-float-nested-forced-clearance-004__0","properties":[],"text":"Test passes if there is a filled green square.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css2__floats-clear__adjoining-float-nested-forced-clearance-004__1-199","name":"wpt__CSS2__floats-clear__adjoining-float-nested-forced-clearance-004__1","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"}],"meta":{"role":"ws-after"}},{"id":"wpt__css2__floats-clear__adjoining-float-nested-forced-clearance-004__2-200","name":"wpt__CSS2__floats-clear__adjoining-float-nested-forced-clearance-004__2","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"meta":{"role":"ws-after"}},{"id":"wpt__css2__floats-clear__adjoining-float-nested-forced-clearance-004__3-201","name":"wpt__CSS2__floats-clear__adjoining-float-nested-forced-clearance-004__3","properties":[],"meta":{"sourceTag":"span"}},{"id":"floats-clear__adjoining-float-nested-forced-clearance-004__3__0-202","name":"floats-clear__adjoining-float-nested-forced-clearance-004__3__0","properties":[{"type":"Clear","data":"BOTH"}],"slot":{"parent":"wpt__css2__floats-clear__adjoining-float-nested-forced-clearance-004__3-201"}},{"id":"floats-clear__adjoining-float-nested-forced-clearance-004__3__0__0-203","name":"floats-clear__adjoining-float-nested-forced-clearance-004__3__0__0","properties":[{"type":"Height","data":{"type":"length","px":10}}],"slot":{"parent":"floats-clear__adjoining-float-nested-forced-clearance-004__3__0-202"}},{"id":"floats-clear__adjoining-float-nested-forced-clearance-004__3__0__0__0-204","name":"floats-clear__adjoining-float-nested-forced-clearance-004__3__0__0__0","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"floats-clear__adjoining-float-nested-forced-clearance-004__3__0__0-203"}}]}"""
    }
}

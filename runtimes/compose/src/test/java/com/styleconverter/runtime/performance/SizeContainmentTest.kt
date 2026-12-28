package com.styleconverter.runtime.performance

import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Wave-56 lane L19, unit U3 — pins for [SizeContainment] on the verbatim
 * converted documents of the opening run (wave56-open). The Swift twin
 * (SizeContainmentTests) pins the same rows and also rasterizes the box.
 */
class SizeContainmentTest {

    private fun roots(doc: String): List<IRComponent> = SlotComposer.compose(IRDocumentDecoder.decode(doc))

    /** contain-animation-001 with one property swapped or added on the div. */
    private fun div(edit: (String) -> String = { it }) = roots(edit(ANIMATION_001))[1]

    @Test
    fun `contain-animation-001 ignores its 100px text on both axes`() {
        val axes = SizeContainment.axes(div())
        assertEquals(SizeContainment.Axes(width = true, height = true), axes)
        // The nbsp measures 29x125 in the opening capture. Reported as 0x0, the
        // four 50px borders alone make the reference's 100x100 square.
        val loose = Constraints(maxWidth = 258, maxHeight = 600)
        assertEquals(IntSize(0, 0), SizeContainment.reportedSize(axes!!, loose, 29, 125))
        // A stretched or fixed axis keeps the size its constraints demand.
        assertEquals(IntSize(258, 40), SizeContainment.reportedSize(
            axes, Constraints(minWidth = 258, maxWidth = 258, minHeight = 40), 29, 125))
    }

    @Test
    fun `an in-flow block contains its height only`() {
        // CSS 2.1 10.3.3: its auto width fills the container, content or not.
        val inFlow = div { it.replace(""""data":"ABSOLUTE"""", """"data":"STATIC"""") }
        assertEquals(SizeContainment.Axes(width = false, height = true), SizeContainment.axes(inFlow))
        assertEquals(IntSize(29, 0), SizeContainment.reportedSize(
            SizeContainment.axes(inFlow)!!, Constraints(), 29, 125))
    }

    @Test
    fun `everything outside the rule keeps its chain`() {
        val contain = """["STRICT"]"""
        // Layout and paint containment do not size the box.
        for (other in listOf("CONTENT", "LAYOUT", "PAINT", "NONE")) {
            assertNull(other, SizeContainment.axes(div { it.replace(contain, """["$other"]""") }))
        }
        // Wave 60: css-sizing-4 §5.2, one length counts for both axes. (The older pin refused it.)
        assertEquals(SizeContainment.Axes(width = true, height = true, widthPx = 500.0, heightPx = 500.0), SizeContainment.axes(div {
            it.replace("""{"type":"Position"""", """{"type":"ContainIntrinsicSize","data":{"width":{"type":"length","px":500}}},{"type":"Position"""") }))
        // A ratio gives the box a size this file does not know.
        for (extra in listOf(
            """{"type":"AspectRatio","data":{"ratio":{"w":1,"h":1},"normalizedRatio":1}}""",
        )) {
            assertNull(extra, SizeContainment.axes(div { it.replace(
                """{"type":"Position"""", """$extra,{"type":"Position"""") }))
        }
        // Both axes declared: the declaration sizes the box, not the content.
        assertNull(SizeContainment.axes(div { it.replace("""{"type":"Position"""",
            """{"type":"Width","data":{"type":"length","px":9}},{"type":"Height","data":{"type":"length","px":9}},{"type":"Position"""") }))
    }

    @Test
    fun `inline-size contains the width of the same box and leaves its height`() {
        // Wave 57 (L10 U3): this row was pinned as "not handled" until then.
        assertEquals(SizeContainment.Axes(width = true, height = false),
            SizeContainment.axes(div { it.replace("""["STRICT"]""", """["INLINE_SIZE"]""") }))
    }

    @Test
    fun `the empty size-contained box of block-in-inline-008 keeps its chain`() {
        // It passes today; a box with no content is 0 inside already.
        fun walk(c: IRComponent): List<IRComponent> = listOf(c) + c.children.orEmpty().flatMap(::walk)
        val contained = roots(BLOCK_IN_INLINE_008).flatMap(::walk)
            .filter { c -> c.properties.any { it.type == "Contain" } }
        assertEquals(1, contained.size)
        assertNull(SizeContainment.axes(contained.single()))
    }

    private companion object {
        const val ANIMATION_001 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-contain__contain-animation-001__0-001","name":"wpt__css-contain__contain-animation-001__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-contain__contain-animation-001__1-002","name":"wpt__css-contain__contain-animation-001__1","properties":[{"type":"BorderTopWidth","data":{"px":50}},{"type":"BorderRightWidth","data":{"px":50}},{"type":"BorderBottomWidth","data":{"px":50}},{"type":"BorderLeftWidth","data":{"px":50}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Position","data":"ABSOLUTE"},{"type":"Contain","data":["STRICT"]},{"type":"AnimationDuration","data":{"type":"app.irmodels.properties.animations.AnimationDurationProperty.AnimationDurationValue.Durations","durations":[{"ms":1000,"original":{"v":1,"u":"S"}}]}},{"type":"AnimationName","data":[{"type":"identifier","name":"bad"}]},{"type":"AnimationPlayState","data":["PAUSED"]},{"type":"FontSize","data":{"px":100,"original":{"type":"length","px":100}}}],"text":" "}]}"""
        const val BLOCK_IN_INLINE_008 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-break__block-in-inline-008__0-141","name":"wpt__css-break__block-in-inline-008__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-break__block-in-inline-008__1-142","name":"wpt__css-break__block-in-inline-008__1","properties":[{"type":"ColumnCount","data":1},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"ColumnFill","data":"AUTO"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"block-in-inline-008__1__0-143","name":"block-in-inline-008__1__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"BorderTopWidth","data":{"px":10}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-break__block-in-inline-008__1-142"}},{"id":"block-in-inline-008__1__0__0-144","name":"block-in-inline-008__1__0__0","properties":[],"slot":{"parent":"block-in-inline-008__1__0-143"},"meta":{"sourceTag":"span"}},{"id":"block-in-inline-008__1__0__0__0-145","name":"block-in-inline-008__1__0__0__0","properties":[{"type":"PaddingBottom","data":{"px":50}}],"slot":{"parent":"block-in-inline-008__1__0__0-144"}},{"id":"block-in-inline-008__1__0__0__0__0-146","name":"block-in-inline-008__1__0__0__0__0","properties":[{"type":"Contain","data":["SIZE"]},{"type":"Height","data":{"type":"length","px":90}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"block-in-inline-008__1__0__0__0-145"}}]}"""
    }
}

package com.styleconverter.runtime.borders

// Wave 57 (lane L12, U2) — a fieldset is a frame with its legend cut into the
// top border (HTML §15.3.13). The pages in FieldsetIR.kt are corpus data; the
// expected numbers are Chrome's boxes in their reference pictures. The iOS
// twin FieldsetBoxTests.swift pins the same strings.
//
// SEEN FAILING without the fix: with `resolve` returning null for a fieldset,
// the six tests that read the rewritten boxes fail (6 of 8).

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.ContentsUnboxing
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FieldsetBoxTest {

    /** The first fieldset of a page, in document order. */
    private fun fieldset(json: String): IRComponent {
        fun find(list: List<IRComponent>): IRComponent? =
            list.firstNotNullOfOrNull { if (it._tag == "fieldset") it else find(it.children.orEmpty()) }
        return requireNotNull(find(SlotComposer.compose(IRDocumentDecoder.decode(json))))
    }

    /** The rewrite as the renderer calls it. */
    private fun resolve(c: IRComponent): IRComponent? = FieldsetBox.resolve(
        ContentsUnboxing.resolve(c), hasBox = !ContentsUnboxing.isDisplayContents(c.properties),
    )

    private fun num(v: Double?): String = v?.let { "%.4g".format(java.util.Locale.ROOT, it).toDouble().toString() } ?: "auto"

    /** box | frame | legend | content, in numbers. */
    private fun outline(json: String): String {
        val box = requireNotNull(resolve(fieldset(json))) { "not drawn as a fieldset" }
        val frame = box.children!!.single()
        assertEquals(FieldsetBox.FRAME_ROLE, frame.role)
        val m = FieldsetFrameMetrics(frame.properties)
        val (legend, content) = frame.children!!
        val p = FieldsetValues.SIDES.joinToString(" ") { num(FieldsetValues.padding(content.properties, it)) }
        return "box ${num(FieldsetValues.px(box.properties, "Width"))}x${num(FieldsetValues.px(box.properties, "Height"))}" +
            " | frame ${num(m.top)} ${num(m.right)} ${num(m.bottom)} ${num(m.left)}" +
            " | legend at ${num(m.left + m.padLeft)} wide ${num(FieldsetValues.staticWidth(legend))} '${legend._text.orEmpty()}'" +
            " | content $p kids ${content.children.orEmpty().size}"
    }

    @Test
    fun `a contained fieldset is as wide as its own bands`() {
        assertEquals(
            "box 64.0xauto | frame 20.0 20.0 20.0 20.0 | legend at 32.0 wide 204.0 '' | content 5.6 12.0 10.0 12.0 kids 1",
            outline(FieldsetIR.containFieldset),
        )
    }

    @Test
    fun `a contained legend does not widen the fieldset`() {
        assertEquals(
            "box 128.0xauto | frame 2.0 2.0 2.0 2.0 | legend at 14.0 wide 100.0 '' | content 5.6 12.0 10.0 12.0 kids 1",
            outline(FieldsetIR.containLegend),
        )
    }

    @Test
    fun `the legend is found behind a display contents wrapper`() {
        assertEquals(
            "box autoxauto | frame 2.0 2.0 2.0 2.0 | legend at 14.0 wide auto 'legend' | content 5.6 12.0 10.0 12.0 kids 1",
            outline(FieldsetIR.nestedLegend),
        )
        // Auto width: the frame subtracts the side margins, the box around it has none.
        val box = requireNotNull(resolve(fieldset(FieldsetIR.nestedLegend)))
        assertEquals(listOf(2.0, 2.0), FieldsetFrameMetrics(box.children!!.single().properties).run { listOf(marginLeft, marginRight) })
        assertNull(FieldsetValues.px(box.properties, "MarginLeft"))
    }

    @Test
    fun `a measured page keeps its outer size`() {
        // Wave 60: one child, the positioned `::before`, which is a box of its own now.
        assertEquals(
            "box 244.0x45.6 | frame 10.0 10.0 10.0 10.0 | legend at 22.0 wide 60.77 'Legend' | content 5.6 12.0 10.0 12.0 kids 1",
            outline(FieldsetIR.anchored),
        )
    }

    @Test
    fun `a page without a fieldset box is left alone`() {
        assertNull("display: contents generates no frame", resolve(fieldset(FieldsetIR.noBox)))
    }

    @Test
    fun `only a frame with a legend and a content is drawn as one`() {
        val frame = requireNotNull(resolve(fieldset(FieldsetIR.containFieldset))).children!!.single()
        assertEquals(true, FieldsetBox.isFrame(frame))
        // The word alone, as a document could carry it: FieldsetFrame would crash on it.
        for (kids in listOf(null, emptyList(), frame.children!!.take(1), frame.children!! + frame.children!!)) {
            var logged = 0
            assertEquals("${kids?.size}", false, FieldsetBox.isFrame(frame.copy(children = kids)) { logged++ })
            assertEquals("not silently", 1, logged)
        }
        // Any other role is not looked at any further.
        assertEquals(false, FieldsetBox.isFrame(frame.copy(role = "ws-after")))
    }

    @Test
    fun `a legend without a box is no rendered legend`() {
        // display-contents-fieldset-002: `legend { display: contents }` with an ::after.
        val drawn = requireNotNull(resolve(fieldset(FieldsetIR.contentsLegend)))
        // Wave 58 (L2 U5): nor any other box; its text stands in the fieldset.
        val text = drawn.children!!.single()
        assertEquals(listOf(null, "legend", 0), listOf(text._tag, text._text, text.properties.size))
    }

    @Test
    fun `a stretched fieldset without a legend gains no padding`() {
        // position-absolute-fieldset passes today: its green square must keep its size.
        val c = fieldset(FieldsetIR.stretched)
        val drawn = requireNotNull(resolve(c))
        assertEquals(c.properties, drawn.properties)
        assertEquals(c.children, drawn.children)
    }

    @Test
    fun `the border runs through the middle of the legend`() {
        // border 2 and legend 100: Chrome's line is 49px below the legend's top.
        val thin = FieldsetFrameMetrics(2.0, 2.0, 2.0, 2.0, 12.0, null)
        assertEquals(listOf(100.0, 49.0, 0.0), listOf(thin.rowHeight(100.0), thin.borderTop(100.0), thin.legendTop(100.0)))
        // border 20 and legend 2: the legend moves instead.
        val thick = FieldsetFrameMetrics(20.0, 20.0, 20.0, 20.0, 12.0, null)
        assertEquals(listOf(20.0, 0.0, 9.0), listOf(thick.rowHeight(2.0), thick.borderTop(2.0), thick.legendTop(2.0)))
    }
}

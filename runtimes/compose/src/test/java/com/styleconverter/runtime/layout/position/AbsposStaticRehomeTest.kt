package com.styleconverter.runtime.layout.position

// Wave 58 (lane L30, U3) — css-position/position-absolute-center-001 … 004 of
// the wave57-final run, the `<p>` left out. Reference: a green 100x100 square
// and no red.
//
// MUST FAIL without the fix: with `applied` returning its input the box is
// no child of the positioned one.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.extractLength
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class AbsposStaticRehomeTest {

    private fun host(json: String): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(json)).single()

    private fun px(c: IRComponent, type: String): Double? =
        (c.properties.lastOrNull { it.type == type }?.let { extractLength(it.data) } as? LengthValue.Exact)?.px

    /** left, top, width, height of the absolute box, which is now the last child of [host]. */
    private fun box(json: String): List<Double?> = host(json).children!!.last().let { c ->
        listOf("Left", "Top", "Width", "Height").map { px(c, it) }
    }

    @Test
    fun `001 and 002 - the box shrinks to the room around its static centre`() {
        // The growing item is 40 wide and starts at 10: centre at 30, so 60 px of room.
        assertEquals(listOf<Double?>(0.0, 0.0, 60.0, 100.0), box(CENTER_1))
        assertEquals(listOf<Double?>(0.0, 0.0, 100.0, 60.0), box(CENTER_2))
        // The items stand where the flex line put them, in a block now.
        val items = host(CENTER_1).children!!.take(2)
        fun place(c: IRComponent) = listOf("Left", "Top", "Width", "Height").map { px(c, it) }
        assertEquals(listOf<Double?>(10.0, 10.0, 40.0, 100.0), place(items[0]))
        assertEquals(listOf<Double?>(60.0, 0.0, 40.0, 100.0), place(items[1]))
        assertEquals(JsonPrimitive("BLOCK"), host(CENTER_1).properties.last { it.type == "Display" }.data)
    }

    @Test
    fun `003 and 004 - the margins move the centred box`() {
        // (100 - (50 + 10)) / 2 = 20; the margins themselves stay declared.
        assertEquals(listOf<Double?>(20.0, 20.0, 50.0, 50.0), box(CENTER_3))
        assertEquals(listOf<Double?>(20.0, 20.0, 50.0, 50.0), box(CENTER_4))
    }

    @Test
    fun `other trees stay as they are`() {
        val host = host(CENTER_3)
        // Applied already: the second pass finds nothing left to move.
        assertSame(host, AbsposStaticRehome.applied(host))
        // A containing block itself, a box with align-content, and one without a height.
        fun raw(change: (IRComponent) -> IRComponent) {
            val flat = IRDocumentDecoder.decode(CENTER_3).components
            val box = flat[3]
            val flex = change(flat[2]).copy(children = listOf(box))
            val tree = flat[0].copy(children = listOf(flat[1], flex))
            assertSame(tree, AbsposStaticRehome.applied(tree))
        }
        raw { it.copy(properties = it.properties + IRProperty("Position", JsonPrimitive("RELATIVE"))) }
        raw { it.copy(properties = it.properties + IRProperty("AlignContent", JsonPrimitive("CENTER"))) }
        raw { it.copy(properties = it.properties.filterNot { p -> p.type == "Height" }) }
    }

    private companion object {
        /** wave57-final per-test IR, verbatim. */
        const val CENTER_1 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-position__position-absolute-center-001__1-040","name":"wpt__css-position__position-absolute-center-001__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Display","data":"FLEX"},{"type":"FlexDirection","data":"ROW"}]},{"id":"position-absolute-center-001__1__0-041","name":"position-absolute-center-001__1__0","properties":[{"type":"FlexGrow","data":{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexGrowProperty.FlexGrowValue.Number","value":1},"normalizedValue":1}},{"type":"Display","data":"FLEX"},{"type":"JustifyContent","data":"CENTER"},{"type":"MarginTop","data":{"px":10}},{"type":"MarginRight","data":{"px":10}},{"type":"MarginBottom","data":{"px":10}},{"type":"MarginLeft","data":{"px":10}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"wpt__css-position__position-absolute-center-001__1-040"},"meta":{"role":"ws-after"}},{"id":"position-absolute-center-001__1__0__0-042","name":"position-absolute-center-001__1__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":0}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"position-absolute-center-001__1__0-041"}},{"id":"position-absolute-center-001__1__0__0__0-043","name":"position-absolute-center-001__1__0__0__0","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"InlineSize","data":{"px":50}},{"type":"BlockSize","data":{"px":10}}],"slot":{"parent":"position-absolute-center-001__1__0__0-042"},"meta":{"sourceTag":"span","role":"ws-after"}},{"id":"position-absolute-center-001__1__0__0__1-044","name":"position-absolute-center-001__1__0__0__1","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"InlineSize","data":{"px":50}},{"type":"BlockSize","data":{"px":10}}],"slot":{"parent":"position-absolute-center-001__1__0__0-042"},"meta":{"sourceTag":"span"}},{"id":"position-absolute-center-001__1__1-045","name":"position-absolute-center-001__1__1","properties":[{"type":"FlexGrow","data":{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexGrowProperty.FlexGrowValue.Number","value":1},"normalizedValue":1}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-position__position-absolute-center-001__1-040"}}]}"""
        const val CENTER_2 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-position__position-absolute-center-002__1-047","name":"wpt__css-position__position-absolute-center-002__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Display","data":"FLEX"},{"type":"FlexDirection","data":"COLUMN"}]},{"id":"position-absolute-center-002__1__0-048","name":"position-absolute-center-002__1__0","properties":[{"type":"FlexGrow","data":{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexGrowProperty.FlexGrowValue.Number","value":1},"normalizedValue":1}},{"type":"Display","data":"FLEX"},{"type":"AlignItems","data":"CENTER"},{"type":"MarginTop","data":{"px":10}},{"type":"MarginRight","data":{"px":10}},{"type":"MarginBottom","data":{"px":10}},{"type":"MarginLeft","data":{"px":10}},{"type":"Width","data":{"type":"length","px":100}}],"slot":{"parent":"wpt__css-position__position-absolute-center-002__1-047"},"meta":{"role":"ws-after"}},{"id":"position-absolute-center-002__1__0__0-049","name":"position-absolute-center-002__1__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":0}},{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"WritingMode","data":"VERTICAL_RL"}],"slot":{"parent":"position-absolute-center-002__1__0-048"}},{"id":"position-absolute-center-002__1__0__0__0-050","name":"position-absolute-center-002__1__0__0__0","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"InlineSize","data":{"px":50}},{"type":"BlockSize","data":{"px":10}}],"slot":{"parent":"position-absolute-center-002__1__0__0-049"},"meta":{"sourceTag":"span","role":"ws-after"}},{"id":"position-absolute-center-002__1__0__0__1-051","name":"position-absolute-center-002__1__0__0__1","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"InlineSize","data":{"px":50}},{"type":"BlockSize","data":{"px":10}}],"slot":{"parent":"position-absolute-center-002__1__0__0-049"},"meta":{"sourceTag":"span"}},{"id":"position-absolute-center-002__1__1-052","name":"position-absolute-center-002__1__1","properties":[{"type":"FlexGrow","data":{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexGrowProperty.FlexGrowValue.Number","value":1},"normalizedValue":1}},{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-position__position-absolute-center-002__1-047"}}]}"""
        const val CENTER_3 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-position__position-absolute-center-003__1-054","name":"wpt__css-position__position-absolute-center-003__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Position","data":"RELATIVE"}]},{"id":"position-absolute-center-003__1__0-055","name":"position-absolute-center-003__1__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderTopWidth","data":{"px":30}},{"type":"BorderRightWidth","data":{"px":20}},{"type":"BorderBottomWidth","data":{"px":20}},{"type":"BorderLeftWidth","data":{"px":30}}],"slot":{"parent":"wpt__css-position__position-absolute-center-003__1-054"},"meta":{"role":"ws-after"}},{"id":"position-absolute-center-003__1__1-056","name":"position-absolute-center-003__1__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Display","data":"FLEX"},{"type":"AlignItems","data":"CENTER"},{"type":"JustifyContent","data":"CENTER"}],"slot":{"parent":"wpt__css-position__position-absolute-center-003__1-054"}},{"id":"position-absolute-center-003__1__1__0-057","name":"position-absolute-center-003__1__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}},{"type":"MarginLeft","data":{"px":10}},{"type":"MarginTop","data":{"px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"position-absolute-center-003__1__1-056"}}]}"""
        const val CENTER_4 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-position__position-absolute-center-004__1-059","name":"wpt__css-position__position-absolute-center-004__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Position","data":"RELATIVE"}]},{"id":"position-absolute-center-004__1__0-060","name":"position-absolute-center-004__1__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderTopWidth","data":{"px":20}},{"type":"BorderRightWidth","data":{"px":30}},{"type":"BorderBottomWidth","data":{"px":30}},{"type":"BorderLeftWidth","data":{"px":20}}],"slot":{"parent":"wpt__css-position__position-absolute-center-004__1-059"},"meta":{"role":"ws-after"}},{"id":"position-absolute-center-004__1__1-061","name":"position-absolute-center-004__1__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Display","data":"FLEX"},{"type":"AlignItems","data":"CENTER"},{"type":"JustifyContent","data":"CENTER"}],"slot":{"parent":"wpt__css-position__position-absolute-center-004__1-059"}},{"id":"position-absolute-center-004__1__1__0-062","name":"position-absolute-center-004__1__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}},{"type":"MarginRight","data":{"px":10}},{"type":"MarginBottom","data":{"px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"position-absolute-center-004__1__1-061"}}]}"""
    }
}

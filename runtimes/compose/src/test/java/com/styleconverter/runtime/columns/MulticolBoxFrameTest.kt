package com.styleconverter.runtime.columns

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Wave 59 lane L2: absolute boxes, opacity, line breaks and pictures in
 * columns. Six corpus documents, verbatim without their first paragraph; the
 * expected places are Chrome's. Same rows in MulticolBoxFrameTests.swift.
 */
class MulticolBoxFrameTest {

    /** wpt css-break/abspos-in-opacity-001 */
    private val opacity = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-break__abspos-in-opacity-001__1-013","name":"wpt__css-break__abspos-in-opacity-001__1","properties":[{"type":"ColumnCount","data":2},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"ColumnFill","data":"AUTO"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}]},{"id":"abspos-in-opacity-001__1__0-014","name":"abspos-in-opacity-001__1__0","properties":[{"type":"Position","data":"RELATIVE"}],"slot":{"parent":"wpt__css-break__abspos-in-opacity-001__1-013"}},{"id":"abspos-in-opacity-001__1__0__0-015","name":"abspos-in-opacity-001__1__0__0","properties":[{"type":"Opacity","data":{"alpha":0.5,"original":{"type":"number","value":0.5}}},{"type":"Height","data":{"type":"length","px":200}}],"slot":{"parent":"abspos-in-opacity-001__1__0-014"}},{"id":"abspos-in-opacity-001__1__0__0__0-016","name":"abspos-in-opacity-001__1__0__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":200}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"abspos-in-opacity-001__1__0__0-015"}}]}"""

    /** wpt css-break/abspos-in-opacity-002 */
    private val percent = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-break__abspos-in-opacity-002__1-018","name":"wpt__css-break__abspos-in-opacity-002__1","properties":[{"type":"ColumnCount","data":5},{"type":"ColumnFill","data":"AUTO"},{"type":"RowGap","data":{"type":"length","px":0}},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}]},{"id":"abspos-in-opacity-002__1__0-019","name":"abspos-in-opacity-002__1__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Opacity","data":{"alpha":0.1,"original":{"type":"number","value":0.1}}}],"slot":{"parent":"wpt__css-break__abspos-in-opacity-002__1-018"}},{"id":"abspos-in-opacity-002__1__0__0-020","name":"abspos-in-opacity-002__1__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"percentage","value":100}}],"slot":{"parent":"abspos-in-opacity-002__1__0-019"}},{"id":"abspos-in-opacity-002__1__0__0__0-021","name":"abspos-in-opacity-002__1__0__0__0","properties":[{"type":"Height","data":{"type":"length","px":500}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"abspos-in-opacity-002__1__0__0-020"}}]}"""

    /** wpt css-break/abspos-in-opacity-003 */
    private val back = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-break__abspos-in-opacity-003__1-023","name":"wpt__css-break__abspos-in-opacity-003__1","properties":[{"type":"ColumnCount","data":5},{"type":"ColumnFill","data":"AUTO"},{"type":"RowGap","data":{"type":"length","px":0}},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}]},{"id":"abspos-in-opacity-003__1__0-024","name":"abspos-in-opacity-003__1__0","properties":[{"type":"Height","data":{"type":"length","px":300}}],"slot":{"parent":"wpt__css-break__abspos-in-opacity-003__1-023"},"meta":{"role":"ws-after"}},{"id":"abspos-in-opacity-003__1__1-025","name":"abspos-in-opacity-003__1__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Opacity","data":{"alpha":0.1,"original":{"type":"number","value":0.1}}}],"slot":{"parent":"wpt__css-break__abspos-in-opacity-003__1-023"}},{"id":"abspos-in-opacity-003__1__1__0-026","name":"abspos-in-opacity-003__1__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":-300}},{"type":"Width","data":{"type":"percentage","value":100}}],"slot":{"parent":"abspos-in-opacity-003__1__1-025"}},{"id":"abspos-in-opacity-003__1__1__0__0-027","name":"abspos-in-opacity-003__1__1__0__0","properties":[{"type":"Height","data":{"type":"length","px":500}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"abspos-in-opacity-003__1__1__0-026"}}]}"""

    /** wpt css-break/block-in-inline-000 */
    private val lineBreak = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-break__block-in-inline-000__1-107","name":"wpt__css-break__block-in-inline-000__1","properties":[{"type":"ColumnCount","data":2},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"ColumnFill","data":"AUTO"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Orphans","data":1},{"type":"Widows","data":1},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"block-in-inline-000__1__0-108","name":"block-in-inline-000__1__0","properties":[],"slot":{"parent":"wpt__css-break__block-in-inline-000__1-107"},"meta":{"sourceTag":"span"}},{"id":"block-in-inline-000__1__0__0-109","name":"block-in-inline-000__1__0__0","properties":[{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"block-in-inline-000__1__0-108"},"meta":{"role":"ws-after"}},{"id":"block-in-inline-000__1__0__0__0-110","name":"block-in-inline-000__1__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BreakInside","data":"AVOID"}],"slot":{"parent":"block-in-inline-000__1__0__0-109"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"block-in-inline-000__1__0__0__1-111","name":"block-in-inline-000__1__0__0__1","properties":[{"type":"BreakBefore","data":"COLUMN"},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"block-in-inline-000__1__0__0-109"}},{"id":"block-in-inline-000__1__0__1-112","name":"block-in-inline-000__1__0__1","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"block-in-inline-000__1__0-108"}}]}"""

    /** wpt css-break/block-max-height-004 */
    private val picture = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-break__block-max-height-004__0-283","name":"wpt__css-break__block-max-height-004__0","properties":[{"type":"Height","data":{"type":"length","px":30}},{"type":"Width","data":{"type":"length","px":100}},{"type":"ColumnWidth","data":{"px":30}},{"type":"ColumnFill","data":"AUTO"},{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}}]},{"id":"block-max-height-004__0__0-284","name":"block-max-height-004__0__0","properties":[{"type":"Display","data":"BLOCK"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":"teal"}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderLeftWidth","data":{"px":5}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"MaxHeight","data":{"type":"length","px":40}}],"slot":{"parent":"wpt__css-break__block-max-height-004__0-283"},"meta":{"sourceTag":"main"}},{"id":"block-max-height-004__0__0__0-285","name":"block-max-height-004__0__0__0","properties":[{"type":"Display","data":"BLOCK"},{"type":"Width","data":{"type":"percentage","value":50}},{"type":"Height","data":{"type":"length","px":80}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9803921568627451,"g":0.5019607843137255,"b":0.4470588235294118},"original":"salmon"}}],"slot":{"parent":"block-max-height-004__0__0-284"},"meta":{"sourceTag":"img"}},{"id":"block-max-height-004__0__0__1-286","name":"block-max-height-004__0__0__1","properties":[{"type":"Display","data":"BLOCK"},{"type":"Width","data":{"type":"percentage","value":50}},{"type":"Height","data":{"type":"length","px":80}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}}],"slot":{"parent":"block-max-height-004__0__0-284"}}]}"""

    /** wpt css-break/block-end-aligned-abspos-with-overflow */
    private val overflow = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-break__block-end-aligned-abspos-with-overflow__0-097","name":"wpt__css-break__block-end-aligned-abspos-with-overflow__0","properties":[{"type":"OverflowX","data":"SCROLL"},{"type":"OverflowY","data":"SCROLL"}],"meta":{"role":"body-root"}},{"id":"wpt__css-break__block-end-aligned-abspos-with-overflow__1-098","name":"wpt__css-break__block-end-aligned-abspos-with-overflow__1","properties":[],"text":"There should be a green square below, and a smaller hotpink square.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-break__block-end-aligned-abspos-with-overflow__2-099","name":"wpt__css-break__block-end-aligned-abspos-with-overflow__2","properties":[{"type":"ColumnCount","data":2},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"ColumnFill","data":"AUTO"},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}}]},{"id":"block-end-aligned-abspos-with-overflow__1__0-100","name":"block-end-aligned-abspos-with-overflow__1__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Height","data":{"type":"percentage","value":100}}],"slot":{"parent":"wpt__css-break__block-end-aligned-abspos-with-overflow__2-099"}},{"id":"block-end-aligned-abspos-with-overflow__1__0__0-101","name":"block-end-aligned-abspos-with-overflow__1__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":20}},{"type":"Bottom","data":{"px":20}}],"slot":{"parent":"block-end-aligned-abspos-with-overflow__1__0-100"}},{"id":"block-end-aligned-abspos-with-overflow__1__0__0__0-102","name":"block-end-aligned-abspos-with-overflow__1__0__0__0","properties":[{"type":"Height","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}}],"slot":{"parent":"block-end-aligned-abspos-with-overflow__1__0__0-101"}},{"id":"block-end-aligned-abspos-with-overflow__1__0__0__0__0-103","name":"block-end-aligned-abspos-with-overflow__1__0__0__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0.4117647058823529,"b":0.7058823529411765},"original":"hotpink"}}],"slot":{"parent":"block-end-aligned-abspos-with-overflow__1__0__0__0-102"}},{"id":"block-end-aligned-abspos-with-overflow__1__0__0__0__0__0-104","name":"block-end-aligned-abspos-with-overflow__1__0__0__0__0__0","properties":[{"type":"Height","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}}],"slot":{"parent":"block-end-aligned-abspos-with-overflow__1__0__0__0__0-103"},"meta":{"role":"ws-after"}},{"id":"block-end-aligned-abspos-with-overflow__1__0__0__0__0__1-105","name":"block-end-aligned-abspos-with-overflow__1__0__0__0__0__1","properties":[{"type":"BreakInside","data":"AVOID"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"block-end-aligned-abspos-with-overflow__1__0__0__0__0-103"}}]}"""

    /** wpt css-break/block-in-inline-011 without the properties that repeat the initial value. */
    private val floated = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-break__block-in-inline-011__1-158","name":"wpt__css-break__block-in-inline-011__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"ColumnCount","data":4},{"type":"ColumnFill","data":"AUTO"},{"type":"RowGap","data":{"type":"length","px":0}},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":70}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":{"r":255,"g":0,"b":0}}},{"type":"Display","data":"BLOCK"}]},{"id":"block-in-inline-011__1__0-159","name":"block-in-inline-011__1__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"INLINE"}],"slot":{"parent":"wpt__css-break__block-in-inline-011__1-158"},"meta":{"sourceTag":"span"}},{"id":"block-in-inline-011__1__0__0-160","name":"block-in-inline-011__1__0__0","properties":[{"type":"Height","data":{"type":"length","px":50}},{"type":"Width","data":{"type":"length","px":25}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"block-in-inline-011__1__0-159"},"meta":{"role":"ws-after"}},{"id":"block-in-inline-011__1__0__1-161","name":"block-in-inline-011__1__0__1","properties":[{"type":"Width","data":{"type":"length","px":25}},{"type":"Height","data":{"type":"length","px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"block-in-inline-011__1__0-159"},"meta":{"role":"ws-after"}},{"id":"block-in-inline-011__1__0__1__0-162","name":"block-in-inline-011__1__0__1__0","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":25}},{"type":"Height","data":{"type":"length","px":300}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"block-in-inline-011__1__0__1-161"}},{"id":"block-in-inline-011__1__0__1__0__0-163","name":"block-in-inline-011__1__0__1__0__0","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Contain","data":["SIZE"]},{"type":"Width","data":{"type":"length","px":25}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"block-in-inline-011__1__0__1__0-162"},"meta":{"role":"ws-after"}},{"id":"block-in-inline-011__1__0__1__0__1-164","name":"block-in-inline-011__1__0__1__0__1","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Contain","data":["SIZE"]},{"type":"Width","data":{"type":"length","px":25}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"block-in-inline-011__1__0__1__0-162"},"meta":{"role":"ws-after"}},{"id":"block-in-inline-011__1__0__1__0__2-165","name":"block-in-inline-011__1__0__1__0__2","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Contain","data":["SIZE"]},{"type":"Width","data":{"type":"length","px":25}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"block-in-inline-011__1__0__1__0-162"}},{"id":"block-in-inline-011__1__0__2-166","name":"block-in-inline-011__1__0__2","properties":[{"type":"Height","data":{"type":"length","px":20}},{"type":"Contain","data":["SIZE"]},{"type":"Width","data":{"type":"length","px":25}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"block-in-inline-011__1__0-159"}},{"id":"block-in-inline-011__1__0__2__0-167","name":"block-in-inline-011__1__0__2__0","properties":[{"type":"Height","data":{"type":"length","px":50}},{"type":"Width","data":{"type":"length","px":25}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"block-in-inline-011__1__0__2-166"}}]}"""

    private fun container(document: String): IRComponent =
        SlotComposer.compose(IRDocumentDecoder.decode(document))
            .first { box -> box.properties.any { it.type == "ColumnCount" || it.type == "ColumnWidth" } }

    private fun tree(box: IRComponent) = MulticolBoxTree.of(box, ComponentRenderer.INHERITED_PROPERTY_TYPES)

    /** `x,y,width,height` in paint order, `shift/full` of a cut piece, `@opacity`. */
    private fun pieces(document: String): List<String> {
        val tree = tree(container(document))
        assertNotNull(tree)
        val plan = MulticolBoxFlow.plan(tree!!.root, tree.columns.copy(widthPx = 100.0))
        return MulticolBoxPieces.drawn(plan, tree).map { p ->
            val alpha = (p.component.properties.lastOrNull { it.type == "Opacity" }?.data as? JsonObject)?.get("alpha")
            "${p.x},${p.y},${p.width},${p.height}" + (if (p.height < p.fullPx) " ${p.shiftPx}/${p.fullPx}" else "") +
                (alpha?.let { " @$it" } ?: "")
        }
    }

    @Test
    fun `U1 an absolute box in a faded one is cut with the columns`() {
        assertEquals(listOf(
            "0,0,50,100 0/200 @0.5", "50,0,50,100 -100/200 @0.5"), pieces(opacity))
    }

    @Test
    fun `U2 a share of the width of a relative box of no height`() {
        assertEquals(listOf(
            "0,0,20,100 0/500 @0.1", "20,0,20,100 -100/500 @0.1", "40,0,20,100 -200/500 @0.1",
            "60,0,20,100 -300/500 @0.1", "80,0,20,100 -400/500 @0.1"), pieces(percent))
    }

    @Test
    fun `U3 a negative top goes back over the columns`() {
        assertEquals(listOf(
            "0,0,20,100 0/500 @0.1", "20,0,20,100 -100/500 @0.1", "40,0,20,100 -200/500 @0.1",
            "60,0,20,100 -300/500 @0.1", "80,0,20,100 -400/500 @0.1"), pieces(back))
    }

    @Test
    fun `U4 a break between boxes is a line, and a forced break leaves its parent`() {
        assertEquals(listOf(
            "0,0,50,50", "50,0,50,100", "0,50,50,50"), pieces(lineBreak))
    }

    @Test
    fun `U5 a picture taller than its column is not cut`() {
        assertEquals(listOf(
            "0,0,42,45", "5,0,16,80", "63,0,16,30 0/80", "121,0,16,30 -30/80", "179,0,16,20 -60/80"), pieces(picture))
        // The page says `<img src="">`; a source to draw is another path's work.
        val tag = "\"sourceTag\":\"img\""
        assertEquals(pieces(picture), pieces(picture.replace(tag, "$tag,\"attrs\":{\"src\":\"\"}")))
        assertNull(tree(container(picture.replace(tag, "$tag,\"attrs\":{\"src\":\"a.png\"}"))))
    }

    @Test
    fun `U6 an absolute box counts from the end of its containing block`() {
        assertEquals(listOf(
            "0,70,20,10", "0,70,20,30 0/80", "50,0,20,50 -30/80", "0,70,20,10", "50,0,50,50"), pieces(overflow))
    }

    @Test
    fun `U8 a float in an inline box goes through the columns, and boxes after it stand beside it`() {
        assertEquals(listOf("0,0,25,50", "0,50,25,50", "25,0,25,100", "50,0,25,100", "75,0,25,100"), pieces(floated))
        // The span is no box of its own only while it paints nothing.
        val box = container(floated)
        val span = box.children!!.single()
        val red = box.properties.filter { it.type == "BackgroundColor" }
        assertNull(tree(box.copy(children = listOf(span.copy(properties = span.properties + red)))))
    }

    @Test
    fun `U7 what nobody compared with a browser keeps the old path`() {
        val box = container(percent)
        fun with(vararg extra: Pair<String, String>) = tree(box.copy(children = box.children!!.map { c ->
            c.copy(properties = c.properties + extra.map { IRProperty(it.first, JsonPrimitive(it.second)) })
        }))
        assertNotNull(with())
        assertNull(with("ZIndex" to "auto"))
        assertNull(with("Float" to "LEFT"))
        assertNull(with("Position" to "FIXED"))
        // Two painted boxes in one faded group.
        val faded = box.children!!.first()
        assertNull(tree(box.copy(children = listOf(faded.copy(
            properties = faded.properties + container(lineBreak).properties.filter { it.type == "BackgroundColor" })))))
        // A picture whose height comes from its file.
        val page = container(picture)
        assertNull(tree(page.copy(children = page.children!!.map { m ->
            m.copy(children = m.children!!.map { i -> i.copy(properties = i.properties.filter { it.type != "Height" }) })
        })))
    }
}

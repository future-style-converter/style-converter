package com.styleconverter.runtime.table

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.effects.shadow.ShadowExtractor
import com.styleconverter.runtime.borders.BordersFacade
import com.styleconverter.runtime.layout.RootFloatForest
import com.styleconverter.runtime.table.TableCellLayers.Layer
import com.styleconverter.runtime.table.TableCellLayers.Part.BOX
import com.styleconverter.runtime.table.TableCellLayers.Part.CONTENT
import com.styleconverter.runtime.table.TableCellLayers.Part.LINES
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 58 lane L7 (U1 to U4) — wave57-final documents, verbatim: borders of rows,
 * groups and columns, the paint order of collapsed borders, floated tables in one
 * row and the width of an absolute table. The Swift twin, CollapsedTablePaintTests,
 * draws the same documents.
 */
class CollapsedTableBandsTest {

    private fun roots(components: String): List<IRComponent> =
        SlotComposer.compose(IRDocumentDecoder.decode(
            """{"irVersion":2,"minReaderVersion":2,"components":[$components]}"""))

    /** css-tables/box-shadow-001 — an inset shadow under a collapsed border. */
    private val shadow = """
        {"id":"wpt__css-tables__box-shadow-001__1-145","name":"wpt__css-tables__box-shadow-001__1","properties":[{"type":"BorderCollapse","data":"COLLAPSE"}],"meta":{"sourceTag":"table"}},
        {"id":"box-shadow-001__1__0-146","name":"box-shadow-001__1__0","properties":[],"slot":{"parent":"wpt__css-tables__box-shadow-001__1-145"},"meta":{"sourceTag":"tr"}},
        {"id":"box-shadow-001__1__0__0-147","name":"box-shadow-001__1__0__0","properties":[{"type":"BorderTopWidth","data":{"px":20}},{"type":"BorderRightWidth","data":{"px":20}},{"type":"BorderBottomWidth","data":{"px":20}},{"type":"BorderLeftWidth","data":{"px":20}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BoxShadow","data":[{"x":{"px":60},"y":{"px":0},"c":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"},"inset":true}]},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"LineHeight","data":{"original":{"type":"length","px":0}}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"box-shadow-001__1__0-146"},"meta":{"sourceTag":"td"}},
        {"id":"box-shadow-001__1__0__0__0-148","name":"box-shadow-001__1__0__0__0","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Height","data":{"type":"length","px":60}},{"type":"Width","data":{"type":"length","px":60}}],"slot":{"parent":"box-shadow-001__1__0__0-147"},"meta":{"sourceTag":"span"}}
    """

    /** css-tables/collapsed-border-paint-phase-001 — a green inline-block over the red border. */
    private val inlineOverBorder = """
        {"id":"wpt__css-tables__collapsed-border-paint-phase-001__1-164","name":"wpt__css-tables__collapsed-border-paint-phase-001__1","properties":[{"type":"BorderCollapse","data":"COLLAPSE"},{"type":"BorderSpacing","data":{"type":"single","px":0}}],"meta":{"sourceTag":"table"}},
        {"id":"collapsed-border-paint-phase-001__1__0-165","name":"collapsed-border-paint-phase-001__1__0","properties":[{"type":"BorderRightWidth","data":{"px":50}},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"wpt__css-tables__collapsed-border-paint-phase-001__1-164"},"meta":{"sourceTag":"td"}},
        {"id":"collapsed-border-paint-phase-001__1__0__0-166","name":"collapsed-border-paint-phase-001__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":50}},{"type":"LineHeight","data":{"multiplier":0,"original":{"type":"number","value":0}}}],"slot":{"parent":"collapsed-border-paint-phase-001__1__0-165"}},
        {"id":"collapsed-border-paint-phase-001__1__0__0__0-167","name":"collapsed-border-paint-phase-001__1__0__0__0","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"collapsed-border-paint-phase-001__1__0__0-166"}}
    """

    /** css-tables/collapsed-border-paint-phase-002 — a red block under the green border. */
    private val blockUnderBorder = """
        {"id":"wpt__css-tables__collapsed-border-paint-phase-002__1-169","name":"wpt__css-tables__collapsed-border-paint-phase-002__1","properties":[{"type":"BorderCollapse","data":"COLLAPSE"},{"type":"BorderSpacing","data":{"type":"single","px":0}}],"meta":{"sourceTag":"table"}},
        {"id":"collapsed-border-paint-phase-002__1__0-170","name":"collapsed-border-paint-phase-002__1__0","properties":[{"type":"BorderRightWidth","data":{"px":100}},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Height","data":{"type":"length","px":100}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"wpt__css-tables__collapsed-border-paint-phase-002__1-169"},"meta":{"sourceTag":"td"}},
        {"id":"collapsed-border-paint-phase-002__1__0__0-171","name":"collapsed-border-paint-phase-002__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}}],"slot":{"parent":"collapsed-border-paint-phase-002__1__0-170"}},
        {"id":"collapsed-border-paint-phase-002__1__0__0__0-172","name":"collapsed-border-paint-phase-002__1__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"collapsed-border-paint-phase-002__1__0__0-171"}}
    """

    /**
     * CSS2/borders/border-conflict-style-107, first row: a red border on a row, a row
     * group, a column and a column group against the cell's green one.
     */
    private val floated = """
        {"id":"wpt__css2__borders__border-conflict-style-107__1-056","name":"wpt__CSS2__borders__border-conflict-style-107__1","properties":[{"type":"BorderCollapse","data":"COLLAPSE"},{"type":"Float","data":"LEFT"}],"meta":{"sourceTag":"table","role":"ws-after"}},
        {"id":"borders__border-conflict-style-107__1__0-057","name":"borders__border-conflict-style-107__1__0","properties":[{"type":"BorderTopWidth","data":{"px":25}},{"type":"BorderRightWidth","data":{"px":25}},{"type":"BorderBottomWidth","data":{"px":25}},{"type":"BorderLeftWidth","data":{"px":25}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"wpt__css2__borders__border-conflict-style-107__1-056"},"meta":{"sourceTag":"tr"}},
        {"id":"borders__border-conflict-style-107__1__0__0-058","name":"borders__border-conflict-style-107__1__0__0","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":25}},{"type":"BorderRightWidth","data":{"px":25}},{"type":"BorderBottomWidth","data":{"px":25}},{"type":"BorderLeftWidth","data":{"px":25}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"borders__border-conflict-style-107__1__0-057"},"meta":{"sourceTag":"td"}},
        {"id":"wpt__css2__borders__border-conflict-style-107__2-059","name":"wpt__CSS2__borders__border-conflict-style-107__2","properties":[{"type":"BorderCollapse","data":"COLLAPSE"},{"type":"Float","data":"LEFT"}],"meta":{"sourceTag":"table","role":"ws-after"}},
        {"id":"borders__border-conflict-style-107__2__0-060","name":"borders__border-conflict-style-107__2__0","properties":[{"type":"BorderTopWidth","data":{"px":25}},{"type":"BorderRightWidth","data":{"px":25}},{"type":"BorderBottomWidth","data":{"px":25}},{"type":"BorderLeftWidth","data":{"px":25}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"wpt__css2__borders__border-conflict-style-107__2-059"},"meta":{"sourceTag":"tbody"}},
        {"id":"borders__border-conflict-style-107__2__0__0-061","name":"borders__border-conflict-style-107__2__0__0","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":25}},{"type":"BorderRightWidth","data":{"px":25}},{"type":"BorderBottomWidth","data":{"px":25}},{"type":"BorderLeftWidth","data":{"px":25}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"borders__border-conflict-style-107__2__0-060"},"meta":{"sourceTag":"td"}},
        {"id":"wpt__css2__borders__border-conflict-style-107__3-062","name":"wpt__CSS2__borders__border-conflict-style-107__3","properties":[{"type":"BorderCollapse","data":"COLLAPSE"},{"type":"Float","data":"LEFT"}],"meta":{"sourceTag":"table","role":"ws-after"}},
        {"id":"borders__border-conflict-style-107__3__0-063","name":"borders__border-conflict-style-107__3__0","properties":[{"type":"BorderTopWidth","data":{"px":25}},{"type":"BorderRightWidth","data":{"px":25}},{"type":"BorderBottomWidth","data":{"px":25}},{"type":"BorderLeftWidth","data":{"px":25}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"wpt__css2__borders__border-conflict-style-107__3-062"},"meta":{"sourceTag":"col","role":"ws-after"}},
        {"id":"borders__border-conflict-style-107__3__1-064","name":"borders__border-conflict-style-107__3__1","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":25}},{"type":"BorderRightWidth","data":{"px":25}},{"type":"BorderBottomWidth","data":{"px":25}},{"type":"BorderLeftWidth","data":{"px":25}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css2__borders__border-conflict-style-107__3-062"},"meta":{"sourceTag":"td"}},
        {"id":"wpt__css2__borders__border-conflict-style-107__4-065","name":"wpt__CSS2__borders__border-conflict-style-107__4","properties":[{"type":"BorderCollapse","data":"COLLAPSE"},{"type":"Float","data":"LEFT"}],"meta":{"sourceTag":"table","role":"ws-after"}},
        {"id":"borders__border-conflict-style-107__4__0-066","name":"borders__border-conflict-style-107__4__0","properties":[{"type":"BorderTopWidth","data":{"px":25}},{"type":"BorderRightWidth","data":{"px":25}},{"type":"BorderBottomWidth","data":{"px":25}},{"type":"BorderLeftWidth","data":{"px":25}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"wpt__css2__borders__border-conflict-style-107__4-065"},"meta":{"sourceTag":"colgroup","role":"ws-after"}},
        {"id":"borders__border-conflict-style-107__4__1-067","name":"borders__border-conflict-style-107__4__1","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":25}},{"type":"BorderRightWidth","data":{"px":25}},{"type":"BorderBottomWidth","data":{"px":25}},{"type":"BorderLeftWidth","data":{"px":25}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css2__borders__border-conflict-style-107__4-065"},"meta":{"sourceTag":"td"}}
    """

    /** css-tables/absolute-tables-008.tentative — a table wider than its containing block. */
    private val absolute = """
        {"id":"wpt__css-tables__absolute-tables-008.tentative__1-009","name":"wpt__css-tables__absolute-tables-008.tentative__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"MarginLeft","data":{"px":100}}]},
        {"id":"absolute-tables-008.tentative__1__0-010","name":"absolute-tables-008.tentative__1__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Position","data":"ABSOLUTE"},{"type":"BorderSpacing","data":{"type":"single","px":0}},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}},{"type":"Left","data":{"px":-100}}],"slot":{"parent":"wpt__css-tables__absolute-tables-008.tentative__1-009"},"meta":{"sourceTag":"table"}},
        {"id":"absolute-tables-008.tentative__1__0__0-011","name":"absolute-tables-008.tentative__1__0__0","properties":[{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"absolute-tables-008.tentative__1__0-010"},"text":"X X X X X X X X X","meta":{"sourceTag":"td"}}
    """

    /**
     * A 2 x 2 table (made for this test; no corpus page has a band that wins): every cell
     * has 2 px of black, and each kind of band is wider or equally wide somewhere.
     */
    private val bands = """
        {"id":"t","name":"t","properties":[{"type":"BorderCollapse","data":"COLLAPSE"}],"meta":{"sourceTag":"table"}},
        {"id":"a","name":"a","properties":[{"type":"BorderTopWidth","data":{"px":4}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"original":"teal"}}],"slot":{"parent":"t"},"meta":{"sourceTag":"colgroup"}},
        {"id":"g","name":"g","properties":[{"type":"BorderTopWidth","data":{"px":4}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"original":"red"}}],"slot":{"parent":"t"},"meta":{"sourceTag":"colgroup"}},
        {"id":"b","name":"b","properties":[{"type":"BorderTopWidth","data":{"px":4}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"original":"navy"}},{"type":"BorderLeftWidth","data":{"px":8}},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderLeftColor","data":{"original":"purple"}}],"slot":{"parent":"g"},"meta":{"sourceTag":"col"}},
        {"id":"body","name":"body","properties":[{"type":"BorderLeftWidth","data":{"px":3}},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderLeftColor","data":{"original":"grey"}},{"type":"BorderBottomWidth","data":{"px":7}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"original":"red"}}],"slot":{"parent":"t"},"meta":{"sourceTag":"tbody"}},
        {"id":"r0","name":"r0","properties":[],"slot":{"parent":"body"},"meta":{"sourceTag":"tr"}},
        {"id":"c00","name":"c00","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"original":"black"}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderRightColor","data":{"original":"black"}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"original":"black"}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderLeftColor","data":{"original":"black"}}],"slot":{"parent":"r0"},"meta":{"sourceTag":"td"}},
        {"id":"c01","name":"c01","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"original":"black"}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderRightColor","data":{"original":"black"}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"original":"black"}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderLeftColor","data":{"original":"black"}}],"slot":{"parent":"r0"},"meta":{"sourceTag":"td"}},
        {"id":"r1","name":"r1","properties":[{"type":"BorderTopWidth","data":{"px":6}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"original":"blue"}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderRightColor","data":{"original":"orange"}},{"type":"BorderBottomWidth","data":{"px":7}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"original":"green"}}],"slot":{"parent":"body"},"meta":{"sourceTag":"tr"}},
        {"id":"c10","name":"c10","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"original":"black"}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderRightColor","data":{"original":"black"}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"original":"black"}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderLeftColor","data":{"original":"black"}}],"slot":{"parent":"r1"},"meta":{"sourceTag":"td"}},
        {"id":"c11","name":"c11","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"original":"black"}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderRightColor","data":{"original":"black"}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"original":"black"}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderLeftColor","data":{"original":"black"}}],"slot":{"parent":"r1"},"meta":{"sourceTag":"td"}}
    """

    private fun px(c: IRComponent, type: String) =
        ValueExtractors.extractDp(c.properties.lastOrNull { it.type == type }?.data)?.value

    private fun grid(components: String) =
        TableSpanGrid.of(CollapsedBorderConflict.resolve(roots(components).first())) ?: error("no grid")

    @Test
    fun `an inset shadow is measured from the padding edge`() {
        val cell = grid(shadow).cells.single().component.properties.map { it.type to it.data }
        val config = ShadowExtractor.extractShadowConfig(cell)
            .withBorderBands(BordersFacade.extractConfig(cell, wptCaptureMode = true).sides)
        // The 20 px border on every side; without it the 60 px shadow left 20 px of red.
        val bands = config.borderBands
        assertEquals(listOf(20f, 20f, 20f, 20f), listOf(bands.left, bands.top, bands.right, bands.bottom).map { it.value })
    }

    @Test
    fun `inline content is above the borders and blocks below them`() {
        assertEquals(listOf(Layer(BOX, 0), Layer(LINES, 0), Layer(CONTENT, 0)), TableCellLayers.order(grid(inlineOverBorder)))
        assertEquals(listOf(Layer(BOX, 0), Layer(CONTENT, 0), Layer(LINES, 0)), TableCellLayers.order(grid(blockUnderBorder)))
    }

    @Test
    fun `the cell wins against row, group, column and column group`() {
        for (table in roots(floated)) {
            val cell = TableSpanGrid.of(CollapsedBorderConflict.resolve(table))!!.cells.single().component
            val colours = cell.properties.filter { it.type.startsWith("Border") && it.type.endsWith("Color") }
            assertEquals(4, colours.size)
            assertTrue(table.id, colours.all { "\"original\":\"green\"" in it.data.toString() })
        }
    }

    /** §17.6.2.1: the wider line wins, then row, row group, column, column group; one cell draws it. */
    @Test
    fun `a wider row, group or column wins its own lines only`() {
        val cells = TableSpanGrid.of(CollapsedBorderConflict.resolve(roots(bands).single()))!!.cells
        assertEquals(listOf(
            "c00: Top 4 teal, Right 8 purple, Bottom 6 blue, Left 3 grey",
            "c01: Top 4 navy, Right 2 black, Bottom 6 blue",
            "c10: Right 8 purple, Bottom 7 green, Left 3 grey",
            "c11: Right 5 orange, Bottom 7 green",
        ), cells.sortedBy { it.component.id }.map { c ->
            fun data(type: String) = c.component.properties.lastOrNull { it.type == type }?.data
            c.component.id + ": " + listOf("Top", "Right", "Bottom", "Left").mapNotNull { side ->
                data("Border${side}Width")?.let { w ->
                    val color = (data("Border${side}Color") as JsonObject).getValue("original") as JsonPrimitive
                    "$side ${ValueExtractors.extractDp(w)!!.value.toInt()} ${color.content}"
                }
            }.joinToString()
        })
    }

    @Test
    fun `floated tables of known size share a row`() {
        val row = RootFloatForest.rewrite(roots(floated)).single()
        assertEquals(List(4) { 50f to 50f }, row.children!!.map { px(it, "Width") to px(it, "Height") })
    }

    @Test
    fun `an absolute table is no wider than its containing block`() {
        val container = roots(absolute).single()
        assertEquals(100f, px(AbsposTableLimit.resolve(container, 16.0).children!!.single(), "MaxWidth"))
        // A word that may be wider than the limit: min-content wins, no limit is written.
        val long = roots(absolute.replace("X X X", "XXXXXXXXXXX")).single()
        assertSame(long, AbsposTableLimit.resolve(long, 16.0))
        // 300 px letters from an ancestor, or a font on the way down: not judged.
        assertSame(container, AbsposTableLimit.resolve(container, 300.0))
        val sized = container.copy(properties = container.properties + IRProperty("FontSize", JsonPrimitive(300)))
        assertSame(sized, AbsposTableLimit.resolve(sized, 16.0))
    }

    @Test
    fun `a td is centred in its row and the half of its line below is no free room`() {
        val g = grid(floated).let { one ->
            one.copy(cells = listOf(one.cells[0], one.cells[0].copy(col = 1)), cols = 2)
        }
        // Both own the 25 px line below: 60 against 100 leaves 40, half of it above.
        assertEquals(listOf(20.0, 0.0), TableCellLayers.offsets(g, listOf(60.0, 100.0), listOf(100.0), 0.0, 1.0))
    }
}

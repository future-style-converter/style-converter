package com.styleconverter.runtime.widgets

// Wave 58 (lane L29, U7) — the grip of a resizable box.
// Twin: UAResizeGripTests.swift.

import com.styleconverter.runtime.StyleApplier
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UAResizeGripTest {
    private fun roots(doc: String): List<IRComponent> = SlotComposer.compose(IRDocumentDecoder.decode(doc))
    private fun List<IRProperty>.with(type: String, value: String) =
        filterNot { it.type == type } + IRProperty(type, JsonPrimitive(value))

    @Test fun `only a resizable scroll container has a grip`() {
        val box = roots(PARAGRAPH).first()
        assertTrue(UAResizeGrip.isShown(box.properties))
        assertFalse(UAResizeGrip.isShown(box.children!!.first().properties))
        val none = box.properties.with("Resize", "NONE")
        val visible = box.properties.with("OverflowX", "VISIBLE").with("OverflowY", "VISIBLE")
        val clip = box.properties.with("OverflowX", "CLIP").with("OverflowY", "CLIP")
        for (other in listOf(none, visible, clip)) assertFalse(UAResizeGrip.isShown(other))
    }

    /** The reference's box ends at (116, 52); its grip runs from 107,49 to 113,43. */
    @Test fun `the grip is the reference's ten pixels`() {
        val pixels = UAControlStretch.grip(116f, 52f).filterIsInstance<UAWidgetOp.FillRect>()
        val at = pixels.map { it.x.toInt() to it.y.toInt() }.toSet()
        assertEquals((0..6).map { 107 + it to 49 - it }.toSet() + (0..2).map { 111 + it to 49 - it }, at)
    }

    private companion object {
        /** The first two boxes of css-anchor-position/anchor-fixed-pos-descendant, verbatim. */
        const val PARAGRAPH = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-anchor-position__anchor-fixed-pos-descendant__0-526","name":"wpt__css-anchor-position__anchor-fixed-pos-descendant__0","properties":[{"type":"Display","data":"BLOCK"},{"type":"OutlineWidth","data":{"type":"length","px":1}},{"type":"OutlineStyle","data":"SOLID"},{"type":"Height","data":{"type":"length","px":20}},{"type":"AnchorName","data":{"type":"single","name":"--foo"}},{"type":"Generic","data":{"propertyName":"anchor-scope","rawValue":"--foo","_unmapped":true}},{"type":"Resize","data":"HORIZONTAL"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":16}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":16}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"}],"meta":{"sourceTag":"p"}},{"id":"anchor-fixed-pos-descendant__0__0-527","name":"anchor-fixed-pos-descendant__0__0","properties":[{"type":"Position","data":"FIXED"},{"type":"PointerEvents","data":{"type":"none"}},{"type":"Left","data":{"px":0}},{"type":"AnchorName","data":{"type":"single","name":"--anchor"}},{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Top","data":{"px":16}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"wpt__css-anchor-position__anchor-fixed-pos-descendant__0-526"},"meta":{"sourceTag":"span"}}]}"""
    }
}

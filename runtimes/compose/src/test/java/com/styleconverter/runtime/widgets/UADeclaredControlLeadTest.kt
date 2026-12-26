package com.styleconverter.runtime.widgets

// Wave 58 (lane L29, U2) — the line space of a control with a baked size.
// Twin: UADeclaredControlLeadTests.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.layout.UAWidgetBlockLine
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UADeclaredControlLeadTest {
    private fun roots(doc: String): List<IRComponent> = SlotComposer.compose(IRDocumentDecoder.decode(doc))

    @Test fun `a baked progress bar stands 3px down its 20px line`() {
        assertEquals(UAWidgetBlockLine.Lead(3.0, 1.0), UADeclaredControlLead.of(roots(PROGRESS).single()))
    }

    @Test fun `a blockified, positioned or resized control has no line`() {
        val bar = roots(PROGRESS).single()
        fun with(type: String, value: String) = bar.copy(
            properties = bar.properties.map { if (it.type == type) it.copy(data = JsonPrimitive(value)) else it })
        for (other in listOf(with("Display", "BLOCK"), with("Position", "ABSOLUTE"), with("Height", "40px"))) {
            assertNull(UADeclaredControlLead.of(other))
        }
    }

    private companion object {
        /** css-ui/appearance-progress-bar-002, verbatim converter wire. */
        const val PROGRESS = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-ui__appearance-progress-bar-002__0-172","name":"wpt__css-ui__appearance-progress-bar-002__0","properties":[{"type":"Appearance","data":{"type":"auto"}},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":160}},{"type":"Height","data":{"type":"length","px":16}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"Display","data":"INLINE_BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"meta":{"sourceTag":"progress","attrs":{"value":0.5}}},{"id":"appearance-progress-bar-002__0__0-173","name":"appearance-progress-bar-002__0__0","properties":[{"type":"Appearance","data":{"type":"none"}}],"slot":{"parent":"wpt__css-ui__appearance-progress-bar-002__0-172"},"meta":{"sourceTag":"progress","attrs":{"value":0.5}}}]}"""
    }
}

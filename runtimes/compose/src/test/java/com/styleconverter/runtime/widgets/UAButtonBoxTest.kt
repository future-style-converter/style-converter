package com.styleconverter.runtime.widgets

// Wave 58 (lane L29, U5) — which box a button draws.
// Twin: UAButtonBoxTests.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.renderer.ContentsUnboxing
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class UAButtonBoxTest {
    private fun roots(doc: String): List<IRComponent> = SlotComposer.compose(IRDocumentDecoder.decode(doc))

    @Test fun `a button the author painted is an ordinary box with its children`() {
        val button = roots(PURPLE).single()
        val box = UAButtonBox.resolve(button)
        assertNull(box._tag)
        assertEquals(button.properties, box.properties)
        assertEquals(1, box.children!!.size)
    }

    @Test fun `the browser's own button style is left to the replica`() {
        val button = roots(BAKED).single()
        val box = UAButtonBox.resolve(button)
        assertEquals("button", box._tag)
        assertEquals(emptyList<IRProperty>(), box.properties.filter {
            it.type == "BackgroundColor" || it.type.startsWith("Border") && !it.type.endsWith("Radius") ||
                it.type.startsWith("Padding") })
        assertSame("once", box, UAButtonBox.resolve(box))
    }

    @Test fun `a painted button with text keeps its replica`() {
        val labelled = roots(PURPLE).single().copy(_text = "ok")
        assertSame(labelled, UAButtonBox.resolve(labelled))
    }

    @Test fun `an unboxed button is only its text`() {
        val text = ContentsUnboxing.resolve(roots(UNBOXED)[2])
        assertEquals("PASS", text._text)
        assertNull(text._tag)
        assertNull(UAWidgetsResolve.resolve(text))
    }

    private companion object {
        /** css-position/containing-block-change-button, verbatim converter wire. */
        const val PURPLE = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-position__containing-block-change-button__0-015","name":"wpt__css-position__containing-block-change-button__0","properties":[{"type":"Width","data":{"type":"length","px":400}},{"type":"Height","data":{"type":"length","px":400}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":{"r":128,"g":0,"b":128}}},{"type":"Position","data":"RELATIVE"},{"type":"Top","data":{"px":0}},{"type":"Left","data":{"px":0}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"MarginTop","data":{"px":50}},{"type":"MarginRight","data":{"px":50}},{"type":"MarginBottom","data":{"px":50}},{"type":"MarginLeft","data":{"px":50}},{"type":"PaddingTop","data":{"px":10}},{"type":"PaddingRight","data":{"px":10}},{"type":"PaddingBottom","data":{"px":10}},{"type":"PaddingLeft","data":{"px":10}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"Display","data":"INLINE_BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"meta":{"sourceTag":"button"}},{"id":"containing-block-change-button__0__0-016","name":"containing-block-change-button__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Top","data":{"px":150}},{"type":"Left","data":{"px":0}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"wpt__css-position__containing-block-change-button__0-015"}}]}"""
        /** The button of css-gaps/flex/flex-gap-decorations-023, verbatim but for its slot. */
        const val BAKED = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-gaps__flex__flex-gap-decorations-023__2-182","name":"wpt__css-gaps__flex__flex-gap-decorations-023__2","properties":[{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":108.641}},{"type":"Height","data":{"type":"length","px":21}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":6}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":6}},{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"OUTSET"},{"type":"BorderRightStyle","data":"OUTSET"},{"type":"BorderBottomStyle","data":"OUTSET"},{"type":"BorderLeftStyle","data":"OUTSET"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9372549019607843,"g":0.9372549019607843,"b":0.9372549019607843},"original":{"r":239,"g":239,"b":239}}},{"type":"Display","data":"INLINE_BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"text":"Set decorations","meta":{"sourceTag":"button"}}]}"""
        /** css-display/display-contents-button, verbatim converter wire. */
        const val UNBOXED = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-display__display-contents-button__0-028","name":"wpt__css-display__display-contents-button__0","properties":[{"type":"FontKerning","data":"NONE"},{"type":"FontFeatureSettings","data":{"type":"features","features":[{"tag":"kern","value":0}]}}],"meta":{"role":"body-root"}},{"id":"wpt__css-display__display-contents-button__1-029","name":"wpt__css-display__display-contents-button__1","properties":[],"text":"You should see the word PASS below.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-display__display-contents-button__2-030","name":"wpt__css-display__display-contents-button__2","properties":[{"type":"All","data":"INITIAL"},{"type":"FontKerning","data":"NONE"},{"type":"FontFeatureSettings","data":{"type":"features","features":[{"tag":"kern","value":0}]}},{"type":"BorderTopWidth","data":{"px":10}},{"type":"BorderRightWidth","data":{"px":10}},{"type":"BorderBottomWidth","data":{"px":10}},{"type":"BorderLeftWidth","data":{"px":10}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Display","data":"CONTENTS"}],"text":"PASS","meta":{"sourceTag":"button"}}]}"""
    }
}

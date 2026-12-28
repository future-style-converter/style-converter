package com.styleconverter.runtime.widgets

// Wave 57 lane L2 (U5) — the text field's placeholder, decoded from the REAL
// wire of css-cascade/revert-layer-015 and css-pseudo/
// first-line-and-placeholder (components copied from their per-test IR of the
// lane's web proof). Swift twin: UAPlaceholderTests.swift.

import com.styleconverter.runtime.core.ir.IRAttrs
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.widgets.UAWidgetsGeometry.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class UAPlaceholderTest {

    /** The one input of a document, with these attrs, as the wire writes it. */
    private fun field(attrs: String): IRComponent = IRDocumentDecoder.decode(
        """{"irVersion":2,"minReaderVersion":2,"components":[
            {"id":"i","name":"i","properties":[
              {"type":"Position","data":"STATIC"},
              {"type":"MarginTop","data":{"px":0.0}},{"type":"MarginRight","data":{"px":0.0}},
              {"type":"MarginBottom","data":{"px":0.0}},{"type":"MarginLeft","data":{"px":0.0}}],
             "meta":{"sourceTag":"input","attrs":$attrs}}]}"""
    ).components.single()

    /** The paint plan of that field, one pin string per op. */
    private fun pins(component: IRComponent): List<String> {
        val spec = UAWidgetsResolve.resolve(component)!!
        assertEquals(Kind.TEXTFIELD, spec.kind)
        return UAWidgetsGeometry.plan(spec) { it.length * 6f }.map { it.pin }
    }

    @Test
    fun `revert-layer-015 shows its placeholder in the browser grey on a green band`() {
        val c = field("""{"placeholder":"placeholder","placeholderBackground":"rgb(0, 128, 0)"}""")
        // Reference: green x 20..165, y 20..35 in a field at (16, 17).
        assertEquals(
            listOf(
                // The field has rounded corners since wave 58 (L29 U1), as in Chrome.
                "fillRRect 0 0 153 21 2 #FFFFFFFF",
                "strokeRRect 0.5 0.5 152 20 2 #FF767676",
                "fillRect 4 3 145 15 #FF008000",
                "label 'placeholder' 4 15 13.33 ua #FF757575",
            ),
            pins(c)
        )
        // No wire height, so the line box still leads the field by its pixel.
        assertNotNull(UAWidgetsResolve.blockLead(c))
    }

    @Test
    fun `first-line-and-placeholder shows red text and no band`() {
        val pins = pins(field("""{"placeholder":"this text should be red","placeholderColor":"rgb(255, 0, 0)"}"""))
        assertEquals(3, pins.size)
        assertEquals("label 'this text should be red' 4 15 13.33 ua #FFFF0000", pins.last())
    }

    @Test
    fun `a value hides the placeholder, its colour and its band`() {
        val shown = UAPlaceholder.shown(
            IRAttrs(value = "typed", placeholder = "hint", placeholderColor = "red", placeholderBackground = "green")
        )
        assertEquals(UAPlaceholder.Shown("typed", UAWidgetsGeometry.BLACK, null), shown)
        // An unreadable token keeps the browser's grey instead of losing the text.
        assertEquals(UAPlaceholder.INK, UAPlaceholder.shown(IRAttrs(placeholder = "hint", placeholderColor = "nope")).ink)
        // Neither attribute: the empty black label of before.
        assertEquals("", UAPlaceholder.shown(null).text)
        assertNull(UAPlaceholder.shown(null).band)
    }

    @Test
    fun `a textarea keeps its lines and characters and is not refused`() {
        // wave 60: the golden schema/conformance/fixtures/v2/textarea-size.json carries both keys.
        val attrs = field("""{"rows":"5","cols":"40"}""").attrs
        assertEquals("5", attrs?.rows)
        assertEquals("40", attrs?.cols)
    }
}

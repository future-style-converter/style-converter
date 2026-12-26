package com.styleconverter.runtime.typography.inline

// Wave 57 L15 U6 — a word with a browser spelling / grammar marker stays inside
// its line; wave 58: and the paragraph draws the marker. The document is the converter's own output for css-text-decor/
// text-decoration-line-grammar-error-color-001 (second block), verbatim.

import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.typography.DecorationColorOps
import com.styleconverter.runtime.typography.DecorationOps
import com.styleconverter.runtime.typography.DecorationRanges
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ErrorMarkerLineTest {

    private fun prop(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))

    @Test
    fun `the marked word folds into one line and the marker is a line of its own`() {
        val host = SlotComposer.compose(IRDocumentDecoder.decode(GRAMMAR_ERROR)).single()
        val outcome = InlineRunFold.fold(
            entries = InlineRunPlan.resolve(host.runs, host.children)!!.entries,
            children = host.children!!, hostProperties = host.properties, hostEffectiveLang = host.lang,
        )
        // Without ErrorMarkerLine: Bailed("member-prop:Generic") — three stacked blocks.
        assertTrue("must fold: $outcome", outcome is InlineRunFold.Outcome.Folded)
        val folded = outcome as InlineRunFold.Outcome.Folded
        assertEquals("The quikc brown fox.", folded.text)
        // The word paints nothing of its own: the author colour beside the
        // marker is inert (the assertion of the test).
        assertEquals(emptyList<InlineRunFold.Span>(), folded.spans)
        val line = folded.lines.single()
        assertEquals(DecorationColorOps.Rgba(83f / 255, 195f / 255, 101f / 255, 1f), line.color)
        // Chrome 155 draws the word from 33.6 to 74.7 px of the line: eleven squares, the last one cut to 1 px, on the
        // first two rows under the baseline. The reference has them at 49..90 from the page's edge.
        val band = DecorationRanges.bands(
            folded.lines, listOf(DecorationRanges.VisualLine(0, folded.text.length, 15f)),
            DecorationRanges.Paragraph(16f, 9f, DecorationOps.LineStyle.SOLID, null, 7f), folded.text.length, { it },
            { _, from, to -> assertEquals("quikc", folded.text.substring(from, to)); 33.6f to 74.7f }, { false },
        ).single()
        val squares = DecorationOps.styleOps(band.band.left, band.band.top, band.band.width, band.band.thickness, band.style)
            .map { it as DecorationOps.Op.Band }
        assertEquals((33..73 step 4).map { it.toFloat() }, squares.map { it.left })
        assertEquals(listOf(2f, 1f), squares.takeLast(2).map { it.width })
        assertTrue(squares.all { it.top == 16f && it.height == 2f })
    }

    @Test
    fun `other untyped values keep their refusal and a lone decoration colour is no marker`() {
        // Not a marker: any other Generic still refuses by name.
        val other = listOf(prop("Generic", """{"propertyName":"display","rawValue":"inline list-item"}"""))
        assertNull(ErrorMarkerLine.of(other))
        assertEquals(InlineSpanRing.Admission.Refused("member-prop:Generic"), InlineSpanRing.admit("span", other, emptyList()))
        // A decoration colour without a marker is a plain member: the paragraph draws a member's
        // line in its own colour (wave 57, lane L3), and here there is no line to draw.
        val colour = listOf(prop("TextDecorationColor", """{"srgb":{"r":1,"g":0,"b":0}}"""))
        assertNull(ErrorMarkerLine.of(colour))
        val admitted = InlineSpanRing.admit("span", colour, emptyList()) as InlineSpanRing.Admission.Admitted
        assertTrue(admitted.style.isPlain)
    }

    private companion object {
        const val GRAMMAR_ERROR = """{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"g1-002","name":"g1","properties":[],"text":"The brown fox.","meta":{"role":"ws-after","runs":[{"text":"The "},{"child":"g1__0"},{"text":" brown fox."}]}},
{"id":"g1__0-003","name":"g1__0","properties":[{"type":"Generic","data":{"propertyName":"text-decoration-line","rawValue":"grammar-error","_unmapped":true}},{"type":"TextDecorationColor","data":{"srgb":{"r":0.7843137254901961,"g":0.8823529411764706,"b":0.19607843137254902,"a":0.75},"original":{"r":200,"g":225,"b":50,"a":0.75}}}],"slot":{"parent":"g1-002"},"text":"quikc","meta":{"sourceTag":"span"}}]}"""
    }
}

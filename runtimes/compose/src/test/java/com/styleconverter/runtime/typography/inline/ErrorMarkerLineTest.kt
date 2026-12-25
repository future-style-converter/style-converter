package com.styleconverter.runtime.typography.inline

// Wave 57 L15 U6 — a word with a browser spelling / grammar marker stays inside
// its line. The document is the converter's own output for css-text-decor/
// text-decoration-line-grammar-error-color-001 (second block), verbatim.

import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ErrorMarkerLineTest {

    private fun prop(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))

    @Test
    fun `the marked word folds into one line and the marker is a named loss`() {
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
        // marker is inert (the assertion of the test) — but the loss is named.
        val span = folded.spans.single()
        assertTrue(span.style.isPlain)
        assertEquals("quikc", folded.text.substring(span.start, span.end))
        assertEquals(listOf("error-marker(grammar-error)"), span.statedLossTypes)
    }

    @Test
    fun `other untyped values and a lone decoration colour keep their refusal`() {
        // Not a marker: any other Generic still refuses by name.
        val other = listOf(prop("Generic", """{"propertyName":"display","rawValue":"inline list-item"}"""))
        assertNull(ErrorMarkerLine.of(other))
        assertEquals(InlineSpanRing.Admission.Refused("member-prop:Generic"), InlineSpanRing.admit("span", other, emptyList()))
        // A real, diverging decoration colour without a marker is still refused.
        val colour = listOf(prop("TextDecorationColor", """{"srgb":{"r":1,"g":0,"b":0}}"""))
        assertTrue(InlineSpanRing.admit("span", colour, emptyList()) is InlineSpanRing.Admission.Refused)
    }

    private companion object {
        const val GRAMMAR_ERROR = """{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"g1-002","name":"g1","properties":[],"text":"The brown fox.","meta":{"role":"ws-after","runs":[{"text":"The "},{"child":"g1__0"},{"text":" brown fox."}]}},
{"id":"g1__0-003","name":"g1__0","properties":[{"type":"Generic","data":{"propertyName":"text-decoration-line","rawValue":"grammar-error","_unmapped":true}},{"type":"TextDecorationColor","data":{"srgb":{"r":0.7843137254901961,"g":0.8823529411764706,"b":0.19607843137254902,"a":0.75},"original":{"r":200,"g":225,"b":50,"a":0.75}}}],"slot":{"parent":"g1-002"},"text":"quikc","meta":{"sourceTag":"span"}}]}"""
    }
}

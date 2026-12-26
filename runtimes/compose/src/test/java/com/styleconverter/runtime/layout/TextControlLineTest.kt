package com.styleconverter.runtime.layout

// Wave 58 (lane L29, U3) — a text run and the checkbox after it share a line.
// Twin: TextControlLineTests.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.layout.position.AtomicInlineShrinkToFit
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class TextControlLineTest {
    private fun roots(doc: String): List<IRComponent> = SlotComposer.compose(IRDocumentDecoder.decode(doc))

    @Test fun `the sentence and its checkbox are items of one row`() {
        val host = roots(SENTENCE).single()
        val row = TextControlLine.resolve(host)
        assertNull(row._text)
        assertNull(row.runs)
        val (label, control) = row.children!!
        assertEquals("The following checkbox should be red:\u00A0", label._text)
        val authored = host.children!!.single()
        assertEquals("the control itself", authored.copy(properties = control.properties), control)
        assertEquals("its style stays", authored.properties, control.properties.dropLast(1))
        // Neither item may take the whole line, or the row has two lines.
        for (item in listOf(label, control)) assertTrue(
            AtomicInlineShrinkToFit.suppressesBlockAutoWidth(item.properties, verticalWritingMode = false))
        assertEquals("FLEX", row.properties.single { it.type == "Display" }.data.jsonPrimitive.content)
        assertEquals("its own style stays", host.properties, row.properties.take(host.properties.size))
    }

    @Test fun `a host that styles its line and a bigger control keep the fallback`() {
        val host = roots(SENTENCE).single()
        val tall = host.copy(properties = host.properties + IRProperty("LineHeight", JsonPrimitive("40px")))
        val field = host.copy(children = host.children!!.map { it.copy(attrs = it.attrs!!.copy(type = "text")) })
        val floated = host.copy(children = host.children!!.map {
            it.copy(properties = it.properties + IRProperty("Float", JsonPrimitive("RIGHT"))) })
        for (other in listOf(tall, field, floated)) assertSame(other, TextControlLine.resolve(other))
    }

    private companion object {
        /** css-ui/accent-color-parent-currentcolor, verbatim converter wire. */
        const val SENTENCE = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-ui__accent-color-parent-currentcolor__0-001","name":"wpt__css-ui__accent-color-parent-currentcolor__0","properties":[{"type":"AccentColor","data":{"type":"color","original":"currentColor"}},{"type":"Color","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"text":"The following checkbox should be red:","meta":{"runs":[{"text":"The following checkbox should be red: "},{"child":"accent-color-parent-currentcolor__0__0"}]}},{"id":"accent-color-parent-currentcolor__0__0-002","name":"accent-color-parent-currentcolor__0__0","properties":[{"type":"Color","data":{"original":"unset"}}],"slot":{"parent":"wpt__css-ui__accent-color-parent-currentcolor__0-001"},"meta":{"sourceTag":"input","attrs":{"type":"checkbox","checked":true}}}]}"""
    }
}

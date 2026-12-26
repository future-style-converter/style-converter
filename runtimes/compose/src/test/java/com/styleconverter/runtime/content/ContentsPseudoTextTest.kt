package com.styleconverter.runtime.content

// Wave 58 L2 U5 — generated text beside other content stands inside its element
// (CSS 2.1 §12.1, css-display-3 §2.5). Twin: ContentsPseudoTextTests.swift.
//
// SEEN FAILING with `mounted` returning its argument: all of them.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.ContentsUnboxing
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class ContentsPseudoTextTest {

    /** What the renderer lays out in the [n]th fieldset of the page below. */
    private fun fieldset(n: Int): IRComponent = ContentsUnboxing.resolve(
        SlotComposer.compose(IRDocumentDecoder.decode(FIELDSETS)).first { it.name == "fs__$n" })

    private fun texts(c: IRComponent) = c.children!!.map { it._text }

    @Test
    fun `an after text stands below the block child of a contents element`() {
        val box = fieldset(2)
        assertEquals(listOf(null, "::after"), texts(box))
        // Neither the element nor its bucket is left to be drawn.
        assertEquals(listOf("fs__2__0__0-127", "fs__2__0-126::after"), box.children!!.map { it.id })
    }

    @Test
    fun `two after texts share one line and the legend has no box`() {
        val box = fieldset(9)
        assertEquals(listOf("legend::after"), texts(box))
        assertNull(box.pseudos)
        assertEquals(emptyList<String>(), box.children!![0].properties.map { it.type })
    }

    @Test
    fun `before and after stand inside the frame of a legend`() {
        val box = fieldset(10)
        assertEquals(listOf("static legend", "legend"), texts(box))
        assertEquals(listOf(true, false), box.children!!.map { c -> c.properties.any { it.type == "BorderTopStyle" } })
    }

    @Test
    fun `every other host keeps its bucket`() {
        fun host(properties: String, bucket: String, more: String = "") = SlotComposer.compose(IRDocumentDecoder.decode(
            """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"h","name":"h","properties":[$properties],
                "text":"One"$more,"pseudos":{$bucket}}]}"""))[0]
        val before = """"before":{"properties":{"content":"\"1 \""},"_text":"1 "}"""
        val contents = """{"type":"Display","data":"CONTENTS"}"""
        // counter-list-item-slot-order: text only, no frame.
        val plain = host("", before)
        assertEquals(setOf("before"), plain.pseudos!!.keys)
        assertSame(plain, ContentsPseudoText.mounted(plain))
        // display-contents-dynamic-before-after-first-letter-001: a colour of its own.
        val styled = before.replace("\"content\"", "\"color\":\"green\",\"content\"")
        assertEquals("One", host(contents, styled)._text)
        assertEquals("One", host("$contents,{\"type\":\"Position\",\"data\":\"RELATIVE\"}", before)._text)
        assertEquals("One", host(contents, before, ""","meta":{"runs":[{"text":"One"}]}""")._text)
        assertEquals("1 One", host(contents, before)._text)
    }

    private companion object {
        /** wave57-final css-display/display-contents-fieldset-002, fieldsets 3, 10 and 11; only the
         *  properties read here, names shortened. */
        const val FIELDSETS = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"fs__2-125","name":"fs__2","properties":[{"type":"BorderTopStyle","data":"GROOVE"},{"type":"Display","data":"BLOCK"}],"meta":{"sourceTag":"fieldset","role":"ws-after"}},{"id":"fs__2__0-126","name":"fs__2__0","properties":[{"type":"Display","data":"CONTENTS"}],"slot":{"parent":"fs__2-125"},"pseudos":{"after":{"properties":{"content":"\"::after\""},"_text":"::after"}}},{"id":"fs__2__0__0-127","name":"fs__2__0__0","properties":[{"type":"Display","data":"BLOCK"}],"slot":{"parent":"fs__2__0-126"},"meta":{"sourceTag":"span"}},{"id":"fs__9-147","name":"fs__9","properties":[{"type":"BorderTopStyle","data":"GROOVE"},{"type":"Display","data":"BLOCK"}],"meta":{"sourceTag":"fieldset","role":"ws-after"},"pseudos":{"after":{"properties":{"content":"\"::after\""},"_text":"::after"}}},{"id":"fs__9__0-148","name":"fs__9__0","properties":[{"type":"Display","data":"CONTENTS"},{"type":"BorderTopStyle","data":"SOLID"}],"slot":{"parent":"fs__9-147"},"meta":{"sourceTag":"legend"},"pseudos":{"after":{"properties":{"content":"\"legend\""},"_text":"legend"}}},{"id":"fs__10-149","name":"fs__10","properties":[{"type":"BorderTopStyle","data":"GROOVE"},{"type":"Display","data":"BLOCK"}],"meta":{"sourceTag":"fieldset","role":"ws-after"}},{"id":"fs__10__0-150","name":"fs__10__0","properties":[{"type":"Display","data":"BLOCK"},{"type":"BorderTopStyle","data":"SOLID"}],"slot":{"parent":"fs__10-149"},"meta":{"sourceTag":"legend"},"pseudos":{"after":{"properties":{"content":"\"legend\""},"_text":"legend"},"before":{"properties":{"content":"\"static \""},"_text":"static "}}},{"id":"fs__10__1-151","name":"fs__10__1","properties":[{"type":"Display","data":"CONTENTS"},{"type":"BorderTopStyle","data":"SOLID"}],"slot":{"parent":"fs__10-149"},"meta":{"sourceTag":"legend"},"pseudos":{"after":{"properties":{"content":"\"legend\""},"_text":"legend"}}}]}"""
    }
}

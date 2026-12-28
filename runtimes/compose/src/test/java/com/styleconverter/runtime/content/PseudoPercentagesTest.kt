package com.styleconverter.runtime.content

// Wave 58 (L9 U1) — percentages and stretched sides of a generated box count from
// its element. Buckets as in the per-test IR of the named documents.
// Twin: PseudoPercentagesTests.swift, same rows.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PseudoPercentagesTest {

    /** The composed host: [props] and [rest] as wire JSON, under a root with [rootProps]. */
    private fun host(props: String, rest: String, rootProps: String = ""): IRComponent =
        SlotComposer.compose(IRDocumentDecoder.decode(
            """{"irVersion":2,"minReaderVersion":2,"components":[
                {"id":"root","name":"root","properties":[$rootProps]},
                {"id":"host","name":"host","properties":[$props],"slot":{"parent":"root"},$rest}]}"""))[0].children!![0]

    private fun IRComponent.data(type: String) = properties.lastOrNull { it.type == type }?.data?.toString()

    // css-anchor-position/anchor-name-multicol-003, the box at 10px / 120px.
    private val anchored = """{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":10}},
        {"type":"Height","data":{"type":"length","px":100}}"""
    private fun cover(place: String) =
        """"pseudos":{"before":{"properties":{"position":"absolute","background":"green","content":"\"\"",$place}}}"""

    @Test
    fun `a percentage counts from the positioned host`() {
        val box = host(anchored, cover(""""width":"100%","height":"50%","top":"50%"""")).children!!.single()
        assertEquals("""{"type":"length","px":10.0}""", box.data("Width"))
        assertEquals("""{"type":"length","px":50.0}""", box.data("Height"))
        assertEquals("""{"px":50.0}""", box.data("Top"))
    }

    @Test
    fun `two sides without a size stretch the box between them`() {
        // css-anchor-position/anchor-position-multicol-002, 150px instead of its host's width.
        val wide = anchored.replace("\"px\":10}", "\"px\":150}")
        val box = host(wide, cover(""""left":"50px","right":"50px","height":"25%"""")).children!!.single()
        assertEquals("""{"px":50.0}""", box.data("Left"))
        assertEquals("""{"type":"length","px":50.0}""", box.data("Width"))
        assertNull(box.data("Right"))
    }

    @Test
    fun `without a positioned host of known size the percentage goes to the layout`() {
        val decls = cover(""""width":"100%","height":"50%"""")
        // Wave 60: the box stays, and its containing block is found when it is drawn.
        for (of in listOf(anchored.replace("ABSOLUTE", "STATIC"), """{"type":"Position","data":"ABSOLUTE"}""")) {
            val box = host(of, decls).children!!.single()
            assertEquals("""{"type":"percentage","value":100.0}""", box.data("Width"))
            assertEquals("\"ABSOLUTE\"", box.data("Position"))
        }
    }
}

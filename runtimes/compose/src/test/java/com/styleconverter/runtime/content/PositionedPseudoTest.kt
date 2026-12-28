package com.styleconverter.runtime.content

// Wave 57 L15 U8 — a `::before` / `::after` with a position is drawn as a real
// box (CSS 2.1 §12.1, §9.7). Twin: PositionedPseudoTests.swift, same rows.

import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class PositionedPseudoTest {

    /** The second box of anchor-function-chain-pseudo-elements as the extractor writes it now. */
    private val chain = """"position":"absolute","left":"60px","top":"0px","anchor-name":"--box",
        "width":"50px","height":"50px","content":"\"\"","background-color":"#99cf99""""

    private fun claim(decls: String) = PseudoGeneratedBox.claim(
        Json.parseToJsonElement("""{"properties":{$decls}}""").jsonObject, "before", null)

    /** A root of the given position holding one host with the bucket. */
    private fun compose(decls: String, extra: String = "") = SlotComposer.compose(IRDocumentDecoder.decode(
        """{"irVersion":2,"minReaderVersion":2,"components":[
            {"id":"root","name":"root","properties":[]},
            {"id":"host","name":"host","properties":[],"slot":{"parent":"root"},
             "pseudos":{"before":{"properties":{$decls}}$extra}}]}"""))[0].children!![0]

    @Test
    fun `the chain box is typed, blockified and placed`() {
        val p = claim(chain)!!.properties.associate { it.type to it.data.toString() }
        assertEquals("\"BLOCK\"", p["Display"])
        assertEquals("\"ABSOLUTE\"", p["Position"])
        assertEquals("""{"px":60.0}""", p["Left"])
        assertEquals("""{"px":0.0}""", p["Top"])
        assertEquals("""{"type":"length","px":50.0}""", p["Width"])
    }

    @Test
    fun `no box without content, under display none, or with a place we cannot read`() {
        assertNotNull(claim(chain))
        // before-dynamic-display-none: the word FAIL must not appear.
        assertNull(claim("$chain,\"display\":\"none\""))
        assertNull(claim(chain.replace("\"content\":\"\\\"\\\"\",", "")))
        assertNull(claim(chain.replace("\"\\\"\\\"\"", "\"none\"")))
        // Wave 60: a declaration nobody reads is lost alone (css-syntax-3 §9), the box and its other values stay:
        // an unresolved anchor, a percentage without a known host, a position-area.
        for (odd in listOf(chain.replace("60px", "calc(anchor(--box right) + 10px)"), chain.replace("\"left\":\"60px\"", "\"left\":\"50%\""),
            "$chain,\"position-area\":\"bottom right\"")) {
            val p = claim(odd)!!.properties.associate { it.type to it.data.toString() }
            assertEquals(odd, """{"type":"length","px":50.0}""", p["Width"])
            assertEquals(odd, "position-area" in odd, p["Left"] == """{"px":60.0}""")
            assertNull(p["PositionArea"])
        }
        // The same insets on a box in flow stay refused.
        assertNull(claim(chain.replace("absolute", "relative") + ",\"display\":\"block\""))
    }

    /** Wave 59: the pink strip of anchor-fixed-pos-descendant. SEEN FAILING without the `inset` case. */
    @Test
    fun `the inset shorthand is four sides`() {
        val strip = """"content":"\"\"","position":"absolute","inset":"0","anchor-name":"--anchor",
            "width":"10px","background-color":"pink""""
        val p = claim(strip)!!.properties.associate { it.type to it.data.toString() }
        for (side in listOf("Top", "Right", "Bottom", "Left")) assertEquals(side, """{"px":0.0}""", p[side])
        val three = PositionedPseudo.insets("1px 2px 3px")!!.associate { it.type to it.data.toString() }
        assertEquals(mapOf("Top" to 1.0, "Right" to 2.0, "Bottom" to 3.0, "Left" to 2.0)
            .mapValues { """{"px":${it.value}}""" }, three)
        // Wave 60, round 6: `auto` declares nothing; `inset: auto 0 0 0` is a strip along the bottom.
        assertEquals(listOf("Right", "Bottom", "Left"), PositionedPseudo.insets("auto 0 0 0")!!.map { it.type })
        assertNull(PositionedPseudo.insets("0 anchor(--a bottom)"))
        assertNull(PositionedPseudo.insets("0 0 0 0 0"))
        // Which of the two is later is not on the wire: no box, on both runtimes.
        for (clash in listOf("$strip,\"bottom\":\"10px\"", "\"top\":\"7px\",$strip")) assertNull(claim(clash))
    }

    @Test
    fun `the box is a child of its host before anything is rendered`() {
        val host = compose(chain, ""","after":{"properties":{"background-color":"#99cf99"}}""")
        assertEquals(listOf("host::before"), host.children!!.map { it.id })
        // Used up, so the renderer's fold cannot draw it twice; the other has no `content`
        // and therefore no box (wave 60, PseudoWithoutBox).
        assertNull(host.pseudos)
        assertSame(host, PositionedPseudo.mounted(host))
        // Wave 60: so is an empty box in flow with a ground of its own.
        assertEquals(listOf("host::before"), compose("""%s""".format(""""content":"\"\"","display":"block","background":"green"""")).children!!.map { it.id })
    }
}

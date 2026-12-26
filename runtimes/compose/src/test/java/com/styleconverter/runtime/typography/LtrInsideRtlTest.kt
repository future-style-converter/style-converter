package com.styleconverter.runtime.typography

// Wave 58 (lane L24, U5) — an ltr box in an rtl one says so, with text only too.

import com.styleconverter.runtime.CorpusTree
import com.styleconverter.runtime.CorpusTree.word
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LtrInsideRtlTest {

    @Test
    fun `the text leaf of contain-body-dir-001 turns back to ltr`() {
        val leaf = CorpusTree.of("css-contain", "contain-body-dir-001")
            .first { it.children.isNullOrEmpty() && !it._text.isNullOrBlank() && it.word("Direction") == "LTR" }
        assertTrue(LtrInsideRtl.turnsBack(leaf, isLtr = true, ambientRtl = true, wptCapture = true))
        // Nothing to turn, an rtl leaf, and the committed fixtures.
        assertFalse(LtrInsideRtl.turnsBack(leaf, isLtr = true, ambientRtl = false, wptCapture = true))
        assertFalse(LtrInsideRtl.turnsBack(leaf, isLtr = false, ambientRtl = true, wptCapture = true))
        assertFalse(LtrInsideRtl.turnsBack(leaf, isLtr = true, ambientRtl = true, wptCapture = false))
        // An empty box draws nothing that has a direction.
        assertFalse(LtrInsideRtl.turnsBack(leaf.copy(_text = null), true, ambientRtl = true, wptCapture = true))
    }
}

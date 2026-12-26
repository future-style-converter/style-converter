// Wave 59 (lane L6) — a box around one word is that word. The document is the
// wire of css-display/display-contents-before-after-003, names shortened. Twin:
// WordBoxTests.swift. SEEN FAILING without the fix: with `asSpan` returning null
// the line does not fold and three rows are drawn.
package com.styleconverter.runtime.typography.inline

import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WordBoxTest {

    private fun fold(from: String = "", to: String = ""): String? {
        val text = if (from.isEmpty()) DOC else DOC.replace(from, to)
        assertTrue(from, from.isEmpty() || text != DOC)
        val host = SlotComposer.compose(IRDocumentDecoder.decode(text)).first()
        val outcome = InlineRunFold.fold(
            entries = InlineRunPlan.resolve(host.runs, host.children)!!.entries,
            children = host.children!!, hostProperties = host.properties, hostEffectiveLang = host.lang)
        return (outcome as? InlineRunFold.Outcome.Folded)?.text
    }

    @Test
    fun `the word joins its line`() {
        assertEquals("PASS", fold())
        assertEquals("PASS", fold("INLINE_FLEX", "INLINE_BLOCK"))
    }

    @Test
    fun `a box that shows or could break stays a box`() {
        assertNull(fold(""""text":"AS"}""", """"text":"A S"}"""))
        assertNull(fold("""{"type":"FlexDirection","data":"COLUMN"}""", """{"type":"Width","data":{"px":50}}"""))
        assertNull(fold("INLINE_FLEX", "FLEX"))
    }

    private companion object {
        const val DOC = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"l","name":"l","properties":[],"text":"PS","meta":{"runs":[{"text":"P"},{"child":"k"},{"text":"S"}]}},{"id":"k","name":"k","properties":[{"type":"Display","data":"INLINE_FLEX"},{"type":"FlexDirection","data":"COLUMN"}],"slot":{"parent":"l"},"text":"AS"}]}"""
    }
}

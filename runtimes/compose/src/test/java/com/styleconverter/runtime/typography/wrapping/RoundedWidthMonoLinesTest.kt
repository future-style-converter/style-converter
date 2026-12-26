package com.styleconverter.runtime.typography.wrapping

// Wave 58 (lane L11, U6) — a line that fits the declared width but not the whole-pixel box.

import com.styleconverter.runtime.typography.inline.FirstLetterLaneDocs as Docs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.ceil

class RoundedWidthMonoLinesTest {
    private val cell = 9.6328f                                       // DejaVu Sans Mono, 16 px
    private val root = Docs.root(Docs.firstLineLineHeight001)

    private fun lines(text: String, advance: (String) -> Float = { ceil(it.length * cell) }) =
        RoundedWidthLine.monospaceLines(root.properties, text, 433, 1f, { cell }, advance)

    @Test fun `45 characters fit a 45ch box`() {
        val all = lines(root._text!!)!!
        assertEquals("sit amet, consectetur adipiscing elit, sed do", all.first())
        assertEquals(45, all.first().length)
        assertEquals(5, all.size)
    }

    @Test fun `the platform keeps every other paragraph`() {
        assertNull(lines("sit amet, consectetur adipiscing elit"))                      // one line
        assertNull(lines("sit amet, consectetur adipiscing elites, sed do eiusmod"))      // no line is lost
        assertNull(lines(root._text!!) { if ('i' in it) 40f else 150f })                 // not a monospace face
    }
}

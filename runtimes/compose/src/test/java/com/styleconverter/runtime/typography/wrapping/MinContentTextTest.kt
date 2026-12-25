package com.styleconverter.runtime.typography.wrapping

import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 57 (lane L4, unit U1) — a `width: min-content` text box breaks at every
 * soft wrap opportunity and nowhere else. Pinned on the converted document of
 * css-text/hyphens/hyphens-auto-min-content. Twin: MinContentTextTests.
 */
class MinContentTextTest {

    /** Every character ten pixels wide: enough to tell the pieces apart. */
    private val tenEach: (String) -> Float = { it.length * 10f }

    @Test
    fun `the corpus date breaks after each hyphen that follows a digit`() {
        val box = IRDocumentDecoder.decode(DATE).components.single()
        assertTrue(MinContentText.sizesTheBox(box.properties))
        // The reference box holds two lines: `12-12` is narrower than `2020-`
        // plus nothing, so the two short pieces share the second line.
        assertEquals(listOf("2020-", "12-12"), MinContentText.lines(box._text!!, "-", tenEach))
    }

    @Test
    fun `another width keyword is not claimed`() {
        // The same document with the keyword its reference does not use.
        val box = IRDocumentDecoder.decode(DATE.replace("min-content\"", "max-content\"")).components.single()
        assertFalse(MinContentText.sizesTheBox(box.properties))
    }

    @Test
    fun `a taken soft hyphen counts into the width it needs`() {
        // css-text-3 §6.1: the hyphen is painted, so `extra‑` is six wide.
        assertEquals(listOf("extra-", "ordi", "nary"),
            MinContentText.lines("extra\u00ADordi nary", "-", tenEach))
    }

    @Test
    fun `text whose breaks the module does not know is left alone`() {
        // Ideographs may break anywhere; the caller keeps its own path.
        assertNull(MinContentText.lines("\u6F22\u5B57", "-", tenEach))
    }

    private companion object {
        const val DATE = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text__hyphens__hyphens-auto-min-content__0-324","name":"wpt__css-text__hyphens__hyphens-auto-min-content__0","properties":[{"type":"Width","data":"min-content"},{"type":"Hyphens","data":"AUTO"},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"text":"2020-12-12"}]}"""
    }
}

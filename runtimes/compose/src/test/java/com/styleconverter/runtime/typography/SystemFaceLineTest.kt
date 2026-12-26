package com.styleconverter.runtime.typography

// Wave 58 (lane L40, U3) — css-counter-styles/cjk-earthly-branch/css3-counter-styles-201:
// 25px items of `line-height: 1.25`. Must fail with HalfLeadingBaseline.deltaY in
// place of SystemFaceLine.deltaY, and with `up` left at 0.

import androidx.compose.ui.text.font.FontFamily
import com.styleconverter.runtime.CorpusTree
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemFaceLineTest {

    /** Android's line of the CJK face at 25px is 37px high, its baseline 29px down. */
    private fun delta(text: String, vararg baselines: Float, height: Int? = 37 * baselines.size) =
        SystemFaceLine.deltaY(text, 25f, 31.25f, baselines.toList(), height)

    @Test
    fun `an item in the system CJK face moves up to the baseline of Inter`() {
        val item = CorpusTree.of("css-counter-styles", "cjk-earthly-branch__css3-counter-styles-201")
            .first { it._tag == "li" }._text!!
        // Centred in 31px the baseline stands at 26px; Chrome's is at 24px.
        assertEquals(-2f, delta(item, 29f), 0f)
        // Not centred, or as high as its boxes: the whole step.
        assertEquals(-5f, delta(item, 29f, height = null), 0f)
        assertEquals(-3f, delta("$item、 $item", 27f, 27f, height = 63), 0f)
        // Latin text at the same place is another fault and stays.
        assertEquals(0f, delta("Test passes", 29f), 0f)
        // Lines that are too far apart, and a Latin line below.
        assertEquals(0f, delta(item, 29f, 29f), 0f)
        assertEquals(0f, delta(item, 27f, 24f, height = 63), 0f)
        assertEquals(0f, delta(item, 0f), 0f)
    }

    /** Wave 59: css-text/hanging-punctuation/hanging-punctuation-block-bound-001, 60px in
     *  90px lines. Must fail with `firstFont` back to null for monospace. */
    @Test
    fun `a CJK line of a monospace element stands on the baseline of the monospace font`() {
        val text = CorpusTree.of("css-text", "hanging-punctuation__hanging-punctuation-block-bound-001")
            .first { it._text?.startsWith("ま") == true }._text!!
        val mono = SystemFaceLine.firstFont(FontFamily.Monospace)!!
        // Android's baselines stand 72px down their 90px lines, Chrome's 66px.
        assertEquals(-6f, SystemFaceLine.deltaY(text, 60f, 90f, listOf(72f, 72f, 72f), 270, mono), 0f)
        assertNull(SystemFaceLine.firstFont(FontFamily.Serif))
    }

    @Test
    fun `a paragraph in the monospaced face takes that face's baseline`() {
        // Wave 59 (lane L3), css-text/hanging-punctuation/hanging-punctuation-block-bound-001:
        // 60px text in lines of 90px. Android's baseline is 71px down, Chrome's 66px.
        val text = "まだよく\nています。\nしかし特"
        val lines = listOf(71f, 71f, 71f)
        val mono = SystemFaceLine.firstFont(FontFamily.Monospace)!!
        assertEquals(-5f, SystemFaceLine.deltaY(text, 60f, 90f, lines, 270, mono), 0f)
        assertEquals(56f to 14f, MonospaceFace.contentArea(60f))
        assertTrue(MonospaceFace.isFirst(FontFamily.Monospace))
        assertFalse(MonospaceFace.isFirst(InterFontFamily))
        // Latin text there keeps the small step it had.
        assertEquals(0f, SystemFaceLine.deltaY("Test passes", 60f, 90f, lines, 270, mono), 0f)
    }

    @Test
    fun `only scripts without a bundled face count`() {
        for (s in listOf("子", "一、", "あ", "ა", "ＰＡＳＳ", "क")) assertTrue(s, SystemFaceLine.needsSystemFace(s))
        for (s in listOf("abc é Ω Я", "“x” – …", "١٠.", "Ա", "০", "ש", "០", "• ▸", "\uFEFFx", "🎉", ""))
            assertFalse(s, SystemFaceLine.needsSystemFace(s))
    }
}

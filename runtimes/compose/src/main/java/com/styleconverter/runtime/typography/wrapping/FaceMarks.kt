package com.styleconverter.runtime.typography.wrapping

import com.styleconverter.runtime.typography.inline.InlineAtomRing
import com.styleconverter.runtime.typography.inline.InlineRunFold
import com.styleconverter.runtime.typography.inline.InlineSpanRing

/**
 * Wave 58 (item 58.37) — lets the pre-break measure a bold word as bold.
 *
 * The line fold hands its measurer bare strings, so a word in another face was measured in the
 * paragraph's: too narrow, and the line it ends then ran past the box. Here each letter of such a
 * word is swapped for a private-use character that names the letter AND the face; the fold moves
 * whole words and never looks at letters, and [unmark] puts them back. Twin: FaceMarks.swift.
 *
 * Only letters and digits are swapped, and the signs of a monospaced word (`get()`), which are as
 * wide as its letters: every character the fold breaks at stays itself.
 */
class FaceMarks private constructor(
    /** The text to fold; the same length as the text it was made from. */
    val text: String,
    private val faces: List<InlineSpanRing.Style>,
) {
    /** One stretch of a marked string that has one face; [face] null = the paragraph's. */
    data class Piece(val text: String, val face: InlineSpanRing.Style?)

    /** The stretches of [marked], letters restored, in order. */
    fun pieces(marked: String): List<Piece> {
        val out = mutableListOf<Piece>()
        // A space inside a monospaced box is as wide as its letters. A strip in between is another box.
        fun between(left: Int, right: Int, text: String) =
            faces.getOrNull(left)?.takeIf { it.mono && left == right && InlineAtomRing.MARKER !in text }
        var at = 0
        while (at < marked.length) {
            val face = faceIndex(marked[at])
            var end = at + 1
            while (end < marked.length && faceIndex(marked[end]) == face) end++
            val text = unmark(marked.substring(at, end))
            out += Piece(text, if (face >= 0 || at == 0 || end == marked.length) faces.getOrNull(face)
                else between(faceIndex(marked[at - 1]), faceIndex(marked[end]), text))
            at = end
        }
        return out
    }

    companion object {
        /** Private Use Area of the BMP, cut into blocks of one face each. */
        private const val BASE = 0xE000
        private const val BLOCK = 0x0590
        private const val MAX_FACES = 4

        /** ASCII signs without the hyphen, where a line breaks, and the two stops, which may hang. */
        private const val SIGNS = "!\"#$%&'()*+/:;<=>?@[\\]^_`{|}~"

        /** The text with the letters of face-changing [spans] swapped, or null when there is nothing to swap. */
        fun of(text: String, original: String?, spans: List<InlineRunFold.Span>?): FaceMarks? {
            if (original == null || spans.isNullOrEmpty()) return null
            // The page's own private-use letters could not be told from ours.
            if (text.any { it.code in BASE until BASE + BLOCK * MAX_FACES }) return null
            val changing = spans.filter { changesFace(it.style) }
            val faces = changing.map { faceOf(it.style) }.distinct()
            if (faces.isEmpty() || faces.size > MAX_FACES) return null
            val map = InlineSpanRing.alignment(original, text) ?: return null
            val chars = text.toCharArray()
            for (span in changing) {
                if (span.start < 0 || span.end > original.length || span.start >= span.end) continue
                val block = BASE + BLOCK * faces.indexOf(faceOf(span.style))
                for (i in map[span.start] until map[span.end]) {
                    val swaps = chars[i].isLetterOrDigit() || (span.style.mono && chars[i] in SIGNS)
                    if (chars[i].code < BLOCK && swaps) chars[i] = (block + chars[i].code).toChar()
                }
            }
            return FaceMarks(String(chars), faces)
        }

        /** The readable text of a marked one. */
        fun unmark(marked: String): String = String(CharArray(marked.length) { i ->
            val face = faceIndex(marked[i])
            if (face < 0) marked[i] else (marked[i].code - BASE - face * BLOCK).toChar()
        })

        private fun faceIndex(c: Char): Int =
            if (c.code in BASE until BASE + BLOCK * MAX_FACES) (c.code - BASE) / BLOCK else -1

        private fun changesFace(s: InlineSpanRing.Style): Boolean =
            s.fontWeight != null || s.fontSizePx != null || s.fontSizeEm != null || s.italic || s.mono || s.own.changesWidth

        /** The attributes that change an advance; ink and lines do not. */
        private fun faceOf(s: InlineSpanRing.Style) = InlineSpanRing.Style(
            fontSizePx = s.fontSizePx, fontSizeEm = s.fontSizeEm, fontWeight = s.fontWeight, italic = s.italic, mono = s.mono,
            // Wave 60: letter spacing and a family of its own (MemberTextStyle).
            own = s.own.copy(line = null))
    }
}

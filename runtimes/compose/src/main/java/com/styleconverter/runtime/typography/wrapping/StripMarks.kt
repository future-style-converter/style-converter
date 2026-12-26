package com.styleconverter.runtime.typography.wrapping

import com.styleconverter.runtime.typography.inline.InlineAtomRing
import com.styleconverter.runtime.typography.inline.InlineRunFold
import com.styleconverter.runtime.typography.inline.MemberSideSpace

/**
 * Measures text that holds the strips of inline boxes (MemberSideSpace), wave
 * 59 lane L3. A strip stands in the text as one [InlineAtomRing.MARKER], which
 * has no width of its own, and a breaker measures pieces that no longer say
 * which strip they hold. So each marker is swapped for a private-use letter that
 * names its width while the lines are looked for, and swapped back after.
 *
 * (css-text/hanging-punctuation/hanging-punctuation-inline-bound-001: the marks
 * of a bordered span hang like those of plain text.)
 */
class StripMarks private constructor(private val widthsPx: List<Float>) {

    fun mark(text: String): String {
        var i = 0
        return buildString { for (c in text) append(if (c == InlineAtomRing.MARKER) FIRST + i++ else c) }
    }

    fun unmark(text: String): String = text.map { if (it in marks) InlineAtomRing.MARKER else it }.joinToString("")

    /** [plain] measures the letters; the strips add their own widths. */
    fun measuring(plain: (String) -> Float): (String) -> Float = { piece ->
        plain(piece.filterNot { it in marks }) + piece.filter { it in marks }.sumOf { widthsPx[it - FIRST].toDouble() }.toFloat()
    }

    private val marks get() = FIRST until FIRST + widthsPx.size

    companion object {
        private const val FIRST = '\uE000'

        /**
         * For the atoms of a run, or null when one of them paints a box of its
         * own. [text] must hold one marker for each and no such letter yet.
         */
        fun of(atoms: List<InlineRunFold.Atom>?, text: String, density: Float): StripMarks? {
            val widths = atoms.orEmpty().map { a ->
                a.spec.left.widthPx.takeIf { a.spec == MemberSideSpace.atom(it) } ?: return null
            }
            val marks = StripMarks(widths.map { it * density })
            val fits = text.count { it == InlineAtomRing.MARKER } == widths.size && text.none { it in marks.marks }
            return marks.takeIf { fits }
        }
    }
}

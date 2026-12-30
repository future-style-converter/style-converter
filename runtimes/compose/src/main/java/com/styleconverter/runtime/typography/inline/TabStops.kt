package com.styleconverter.runtime.typography.inline

// A preserved tab goes to the next tab stop (css-text-3 §4.2): the stops stand every `tab-size` from
// the start of the line, a length or so many advances of the space. Compose draws no tab of its own
// width. The tab stays in the text until the text is drawn (wave 61), is measured there in the faces
// of its line, and becomes one space stretched to its way. Not a space with letter spacing: Android
// puts half of that in front of the letter and drops it at the edge of a line, where the tabs of
// code stand. Where white space is not kept, spaces are written for it.
// Pieces are measured between two digits: a line of its own rounds its width, and drops that half too.
// Twin: TabStops.swift on SwiftUI.

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.unit.sp
import kotlin.math.floor

internal object TabStops {

    /** Marks of the fold that take no column. */
    private val NO_COLUMN = setOf(InlineAtomRing.MARKER, MemberSideSpace.JOINER, '\u00AD')

    private val NO_SPACING = SpanStyle(letterSpacing = 0.sp)

    private val DIGIT = AnnotatedString("0")

    /** A glyph cannot be scaled to nothing. */
    private const val NO_WIDTH = 0.001f

    /** [text] with its tabs as spaces, by the count of its letters. */
    fun expand(text: String, size: Int): String {
        if (text.indexOf('\t') < 0) return text
        var column = 0
        return buildString(text.length + size) {
            for (c in text) {
                if (c == '\t') {
                    val gap = if (size <= 0) 0 else size - column % size
                    repeat(gap) { append(' ') }
                    column += gap
                } else { append(c); column = after(c, column) }
            }
        }
    }

    /**
     * [text] with one space for every tab, as wide as the way to the next multiple of [length], or of [count] spaces,
     * from the start of the line. [spaces] are some spaces with the spacing of letters and words that the text gives
     * them: a stop by count has both (css-text-3 §4.2). [advance] measures a line of text, in the unit of [length].
     */
    fun placed(text: AnnotatedString, length: Float?, count: Int, advance: (AnnotatedString) -> Float,
               spaces: AnnotatedString = AnnotatedString(" ")): AnnotatedString {
        if (text.text.indexOf('\t') < 0) return text
        val none = advance(DIGIT + DIGIT)
        fun inside(piece: AnnotatedString) = advance(DIGIT + piece + DIGIT) - none
        val digit = advance(DIGIT)
        val stop = length ?: (inside(spaces) / spaces.length * count)
        // What the first letter of a line loses of its spacing. A tab in its place has none to lose.
        val lost = (inside(DIGIT) - digit) / 2
        val out = AnnotatedString.Builder(text.text.replace('\t', ' '))
        text.spanStyles.forEach { out.addStyle(it.item, it.start, it.end) }
        text.paragraphStyles.forEach { out.addStyle(it.item, it.start, it.end) }
        // The boxes in a line are bound by these.
        text.getStringAnnotations(0, text.length).forEach { out.addStringAnnotation(it.tag, it.item, it.start, it.end) }
        // The pen on the line, and where the letters begin that it does not count yet.
        var x = 0f
        var from = 0
        text.text.forEachIndexed { i, c ->
            if (c == '\n') { x = 0f; from = i + 1 }
            if (c != '\t') return@forEachIndexed
            if (i > from) x += inside(text.subSequence(from, i))
            from = i + 1
            val next = target(x, stop, digit)
            // The space of the tab's own face, without the spacing that the text has.
            val styles = text.spanStyles.filter { it.start <= i && it.end > i }.map { AnnotatedString.Range(it.item, 0, 1) }
            val bare = inside(AnnotatedString(" ", styles + AnnotatedString.Range(NO_SPACING, 0, 1)))
            val way = next - x - if (i == 0 || text.text[i - 1] == '\n') lost else 0f
            if (bare > 0f) out.addStyle(NO_SPACING.copy(textGeometricTransform = TextGeometricTransform(scaleX = (way / bare).coerceAtLeast(NO_WIDTH))), i, i + 1)
            x = next
        }
        return out.toAnnotatedString()
    }

    /** A stop nearer than half a digit is skipped; `tab-size: 0` has no width at all. */
    fun target(x: Float, stop: Float, digit: Float): Float {
        if (stop <= 0f) return x
        val next = (floor(x / stop + 0.0001f) + 1) * stop
        return if (next - x < digit / 2) next + stop else next
    }

    private fun after(c: Char, column: Int): Int = if (c == '\n') 0 else if (c in NO_COLUMN) column else column + 1
}

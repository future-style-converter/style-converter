package app.parsing.css.properties.longhands.effects

// Parses the text after `round` in inset() / rect() / xywh() when it is more
// than one length: css-backgrounds-3 §4.1 `<length-percentage>{1,4}
// [ / <length-percentage>{1,4} ]?`. The one-length form is read by the
// caller, whose wire bytes predate this file.

import app.irmodels.IRLength
import app.irmodels.properties.effects.ClipRoundRadii
import app.parsing.css.properties.primitiveParsers.LengthParser
import app.parsing.css.properties.primitiveParsers.splitAtBlanks
import app.parsing.css.properties.primitiveParsers.splitAtSlashes

internal object ClipRoundRadiiParser {

    /** The radii, or null when any token is not a length (the tail is then dropped, as before). */
    fun parse(tail: String): ClipRoundRadii? {
        val halves = tail.splitAtSlashes()
        // At most one slash separates the horizontal from the vertical set.
        if (halves.size > 2) return null
        val horizontal = expand(halves[0]) ?: return null
        val vertical = if (halves.size == 2) expand(halves[1]) ?: return null else null
        return ClipRoundRadii(horizontal, vertical)
    }

    /** One to four values to TL, TR, BR, BL by the border-radius rule. */
    private fun expand(half: String): List<IRLength>? {
        val v = half.trim().splitAtBlanks().map { LengthParser.parse(it, percentInMath = true) ?: return null }
        return when (v.size) {
            1 -> List(4) { v[0] }
            // Two: the diagonals. Three: TL, TR = BL, BR.
            2 -> listOf(v[0], v[1], v[0], v[1])
            3 -> listOf(v[0], v[1], v[2], v[1])
            4 -> v
            else -> null
        }
    }
}

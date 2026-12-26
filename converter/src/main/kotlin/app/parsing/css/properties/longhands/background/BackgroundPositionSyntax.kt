package app.parsing.css.properties.longhands.background

/**
 * The three- and four-value forms of `background-position` (css-backgrounds-3 §2.6), split into one
 * text per axis and brought to the few forms the wire has:
 *
 *   right 10px top      → x `right 10px`, y `top`      (an offset from the far edge stays one)
 *   left 10px bottom 5% → x `10px`,       y `95%`      (from the near edge it is a plain length,
 *                                                       a percentage counts from either edge)
 *   calc(100% - 10px)   → `right 10px`                 (the older way to write the same offset)
 *
 * Before wave 59 three values were dropped and four came out as an edge offset no runtime read,
 * so an icon at the right edge of a field stood at its left.
 */
internal object BackgroundPositionSyntax {

    private val horizontal = setOf("left", "right")
    private val vertical = setOf("top", "bottom")

    /** `100% - 10px` or `100% + 10px`; the sign and the length are the groups. */
    private val fromFarEdge = Regex("""calc\(\s*100%\s+([+-])\s+(\d*\.?\d+[a-z]+)\s*\)""")

    /** The x and the y text of three or four tokens, or null when they are no position. */
    fun axes(tokens: List<String>): Pair<String, String>? {
        val groups = mutableListOf<MutableList<String>>()
        for (token in tokens.map { it.lowercase() }) {
            if (token in horizontal || token in vertical || token == "center") groups += mutableListOf(token)
            else {
                // An offset belongs to the edge before it: one each, and none to `center`.
                val edge = groups.lastOrNull() ?: return null
                if (edge.size > 1 || edge[0] == "center") return null
                edge += token
            }
        }
        if (groups.size != 2) return null
        val (a, b) = groups
        // The two axes may come in either order; two edges of one axis are invalid.
        val swapped = a[0] in vertical || b[0] in horizontal
        val (x, y) = if (swapped) b to a else a to b
        if (x[0] in vertical || y[0] in horizontal) return null
        return x.joinToString(" ") to y.joinToString(" ")
    }

    /** One axis in the shortest form: a keyword, a length, a percentage or `<far edge> <length>`; other text as it is. */
    fun normalized(axis: String): String {
        val parts = axis.trim().lowercase().split(Regex("""\s+"""))
        if (parts.size != 2) return axis.trim()
        val (edge, offset) = parts
        return when (edge) {
            "left", "top" -> offset
            "right", "bottom" -> offset.removeSuffix("%").takeIf { offset.endsWith("%") }?.toDoubleOrNull()
                ?.let { "${100 - it}%" } ?: "$edge $offset"
            else -> axis.trim()
        }
    }

    /** `calc(100% - 10px)` as `<farEdge> 10px`; every other text as it is. */
    fun withoutCalc(axis: String, farEdge: String): String {
        val match = fromFarEdge.matchEntire(axis.trim().lowercase()) ?: return axis
        val (sign, length) = match.destructured
        return if (sign == "-") "$farEdge $length" else "$farEdge -$length"
    }
}

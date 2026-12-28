package app.parsing.css.properties.shorthands


/**
 * Expands `grid-template` (css-grid-2 §7.4) and the part of `grid` that means the same:
 *
 * - `none`
 * - `<rows> / <columns>`
 * - `[ <line-names>? <string> <track-size>? <line-names>? ]+ [ / <columns> ]?`
 *
 * In the last form every string is a row of `grid-template-areas`, and a row without a size is `auto`.
 */
object GridTemplateExpander : ShorthandExpander {
    override fun expand(value: String): Map<String, String> {
        val (rows, columns) = splitAtSlash(value.trim()) ?: return emptyMap()
        if (rows.isEmpty()) return emptyMap()
        if (columns == null && rows.lowercase() in setOf("inherit", "initial", "unset", "revert", "revert-layer")) return mapOf(
            "grid-template-rows" to rows, "grid-template-columns" to rows, "grid-template-areas" to rows)
        if (columns == null && rows.lowercase() == "none") return mapOf(
            "grid-template-rows" to "none", "grid-template-columns" to "none", "grid-template-areas" to "none")
        val out = LinkedHashMap<String, String>()
        if (rows.none { it == '"' || it == '\'' }) out["grid-template-rows"] = rows
        else out.putAll(areaRows(rows) ?: return emptyMap())
        if (columns != null) out["grid-template-columns"] = columns
        return out
    }

    /** The two halves, or null when there is more than one `/` outside strings and brackets. */
    private fun splitAtSlash(value: String): Pair<String, String?>? {
        val parts = mutableListOf(StringBuilder())
        var depth = 0
        var quote: Char? = null
        for (c in value) {
            when {
                quote != null -> if (c == quote) quote = null
                c == '"' || c == '\'' -> quote = c
                c == '(' || c == '[' -> depth++
                c == ')' || c == ']' -> depth--
                c == '/' && depth == 0 -> { parts += StringBuilder(); continue }
            }
            parts.last().append(c)
        }
        if (parts.size > 2) return null
        return parts[0].trim().toString() to parts.getOrNull(1)?.trim()?.toString()
    }

    private val PIECE = Regex(""""[^"]*"|'[^']*'|\[[^\]]*]|(?:[^\s\["'(]+(?:\((?:[^()]|\([^()]*\))*\))?)+""")

    /** Areas and sizes row by row; null when a size stands where no string opened a row. */
    private fun areaRows(rows: String): Map<String, String>? {
        val areas = mutableListOf<String>()
        val tracks = mutableListOf<String>()
        var sized = true
        for (piece in PIECE.findAll(rows).map { it.value }) {
            when {
                piece[0] == '"' || piece[0] == '\'' -> {
                    if (!sized) tracks += "auto"
                    areas += "\"${piece.substring(1, piece.length - 1)}\""
                    sized = false
                }
                // Names before a string belong to the line above it, so an unsized row ends here.
                piece[0] == '[' -> {
                    if (!sized) { tracks += "auto"; sized = true }
                    tracks += piece
                }
                sized -> return null
                else -> { tracks += piece; sized = true }
            }
        }
        if (!sized) tracks += "auto"
        return linkedMapOf("grid-template-rows" to tracks.joinToString(" "), "grid-template-areas" to areas.joinToString(" "))
    }
}

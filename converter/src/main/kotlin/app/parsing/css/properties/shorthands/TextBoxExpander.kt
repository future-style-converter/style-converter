package app.parsing.css.properties.shorthands

/**
 * css-inline-3 §6.3 — `text-box: normal | <'text-box-trim'> || <'text-box-edge'>`.
 *
 * `normal` trims nothing; an edge without a trim trims both sides. The converter has no
 * word for the edge `auto`, which is the initial value, so an edge that is not written is
 * left out.
 */
object TextBoxExpander : ShorthandExpander {
    private val globalKeywords = setOf("inherit", "initial", "unset", "revert", "revert-layer")
    private val trims = setOf("none", "trim-start", "trim-end", "trim-both")
    private val edges = setOf("leading", "text", "cap", "ex", "alphabetic", "ideographic", "ideographic-ink")

    override fun expand(value: String): Map<String, String> {
        val lower = value.trim().lowercase()
        if (lower in globalKeywords) return mapOf("text-box-trim" to lower, "text-box-edge" to lower)
        if (lower == "normal") return mapOf("text-box-trim" to "none")
        val words = lower.split(Regex("\\s+"))
        val trim = words.filter { it in trims }
        val edge = words.filter { it in edges }
        // Anything else makes the whole declaration invalid (css-syntax-3 §9).
        val known = trim.size + edge.size + words.count { it == "auto" } == words.size
        if (!known || trim.size > 1 || edge.size > 2 || words.isEmpty()) return emptyMap()
        val out = mutableMapOf("text-box-trim" to (trim.firstOrNull() ?: "trim-both"))
        if (edge.isNotEmpty()) out["text-box-edge"] = edge.joinToString(" ")
        return out
    }
}

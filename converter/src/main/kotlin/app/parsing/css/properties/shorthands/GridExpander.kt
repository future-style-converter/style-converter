package app.parsing.css.properties.shorthands

/**
 * Expands the `grid` shorthand property.
 *
 * This is a complex shorthand that can specify:
 * - grid-template-rows / grid-template-columns
 * - grid-template-areas with row tracks
 * - grid-auto-flow with auto tracks
 */
object GridShorthandExpander : ShorthandExpander {
    private val globalKeywords = setOf("inherit", "initial", "unset", "revert", "revert-layer")

    override fun expand(value: String): Map<String, String> {
        val trimmed = value.trim()
        val lower = trimmed.lowercase()

        if (lower in globalKeywords) {
            return mapOf(
                "grid-template-rows" to trimmed,
                "grid-template-columns" to trimmed,
                "grid-template-areas" to trimmed,
                "grid-auto-rows" to trimmed,
                "grid-auto-columns" to trimmed,
                "grid-auto-flow" to trimmed
            )
        }

        if (lower == "none") {
            return mapOf(
                "grid-template-rows" to "none",
                "grid-template-columns" to "none",
                "grid-template-areas" to "none"
            )
        }

        val result = mutableMapOf<String, String>()

        // Check for auto-flow syntax: "auto-flow [dense] <tracks> / <explicit-tracks>"
        // or "<explicit-tracks> / auto-flow [dense] <tracks>"
        if (lower.contains("auto-flow")) {
            val parts = trimmed.split("/").map { it.trim() }
            if (parts.size == 2) {
                val (first, second) = parts
                if (first.lowercase().contains("auto-flow")) {
                    // auto-flow in rows
                    val flowPart = first.replace(Regex("auto-flow\\s*", RegexOption.IGNORE_CASE), "").trim()
                    result["grid-auto-flow"] = if (first.lowercase().contains("dense")) "row dense" else "row"
                    if (flowPart.isNotEmpty() && flowPart.lowercase() != "dense") {
                        result["grid-auto-rows"] = flowPart.replace("dense", "").trim()
                    }
                    result["grid-template-columns"] = second
                } else {
                    // auto-flow in columns
                    result["grid-template-rows"] = first
                    val flowPart = second.replace(Regex("auto-flow\\s*", RegexOption.IGNORE_CASE), "").trim()
                    result["grid-auto-flow"] = if (second.lowercase().contains("dense")) "column dense" else "column"
                    if (flowPart.isNotEmpty() && flowPart.lowercase() != "dense") {
                        result["grid-auto-columns"] = flowPart.replace("dense", "").trim()
                    }
                }
                return result
            }
        }

        // Simple syntax: rows / columns
        val slashParts = trimmed.split("/").map { it.trim() }
        if (slashParts.size == 2) {
            result["grid-template-rows"] = slashParts[0]
            result["grid-template-columns"] = slashParts[1]
        } else {
            result["grid-template-rows"] = trimmed
        }

        return result
    }
}

/**
 * Expands the `grid-row` shorthand property.
 *
 * Syntax: grid-row: <start> / <end>?
 *
 * Examples:
 * - "1" → grid-row-start: 1
 * - "1 / 3" → grid-row-start: 1, grid-row-end: 3
 * - "span 2" → grid-row-start: span 2
 */
object GridRowExpander : ShorthandExpander {
    override fun expand(value: String): Map<String, String> {
        val parts = value.split("/").map { it.trim() }

        return when (parts.size) {
            1 -> gridLines("grid-row-start" to parts[0], "grid-row-end" to omittedLine(parts[0]))
            2 -> mapOf(
                "grid-row-start" to parts[0],
                "grid-row-end" to parts[1]
            )
            else -> emptyMap()
        }
    }
}

/**
 * Expands the `grid-column` shorthand property.
 *
 * Syntax: grid-column: <start> / <end>?
 *
 * Examples:
 * - "1" → grid-column-start: 1
 * - "1 / 3" → grid-column-start: 1, grid-column-end: 3
 * - "span 2" → grid-column-start: span 2
 */
object GridColumnExpander : ShorthandExpander {
    override fun expand(value: String): Map<String, String> {
        val parts = value.split("/").map { it.trim() }

        return when (parts.size) {
            1 -> gridLines("grid-column-start" to parts[0], "grid-column-end" to omittedLine(parts[0]))
            2 -> mapOf(
                "grid-column-start" to parts[0],
                "grid-column-end" to parts[1]
            )
            else -> emptyMap()
        }
    }
}

/**
 * Expands the `grid-area` shorthand property.
 *
 * Syntax: grid-area: <row-start> / <column-start>? / <row-end>? / <column-end>?
 *
 * Examples:
 * - "header" → grid-row-start: header (named area)
 * - "1 / 2" → grid-row-start: 1, grid-column-start: 2
 * - "1 / 2 / 3 / 4" → all four values
 */
object GridAreaExpander : ShorthandExpander {
    override fun expand(value: String): Map<String, String> {
        val parts = value.split("/").map { it.trim() }
        if (parts.size !in 1..4) return emptyMap()

        // css-grid-2 §8.4: an omitted line copies its opposite when that one is a
        // <custom-ident> (`grid-area: header` names all four lines), else it is auto.
        val rowStart = parts[0]
        val columnStart = parts.getOrNull(1) ?: omittedLine(rowStart)
        return gridLines(
            "grid-row-start" to rowStart,
            "grid-column-start" to columnStart,
            "grid-row-end" to (parts.getOrNull(2) ?: omittedLine(rowStart)),
            "grid-column-end" to (parts.getOrNull(3) ?: columnStart?.let(::omittedLine))
        )
    }
}

/** The value of a line left out beside [opposite]: the same name, or null (`auto`, the initial). */
private fun omittedLine(opposite: String): String? =
    opposite.takeIf { CUSTOM_IDENT.matches(it) && it.lowercase() !in NOT_A_LINE_NAME }

/** The written lines only; an omitted `auto` stays off the wire. */
private fun gridLines(vararg lines: Pair<String, String?>): Map<String, String> =
    lines.mapNotNull { (name, value) -> value?.let { name to it } }.toMap()

private val CUSTOM_IDENT = Regex("""-?[A-Za-z_\u0080-\uFFFF][-\w\u0080-\uFFFF]*|--[-\w\u0080-\uFFFF]+""")

/** Words that fit the ident grammar and are still not a line name (css-values-4 §4.2). */
private val NOT_A_LINE_NAME = setOf("auto", "span", "inherit", "initial", "unset", "revert", "revert-layer")

/**
 * Expands the `grid-template` shorthand property.
 *
 * Simplified: only handles "rows / columns" syntax.
 */
object GridTemplateExpander : ShorthandExpander {
    override fun expand(value: String): Map<String, String> {
        val parts = value.split("/").map { it.trim() }

        return when (parts.size) {
            1 -> mapOf("grid-template-rows" to parts[0])
            2 -> mapOf(
                "grid-template-rows" to parts[0],
                "grid-template-columns" to parts[1]
            )
            else -> emptyMap()
        }
    }
}

/**
 * Expands the `grid-gap` shorthand property (deprecated, use `gap`).
 */
object GridGapExpander : ShorthandExpander {
    override fun expand(value: String): Map<String, String> {
        val parts = value.trim().split("""\s+""".toRegex())

        return when (parts.size) {
            1 -> mapOf(
                "row-gap" to parts[0],
                "column-gap" to parts[0]
            )
            2 -> mapOf(
                "row-gap" to parts[0],
                "column-gap" to parts[1]
            )
            else -> emptyMap()
        }
    }
}

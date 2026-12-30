package app.parsing.css.properties.primitiveParsers

/*
 * Splits and lower-casing that leave a CSS function whole. A blank, a comma or a slash inside
 * parentheses belongs to the function: `calc(1em + 30px) 3em` is TWO values, `calc(10px / 2)` one.
 * Drop-in replacements for `split("\\s+")`, `split(",")`, `split("/")` and `lowercase()`: without a
 * parenthesis in the text the result is the same.
 */

/** Split at white space outside parentheses. Blank text gives one empty part, as `split` does. */
internal fun String.splitAtBlanks(): List<String> =
    TokenizationUtils.tokenizeByWhitespace(this).ifEmpty { listOf("") }

/** Split at commas outside parentheses; every part is trimmed and kept, empty ones too. */
internal fun String.splitAtCommas(): List<String> = splitOutside(',')

/** Split at slashes outside parentheses; every part is trimmed and kept, empty ones too. */
internal fun String.splitAtSlashes(): List<String> = splitOutside('/')

private fun String.splitOutside(separator: Char): List<String> {
    val parts = mutableListOf<String>()
    var depth = 0
    var from = 0
    forEachIndexed { at, c ->
        when {
            c == '(' -> depth++
            c == ')' -> depth--
            c == separator && depth == 0 -> { parts += substring(from, at).trim(); from = at + 1 }
        }
    }
    return parts + substring(from).trim()
}

private val MATH_HEAD =
    """(?<![\w-])(?:(?:-webkit-)?calc|min|max|clamp|round|mod|rem|abs|sign|hypot|sin|cos|tan|asin|acos|atan2?|pow|sqrt|log|exp|progress)\("""
        .toRegex(RegexOption.IGNORE_CASE)

/** True when a math function stands anywhere in the text (`minmax(` is none, though it ends in the same letters). */
internal fun String.containsMath(): Boolean = MATH_HEAD.containsMatchIn(this)

/** True when the text begins with a math function. */
internal fun String.startsWithMath(): Boolean = MATH_HEAD.matchesAt(this, 0)

/**
 * Lower-case the CSS keywords and units, but keep every math function as the author wrote it: it goes
 * on the wire verbatim, and a `var(--Name)` inside it is case-sensitive (css-variables-1 §2).
 */
internal fun String.lowercaseKeepingMath(): String {
    val out = StringBuilder(length)
    var from = 0
    while (true) {
        val head = MATH_HEAD.find(this, from) ?: break
        val end = TokenizationUtils.findMatchingCloseParen(this, head.range.last)
        if (end < 0) break                                              // unbalanced: no function to keep
        out.append(substring(from, head.range.first).lowercase()).append(this, head.range.first, end + 1)
        from = end + 1
    }
    return out.append(substring(from).lowercase()).toString()
}

package app.parsing.css.properties.primitiveParsers

/**
 * Escapes in NAMES (wave 60). css-syntax-3 §4.3.7: `\61` and `a` are the same character, inside a string and outside of
 * one. CssStringParser decodes strings; a name kept its backslash, so `grid-area: \61` found no area and the usual
 * spelling of a Chinese font, `font-family: \5FAE\8F6F\96C5\9ED1`, was a family nobody has. The space behind the
 * digits belongs to the escape, so this runs before a value is split at its spaces.
 */
object CssIdentEscapes {

    fun decode(value: String): String {
        if ('\\' !in value) return value
        val out = StringBuilder()
        var i = 0
        while (i < value.length) {
            val c = value[i]
            val end = when {
                c == '"' || c == '\'' -> endOf(value, i + 1, c)                                  // CssStringParser's part
                value.startsWith("url(", i, ignoreCase = true) -> endOf(value, i + 4, ')')
                else -> i
            }
            if (end > i) {
                out.append(value, i, end)
                i = end
            } else if (c == '\\' && i + 1 < value.length && value[i + 1] !in "\n\r\u000C") {
                val one = StringBuilder()
                val next = CssStringParser.consumeEscape(value, i + 1, one)
                // What would no longer be part of a name without its backslash keeps it (`\31 23` is no number, `\,` no comma).
                if (isNameCharacter(one.codePointAt(0), out)) out.append(one) else out.append(value, i, next)
                i = next
            } else {
                out.append(c)
                i++
            }
        }
        return out.toString()
    }

    /** Just behind [close], or the end of [s]; an escaped [close] does not count. */
    private fun endOf(s: String, from: Int, close: Char): Int {
        var i = from
        while (i < s.length && s[i] != close) i += if (s[i] == '\\') 2 else 1
        return minOf(i + 1, s.length)
    }

    /** css-syntax-3 §4.2: an ident-start code point, or behind one also a digit or a hyphen. */
    private fun isNameCharacter(cp: Int, before: CharSequence): Boolean {
        val start = cp >= 0x80 || cp == '_'.code || cp in 'a'.code..'z'.code || cp in 'A'.code..'Z'.code
        val last = before.lastOrNull() ?: return start
        val inName = last.code >= 0x80 || last == '_' || last in 'a'..'z' || last in 'A'..'Z'
        return start || (inName && (cp in '0'.code..'9'.code || cp == '-'.code))
    }
}

package com.styleconverter.runtime.typography.wrapping

/**
 * The break points inside text that is written without spaces, wave 58 lane L27.
 * UAX #14 (the rules css-text-3 §5.1 points to) lets a line break between any two
 * ideographs, kana or Hangul syllables, except before a closing mark and after
 * an opening one.
 *
 * Minikin knows these rules and breaks every ordinary run. This file is for the
 * one that needs the lines before Compose has them ([HangingPunctuation]); the
 * Swift twin (IdeographBreaks.swift) breaks all such text, and has the spaces of
 * HangingSpaces.swift on top.
 */
object IdeographBreaks {

    /**
     * GreedyLineBreaker's fold with these points added; [measure] is the part of a line that must
     * fit. [keepAll] is `word-break: keep-all`, see [offsets].
     */
    fun lines(text: String, width: Float, hyphenChar: String, measure: (String) -> Float, keepAll: Boolean = false): List<String> =
        text.split("\n").flatMap { paragraph ->
            val out = ArrayList<String>()
            var line = ""
            for (raw in paragraph.split(" ").filter { it.isNotEmpty() }) {
                val prefix = if (line.isEmpty()) "" else "$line "
                var word = adding(WordBreakOpportunities.analyze(raw), keepAll)
                if (measure(prefix + word.text) <= width) { line = prefix + word.text; continue }
                // The part of the word that still fits here, else a new line for it.
                var cut = if (prefix.isEmpty()) null
                    else WordBreakOpportunities.split(word, prefix, width, measure, hyphenChar)
                if (prefix.isNotEmpty()) out += if (cut != null) prefix + cut.first else line
                cut?.let { word = it.second }
                while (measure(word.text) > width) {
                    cut = WordBreakOpportunities.split(word, "", width, measure, hyphenChar, true) ?: break
                    out += cut.first
                    word = cut.second
                }
                line = word.text
            }
            out += line
            out
        }

    /** [word] with the ideographic break points added to its own ones, which win: they may paint a hyphen. */
    private fun adding(word: WordBreakOpportunities.Word, keepAll: Boolean): WordBreakOpportunities.Word {
        val own = word.ops.map { it.offset }.toSet()
        val extra = offsets(word.text, keepAll).filter { it !in own }.map { WordBreakOpportunities.Op(it, paintsHyphen = false) }
        return word.copy(ops = (word.ops + extra).sortedBy { it.offset })
    }

    /**
     * The UTF-16 offsets at which [text] may break, ascending. Under `word-break: keep-all`
     * (css-text-3 §5.2) there is no break between two letters; the ones that punctuation
     * gives, after a stop or before an opening bracket, stay.
     */
    fun offsets(text: String, keepAll: Boolean = false): List<Int> {
        val out = ArrayList<Int>()
        var at = 0
        while (at < text.length) {
            val a = text.codePointAt(at)
            at += Character.charCount(a)
            if (at < text.length && mayBreak(a, text.codePointAt(at), keepAll)) out += at
        }
        return out
    }

    private fun mayBreak(a: Int, b: Int, keepAll: Boolean): Boolean {
        // A mark stays with its base (LB9), a joiner with both sides (LB8a, LB11).
        when (Character.getType(b).toByte()) {
            Character.NON_SPACING_MARK, Character.COMBINING_SPACING_MARK,
            Character.ENCLOSING_MARK, Character.FORMAT -> return false
        }
        if (a == 0x200D || a == 0x2060 || a == 0xFEFF) return false
        // LB13, LB14: a closing mark cannot open a line, an opening one not end it.
        if (closes(b) || opens(a)) return false
        // LB12, LB19: no-break space and undirected quotes hold on to both sides.
        if (holds(a) || holds(b)) return false
        // An iteration mark (々) closes by class but is a letter.
        if (keepAll && !opens(b) && (!closes(a) || Character.isLetter(a))) return false
        return isIdeographic(a) || isIdeographic(b)
    }

    private fun closes(c: Int): Boolean = when (Character.getType(c).toByte()) {
        Character.END_PUNCTUATION, Character.FINAL_QUOTE_PUNCTUATION -> true
        else -> c < 0x10000 && c.toChar() in NON_STARTERS
    }

    private fun opens(c: Int): Boolean = when (Character.getType(c).toByte()) {
        Character.START_PUNCTUATION, Character.INITIAL_QUOTE_PUNCTUATION -> true
        else -> false
    }

    private fun holds(c: Int): Boolean =
        c == 0xA0 || c == 0x2007 || c == 0x202F || c == '"'.code || c == '\''.code

    /**
     * Stops, commas, exclamation marks, middle dots, iteration marks (UAX #14
     * CL, EX, IS, NS) that are not closing punctuation by category. Small kana
     * and the long-vowel mark are not here: `line-break: auto` lets them open a
     * line for Japanese (class CJ, css-text-3 §5.3).
     */
    private const val NON_STARTERS = "、。，．､｡,.!?:;%！？：；％・･゛゜ゝゞヽヾ々〻〜゠‼⁇⁈⁉…‥"

    /** Ideographs, kana, Hangul and full-width forms, plus the ideograph planes; not the space U+3000. */
    private fun isIdeographic(c: Int): Boolean = c != 0x3000 &&
        (c in 0x2E80..0x9FFF || c in 0xAC00..0xD7AF || c in 0xF900..0xFAFF ||
            c in 0xFF00..0xFFEF || c in 0x20000..0x3FFFF)
}

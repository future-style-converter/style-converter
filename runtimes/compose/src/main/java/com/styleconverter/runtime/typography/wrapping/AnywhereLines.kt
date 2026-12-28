package com.styleconverter.runtime.typography.wrapping

// Wave 60, round 5 — the lines of a text that may break inside a word (css-text-3 §5.2, §5.5):
//
//  - `overflow-wrap: anywhere | break-word`, `word-break: break-word`: a word that fits no line of its
//    own goes to a new line and fills it to the last letter. Minikin cuts an address before each slash
//    first and leaves the rest of the line empty.
//  - `word-break: break-all`: a line may end between any two letters or digits; signs keep their rules.
//
// Null leaves the text to Minikin: no word is too long. Twin: WordBreakOpportunities.swift on SwiftUI.

import java.text.BreakIterator

internal object AnywhereLines {

    /** @param advance the width of a piece of text in one line. */
    fun lines(text: String, width: Float, breakAll: Boolean, advance: (String) -> Float): List<String>? {
        if (width <= 0f || text.length > LONGEST) return null
        val out = mutableListOf<String>()
        var cut = false
        for (part in text.split('\n')) {
            var line = ""
            val before = out.size
            for (piece in pieces(part)) {
                val word = piece.trimEnd(' ')
                if (advance(line + word) <= width + FITS) { line += piece; continue }
                val long = breakAll || advance(word) > width + FITS
                if (!long || !breakAll && line.isNotBlank()) { if (line.isNotEmpty()) out += line.trimEnd(' '); line = "" }
                if (!long) { line = piece; continue }
                cut = true
                val rest = StringBuilder(piece)
                while (advance(line + rest.trimEnd(' ')) > width + FITS) {
                    val end = longest(line, rest.toString(), width, breakAll, advance)
                    // The first letter of a line always stays, or there would be no end.
                    val taken = if (end == 0 && line.isEmpty()) boundary(rest.toString(), 1) else end
                    out += (line + rest.substring(0, taken)).trimEnd(' ')
                    rest.delete(0, taken); line = ""
                }
                line = rest.toString()
            }
            // Nothing is left when the last letter was wider than its line.
            if (line.isNotEmpty() || out.size == before) out += line.trimEnd(' ')
        }
        return out.takeIf { cut }
    }

    /** [text] cut where a line may end without this rule. */
    private fun pieces(text: String): List<String> {
        val stops = BreakIterator.getLineInstance().apply { setText(text) }
        val out = mutableListOf<String>()
        var from = 0
        var at = stops.next()
        while (at != BreakIterator.DONE) {
            // No line ends behind a slash inside an address (Blink's own table for ASCII).
            if (at == text.length || !(text[at - 1] == '/' && text[at].isLetterOrDigit())) { out += text.substring(from, at); from = at }
            at = stops.next()
        }
        return out
    }

    /** How many letters of [word] fit behind [line]. */
    private fun longest(line: String, word: String, width: Float, breakAll: Boolean, advance: (String) -> Float): Int {
        val letters = BreakIterator.getCharacterInstance().apply { setText(word) }
        var best = 0
        var at = letters.next()
        while (at != BreakIterator.DONE && at < word.length) {
            if (advance(line + word.substring(0, at)) > width + FITS) break
            if (!breakAll || word[at - 1].isLetterOrDigit() && word[at].isLetterOrDigit()) best = at
            at = letters.next()
        }
        return best
    }

    private fun boundary(word: String, from: Int): Int = BreakIterator.getCharacterInstance().apply { setText(word) }.let { if (from >= word.length) word.length else it.following(from - 1) }

    private const val FITS = 0.01f
    private const val LONGEST = 4000
}

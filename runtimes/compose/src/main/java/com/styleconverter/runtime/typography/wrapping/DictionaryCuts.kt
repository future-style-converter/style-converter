package com.styleconverter.runtime.typography.wrapping

/**
 * DictionaryCuts.kt
 * typography/wrapping — wave 57 (lane L4, unit U6-hyphenate-limits).
 *
 * `hyphens: auto` text whose dictionary breaks Minikin would get wrong.
 * Compose has a switch for the dictionary and nothing else: it cannot be told
 * the author's `hyphenate-limit-chars` or `hyphenate-character`, and where even the first syllable is
 * wider than the box Minikin cuts between letters, although css-text-3 §5.5
 * lets the syllable overflow (WPT css-text/hyphens/hyphenate-limit-chars-001:
 * `ex-`, `am-`, `ple` in a 1ch box, drawn as one letter per line).
 *
 * For those runs alone this file breaks the lines itself: the dictionary
 * points become soft hyphens, which the ordinary fold already spends and
 * paints ([GreedyLineBreaker]). Every other run stays Minikin's. Pure Kotlin;
 * the points come from [MinikinDictionary]. On iOS the runtime always breaks
 * these lines itself (GreedyLineBreaker.swift).
 */
object DictionaryCuts {

    /**
     * The run's lines, or null when Minikin breaks it correctly by itself.
     *
     * @param width the content-box inline size in px.
     * @param hyphenChar what a taken break paints (css-text-4 §6.3).
     * @param limits the author's `hyphenate-limit-chars`, if any.
     * @param points the dictionary: offsets inside one word, ascending.
     * @param measure single-line advance in the render style.
     */
    @JvmStatic
    fun lines(
        text: String,
        width: Float,
        hyphenChar: String,
        limits: HyphenationLimits?,
        points: (String) -> List<Int>,
        measure: (String) -> Float,
    ): List<String>? {
        // The width is unknown on the first composition.
        if (width <= 0f) return null
        var minikinIsWrong = false
        val marked = WORD.replace(text) { match ->
            val word = match.value
            // css-text-3 §5.3: a word with its own hyphens ignores the dictionary.
            if (WordBreakOpportunities.analyze(word).let { it.ops.isNotEmpty() || it.text != word }) return@replace word
            val all = points(word)
            val allowed = limits?.admitted(all, word) ?: all
            // Minikin would break where the author forbade it…
            if (allowed != all) minikinIsWrong = true
            // …or paint its own hyphen where the author wrote another string, or none
            // (`hyphenate-character: ""`, css-text-4 §6.3)…
            if (allowed.isNotEmpty() && hyphenChar !in MINIKIN_HYPHENS)
                minikinIsWrong = true
            // …or between letters, because not even the first head fits. The box
            // arrives in whole pixels, so a head that fills it exactly would read up
            // to one pixel too wide. A safety margin: no corpus document has such a
            // box (hyphenate-character-002's 4.5ch leaves every head room to spare).
            val first = allowed.firstOrNull()
            if (first != null && measure(word.take(first) + hyphenChar) > width + 1f && measure(word) > width)
                minikinIsWrong = true
            // Each point becomes a soft hyphen, the mark the fold knows.
            allowed.foldRight(word) { at, w -> w.substring(0, at) + SHY + w.substring(at) }
        }
        return if (minikinIsWrong) GreedyLineBreaker.lines(marked, width, measure, hyphenChar) else null
    }

    /** A run of anything but the separators the fold splits on. */
    private val WORD = Regex("[^ \\n]+")

    /** What Minikin paints at a break: U+2010, or `-` in a face without it. */
    private val MINIKIN_HYPHENS = setOf(WordBreakOpportunities.DEFAULT_HYPHEN_CHARACTER, "-")

    /** U+00AD SOFT HYPHEN. */
    private const val SHY = "\u00AD"
}

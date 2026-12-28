package com.styleconverter.runtime.typography.wrapping

// ClampedRunLines.kt
// typography/wrapping — wave 58 (lane L31). The lines of a text run under a
// `line-clamp` whose marker is drawn, with the marker placed by the CSS rule.
//
// css-overflow-4 §4.2: the block ellipsis stands at the end of the last line
// before the clamp, and content of that line is hidden "at soft wrap
// opportunities" until it fits. Until this wave the rule
// (GreedyLineBreaker.clampLines) ran only for a run the pre-break had fired
// for another reason (an overlong word, a taken hyphen). Every other run got
// the platform's ellipsis, which cuts inside a word (block-ellipsis-001
// android: `…room unc…` where the reference has `…room…`), or none at all:
// `white-space: pre` lines never wrap, so Compose draws them unclipped and
// marker-less (block-ellipsis-026 android, line-clamp-001 android).
//
// Two kinds of run, one answer each; null = this file does not own the run
// and the caller goes on as before:
//   • [hard] — the run does not wrap (`pre`, `nowrap`): its lines are its
//     newlines. Such a line has no soft wrap opportunity, so the marker
//     follows the whole line when both fit and stands alone when they do not
//     (block-ellipsis-013 / -014 / -015 / -017: the reference's second line
//     is the ellipsis only).
//   • [soft] — the run wraps: the greedy fold's lines, clamped.
//
// Pure Kotlin (no Compose, no Android). Twin of the SwiftUI runtime's
// StyleEngine/typography/ClampedRunLines.swift (which needs only `hard`:
// that runtime folds every wrapping run already).
object ClampedRunLines {

    /** The object replacement character an inline atom rides as: it is
     *  measured as a bare glyph, so a run holding one is not ours to fold. */
    private const val ATOM: Char = '\uFFFC'

    /**
     * The run's lines when it is clamped with a drawn marker, or null.
     *
     * @param cap [DrawnLineClamp.cap] — null means no drawn clamp.
     * @param followed [DrawnLineClamp.followed] — content stands behind the run.
     * @param wraps false for `white-space: pre | nowrap` / `text-wrap: nowrap`.
     * @param midWordBreak `overflow-wrap: anywhere | break-word`, `word-break: break-all`.
     * @param preservesSpaces `pre-wrap` / `break-spaces`: the fold would collapse them.
     * @param letters [DrawnLineClamp.cutsLetters] — the marker may stand behind any letter.
     * @param dictionary the platform hyphenates this run from a dictionary.
     */
    @JvmStatic
    fun lines(
        text: String,
        maxWidth: Float,
        cap: Int?,
        followed: Boolean = false,
        wraps: Boolean,
        midWordBreak: Boolean,
        preservesSpaces: Boolean,
        dictionary: Boolean,
        hyphenChar: String,
        letters: Boolean = false,
        measure: (String) -> Float
    ): List<String>? {
        // No drawn clamp, or no line box to fit the marker into.
        if (cap == null || cap <= 0 || maxWidth <= 0f) return null
        val clamp = GreedyLineBreaker.Clamp(cap, followed = followed, letters = letters)
        if (!wraps) return hard(text, clamp, maxWidth, measure)
        // Breaks this fold does not make: left to the platform, as before.
        val foreign = when {
            preservesSpaces -> "preserved spaces"
            dictionary -> "dictionary hyphenation"
            text.indexOf(ATOM) >= 0 -> "an inline atom"
            else -> null
        }
        if (foreign != null) {
            warnOnce(foreign)
            return null
        }
        return soft(text, clamp, maxWidth, midWordBreak, hyphenChar, measure)
    }

    /** A run that does not wrap: one line per newline. */
    @JvmStatic
    fun hard(text: String, clamp: GreedyLineBreaker.Clamp, maxWidth: Float, measure: (String) -> Float): List<String>? {
        val all = text.split('\n')
        // A newline that ends the text opens no further line (CSS 2.1 §16.6.1).
        val lines = if (all.size > 1 && all.last().isEmpty()) all.dropLast(1) else all
        // Nothing behind line N: no marker (css-overflow-4 §4.2).
        if (!hides(lines.size, clamp)) return null
        val kept = lines.subList(0, clamp.lines).toMutableList()
        val last = kept[clamp.lines - 1]
        // No soft wrap opportunity on such a line: all of it, or none of it.
        kept[clamp.lines - 1] = if (measure(last + clamp.marker) <= maxWidth) last + clamp.marker else clamp.marker
        return kept
    }

    /** A run that wraps: the fold's lines, the marker placed by clampLines. */
    private fun soft(
        text: String,
        clamp: GreedyLineBreaker.Clamp,
        maxWidth: Float,
        midWordBreak: Boolean,
        hyphenChar: String,
        measure: (String) -> Float
    ): List<String>? {
        val folded = GreedyLineBreaker.lines(text, maxWidth, measure, hyphenChar)
        if (!hides(folded.size, clamp)) return null
        // The fold writes one space for every run of them: preserved spaces of a member
        // that stand IN a kept line would be lost there (those behind it hang and go).
        if (text.indexOf("  ") in 0 until folded.take(clamp.lines).joinToString(" ").length) return null
        // The author allows a break inside a word and a kept line needs one:
        // the fold breaks at spaces only, so that run stays the platform's.
        if (midWordBreak && folded.take(clamp.lines).any { measure(it) > maxWidth }) return null
        val clamped = GreedyLineBreaker.clampLines(folded, clamp, maxWidth, measure, text, hyphenChar)
        // clampLines declined (it logged why): the same instance comes back.
        return if (clamped === folded) null else clamped
    }

    /** Does the clamp hide anything behind a run of [count] lines? */
    private fun hides(count: Int, clamp: GreedyLineBreaker.Clamp): Boolean =
        count > clamp.lines || (clamp.followed && count == clamp.lines)

    /** The declines already logged, by reason. */
    private val warned = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    /** No silent fallthrough: each decline above, named once per reason
     *  (guarded: the JVM suite has no android.util.Log). */
    private fun warnOnce(reason: String) {
        if (!warned.add(reason)) return
        runCatching {
            android.util.Log.w("LineClamp", "line-clamp on a wrapping run with $reason: the platform's ellipsis stays")
        }
    }
}

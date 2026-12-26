package com.styleconverter.runtime.typography.inline

// Wave 58 (lane L31, U2) — a piece of a line with `white-space: nowrap` or
// `pre` (`walked <span style="white-space: nowrap">into the room</span>
// quietly`). css-text-3 §3 and §5.1: there is no soft wrap opportunity inside
// such a piece, and `pre` keeps its spaces. The paragraph fold takes one
// `white-space` for the whole line, so it refused the piece and the line was
// drawn as stacked blocks: css-overflow/line-clamp/block-ellipsis-027 and
// -031 lost the words of the piece and the clamp's marker.
//
// The same thing in characters: inside the piece every space that may not
// break becomes U+00A0 NO-BREAK SPACE — as wide as a space, never a break,
// never collapsed (css-text-3 §4.1.1 collapses U+0020 only) — and the
// declaration goes. The piece is then plain text of the line, which the fold
// takes. The spaces at the two ends of a `nowrap` piece stay: the break
// beside them belongs to the line around the piece (§5.1), and they collapse.
//
// Also: an empty `<wbr>` in a line that never wraps is dropped (see
// [withoutIdleBreaks]).
//
// Not rewritten (the stacked drawing stays): a piece with a newline or a tab
// (a forced break / a tab stop inside the line), with children, one that is
// no plain inline box, or one with a break opportunity that is no space (a
// hyphen, a dash, U+00AD, U+200B, a CJK or South-East Asian letter: the line
// could still break there once the declaration is gone — logged).
// Capture-gated by the caller.
// Twin of the SwiftUI runtime's UnbrokenMembers.swift.

import com.styleconverter.runtime.core.ir.IRComponent

object UnbrokenMembers {

    private const val NBSP = '\u00A0'

    /** Declarations that make the piece something else than an inline box in the line. */
    private val OTHER_BOX = setOf("Display", "Position", "Float")

    /** `nowrap` or `pre` when [kid] is a piece this file rewrites, else null. */
    private fun mode(kid: IRComponent): String? {
        val text = kid._text ?: return null
        if (text.isEmpty() || text.any { it == '\n' || it == '\t' || it == '\r' }) return null
        if (!kid.children.isNullOrEmpty() || !kid.runs.isNullOrEmpty()) return null
        if (kid.selectors.isNotEmpty() || kid.media.isNotEmpty()) return null
        if (kid.properties.any { it.type in OTHER_BOX }) return null
        val mode = LineBoxChildMetrics.keyword(kid.properties, "WhiteSpace")?.takeIf { it == "nowrap" || it == "pre" }
            ?: return null
        if (text.codePoints().anyMatch(::breaksWithoutSpace)) {
            // No silent fallthrough: the stacked drawing stays for this piece.
            runCatching { android.util.Log.i("UnbrokenMembers", "${kid.name}: a $mode piece with a break opportunity that is no space; not folded") }
            return null
        }
        return mode
    }

    /** A character the line may break at or after although it is no space
     *  (UAX #14 classes HY, BA, ZW, ID, SA and the Hangul ones): making the
     *  spaces unbreakable would not keep such a piece on one line. U+2011
     *  NON-BREAKING HYPHEN is none. [c] is a code point. Same table in the
     *  Swift twin and in the tests of both. */
    internal fun breaksWithoutSpace(c: Int): Boolean {
        if (c == 0x2D || c == 0xAD || c == 0x200B || c == 0x058A) return true
        if (c in 0x2010..0x2014 && c != 0x2011) return true
        // Thai, Lao, Myanmar, Khmer (SA).
        if (c in 0x0E00..0x0EFF || c in 0x1000..0x109F || c in 0x1780..0x17FF) return true
        // Hangul Jamo; CJK radicals to the unified ideographs; Hangul
        // syllables; compatibility ideographs; full-width forms.
        if (c in 0x1100..0x11FF || c in 0x2E80..0x9FFF || c in 0xAC00..0xD7AF ||
            c in 0xF900..0xFAFF || c in 0xFF00..0xFFEF) return true
        // Tangut to Nushu and the kana supplements; emoji and the other
        // pictographs (class ID by default); the supplementary ideographs.
        return c in 0x16FE0..0x18DFF || c in 0x1AFF0..0x1B2FF || c in 0x1F000..0x1FAFF || c in 0x20000..0x3FFFF
    }

    /** The text of the piece with its unbreakable spaces written as such. */
    internal fun unbroken(text: String, mode: String): String {
        // `pre` keeps every space where it is, the ones at the ends too.
        if (mode == "pre") return text.replace(' ', NBSP)
        // `nowrap` collapses first (§4.1.1); only spaces between words are inside.
        val collapsed = text.replace(Regex(" +"), " ")
        val first = collapsed.indexOfFirst { it != ' ' }
        val last = collapsed.indexOfLast { it != ' ' }
        if (first < 0) return collapsed
        return collapsed.substring(0, first) + collapsed.substring(first, last + 1).replace(' ', NBSP) +
            collapsed.substring(last + 1)
    }

    /** Does the host itself declare a line that never wraps? */
    private fun neverWraps(host: IRComponent): Boolean =
        LineBoxChildMetrics.keyword(host.properties, "WhiteSpace").let { it == "nowrap" || it == "pre" }

    /** An empty `<wbr>`: a soft wrap opportunity and nothing else (HTML §4.5.28). */
    private fun isBareBreak(kid: IRComponent): Boolean =
        kid._tag == "wbr" && kid._text.isNullOrEmpty() && kid.children.isNullOrEmpty()

    /**
     * [host] without the `<wbr>`s of a line that never wraps: such a line
     * takes no soft wrap opportunity (css-text-3 §3), so they are nothing,
     * and the text around them is one run again (block-ellipsis-015: the
     * `<wbr>` cut the `pre` text in two stacked boxes, neither of which
     * knew the other's lines). The host's own declaration only — an
     * inherited `white-space` is not visible here and keeps the old drawing.
     */
    private fun withoutIdleBreaks(host: IRComponent, named: Set<String>): IRComponent {
        val kids = host.children ?: return host
        val runs = host.runs ?: return host
        if (!neverWraps(host)) return host
        val idle = kids.filter { (it.name in named || it.id in named) && isBareBreak(it) }
        if (idle.isEmpty()) return host
        val gone = idle.flatMap { listOf(it.name, it.id) }.toSet()
        // The runs without them, neighbouring texts joined.
        val joined = ArrayList<com.styleconverter.runtime.core.ir.IRRun>()
        for (run in runs) {
            val child = run.child
            if (child != null && child in gone) continue
            val text = run.text
            val before = joined.lastOrNull()?.text
            if (text != null && before != null) {
                joined[joined.lastIndex] = com.styleconverter.runtime.core.ir.IRRun(text = before + text)
            } else joined.add(run)
        }
        val left = kids.filterNot { it in idle }
        // Only text left: the host is a plain text box again.
        if (joined.none { it.child != null }) {
            return host.copy(
                _text = joined.joinToString("") { it.text.orEmpty() },
                runs = null, children = left.ifEmpty { null })
        }
        return host.copy(runs = joined, children = left)
    }

    /** [host] with its `nowrap` / `pre` pieces rewritten, or the same instance. */
    fun resolve(component: IRComponent): IRComponent {
        // Only pieces of a line: the host names them among its text.
        val named = component.runs?.mapNotNull { it.child }?.toSet() ?: return component
        val host = withoutIdleBreaks(component, named)
        val kids = host.children ?: return host
        if (kids.none { (it.name in named || it.id in named) && mode(it) != null }) return host
        return host.copy(children = kids.map { kid ->
            val mode = if (kid.name in named || kid.id in named) mode(kid) else null
            if (mode == null) kid
            else kid.copy(
                _text = unbroken(kid._text!!, mode),
                properties = kid.properties.filterNot { it.type == "WhiteSpace" })
        })
    }
}

package com.styleconverter.runtime.typography.inline

// Wave 58 (lane L11, U4) — css-overflow-4 §5: after line N of a `line-clamp: N` element comes the block ellipsis, and
// nothing behind it is drawn. The native runtimes capped the HEIGHT of the element: the marker was missing wherever the
// lines come from newlines, breaks or nested blocks, and lines of another height were cut through.
//
// Where the lines are provable from the document, the element is rewritten instead: the content up to the end of line N,
// "…" behind it as text of the block that holds that line (§4.2: it stands in the root inline box, so it has that
// block's font and colour), nothing after it, and no `line-clamp` left. Everything else keeps the height cap; the reason
// is logged. Twin of iOS StyleEngine/typography/inline/ClampCut.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRRun
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.scrolling.LineClampCap
import com.styleconverter.runtime.typography.LineClampWire

internal class ClampCut private constructor(
    private val n: Int, private val marker: String, private val exact: Boolean, private val breaksWords: Boolean,
) {

    /** What a block hands to its lines. [cell] is the width of one character, [room] that of a line, in one unit. */
    private data class Context(val fontPx: Float, val room: Float, val whiteSpace: String, val family: Boolean) {
        fun cell(exact: Boolean) = if (exact) 1f else fontPx * WIDEST_EM
    }

    /** Line N ends in the block at [path], in its piece [entry] after [keep] characters; -1 = in front of the piece. [alone]: nothing
     *  of line N stays, and only the width of the line in front of it had ended that one. */
    private data class End(val path: List<Int>, val entry: Int, val keep: Int, val alone: Boolean)

    private var lines = 0
    private var end: End? = null
    private var more = false

    private fun walk(c: IRComponent, ctx: Context, path: List<Int>) {
        val pieces = ClampReads.piecesOf(c)
        var i = 0
        while (i < pieces.size && !more) {
            val child = (pieces[i] as? InlineRunPlan.Entry.Child)?.let { c.children!![it.index] }
            if (child != null && LineBoxChildMetrics.keyword(child.properties, "Display") == "none") { i++; continue }
            if (child == null || ClampReads.isInline(child)) {
                val units = ArrayList<ClampLines.Glyph>()
                while (i < pieces.size) {
                    val p = pieces[i]
                    val kid = (p as? InlineRunPlan.Entry.Child)?.let { c.children!![it.index] }
                    if (kid != null && !ClampReads.isInline(kid)) break
                    if (kid == null) text((p as InlineRunPlan.Entry.Text).text, i, ctx, units) else inlineChild(kid, i, ctx, units)
                    i++
                }
                count(units, ctx, path)
                continue
            }
            // An independent formatting context is one box; its lines are not this element's (css-overflow-4 §5).
            if (LineBoxChildMetrics.isScrollContainer(child.properties)) {
                if (end != null) throw ClampRefused("a scroller behind the clamp")
            } else walk(child, nested(child, ctx), path + i)
            i++
        }
    }

    private fun count(units: List<ClampLines.Glyph>, ctx: Context, path: List<Int>) {
        for (line in ClampLines.lines(units, ctx.room, exact) ?: throw ClampRefused("a line that may wrap")) {
            if (end != null) { more = true; return }
            if (++lines < n) continue
            val keep = ClampLines.keptBeforeMarker(line, ctx.room, if (marker.isEmpty()) 0f else ctx.cell(exact), exact) ?: throw ClampRefused("a marker that may not fit")
            val last = units.getOrNull(keep - 1)
            end = if (last == null) End(path, units[0].entry, -1, false)
                else End(path, last.entry, last.offset + 1, alone = keep == line.start && !last.brk)
        }
    }

    private fun text(s: String, entry: Int, ctx: Context, out: MutableList<ClampLines.Glyph>, atomic: Boolean = false, from: Int = 0) {
        val ws = ctx.whiteSpace
        val keepsBreaks = ws.startsWith("pre") || ws == "break-spaces"
        val keepsSpaces = keepsBreaks && ws != "pre-line"
        val wraps = !atomic && ws != "pre" && ws != "nowrap"
        // Behind line N only one thing counts: whether anything stands there.
        if (end != null) { if (s.any { keepsBreaks || it !in " \t\n\r" }) more = true; return }
        val hangs = ws == "pre-wrap" && s.all { it == ' ' }                             // the one preserved text counted here
        if (exact && wraps && keepsBreaks && !hangs) throw ClampRefused("white-space: $ws")
        if (exact && wraps && breaksWords && s.split(' ', '\n').any { it.length > ctx.room }) throw ClampRefused("a word that breaks")
        s.forEachIndexed { index, ch ->
            val at = from + index
            val softHyphen = ch == '\u00AD'
            // UAX #14 HY: a hyphen between letters is a place to break; one in front of a digit is not.
            val hyphen = ch == '-' && s.getOrNull(index - 1)?.isLetter() == true && s.getOrNull(index + 1)?.isLetter() == true
            when {
                // U+1680: a space that hangs under any `white-space` (css-text-3 §4.1.3), one cell wide.
                hangs || (exact && ch == '\u1680') -> out.add(ClampLines.Glyph(ch, entry, at, ctx.cell(exact), space = true, wraps = wraps, hangs = true))
                ch == '\n' && keepsBreaks -> out.add(ClampLines.Glyph(ch, entry, at, 0f, brk = true))
                ch in " \t\n\r" && !keepsSpaces -> out.add(ClampLines.Glyph(ch, entry, at, ctx.cell(exact), space = true, wraps = wraps))
                ch < ' ' || (ch > '\u024F' && ch !in OTHER_NARROW) -> throw ClampRefused("a character of unknown width")
                // More places to break than the spaces: UAX #14 decides, not this count.
                exact && wraps && !hyphen && (softHyphen || ch in "-/?%|") -> throw ClampRefused("a break inside a word")
                else -> out.add(ClampLines.Glyph(ch, entry, at, if (softHyphen) 0f else ctx.cell(exact), wraps = wraps, after = hyphen))
            }
        }
    }

    private fun inlineChild(kid: IRComponent, entry: Int, ctx: Context, out: MutableList<ClampLines.Glyph>) {
        if (ClampReads.isBreak(kid)) { out.add(ClampLines.Glyph('\n', entry, 0, 0f, brk = true)); return }
        if (kid._tag == "wbr") { if (ctx.whiteSpace == "pre" || ctx.whiteSpace == "nowrap") return else throw ClampRefused("wbr") }
        if (kid._text == null || kid.children.orEmpty().any { !ClampReads.isBreak(it) }) throw ClampRefused("a nested inline element")
        val own = nested(kid, ctx)
        val edges = ClampReads.inlineBands(kid.properties)!!                   // nested() refused an unknown one
        val atomic = LineBoxChildMetrics.keyword(kid.properties, "Display") == "inline_block"
        if (atomic && out.lastOrNull()?.space == false) throw ClampRefused("an inline block inside a word")
        val first = out.size
        // Its text, or its texts between breaks: offsets run through all of them.
        var from = 0
        for (piece in ClampReads.piecesOf(kid)) {
            if (piece is InlineRunPlan.Entry.Text) {
                text(piece.text, entry, own, out, atomic, from)
                from += piece.text.length
            } else out.add(ClampLines.Glyph('\n', entry, from++, 0f, brk = true))
        }
        // The box's own edges take room on the line as well.
        if (edges > 0f && first < out.size) out[first] = out[first].let { it.copy(width = it.width + edges) }
    }

    /** The values [c] hands to its own lines. */
    private fun nested(c: IRComponent, ctx: Context): Context {
        ClampReads.guard(c)
        if (c._tag != null && c._tag !in ClampReads.PLAIN_TAGS) throw ClampRefused("<${c._tag}>")
        val p = c.properties
        if (p.any { it.type in ClampReads.WORD_BREAKING }) throw ClampRefused("other break rules")
        val font = ClampReads.fontPx(p, ctx.fontPx) ?: throw ClampRefused("a font size of unknown length")
        if (p.any { it.type == "FontFamily" } && ctx.family != ClampReads.isMono(p)) throw ClampRefused("another font")
        if (exact && font != ctx.fontPx) throw ClampRefused("another cell")
        val bands = ClampReads.inlineBands(p) ?: throw ClampRefused("edges of unknown length")
        val width = p.lastOrNull { it.type == "Width" && LineBoxChildMetrics.keyword(p, "Display") != "inline" }
        if (exact && (bands != 0f || width != null)) throw ClampRefused("another line length")
        var room = if (width == null) ctx.room else minOf(ctx.room, ValueExtractors.extractDp(width.data)?.value ?: throw ClampRefused("a width of unknown length"))
        // An inline box shares its parent's line; a block narrows it.
        if (!ClampReads.isInline(c)) room -= bands
        return ctx.copy(fontPx = font, room = room, whiteSpace = ClampReads.keywordOf(p, "WhiteSpace") ?: ctx.whiteSpace)
    }

    /** [c] up to the end of line N, then the marker. */
    private fun rebuilt(c: IRComponent, at: End, depth: Int, above: Boolean): IRComponent {
        val rtl = ClampReads.keywordOf(c.properties, "Direction")?.let { it == "rtl" } ?: above
        val pieces = ClampReads.piecesOf(c)
        val stop = if (depth < at.path.size) at.path[depth] else at.entry
        val texts = ArrayList<IRRun>()
        val kids = ArrayList<IRComponent>()
        fun add(kid: IRComponent) { kids.add(kid); texts.add(IRRun(child = kid.name.ifEmpty { kid.id })) }
        fun add(s: String) {
            val last = texts.lastOrNull()?.text
            if (last != null) texts[texts.lastIndex] = IRRun(text = last + s) else if (s.isNotEmpty()) texts.add(IRRun(text = s))
        }
        pieces.forEachIndexed { i, p ->
            val kid = (p as? InlineRunPlan.Entry.Child)?.let { c.children!![it.index] }
            val s = (p as? InlineRunPlan.Entry.Text)?.text
            when {
                i > stop -> return@forEachIndexed
                i == stop && depth < at.path.size -> add(rebuilt(kid!!, at, depth + 1, rtl))
                i == stop && at.keep < 0 -> return@forEachIndexed
                s != null -> add(if (i == stop) s.take(at.keep) else s)
                else -> add(unbroken(if (i == stop && kid!!._text != null) head(kid, at.keep, rtl) else kid!!))
            }
        }
        if (depth == at.path.size) {
            // A marker without a word of its line must not go up to the line before.
            if (at.alone) add(IRComponent(id = "${c.id}-clamp", name = "${c.name}-clamp", _tag = "br", role = "line-break", isMade = true))
            add(marker)
        }
        val whole = texts.mapNotNull { it.text }.joinToString("")
        val own = whole.length - if (depth == at.path.size) marker.length else 0    // "…" is never bold
        val cut = TextRanges.cut(c, own).copy(_text = whole.ifEmpty { null }, children = kids.ifEmpty { null }, runs = if (kids.isEmpty()) null else texts,
            // The marker is written here: a clamp that ClampHandoff gave to a block on the way would draw a second one.
            properties = c.properties.filterNot { it.type == "LineClamp" })
        // The marker shares the line with an element: only a folded paragraph draws that (InlineRunFold).
        if (depth == at.path.size && kids.any { it._tag != "br" && it.role != "line-break" && ClampReads.isInline(it) }) {
            val fold = InlineRunFold.fold(InlineRunPlan.resolve(texts, kids)!!.entries, kids, c.properties, c.lang)
            if (fold !is InlineRunFold.Outcome.Folded) throw ClampRefused("a line that does not fold")
        }
        return cut
    }

    /** The first [keep] characters of an inline element. */
    private fun head(kid: IRComponent, keep: Int, rtl: Boolean): IRComponent {
        // (L43) A box that goes on behind the clamp has no end edge on this line.
        if (kid.children.isNullOrEmpty()) {
            val text = kid._text!!
            return ClampSlice.open(TextRanges.cut(kid, keep).copy(_text = text.take(keep)), kid, rtl, text.drop(keep), breaks = false)
        }
        // It holds breaks: line N must end in front of the first one, for a break inside an element does not fold.
        val pieces = ClampReads.piecesOf(kid)
        val first = (pieces.first() as? InlineRunPlan.Entry.Text)?.text
        if (first == null || keep > first.length) throw ClampRefused("a break inside an inline element")
        // Behind the break: another one, or text. With neither, the end tag closes the box in front of the break.
        val behind = pieces.drop(2)
        val rest = behind.joinToString("") { (it as? InlineRunPlan.Entry.Text)?.text.orEmpty() }
        return ClampSlice.open(TextRanges.cut(kid, keep).copy(_text = first.take(keep), children = null, runs = null), kid, rtl, rest,
            breaks = behind.any { it is InlineRunPlan.Entry.Child })
    }

    /**
     * An inline element with a `white-space: pre` of its own does not fold; without a line feed its text is the same with
     * U+00A0 for every space, which is preserved and never broken either (css-text-3 §4.1.1, §5.2).
     */
    private fun unbroken(kid: IRComponent): IRComponent {
        val text = kid._text ?: return kid
        if (!ClampReads.isInline(kid) || ClampReads.keywordOf(kid.properties, "WhiteSpace") != "pre" || text.any { it < ' ' }) return kid
        return kid.copy(_text = text.replace(' ', '\u00A0'), properties = kid.properties.filterNot { it.type == "WhiteSpace" })
    }

    companion object {
        /** U+2026: what `block-ellipsis: auto` draws (§4.2). */
        const val MARKER = "…"

        /** No character this file counts is wider than this in a font of the runtimes ("W", "@" in Inter Bold). */
        private const val WIDEST_EM = 1.15f
        private const val OTHER_NARROW = "…‘’“”–—"

        /**
         * [component] cut after its clamped line, or the same instance. [inherited] is the parent's inheritable list,
         * [containingWidthPx] the width an auto-width element fills.
         */
        fun resolve(component: IRComponent, inherited: List<IRProperty>, containingWidthPx: Float?): IRComponent {
            val p = component.properties
            val clamped = p.any { it.type == "LineClamp" }
            // The cheap tests first. `continue: collapse` draws no marker (`block-ellipsis` starts as `no-ellipsis`).
            val n = (if (clamped) LineClampCap.linesCount(p.map { it.type to it.data }) else ClampReads.collapsedLines(component, inherited))
                ?.takeIf { it >= 1 } ?: return component
            if (LineClampWire.markerSuppressed(p)) return component             // `no-ellipsis`: the cap does it
            val own = inherited.filter { i -> p.none { it.type == i.type } } + p
            // A monospaced line is counted in cells; what that count refuses is estimated in px.
            val width = p.lastOrNull { it.type == "Width" }?.data
            val written = ClampReads.unit(width, "CH")
            val cells = if (ClampReads.isMono(own) && (written != null || !ClampReads.isBorderBox(p))) ClampReads.count(width, "CH", component, inherited) else null
            if (cells != null) try {
                return cut(component, n, clamped, inherited, own, containingWidthPx, cells)
            } catch (r: ClampRefused) {
                if (written != null) return kept(component, r)
            }
            return try { cut(component, n, clamped, inherited, own, containingWidthPx, null) } catch (r: ClampRefused) { kept(component, r) }
        }

        private fun kept(component: IRComponent, r: ClampRefused): IRComponent {
            runCatching { android.util.Log.i("ClampCut", "${component.name}: ${r.message} — height cap only") }
            return component
        }

        private fun cut(component: IRComponent, n: Int, clamped: Boolean, inherited: List<IRProperty>, own: List<IRProperty>,
            containingWidthPx: Float?, cells: Float?): IRComponent {
            val p = component.properties
            // A justified line is stretched where it is drawn, and only while the clamp says that text follows it (BrokenRunJustify).
            if (clamped && ClampReads.keywordOf(own, "TextAlign") == "justify") throw ClampRefused("text-align: justify")
            ClampReads.guard(component)
            if (component.selectors.isNotEmpty() || component.media.isNotEmpty()) throw ClampRefused("states")
            own.forEach { if (it.type in ClampReads.UNCOUNTED && !ClampReads.inert(it)) throw ClampRefused(it.type) }
            val mono = ClampReads.isMono(own)
            val base = ClampReads.fontPx(inherited, 16f) ?: 16f
            val font = ClampReads.fontPx(p, base) ?: throw ClampRefused("a font size of unknown length")
            val width = p.lastOrNull { it.type == "Width" }?.data
            val exact = cells != null
            val px = if (width == null) containingWidthPx else ValueExtractors.extractDp(width)?.value
            val room = if (cells != null) cells else (px ?: throw ClampRefused("a width of unknown length")) -
                (ClampReads.inlineBands(p) ?: throw ClampRefused("edges of unknown length"))
            if (exact && ClampReads.keywordOf(own, "WhiteSpace") !in setOf("pre", "nowrap") &&
                (ClampReads.keywordOf(own, "WordBreak") ?: "normal") != "normal") throw ClampRefused("word-break")
            val cut = ClampCut(n, if (clamped) MARKER else "", exact, (ClampReads.keywordOf(own, "OverflowWrap") ?: "normal") != "normal")
            cut.walk(component, Context(font, room, ClampReads.keywordOf(own, "WhiteSpace") ?: "normal", mono), emptyList())
            val at = cut.end
            if (at == null || !cut.more) return component                   // nothing behind line N: no marker
            return cut.rebuilt(component, at, 0, ClampReads.keywordOf(own, "Direction") == "rtl")
        }
    }
}

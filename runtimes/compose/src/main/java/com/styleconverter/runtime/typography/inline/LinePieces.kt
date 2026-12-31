package com.styleconverter.runtime.typography.inline

// ── Wave 60, round 3 — a sentence with boxes in it ───────────────────────
//
// `Click <button>here</button> now`, a picture before a label, a badge of two words in a
// sentence, one faded word: the paragraph fold (InlineRunFold) draws text and refuses
// such a line, and each part of it stood on a line of its own. CSS 2.1 §9.4.2 puts all
// inline-level boxes of a block container on shared lines.
//
// Pure half: [of] takes the runs of a container apart into the smallest PIECES that no
// line can break: words of its own text, words of its inline members (with the member's
// style, the left edge on its first word and the right edge on its last,
// css-break-3 §5.4 `slice`), whole boxes, `<br>`. PieceLines draws each piece and
// BoxLine.place puts them on lines.
//
// The rules (which boxes stand on a line, how they are aligned, what a member with an
// unknown declaration becomes) are those of LineAtom and LenientMember in the shared
// design. A piece is one component here, so opacity, `position: relative`, a larger
// line height and `capitalize` are DRAWN, on the box around the piece (LinePieceBox).
//
// null, the container keeps its old path: vertical lines, kept white space with a tab in it, a
// block, a float or an absolute box among the runs, a single piece.

import com.styleconverter.runtime.core.ir.AnonymousLine
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRRun
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.images.ReplacedImageContent
import com.styleconverter.runtime.layout.BoxLine
import com.styleconverter.runtime.layout.FloatEdge
import com.styleconverter.runtime.layout.FloatFlowItems
import com.styleconverter.runtime.spacing.InlineLevel
import com.styleconverter.runtime.spacing.TextAmongBlocks
import kotlinx.serialization.json.JsonPrimitive
import java.text.BreakIterator

internal object LinePieces {

    /** @param text the words of a piece; "" for a box or a `<br>`.
     *  @param box what draws it; null for the container's own text.
     *  @param child the container's child it comes from, or -1.
     *  @param glued no line may end before it.
     *  @param hangs it ends with a word space.
     *  @param soft glued, but a line may end before it when its word is wider than a line. */
    data class Piece(
        val text: String, val box: IRComponent?, val child: Int = -1, val isAtom: Boolean = false,
        val breaks: Boolean = false, val glued: Boolean = false, val hangs: Boolean = false, val level: Int = 0,
        val soft: Boolean = false,
        /** A float written among the words ([box] draws it): the line makes room for it (BoxLineBand). */
        val float: FloatEdge? = null,
    )

    private const val MARK = '\uFFFC'

    /** Text or a box, with the members around it from the outside in. */
    private class Leaf(var text: String, val chain: List<IRComponent>, val child: Int, val atom: IRComponent? = null, val float: FloatEdge? = null) {
        /** The innermost `white-space` of the members around it, or null for the container's. */
        val space: String? = chain.asReversed().firstNotNullOfOrNull { LineBoxChildMetrics.keyword(it.properties, "WhiteSpace") }
    }

    /** Boxes that are always one piece: they have their own drawing (LineAtom.isAtom of the design). */
    private val BOX_TAGS = setOf("img", "svg", "canvas", "video", "picture", "object", "embed", "iframe",
        "button", "input", "select", "textarea", "meter", "progress")

    /** Declarations of the container that are about its box or its lines, not about a word. */
    private val NOT_FOR_WORDS = setOf("Width", "InlineSize", "Height", "BlockSize", "TextAlign", "TextAlignLast", "TextIndent",
        "MinWidth", "MaxWidth", "MinHeight", "MaxHeight", "WhiteSpace", "TextWrap", "TextOverflow", "LineClamp", "MaxLines")

    /** `position: relative` as a shift, which leaves the baseline of the piece alone (CSS 2.1 §9.4.3); px only. */
    fun shifted(properties: List<IRProperty>): List<IRProperty> {
        if (properties.none { it.type == "Position" && it.data == JsonPrimitive("RELATIVE") }) return properties
        fun px(type: String) = properties.lastOrNull { it.type == type }?.let { com.styleconverter.runtime.core.types.ValueExtractors.extractDp(it.data)?.value?.toDouble() }
        val x = px("Left") ?: px("Right")?.let { -it } ?: 0.0
        val y = px("Top") ?: px("Bottom")?.let { -it } ?: 0.0
        fun length(v: Double) = kotlinx.serialization.json.JsonObject(mapOf("type" to JsonPrimitive("length"), "px" to JsonPrimitive(v)))
        val rest = properties.filter { it.type !in setOf("Top", "Right", "Bottom", "Left") }
        return if (x == 0.0 && y == 0.0) rest else rest + IRProperty("Translate", kotlinx.serialization.json.JsonObject(
            mapOf("type" to JsonPrimitive("2d"), "x" to length(x), "y" to length(y))))
    }

    /** `baseline-source: first` of a box on a line (css-inline-3). */
    fun standsOnFirstLine(c: IRComponent?): Boolean = com.styleconverter.runtime.core.types.ValueExtractors
        .extractKeyword(c?.properties?.lastOrNull { it.type == "BaselineSource" }?.data)?.uppercase() == "FIRST"

    /** How far [shifted] moves a word down: its own shift and that of the member inside it. */
    fun movedDown(c: IRComponent): Float {
        fun y(p: List<IRProperty>) = ((p.lastOrNull { it.type == "Translate" }?.data as? kotlinx.serialization.json.JsonObject)?.get("y"))
            ?.let { com.styleconverter.runtime.core.types.ValueExtractors.extractDp(it)?.value } ?: 0f
        val own = if (c.properties.any { it.type == "Position" }) y(shifted(c.properties)) else 0f
        return own + if (isAtom(c)) 0f else c.children.orEmpty().singleOrNull()?.let(::movedDown) ?: 0f
    }

    /** The container's declarations for its own words. */
    fun wordProperties(host: List<IRProperty>): List<IRProperty> = host.filter { it.type !in NOT_FOR_WORDS } +
        IRProperty("WhiteSpace", JsonPrimitive("NOWRAP"))

    /** Words that run against their container's direction. */
    fun directed(properties: List<IRProperty>, rtl: Boolean): List<IRProperty> =
        properties.filter { it.type != "Direction" } + IRProperty("Direction", JsonPrimitive(if (rtl) "RTL" else "LTR"))

    /**
     * Has a member of [children] larger type than the container, so that its line is higher (CSS 2.1 §10.8.1)?
     * The paragraph has one height for all lines. `sup` and `sub` have their own growth (ShiftedSpanLineGrowth).
     */
    fun raisesLine(children: List<IRComponent>, properties: List<IRProperty>): Boolean {
        // A word that `position: relative` moves leaves the line as it is; the paragraph makes the line higher.
        fun moves(c: IRComponent): Boolean = isInline(c) && !isAtom(c) && (c.properties.any { it.type == "Position" } &&
            shifted(c.properties).any { it.type == "Translate" } || c.children.orEmpty().any(::moves))
        if (children.any(::moves)) return true
        val size = ClampReads.fontPx(properties, 16f) ?: return false
        val line = properties.lastOrNull { it.type == "LineHeight" }?.data
        // A height in px is the same for all members; `normal` and a number count from each one's size.
        if (line != null && ((line as? kotlinx.serialization.json.JsonObject)?.get("multiplier") == null)) return false
        fun larger(c: IRComponent): Boolean = c._tag?.lowercase() !in setOf("sup", "sub", "big") && isInline(c) && !isAtom(c) &&
            (c.properties.any { it.type == "FontSize" } && (ClampReads.fontPx(c.properties, size) ?: size) > size + 1f &&
                c.properties.none { it.type == "LineHeight" } || c.children.orEmpty().any(::larger))
        return children.any(::larger)
    }

    fun isAtom(c: IRComponent): Boolean = (AnonymousLine.display(c)?.startsWith("INLINE_") == true && WordBox.asSpan(c) == null) ||
        c._tag?.lowercase() in BOX_TAGS || ReplacedImageContent.isCandidate(c)

    /** An inline-level child in the flow. */
    fun isInline(c: IRComponent): Boolean = InlineLevel.holds(c) && AnonymousLine.display(c) != "CONTENTS" &&
        !ComponentRenderer.isOutOfFlowChild(c.properties) &&
        LineBoxChildMetrics.keyword(c.properties, "Float").let { it == null || it == "none" }

    /** Does [host] have words of its own on the lines of its boxes, and can they be cut? */
    fun holdsWords(host: IRComponent): Boolean = host.runs.orEmpty().any { !it.text.isNullOrBlank() } && of(host.runs, host.children, host.properties) != null

    fun of(runs: List<IRRun>?, children: List<IRComponent>?, properties: List<IRProperty>, rtl: Boolean = false): List<Piece>? {
        val plan = InlineRunPlan.resolve(runs, children) ?: return null
        if (plan.unreferenced.isNotEmpty() || BoxLine.isVertical(properties)) return null
        return of(plan, children!!, properties, rtl)
    }

    /** Texts parted by `<br>` alone: a paragraph for each is right, and it knows soft hyphens and `letter-spacing` at its ends. */
    private fun isBrokenText(plan: InlineRunPlan.Plan, children: List<IRComponent>): Boolean =
        plan.entries.all { it is InlineRunPlan.Entry.Text || it is InlineRunPlan.Entry.Child && BoxLine.isBreak(children[it.index]) }

    /** @param always also for text that a paragraph draws: beside a float every line has its own room. */
    fun of(plan: InlineRunPlan.Plan, children: List<IRComponent>, properties: List<IRProperty>, rtl: Boolean, always: Boolean = false): List<Piece>? {
        if (BoxLine.isVertical(properties) || !always && isBrokenText(plan, children)) return null
        val space = LineBoxChildMetrics.keyword(properties, "WhiteSpace")
        val feeds = space in FEEDS
        if (!feeds && StackedRunText.preservesSpaces(properties)) return null
        val leaves = mutableListOf<Leaf>()
        for (entry in plan.entries) when (entry) {
            is InlineRunPlan.Entry.Text -> leaves += Leaf(entry.text, emptyList(), -1)
            is InlineRunPlan.Entry.Child -> if (!flatten(children[entry.index], emptyList(), entry.index, leaves, always, rtl)) return null
        }
        // css-text-3 §4.1.3: a tab stop counts from the start of the line, which a piece does not know.
        if (feeds && leaves.any { '\t' in it.text }) return null
        val whole = if (feeds) leaves.flatMap(::lines) else leaves
        if (feeds && space != "pre_line") whole.forEach { if (it.atom == null) it.text = it.text.replace("\r", "") } else collapse(whole)
        val host = IRComponent(id = "", name = "", properties = properties)
        val parts = cut(whole.filter { it.text.isNotEmpty() || it.float != null }, host, space == "nowrap" || space == "pre", rtl)
        return parts.takeIf { it.size > 1 || always && it.isNotEmpty() }
    }

    /** `white-space` that ends a line at a line feed of the text. */
    private val FEEDS = setOf("pre", "pre_wrap", "pre_line")

    /** [leaf] with each of its line feeds as a leaf of its own. */
    private fun lines(leaf: Leaf): List<Leaf> = if (leaf.atom != null || '\n' !in leaf.text || leaf.text == "\n") listOf(leaf) else
        leaf.text.split('\n').flatMapIndexed { i, t -> listOfNotNull(if (i > 0) Leaf("\n", leaf.chain, leaf.child) else null, Leaf(t, leaf.chain, leaf.child).takeIf { t.isNotEmpty() }) }

    /** [c] as leaves behind [out]; false when a line cannot hold it. */
    private fun flatten(c: IRComponent, chain: List<IRComponent>, child: Int, out: MutableList<Leaf>, floats: Boolean, rtl: Boolean): Boolean {
        if (AnonymousLine.display(c) == "NONE") return true
        // Beside floats the lines know where one among their words goes (CSS 2.1 §9.5.1).
        if (floats) FloatFlowItems.edge(c, rtl)?.let { edge -> out += Leaf("", chain, child, atom = c, float = edge); return true }
        if (!isInline(c)) return false
        if (BoxLine.isBreak(c)) { out += Leaf("\n", chain, child); return true }
        // A base and its reading are one box, which no line breaks (css-ruby-1 §3.1).
        if (com.styleconverter.runtime.typography.ruby.RubyPairs.isWritten(c)) {
            out += Leaf(MARK.toString(), chain, child, atom = c.copy(properties = c.properties + IRProperty("Display", JsonPrimitive("INLINE_BLOCK"))))
            return true
        }
        val own = if (isAtom(c)) null else WordBox.asSpan(c)?.takeIf { AnonymousLine.display(c)?.startsWith("INLINE_") == true } ?: c
        // Generated content that is still a bucket draws itself; so does a list marker.
        if (own == null || own.pseudos != null || own.markerText != null) { out += Leaf(MARK.toString(), chain, child, atom = c); return true }
        val kids = own.children.orEmpty()
        // `a { position: relative } a::after { position: absolute }`: one piece, as wide as its text; the placed box counts from it.
        if (kids.any { ComponentRenderer.isOutOfFlowChild(it.properties) } && LineBoxChildMetrics.keyword(own.properties, "Position") == "relative") {
            out += Leaf(MARK.toString(), chain, child, atom = c.copy(properties = c.properties.filter { it.type != "Display" } + IRProperty("Display", JsonPrimitive("INLINE_BLOCK"))))
            return true
        }
        if (kids.any(TextAmongBlocks::isInFlowBlock)) return false
        val around = chain + own
        if (kids.isEmpty()) {
            if (!own._text.isNullOrEmpty()) out += Leaf(own._text, around, child)
            else if (own.properties.any { it.type.startsWith("Padding") || it.type.startsWith("Border") }) out += Leaf(MARK.toString(), chain, child, atom = c)
            return true
        }
        val runs = own.runs?.takeIf { it.isNotEmpty() }
            ?: (listOfNotNull(own._text?.takeIf { it.isNotEmpty() }?.let { IRRun(text = it) }) + AnonymousLine.runs(kids))
        val plan = InlineRunPlan.resolve(runs, kids) ?: return false
        for (entry in plan.entries) when (entry) {
            is InlineRunPlan.Entry.Text -> out += Leaf(entry.text, around, child)
            is InlineRunPlan.Entry.Child -> if (!flatten(kids[entry.index], around, child, out, floats, rtl)) return false
        }
        return true
    }

    /** One space for every run of white space, none at the two ends of a line (css-text-3 §4.1.1). */
    private fun collapse(leaves: List<Leaf>) {
        var spaced = true
        for (leaf in leaves) {
            // A float is not in the line: the space before it and the one behind it are one.
            if (leaf.float != null) continue
            // Nor is the marker of a box that is placed elsewhere (AncestorLift).
            if (com.styleconverter.runtime.layout.position.AncestorLift.isPlace(leaf.atom)) continue
            if (leaf.atom != null) { spaced = false; continue }
            if (leaf.text == "\n") { spaced = true; continue }
            // `white-space: pre` on a member keeps its spaces; a line break inside it is not modelled.
            if (leaf.space == "pre" || leaf.space == "pre_wrap") { leaf.text = leaf.text.replace(' ', '\u00A0'); spaced = false; continue }
            val out = StringBuilder()
            for (ch in leaf.text) if (ch in " \t\n\r\u000C") { if (!spaced) out.append(' '); spaced = true } else { out.append(ch); spaced = false }
            leaf.text = out.toString()
        }
        val last = leaves.lastOrNull { it.text.isNotEmpty() }
        if (last?.atom == null && last?.text != "\n") last?.let { it.text = it.text.trimEnd(' ') }
    }

    private fun cut(leaves: List<Leaf>, host: IRComponent, nowrap: Boolean, rtl: Boolean): List<Piece> {
        val whole = leaves.joinToString("") { it.text }
        val stops = HashSet<Int>()
        if (!nowrap) BreakIterator.getLineInstance().let { it.setText(whole); var i = it.first(); while (i != BreakIterator.DONE) { stops += i; i = it.next() } }
        val bidi = MemberBidi.levels(whole, leaves.flatMap { leaf -> List(leaf.text.length) { leaf.chain.lastOrNull { m -> MemberBidi.override(m.properties) != null } } }, rtl)
        // No line ends behind a slash inside an address (Blink's own table for ASCII).
        stops.removeAll { it in 1 until whole.length && whole[it - 1] == '/' && whole[it].isLetterOrDigit() }
        // In a line of both directions a space is a piece of its own, or it would stand on the wrong side of its word.
        val mixed = rtl && !bidi.isRightToLeft || !rtl && !bidi.isLeftToRight
        class Part(val leaf: Leaf, val from: Int, val to: Int, val at: Int, val soft: Boolean = false, val anywhere: Boolean = false)
        val parts = mutableListOf<Part>()
        var at = 0
        for (leaf in leaves) {
            if (leaf.float != null) { parts += Part(leaf, 0, 0, at); continue }
            var from = 0
            val whole = leaf.space == "nowrap"
            // `overflow-wrap: anywhere`: a word that no line holds is cut between two letters (css-text-3 §5.5).
            val cuts = !nowrap && !whole && (leaf.chain + host).any(::breaksWords)
            // `word-break: break-all`: a line may end between any two letters (§5.2). Of a very long text only in long words: each letter is a box.
            val all = cuts && leaf.text.length <= ALL_LETTERS && (leaf.chain + host).any(::breaksAll)
            for (i in 1..leaf.text.length) if (i == leaf.text.length || at + i in stops && !whole ||
                mixed && (leaf.text[i] == ' ' || leaf.text[i - 1] == ' ' || bidi.getLevelAt(at + i) != bidi.getLevelAt(at + i - 1))) {
                if (all) for (k in from until i) { if (leaf.text[k] != ' ' || k == from) parts += Part(leaf, k, if (k + 1 < i && leaf.text[k + 1] == ' ') k + 2 else k + 1, at + k,
                    anywhere = k > from && leaf.text[k].isLetterOrDigit() && leaf.text[k - 1].isLetterOrDigit()) }
                else if (cuts && i - from > LONG_WORD) for (k in from until i) parts += Part(leaf, k, k + 1, at + k, soft = k > from)
                else parts += Part(leaf, from, i, at + from)
                from = i
            }
            at += leaf.text.length
        }
        return parts.mapIndexed { n, part ->
            val text = part.leaf.text.substring(part.from, part.to)
            val chain = part.leaf.chain
            part.leaf.float?.let { return@mapIndexed Piece("", if (chain.isEmpty()) part.leaf.atom else withInherited(chain, part.leaf.atom!!),
                part.leaf.child, isAtom = true, float = it) }
            val before = parts.subList(0, n).lastOrNull { it.leaf.float == null }
            // An atom may stand at the start or the end of a line, unless a no-break space binds it.
            val beside = part.at > 0 && !nowrap && (part.leaf.atom != null || before?.leaf?.atom != null) &&
                whole[part.at - 1] != '\u00A0' && whole[part.at] != '\u00A0' && whole[part.at] !in ".,;:!?)]}’”" && whole[part.at - 1] !in "([{‘“"
            val glued = before != null && part.at !in stops && !beside && !part.anywhere && before.leaf.text != "\n"
            // A level per piece; a space or a sign takes what stands around it.
            val level = bidi.getLevelAt(part.at + text.indexOfFirst(Char::isLetterOrDigit).coerceAtLeast(0))
            val lined = chain.any { m -> isLined(m) } || isLined(host)
            // A sign at the end of a piece stands on the side its run gives it, not the paragraph's (UAX 9, N1).
            val turned = level % 2 == 1
            fun wrapped(inner: IRComponent?): IRComponent? = chain.foldRight(inner) { member, below ->
                val first = parts.take(n).none { it.leaf.float == null && member in it.leaf.chain }
                val last = parts.drop(n + 1).none { it.leaf.float == null && member in it.leaf.chain }
                val open = member.copy(id = "${member.id}~$n", name = "${member.name}~$n", properties = edges(member.properties, first, last, turned).let { if (turned == rtl) it else directed(it, turned) })
                if (below == null) shown(text, lined).let { TextRanges.taken(source = member, from = part.from, to = part.to,
                    box = open.copy(_text = it, runs = null, children = null, textStyles = null, decorations = open.decorations?.filter { d -> d.start == null })) }
                else open.copy(_text = null, textStyles = null, children = listOf(below), runs = listOf(IRRun(child = below.name)))
            }
            when {
                part.leaf.text == "\n" -> Piece("", null, breaks = true)
                part.leaf.atom != null -> Piece("", if (chain.isEmpty()) part.leaf.atom else withInherited(chain, part.leaf.atom),
                    part.leaf.child, isAtom = true, glued = glued, level = level)
                chain.isEmpty() -> Piece(shown(text, lined), null, glued = glued, hangs = text.endsWith(' '), level = level, soft = part.soft)
                else -> Piece(shown(text, lined), wrapped(null), part.leaf.child, glued = glued, hangs = text.endsWith(' '), level = level, soft = part.soft)
            }
        }
    }

    /** The space at the end stays in the piece, so a line under the words has no gap; as U+00A0 no label trims it. */
    private fun shown(text: String, lined: Boolean): String =
        text.replace(KEPT_SPACES) { "\u00A0".repeat(it.value.length) }.let { if (it.endsWith('\u00A0') && text.endsWith(' ')) it + (if (lined) "\uFEFF" else "") else it }

    /** Two spaces are there only where `white-space` keeps them. */
    private val KEPT_SPACES = Regex(" {2,}|^ | $")

    private const val LONG_WORD = 24
    private const val ALL_LETTERS = 400

    private fun breaksAll(c: IRComponent) = LineBoxChildMetrics.keyword(c.properties, "WordBreak") in setOf("break-all", "break_all")

    private fun breaksWords(c: IRComponent) = LineBoxChildMetrics.keyword(c.properties, "OverflowWrap") in setOf("anywhere", "break-word", "break_word") ||
        LineBoxChildMetrics.keyword(c.properties, "WordBreak") in setOf("break-all", "break_all", "break-word", "break_word")

    /** Has it a line under its words? Such a line leaves the last space out, unless a letter follows. */
    private fun isLined(c: IRComponent) = !c.decorations.isNullOrEmpty() || c._tag?.lowercase() in setOf("a", "u", "ins", "s", "del", "strike") ||
        c.properties.any { it.type == "TextDecorationLine" }

    /** A box inside a link or a `<b>`: it keeps what it would inherit from the members around it. */
    private fun withInherited(chain: List<IRComponent>, atom: IRComponent): IRComponent {
        val passed = chain.flatMap { m -> m.properties.filter { it.type in ComponentRenderer.INHERITED_PROPERTY_TYPES } }
        return if (passed.isEmpty()) atom else atom.copy(properties = passed.filter { p -> atom.properties.none { it.type == p.type } } + atom.properties)
    }

    /** The edges of a member only where it starts and ends (css-break-3 §5.4). */
    private fun edges(properties: List<IRProperty>, first: Boolean, last: Boolean, rtl: Boolean): List<IRProperty> {
        val left = if (rtl) last else first
        val right = if (rtl) first else last
        if (left && right) return properties
        return properties.filterNot { p -> (!left && isSide(p.type, "Left")) || (!right && isSide(p.type, "Right")) }
    }

    private fun isSide(type: String, side: String): Boolean = type == "Margin$side" || type == "Padding$side" ||
        type.startsWith("Border$side") || type == "BorderTop${side}Radius" || type == "BorderBottom${side}Radius"
}

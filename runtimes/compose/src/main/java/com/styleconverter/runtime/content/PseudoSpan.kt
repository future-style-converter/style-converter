package com.styleconverter.runtime.content

// ── Wave 60 — a generated box with a style of its own is a child ─────────
//
// `li + li::before { content: "/"; margin-right: 6px; color: gray }`, a number in bold, a
// square bullet, an icon with a ground, a divider line under a heading: the text fold
// (PseudoTextFold) can only put more letters into the element's one style, and it refused
// the whole box for one declaration it did not know. In a browser the box is the first or
// last child of its element (CSS 2.1 §12.1), so it becomes one here, on the composed tree:
//  - inline or inline-block: a `<span>` named by `meta.runs`, on the line of the text
//    (AnonymousLine, InlineRunFold and LinePieces draw it);
//  - block-level: a block before or after the element's own line, which goes into the
//    anonymous block it is anyway (§9.2.1.1);
//  - in a flex or grid container: an item (css-flexbox-1 §4).
// The declarations are typed by PseudoDeclarations: one that is not understood is lost
// alone and logged.
//
// Left as they were: a bucket without a style of its own (the text fold), an absolute box
// (PositionedPseudo) and a floated one, `display: contents`, vertical lines, the root,
// a clearfix (`content: ""` in a block or table without a size or an ink). `content: " "` is
// one too: white space that collapses makes no line (css-text-3 §4.1.1, CSS 2.1 §9.4.2).
//
// Runs before ComputedLengths, which gives the em and rem of the box their pixels.
// Twin: StyleEngine/content/PseudoSpan.swift on SwiftUI.

import com.styleconverter.runtime.core.ir.AnonymousLine
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRRun
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.FloatFlowHost
import com.styleconverter.runtime.spacing.InlineLevel
import com.styleconverter.runtime.typography.inline.StackedRunText
import com.styleconverter.runtime.typography.inline.TextRanges
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object PseudoSpan {

    private val HOSTS = setOf(null, "BLOCK", "INLINE", "INLINE_BLOCK", "LIST_ITEM", "TABLE_CELL", "FLOW_ROOT")
    private val ITEM_HOSTS = setOf("FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID")
    private val BLOCKS = setOf("block", "flow-root", "flex", "grid", "table", "list-item")
    private val INLINES = setOf(null, "inline", "inline-block", "inline-flex", "inline-grid")

    /** What puts ink or room on a box without text. */
    private fun shows(p: IRProperty): Boolean = p.type == "BackgroundColor" || p.type == "BoxShadow" ||
        ((p.type.startsWith("Margin") || p.type.startsWith("Padding") || p.type.endsWith("Width") && p.type.startsWith("Border") ||
            p.type == "Width" || p.type == "Height" || p.type == "MinWidth" || p.type == "MinHeight") &&
            ValueExtractors.extractDp(p.data)?.value != 0f)

    fun applied(root: IRComponent): IRComponent = applied(root, 0, null)

    /** @param quotes how many `<q>` stand around [given].
     *  @param said the `quotes` of the boxes around it, which a `<q>` inherits (css-content-3 §2.4.1). */
    private fun applied(given: IRComponent, quotes: Int, said: IRProperty?): IRComponent {
        val own = given.properties.lastOrNull { it.type == "Quotes" }
        val root = if (own == null && said != null && given._tag?.lowercase() == "q") given.copy(properties = given.properties + said) else given
        val children = root.children ?: return mounted(root, quotes)
        val inside = if (root._tag?.lowercase() == "q") quotes + 1 else quotes
        val walked = children.map { applied(it, inside, own ?: said) }
        return mounted(if (walked.indices.all { walked[it] === children[it] }) root else root.copy(children = walked), quotes)
    }

    /** `<q>`: the browser's sheet generates its marks (HTML §15.3.6); the document has only the words. */
    private fun quoted(q: IRComponent, around: Int): IRComponent {
        if (q._tag?.lowercase() != "q" || q.pseudos != null) return q
        // css-content-3 §2.4.1: a pair for each depth, the last one for all deeper ones.
        val pairs = (q.properties.lastOrNull { it.type == "Quotes" }?.data as? JsonObject)?.get("pairs") as? JsonArray
        val pair = pairs?.let { it.getOrNull(around) ?: it.lastOrNull() } as? JsonObject
        if (pair == null && q.properties.any { it.type == "Quotes" }) return q
        val inner = pair == null && around > 0
        val open = (pair?.get("open") as? JsonPrimitive)?.contentOrNull ?: if (inner) "\u2018" else "\u201C"
        val close = (pair?.get("close") as? JsonPrimitive)?.contentOrNull ?: if (inner) "\u2019" else "\u201D"
        // Bold words or a link in it: the marks are runs of their own.
        if (!q.runs.isNullOrEmpty()) return if (q.runs.first().text?.trimStart()?.firstOrNull()?.let { it in "\u201C\u2018\"" } == true) q else
            q.copy(_tag = "span", runs = listOf(IRRun(text = open)) + q.runs + IRRun(text = close), properties = q.properties.filter { it.type != "Quotes" })
        val text = q._text?.takeIf { it.isNotBlank() && it.first() !in "\u201C\u2018\"" && q.children.isNullOrEmpty() } ?: return q
        return TextRanges.moved(q, open.length).copy(_tag = "span", _text = open + text + close, properties = q.properties.filter { it.type != "Quotes" })
    }

    /** [bucket] without a text that is white space and no line: in a block-level box of its own. */
    private fun withoutBlanks(host: IRComponent, bucket: JsonElement): JsonElement {
        val text = text(bucket)
        if (text.isEmpty() || text.any { it !in " \t\n" } || raw(bucket, "white-space")?.startsWith("pre") == true ||
            raw(bucket, "white-space") == null && StackedRunText.preservesSpaces(host.properties)) return bucket
        val isBlock = raw(bucket, "display") in BLOCKS || raw(bucket, "position") in setOf("absolute", "fixed") ||
            raw(bucket, "float").let { it != null && it != "none" } || AnonymousLine.display(host) in ITEM_HOSTS
        return if (isBlock) JsonObject((bucket as JsonObject) + ("_text" to JsonPrimitive(""))) else bucket
    }

    private fun mounted(box: IRComponent, quotes: Int): IRComponent {
        val host = quoted(box, quotes).let { h -> h.pseudos?.let { p ->
            val clean = p.mapValues { (role, bucket) -> if (role == "before" || role == "after") withoutBlanks(h, bucket) else bucket }
            if (clean.all { (role, bucket) -> bucket === p[role] }) h else h.copy(pseudos = JsonObject(clean)) } ?: h }
        val pseudos = host.pseudos ?: return wordsOfAGrid(host)
        val display = AnonymousLine.display(host)
        if (host.role == "body-root" || display !in HOSTS && display !in ITEM_HOSTS) return host
        if (com.styleconverter.runtime.layout.BoxLine.isVertical(host.properties)) return host
        if (raw(pseudos["before"], "float") != null || raw(pseudos["after"], "float") != null) floated(host, pseudos)?.let { return it }
        val before = pseudos["before"]?.let { box(host, "before", it) ?: if (isBox(it)) return host else null }
        val after = pseudos["after"]?.let { box(host, "after", it) ?: if (isBox(it)) return host else null }
        // Plain text in a block is the text fold's; beside a box with a style both go this way, or the order would
        // change. A member of a line, a button, an inline-block, a flex container and a table cell have no such fold.
        val folded = host._tag?.lowercase() !in CELLS && display != "TABLE_CELL" && display !in ITEM_HOSTS && display?.startsWith("INLINE_") != true && !(InlineLevel.holds(host) && display.let { it == null || it == "INLINE" })
        if (listOfNotNull(before, after).none { !isPlain(it) || !folded }) return host
        val rest = JsonObject(pseudos.filter { (role, _) -> !(role == "before" && before != null || role == "after" && after != null) })
            .takeIf { it.isNotEmpty() }
        val bare = host.copy(pseudos = rest)
        return if (display in ITEM_HOSTS) items(bare, before, after) else flow(bare, before, after)
    }

    /** A flex or grid container: its text is an anonymous item between the two. */
    private fun items(host: IRComponent, before: IRComponent?, after: IRComponent?): IRComponent {
        val own = if (host.runs != null || !host._text.isNullOrBlank()) listOf(line(host, host.children)) else host.children.orEmpty()
        // Text and element children of one container are several items: not modelled, so the children stay as they are.
        if (host.runs != null && !host.children.isNullOrEmpty()) return host.copy(
            children = listOfNotNull(before) + host.children + listOfNotNull(after),
            runs = listOfNotNull(before?.let(::run)) + host.runs + listOfNotNull(after?.let(::run)))
        return host.copy(_text = null, runs = null, textStyles = null, children = listOfNotNull(before) + own + listOfNotNull(after))
    }

    /**
     * Round 7: the words of a grid without element children are one anonymous item (css-grid-2 §6), which
     * `place-items: center` puts in the middle: the round letter in front of a card. Only where the grid places its items.
     */
    private fun wordsOfAGrid(host: IRComponent): IRComponent {
        if (AnonymousLine.display(host) !in setOf("GRID", "INLINE_GRID") || !host.children.isNullOrEmpty() || host._text.isNullOrBlank() || host.pseudos != null ||
            host.properties.none { it.type in PLACING }) return host
        return items(host, null, null)
    }

    private fun flow(host: IRComponent, before: IRComponent?, after: IRComponent?): IRComponent {
        val children = host.children.orEmpty()
        val (blocks, inlines) = listOfNotNull(before, after).partition { !InlineLevel.holds(it) }
        var out = host
        if (inlines.isNotEmpty() && children.isEmpty() && inlines.all(::isPlain)) {
            // Letters in the style of the element's own: one text.
            val lead = inlines.firstOrNull { it === before }?._text.orEmpty()
            out = TextRanges.moved(host, lead.length).copy(_text = lead + host._text.orEmpty() + inlines.firstOrNull { it === after }?._text.orEmpty())
        } else if (inlines.isNotEmpty()) {
            val own = runs(host)
            val first = inlines.firstOrNull { it === before }?.let(::lines) ?: Own(host, emptyList())
            val last = inlines.firstOrNull { it === after }?.let(::lines) ?: Own(host, emptyList())
            out = own.host.copy(children = first.children + own.host.children.orEmpty() + last.children, runs = first.runs + own.runs + last.runs)
        }
        if (blocks.isEmpty()) return out
        // The element's own line stands between its blocks.
        val hasLine = !out._text.isNullOrBlank() || !out.runs.isNullOrEmpty()
        val middle = when {
            !hasLine -> children
            out.children.orEmpty().all(InlineLevel::holds) -> listOf(line(out, out.children))
            // Blocks among the runs: the runs name the new box too, AnonymousLineCut parts them.
            else -> return out.copy(children = listOfNotNull(before?.takeIf { it in blocks }) + out.children.orEmpty() + listOfNotNull(after?.takeIf { it in blocks }),
                runs = listOfNotNull(before?.takeIf { it in blocks }?.let(::run)) + (out.runs ?: listOf(IRRun(text = out._text))) + listOfNotNull(after?.takeIf { it in blocks }?.let(::run)))
        }
        return out.copy(_text = null, runs = null, textStyles = null,
            children = listOfNotNull(before?.takeIf { it in blocks }) + middle + listOfNotNull(after?.takeIf { it in blocks }))
    }

    /** Only letters, in the style of the element. */
    private fun isPlain(box: IRComponent) = box.properties.isEmpty() && box.runs == null && box._tag != "img"

    private fun run(box: IRComponent) = IRRun(child = box.name)

    /** The anonymous block of the element's own content, with the ranges of its text. */
    private fun line(host: IRComponent, children: List<IRComponent>?): IRComponent =
        TextRanges.taken(source = host, box = AnonymousLine.line(host, children?.takeIf { it.isNotEmpty() }, host._text, host.runs, host.lang)).let { line ->
            // The bold of a heading is the tag's, and the line has none.
            if (host._tag?.lowercase() !in BOLD_TAGS || host.properties.any { it.type == "FontWeight" }) line
            else line.copy(properties = line.properties + IRProperty("FontWeight", JsonObject(mapOf("weight" to JsonPrimitive(700)))))
        }

    private class Own(val host: IRComponent, val runs: List<IRRun>) { val children = runs.mapNotNull { r -> host.children?.find { it.name == r.child } } }

    /** [box] as members of a line: an inline box with line breaks in its text is one span for each line of it. */
    private fun lines(box: IRComponent): Own {
        val display = AnonymousLine.display(box)
        if (box.runs == null || display != null && display != "INLINE") return Own(IRComponent(id = "", name = "", children = listOf(box)), listOf(run(box)))
        val members = box.runs.mapIndexed { i, r -> box.children?.find { it.name == r.child }
            ?: box.copy(id = "${box.id}~$i", name = "${box.name}~$i", _text = r.text, runs = null, children = null) }
        return Own(IRComponent(id = "", name = "", children = members), members.map(::run))
    }

    /** The element's own line: its runs, its text, or its children one after the other. */
    private fun runs(host: IRComponent): Own {
        if (!host.runs.isNullOrEmpty()) return Own(host, host.runs)
        val children = host.children.orEmpty()
        if (host._text.isNullOrBlank()) return Own(host, AnonymousLine.runs(children))
        // Bold or underlined parts are ranges of the text: they go along in a span of their own.
        val ranged = host.textStyles != null || host.decorations?.any { it.start != null } == true
        if (!ranged || children.isNotEmpty()) return Own(host, listOf(IRRun(text = host._text)) + AnonymousLine.runs(children))
        val span = TextRanges.taken(source = host, box = IRComponent(id = "${host.id}::text", name = "${host.name}::text",
            _text = host._text, _tag = "span", lang = host.lang))
        return Own(host.copy(children = listOf(span), textStyles = null, decorations = host.decorations?.filter { it.start == null }?.takeIf { it.isNotEmpty() }),
            listOf(IRRun(child = span.name)))
    }

    /**
     * Round 7: `::before { content: ""; float: left; width: 12px }`, a square in front of a text, is a float of its host
     * like any child (CSS 2.1 §12.1). Null when the host's lines cannot go around it: then nothing changes.
     */
    private fun floated(host: IRComponent, pseudos: JsonObject): IRComponent? {
        if (AnonymousLine.display(host) in ITEM_HOSTS) return null
        val floats = listOf("before", "after").filter { raw(pseudos[it], "float") in setOf("left", "right", "inline-start", "inline-end") }
        val boxes = floats.associateWith { role -> box(host, role, pseudos.getValue(role), float = raw(pseudos[role], "float")) ?: return null }
        val own = runs(host.copy(pseudos = null))
        val made = own.host.copy(children = listOfNotNull(boxes["before"]) + own.host.children.orEmpty() + listOfNotNull(boxes["after"]),
            runs = listOfNotNull(boxes["before"]?.let(::run)) + own.runs + listOfNotNull(boxes["after"]?.let(::run)),
            pseudos = JsonObject(pseudos - floats.toSet()).takeIf { it.isNotEmpty() })
        return made.takeIf { FloatFlowHost.claim(it, it.properties) is FloatFlowHost.Answer.Claimed }
    }

    private fun raw(bucket: JsonElement?, name: String): String? =
        (((bucket as? JsonObject)?.get("properties") as? JsonObject)?.get(name) as? JsonPrimitive)?.contentOrNull?.trim()?.lowercase()

    /** Does a bucket that [box] left alone still make a box that another path draws? A clearfix does not. */
    private fun isBox(bucket: JsonElement): Boolean = text(bucket).isNotEmpty() || raw(bucket, "position") in setOf("absolute", "fixed") ||
        raw(bucket, "float").let { it != null && it != "none" }

    private fun text(bucket: JsonElement): String = ((bucket as? JsonObject)?.get("_text") as? JsonPrimitive)?.contentOrNull.orEmpty()

    /** The generated box as a component, or null when this file leaves it to others. */
    private fun box(host: IRComponent, role: String, bucket: JsonElement, float: String? = null): IRComponent? {
        val declarations = (bucket as? JsonObject)?.get("properties") as? JsonObject ?: return null
        val display = raw(bucket, "display")
        if (raw(bucket, "position") in setOf("absolute", "fixed") || float == null && raw(bucket, "float").let { it != null && it != "none" }) return null
        if (display !in BLOCKS && display !in INLINES) return null
        val text = text(bucket)
        if (text.isEmpty()) Regex("url\\(\\s*[\"']?([^\"')]+)[\"']?\\s*\\)", RegexOption.IGNORE_CASE).matchEntire((declarations["content"] as? JsonPrimitive)?.contentOrNull.orEmpty().trim())
            // `content: url(clock.svg)` is a picture with its own size (css-content-3 §2).
            ?.let { return IRComponent(id = "${host.id}::$role", name = "${host.name}::$role", _tag = "img", attrs = com.styleconverter.runtime.core.ir.IRAttrs(src = it.groupValues[1]),
                properties = PseudoDeclarations.typed(declarations, role).filter { p -> p.type !in SIZES } +
                    if (display in BLOCKS) listOf(IRProperty("Display", JsonPrimitive("BLOCK"))) else emptyList()) }
        // A float is a block, whatever it says (CSS 2.1 §9.7).
        val inline = float == null && (display == null || display == "inline")
        // A size does nothing on an inline box (CSS 2.1 §10.2), and flex children are never inline.
        val typed = PseudoDeclarations.typed(declarations, role).filter { !inline || it.type !in SIZES || AnonymousLine.display(host) in ITEM_HOSTS }
        if (text.isEmpty() && typed.none(::shows)) return null
        val own = when {
            float != null -> listOf(IRProperty("Display", JsonPrimitive("BLOCK")), IRProperty("Float", JsonPrimitive(float.uppercase().replace('-', '_'))))
            display == null || display == "inline" -> emptyList()
            display == "table" || display == "list-item" -> listOf(IRProperty("Display", JsonPrimitive("BLOCK")))
            else -> listOf(IRProperty("Display", JsonPrimitive(display.uppercase().replace('-', '_'))))
        }
        // `content: "one\A two"; white-space: pre`: every line of it, with a `<br>` between them.
        val lines = text.split('\n')
        if (lines.size > 1 && raw(bucket, "white-space") in setOf("pre", "pre-line", "pre-wrap")) {
            val breaks = List(lines.size - 1) { IRComponent(id = "${host.id}::$role-br$it", name = "${host.name}::$role-br$it", _tag = "br") }
            return IRComponent(id = "${host.id}::$role", name = "${host.name}::$role", properties = own + typed.filter { it.type != "WhiteSpace" },
                _tag = if (display in BLOCKS) null else "span", lang = host.lang, children = breaks,
                runs = lines.flatMapIndexed { i, l -> listOfNotNull(IRRun(text = l).takeIf { l.isNotEmpty() }, breaks.getOrNull(i)?.let(::run)) })
        }
        return PseudoItems.placed(IRComponent(id = "${host.id}::$role", name = "${host.name}::$role", properties = own + typed,
            _text = text.takeIf { it.isNotEmpty() }?.let { trimmed(it, inline, host.properties) },
            // The wire leaves the tag of a plain block out.
            _tag = if (display in BLOCKS || float != null) null else "span", lang = host.lang), justified = true)
    }

    /** White space at the ends of a block or an inline-block hangs (css-text-3 §4.1.2). */
    private fun trimmed(text: String, inline: Boolean, host: List<IRProperty>): String =
        if (inline || StackedRunText.preservesSpaces(host)) text else text.trim().ifEmpty { text }

    private val PLACING = setOf("AlignItems", "JustifyItems", "AlignContent", "JustifyContent")
    private val CELLS = setOf("td", "th")
    private val BOLD_TAGS = setOf("h1", "h2", "h3", "h4", "h5", "h6", "th", "b", "strong")
    private val SIZES = setOf("Width", "Height", "MinWidth", "MinHeight", "MaxWidth", "MaxHeight")
}

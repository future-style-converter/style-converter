package com.styleconverter.runtime.layout

// ── Wave 60 (floats, step S4) — the blocks whose text goes around floats ─
//
// CSS 2.1 §9.5. A block that holds a float gets the children block layout knows: floats,
// blocks, and an anonymous block around every line of text and inline boxes (§9.2.1.1).
// A float inside an inline element (the drop cap in `<span class="lead"><span class="cap">`)
// comes out of it.
//
// Round 6: a float among the words of a line stays in that line (BoxLineBand finds its
// place), and a block whose floats may be higher than itself makes its parent a host too,
// as far up as something follows it: `<p><img style="float: left">short</p><p>text</p>`.
//
// Runs once on the composed tree. A block it takes is marked (IRComponent.flowsAroundFloats);
// the renderer lays a marked block out with FloatFlowLayout and nothing else asks for its
// floats. A block it refuses keeps its old path, and the reason is logged.
//
// Twin: layout/FloatFlowHost.swift on SwiftUI.

import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.AnonymousLine
import com.styleconverter.runtime.core.ir.AnonymousLineCut
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRRun
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.spacing.InlineLevel
import com.styleconverter.runtime.typography.inline.LinePieces
import com.styleconverter.runtime.typography.inline.TextRanges

internal object FloatFlowHost {

    sealed interface Answer {
        data class Claimed(val host: IRComponent) : Answer
        data class Refused(val reason: String) : Answer
    }

    private const val LINE = "#float"
    /** The empty block a clearing `<br>` leaves. */
    private const val CLEARS = "#float-clear"
    /** The block around everything in the flow of a box that has absolute children too. */
    private const val FLOW = "#float-flow"

    /** A zero width space: the text of a line without letters, which no trim takes for a blank. */
    private const val EMPTY_LINE = "\u200B"

    private val DISPLAYS = setOf("BLOCK", "FLOW_ROOT", "LIST_ITEM", "INLINE_BLOCK", "TABLE_CELL")
    private val CUTS = setOf("ColumnCount", "ColumnWidth", "TextOverflow", "LineClamp", "MaxLines")

    fun applied(roots: List<IRComponent>): List<IRComponent> = roots.mapIndexed { i, root ->
        HungFloats.marked(walk(root, emptyList(), marker = false, blocked = false, columns = false, followed = roots.drop(i + 1).any(::isInFlow))) }

    fun applied(root: IRComponent): IRComponent = applied(listOf(root))[0]

    /** [blocked]: a block above keeps its old layout although it holds floats, and this one is in its formatting
     *  context: it cannot know them. [columns]: the box stands in columns, whose code cuts it into parts.
     *  [followed]: something stands behind the box that its floats can reach. */
    private fun walk(box: IRComponent, inherited: List<IRProperty>, marker: Boolean, blocked: Boolean, columns: Boolean, followed: Boolean): IRComponent {
        val children = box.children
        if (children.isNullOrEmpty()) return box
        val merged = ComponentRenderer.mergeInherited(box.properties, inherited)
        val down = inheritable(merged)
        val cuts = columns || listOf("ColumnCount", "ColumnWidth").any { t ->
            box.properties.any { it.type == t } && FloatFlowItems.word(box.properties, t) != "AUTO" }
        val apart = FloatFlowItems.isBox(box) || FloatFlowItems.floats(box) || ComponentRenderer.isOutOfFlowChild(box.properties) || LinePieces.isAtom(box)
        val words = !box.runs.isNullOrEmpty() || !box._text.isNullOrBlank()
        val behind = children.indices.map { i -> followed && !apart || words || children.drop(i + 1).any(::isInFlow) }
        fun inside(blocked: Boolean): IRComponent {
            val walked = children.mapIndexed { i, child ->
                val apart = FloatFlowItems.floats(child) || FloatFlowItems.isBox(child)
                walk(child, down, FloatFlowItems.showsMarker(child, box, down) && !FloatFlowItems.hangsMarker(child, box, down), blocked && !apart, cuts, behind[i])
            }
            // Untouched children keep the instance: render keys and frozen captures.
            return if (walked.indices.all { walked[it] === children[it] }) box else box.copy(children = walked)
        }
        // A clearance plan reaches from the box that makes it down to the floats in its blocks.
        val planned = FloatClearance.resolve(box) != null
        val out = inside(blocked || planned)
        if (!holdsFloat(out)) {
            // Only floats of its blocks: a refusal leaves them where they are.
            if (blocked || planned || cuts || out.children.orEmpty().withIndex().none { (i, c) -> behind[i] && FloatFlowItems.handsOut(c) }) return out
            return when (val answer = claim(out, merged, marker)) {
                is Answer.Claimed -> answer.host
                is Answer.Refused -> out.also { refused(it, answer.reason) }
            }
        }
        val answer = when {
            blocked -> Answer.Refused("blocked-ancestor")
            planned -> Answer.Refused("other-plan")
            cuts -> Answer.Refused("columns")
            else -> claim(out, merged, marker)
        }
        return when (answer) {
            is Answer.Claimed -> answer.host
            is Answer.Refused -> {
                refused(box, answer.reason)
                if (blocked || planned) out else inside(true)
            }
        }
    }

    private fun refused(box: IRComponent, reason: String) = PropertyTracker.logOnce("float-flow:$reason:${box.id}",
        "text beside a float: $reason, the block keeps its old layout")

    private fun isInFlow(c: IRComponent) = AnonymousLine.display(c) != "NONE" && !ComponentRenderer.isOutOfFlowChild(c.properties)

    /** Is [box] the anonymous block around a line of a host? */
    fun isLine(box: IRComponent): Boolean = LINE in box.id && box.id.substringAfterLast(LINE).firstOrNull()?.isDigit() == true

    fun inheritable(merged: List<IRProperty>): List<IRProperty> = merged.filter { it.type in ComponentRenderer.INHERITED_PROPERTY_TYPES }

    /** A float among the children, or in an inline one. */
    private fun holdsFloat(box: IRComponent): Boolean = box.children.orEmpty().any {
        FloatFlowItems.floats(it) || LinePieces.isInline(it) && !LinePieces.isAtom(it) && holdsFloat(it) }

    /** The block with its new children, or why it stays as it is. */
    fun claim(box: IRComponent, merged: List<IRProperty>, marker: Boolean = false): Answer {
        refusal(box, merged)?.let { return Answer.Refused(it) }
        if (marker) return Answer.Refused("marker-host")
        val placed = box.children.orEmpty().filter { ComponentRenderer.isOutOfFlowChild(it.properties) }
        if (placed.isNotEmpty()) return aroundPlaced(box, merged, placed)
        // Shapes with a proven layout of their own keep it.
        if (FloatAvoidPlan.shape(box) != null || FloatClearance.resolve(box) != null) return Answer.Refused("other-plan")
        val children = blocks(box, inheritable(merged)) ?: return Answer.Refused("line")
        children.firstNotNullOfOrNull(FloatFlowItems::refusal)?.let { return Answer.Refused(it) }
        if (children.none { FloatFlowItems.floats(it) || FloatFlowItems.handsOut(it) }) return Answer.Refused("no-float")
        // How wide floats alone want to be is not known before they are placed (§10.3.5): beside each other, as before.
        if (children.all(FloatFlowItems::floats) && shrinks(box)) return Answer.Refused("only-floats")
        return Answer.Claimed(box.copy(children = children, _text = null, runs = null, textStyles = null,
            pseudos = FloatClearfix.dropped(box.pseudos), flowsAroundFloats = true, holdsFloats = box.holdsFloats || FloatClearfix.clears(box.pseudos)))
    }

    /**
     * A card with a floated picture and a badge in its corner: what is in the flow becomes one block that is the
     * host, and the absolute children stay with the box. Their place must not depend on the flow (CSS 2.1 §10.3.7).
     */
    private fun aroundPlaced(box: IRComponent, merged: List<IRProperty>, placed: List<IRComponent>): Answer {
        fun says(c: IRComponent, vararg types: String) = c.properties.any { it.type in types && FloatFlowItems.word(listOf(it), it.type) != "AUTO" }
        if (!placed.all { says(it, "Left", "Right", "InsetInlineStart", "InsetInlineEnd") && says(it, "Top", "Bottom", "InsetBlockStart", "InsetBlockEnd") })
            return Answer.Refused("absolute-child")
        val names = placed.flatMapTo(HashSet()) { listOf(it.name, it.id) }
        val flow = claim(box.copy(children = box.children.orEmpty() - placed.toSet(),
            runs = box.runs?.filter { it.child == null || it.child !in names }), merged)
        if (flow !is Answer.Claimed) return flow
        val inner = IRComponent(id = box.id + FLOW, name = box.name + FLOW, children = flow.host.children, lang = box.lang, flowsAroundFloats = true, holdsFloats = flow.host.holdsFloats, isMade = true)
        return Answer.Claimed(box.copy(children = listOf(inner) + placed, _text = null, runs = null, textStyles = null,
            pseudos = FloatClearfix.dropped(box.pseudos), holdsFloats = flow.host.holdsFloats))
    }

    private fun refusal(box: IRComponent, merged: List<IRProperty>): String? {
        val display = AnonymousLine.display(box)
        if ((display ?: "BLOCK") !in DISPLAYS || display == null && InlineLevel.holds(box)) return "display"
        if (FloatFlowItems.word(merged, "WritingMode") !in setOf(null, "HORIZONTAL_TB")) return "vertical"
        box.properties.firstOrNull { it.type in CUTS }?.let { return it.type }
        if (box.selectors.isNotEmpty() || box.media.isNotEmpty()) return "selectors"
        if (FloatClearfix.dropped(box.pseudos) != null) return "pseudo-content"
        return null
    }

    /** Does the box take its width from its content? */
    private fun shrinks(box: IRComponent): Boolean = !KnownWidth.declares(box.properties) &&
        (AnonymousLine.display(box) == "INLINE_BLOCK" || FloatFlowItems.floats(box) || ComponentRenderer.isOutOfFlowChild(box.properties))

    /** Floats and blocks as they are, and an anonymous block around each line; null when a line cannot be made. */
    private fun blocks(box: IRComponent, inherited: List<IRProperty>): List<IRComponent>? {
        val children = box.children.orEmpty()
        val runs = box.runs?.takeIf { it.isNotEmpty() }
            // Text without runs: its place among the children is not known.
            ?: if (box._text.isNullOrBlank()) AnonymousLine.runs(children) else return null
        val out = mutableListOf<IRComponent>()
        var line = mutableListOf<IRRun>()
        var members = mutableListOf<IRComponent>()
        var next = 0
        fun close(): Boolean {
            val kept = AnonymousLineCut.trimmed(line)
            val held = members
            line = mutableListOf()
            members = mutableListOf()
            if (kept.isEmpty()) return true
            out += line(box, kept, held, out.size, inherited) ?: return false
            return true
        }
        for (run in runs) {
            if (run.child == null) { line += run; continue }
            var child = children.getOrNull(next)?.takeIf { it.name == run.child || it.id == run.child } ?: return null
            next++
            // `<br clear="all">` ends its line, and what follows begins below the floats (CSS 2.1 §9.5.2).
            if (child._tag?.lowercase() == "br" && FloatClear.extract(child.properties) != FloatClear.NONE) {
                // Alone in its line it still makes one, as high as the letters of the block.
                if (AnonymousLineCut.trimmed(line).isEmpty() && members.isEmpty())
                    out += AnonymousLine.line(IRComponent(id = "${box.id}$LINE${out.size}", name = "${box.name}$LINE${out.size}"), null, EMPTY_LINE, null, box.lang)
                if (!close()) return null
                out += IRComponent(id = "${box.id}$CLEARS${out.size}", name = "${box.name}$CLEARS${out.size}", properties = child.properties.filter { it.type == "Clear" })
                continue
            }
            if (!LinePieces.isInline(child)) {
                // A float behind words of its line belongs to that line (§9.5.1 rules 6 and 8; BoxLineBand).
                if (FloatFlowItems.floats(child) && AnonymousLineCut.trimmed(line).isNotEmpty()) { line += run; members += child; continue }
                if (!close()) return null
                out += child
                continue
            }
            if (AnonymousLineCut.trimmed(line).isEmpty()) leadingFloat(child)?.let { (float, rest) ->
                if (!close()) return null
                out += float
                child = rest
            }
            line += run
            members += child
        }
        return if (close() && next == children.size) out else null
    }

    /** The anonymous block around one line, or null when the renderer would not draw it as one. */
    private fun line(box: IRComponent, runs: List<IRRun>, members: List<IRComponent>, index: Int, inherited: List<IRProperty>): IRComponent? {
        val named = IRComponent(id = "${box.id}$LINE$index", name = "${box.name}$LINE$index")
        val styled = !box.textStyles.isNullOrEmpty()
        if (members.isNotEmpty())
            // The ranges count letters of the whole text.
            return if (styled || !FloatFlowItems.makesLines(runs, members, inherited)) null
            else AnonymousLine.line(named, members, null, runs, box.lang)
        val text = runs.mapNotNull { it.text }.joinToString("")
        val made = AnonymousLine.line(named, null, text, null, box.lang)
        val at = box._text.orEmpty().indexOf(text)
        if (at < 0) return if (styled) null else made
        return TextRanges.taken(made, source = box, from = at, to = at + text.length)
    }

    /** A float that is the first content of an inline element, and the element without it. */
    private fun leadingFloat(box: IRComponent): Pair<IRComponent, IRComponent>? {
        val first = box.children?.firstOrNull() ?: return null
        // An inline-block keeps its floats: it is a formatting context of its own (CSS 2.1 §9.4.1).
        if (!FloatFlowItems.floats(first) || !LinePieces.isInline(box) || LinePieces.isAtom(box) || box.pseudos != null || !box.textStyles.isNullOrEmpty()) return null
        var runs = box.runs.orEmpty()
        val at = runs.indexOfFirst { it.child != null || !it.text.isNullOrBlank() }
        if (at >= 0) {
            if (runs[at].child != first.name && runs[at].child != first.id) return null
            runs = runs.drop(at + 1)
        } else if (!box._text.isNullOrBlank()) return null
        val rest = box.children.drop(1)
        // What the element hands down goes with the float.
        val own = first.properties.mapTo(HashSet()) { it.type }
        val handed = inheritable(box.properties).filter { it.type !in own }
        val text = if (rest.isEmpty() && runs.isNotEmpty()) runs.mapNotNull { it.text }.joinToString("") else box._text
        return first.copy(properties = handed + first.properties) to
            box.copy(_text = text, children = rest.ifEmpty { null }, runs = if (rest.isEmpty()) null else runs.ifEmpty { null })
    }
}

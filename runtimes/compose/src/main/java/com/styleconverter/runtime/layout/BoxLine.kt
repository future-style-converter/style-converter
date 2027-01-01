package com.styleconverter.runtime.layout

// ── Wave 60 — lines that hold boxes (lone-or-textless-inline-content-has-no-line) ──
//
// The lines of a block container whose inline content holds boxes: a pill in a
// table cell, a button under a paragraph, a check box beside its label, an image
// alone in a `<div>`. One such box, or a box beside a `<span>`, was stacked as a
// block: at the left edge whatever `text-align` says, without the word space before
// the next one and without the line's own height around it.
//
// Pure half: which children stand together on lines, and where every box goes
// (CSS 2.1 §9.4.2, §10.8). BoxLineLayout measures and places.
//
// Left to others: lines of text only (AnonymousLine, InlineRunFold), two or more
// controls or links at the start of the line (InlineFlowLayout), text beside boxes in
// ONE container (`meta.runs` with a box: the text cannot be cut here).
//
// Twin: StyleEngine/layout/BoxLine.swift on SwiftUI.

import com.styleconverter.runtime.core.ir.AnonymousLine
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.images.ReplacedImageContent
import com.styleconverter.runtime.spacing.InlineLevel
import com.styleconverter.runtime.spacing.TextAmongBlocks
import com.styleconverter.runtime.typography.HalfLeadingBaseline
import com.styleconverter.runtime.typography.inline.LineBoxChildMetrics
import com.styleconverter.runtime.widgets.UAWidgetsResolve
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object BoxLine {

    /** Children in order: one block, or a group that shares lines. */
    data class Group(val indices: List<Int>, val isLine: Boolean)

    enum class Align { BASELINE, MIDDLE, TEXT_TOP, TEXT_BOTTOM, TOP, BOTTOM }

    /** One box of a line: its margin box, the baseline measured from its top. */
    data class Box(
        val width: Float, val height: Float, val baseline: Float,
        val align: Align = Align.BASELINE,
        val spaceAfter: Boolean = false,
        /** A `<br>`: the line ends here. */
        val breaks: Boolean = false,
        /** No line may end before this box: a full stop behind a button, the second half of a word. */
        val glued: Boolean = false,
        /** [glued] only as long as the whole word fits a line of its own. */
        val soft: Boolean = false,
        /** The space at the end of its text, part of [width]; at the end of a line it hangs. */
        val hang: Float = 0f,
        /** `vertical-align: super | sub | <length>`: how far its baseline stands over the line's. */
        val raise: Float = 0f,
        /** Its bidi level, when the line has text of both directions. */
        val level: Int = 0,
        /** A word space stands at its end or is all of it: `text-align: justify` widens it. */
        val stretches: Boolean = false,
        /** A float among the words of the line (CSS 2.1 §9.5): it takes no part in the line, BoxLineBand places it. */
        val float: FloatEdge? = null,
        val clear: FloatClear = FloatClear.NONE,
    )

    /** What a native control has below its baseline, and the margins its picture leaves out; null for any other box.
     *  Its picture alone, without the line space of a lone control: whoever asks sets LocalInlineAtomRunMember. */
    data class Control(val below: Float, val start: Float = 0f, val end: Float = 0f)

    /** Has [container] letters or lines of its own? InlineFlowLayout sets controls on lines of 16px letters, 20px high, whatever the page says (§10.8.1). */
    fun hasOwnLetters(container: IRComponent): Boolean = container.properties.any { p ->
        p.type == "LineHeight" || p.type == "FontSize" && ValueExtractors.extractDp(p.data)?.value?.let { it != 16f } == true }

    fun control(child: IRComponent): Control? {
        if (UAWidgetsResolve.resolve(child) == null) return null
        fun own(type: String) = child.properties.lastOrNull { it.type == type }?.let { ValueExtractors.extractDp(it.data)?.value ?: 0f }
        fun sides(below: Float, start: Float, end: Float) =
            Control(below, if (own("MarginLeft") != null) 0f else start, if (own("MarginRight") != null) 0f else end)
        return when (val kind = com.styleconverter.runtime.core.renderer.ComponentRenderer.atomKindOf(child)) {
            // The browser's `margin: 3px 3px 3px 4px`, and `3px 3px 0 5px`. The border stands on the baseline, a margin below that.
            UAWidgetIntrinsics.Kind.CHECKBOX -> sides(own("MarginBottom") ?: 0f, 4f, 3f)
            UAWidgetIntrinsics.Kind.RADIO -> sides(own("MarginBottom") ?: 0f, 5f, 3f)
            UAWidgetIntrinsics.Kind.RANGE -> sides(6f, 2f, 2f)
            // 14px above, as UAWidgetBlockLine has it; the other table counts it against a colour field.
            UAWidgetIntrinsics.Kind.SELECT -> Control(5f)
            else -> Control(UAWidgetIntrinsics.spec(kind).descentPx.toFloat())
        }
    }

    /** An inline-block that scrolls, or hides what is too much, stands on its bottom edge, whatever it holds (CSS 2.1 §10.8.1).
     *  `clip` is no such thing (css-overflow-3 §3.1): the runtime's own fields have it. */
    fun standsOnEdge(child: IRComponent): Boolean = AnonymousLine.display(child) == "INLINE_BLOCK" &&
        child.properties.any { (it.type == "OverflowX" || it.type == "OverflowY") &&
            ValueExtractors.extractKeyword(it.data)?.uppercase() in setOf("HIDDEN", "AUTO", "SCROLL") }

    /** @property lines where each line ends and how high it is, for lines that floats shorten (BoxLineBand). */
    data class Placed(val x: List<Float>, val y: List<Float>, val width: Float, val height: Float, val lines: List<Line> = emptyList(),
        /** The margin boxes of the floats among the boxes (BoxLineBand). */
        val floats: List<FloatBand.Rect> = emptyList())

    /** @property end the index past its last box. */
    data class Line(val end: Int, val height: Float)

    /** The line's own text style: what every line holds at least (§10.8.1), a space,
     *  and half the height of an `x` (`vertical-align: middle`). */
    data class Strut(val up: Float, val down: Float, val space: Float, val halfX: Float, val size: Float = halfX / 0.27f,
        /** Pixels in a css px; the other values are pixels already. */
        val density: Float = 1f)

    private val DRAWN_TAGS =
        setOf("svg", "canvas", "video", "button", "input", "select", "textarea", "meter", "progress")

    /** Do the lines of [container] run down? VerticalBoxLineLayout places them (css-writing-modes-4 §3.1). */
    fun isVertical(container: List<IRProperty>): Boolean = LineBoxChildMetrics.keyword(container, "WritingMode")
        .let { it != null && !it.startsWith("horizontal") }

    /** The groups of [children] (all in the flow), or null for a container left to others. */
    fun groups(children: List<IRComponent>): List<Group>? {
        // A line with a box in it (an inline-block, a control, an image) is this layout's,
        // or a phrase among blocks: `<strong style="display: block">` and a span below it.
        val amongBlocks = children.any { !InlineLevel.holds(it) }
        val out = mutableListOf<Group>()
        var streak = mutableListOf<Int>()
        fun close(): Boolean {
            val line = streak
            streak = mutableListOf()
            if (line.all { isBreak(children[it]) }) {
                // The wire gives a `<br>` alone the height of its empty line.
                line.forEach { out += Group(listOf(it), isLine = false) }
                return true
            }
            out += Group(line, isLine = true)
            return (line.any { isAtom(children[it]) } || amongBlocks && line.none { hasGround(children[it]) }) &&
                line.all { isAtom(children[it]) || AnonymousLine.isMember(children[it]) }
        }
        children.forEachIndexed { i, child ->
            // A removed child has no box to place; a float has its own rules.
            if (AnonymousLine.display(child) == "NONE" || isFloated(child)) return null
            if (InlineLevel.holds(child)) streak += i
            else {
                if (!close()) return null
                out += Group(listOf(i), isLine = false)
            }
        }
        if (!close()) return null
        // Native controls, each alone on its line, stand right without it.
        val lines = out.filter { it.isLine }
        return out.takeIf { lines.any { it.indices.size > 1 || !isNativeControl(children[it.indices[0]]) } }
    }

    /** Is [child] as wide as its content? An inline box around a block is not: the block
     *  splits it and is as wide as the container (CSS 2.1 §9.2.1.1). */
    fun hugs(child: IRComponent): Boolean = InlineLevel.holds(child) &&
        !((AnonymousLine.display(child) ?: "INLINE") == "INLINE" && child.children.orEmpty().any(TextAmongBlocks::isInFlowBlock))

    fun isBreak(child: IRComponent): Boolean = child._tag?.lowercase() == "br"

    private fun hasGround(child: IRComponent) = child.properties.any { it.type == "BackgroundColor" }

    private fun isFloated(child: IRComponent) = child.properties.lastOrNull { it.type == "Float" }
        ?.let { ValueExtractors.extractKeyword(it.data)?.uppercase() }.let { it != null && it != "NONE" }

    /** Does [child] hold text, so that it stands on the baseline of its last line? */
    fun isTextual(child: IRComponent): Boolean = !child._text.isNullOrBlank() || child.runs != null || child.children?.any(::isTextual) == true

    /**
     * The baseline of a box [height] high where the layout only asks for sizes and gives none. A box without text stands
     * on its bottom edge. One with text is taken as if its line were in the middle: right for a field or a button, and
     * for any other box as high as the line the height of the line is the box's, wherever its baseline is. With the
     * bottom edge for all of them a flex row was higher than the fields in it.
     */
    fun guessedBaseline(height: Float, strut: Strut, textual: Boolean): Float =
        if (!textual) height else (height - strut.up - strut.down) / 2f + strut.up

    private fun isNativeControl(child: IRComponent) = UAWidgetsResolve.resolve(child) != null

    private fun isAtom(child: IRComponent): Boolean =
        AnonymousLine.display(child)?.startsWith("INLINE_") == true || ReplacedImageContent.isCandidate(child) ||
            isNativeControl(child) || child._tag?.lowercase() in DRAWN_TAGS

    /** `text-align` as a share of the free room, from the start side: 0, 0.5 or 1. */
    fun anchor(properties: List<com.styleconverter.runtime.core.ir.IRProperty>, rtl: Boolean): Float =
        when (ValueExtractors.extractKeyword(properties.lastOrNull { it.type == "TextAlign" }?.data)?.uppercase()?.removePrefix("-WEBKIT-")) {
            "CENTER" -> 0.5f
            "END" -> 1f
            "RIGHT" -> if (rtl) 0f else 1f
            "LEFT" -> if (rtl) 1f else 0f
            else -> 0f
        }

    /** `vertical-align` of a box; a length or another keyword counts as `baseline`. */
    fun align(child: IRComponent): Align {
        val data = child.properties.lastOrNull { it.type == "VerticalAlign" }?.data ?: return Align.BASELINE
        val word = ValueExtractors.extractKeyword(data) ?: ((data as? JsonObject)?.get("value") as? JsonPrimitive)?.contentOrNull
        return when (word?.uppercase()) {
            "MIDDLE" -> Align.MIDDLE
            "TOP" -> Align.TOP
            "BOTTOM" -> Align.BOTTOM
            "TEXT_TOP", "TEXT-TOP" -> Align.TEXT_TOP
            "TEXT_BOTTOM", "TEXT-BOTTOM" -> Align.TEXT_BOTTOM
            else -> Align.BASELINE
        }
    }

    /** How far `super`, `sub`, a length or a percentage raises a box (CSS 2.1 §10.8.1), in a line of [strut]. */
    fun raise(child: IRComponent, strut: Strut): Float {
        val data = child.properties.lastOrNull { it.type == "VerticalAlign" }?.data ?: return 0f
        ValueExtractors.extractDp(data)?.value?.let { return it * strut.density }
        val word = ValueExtractors.extractKeyword(data) ?: ((data as? JsonObject)?.get("value") as? JsonPrimitive)?.contentOrNull
        if ((data as? JsonObject)?.get("type") == JsonPrimitive("percentage"))
            return (word?.toFloatOrNull() ?: 0f) / 100f * (strut.up + strut.down)
        return when (word?.uppercase()) {                       // the steps Blink takes
            "SUPER" -> strut.size / 3f + strut.density
            "SUB" -> -(strut.size / 5f + strut.density)
            else -> 0f
        }
    }

    /** The order in which a line with text of both directions is seen, from its start side (UAX 9, rule L2). */
    private fun seen(line: List<Int>, boxes: List<Box>, rtl: Boolean): List<Int> {
        val base = if (rtl) 1 else 0
        if (line.all { boxes[it].level == base }) return line
        val order: Array<Any> = Array(line.size) { line[it] }
        java.text.Bidi.reorderVisually(ByteArray(line.size) { boxes[line[it]].level.toByte() }, 0, order, 0, line.size)
        return order.map { it as Int }.let { if (rtl) it.reversed() else it }
    }

    /** Do the lines of a block with the declarations [own] break only at a `<br>` (css-text-3 §3)? [around]: what it inherits. */
    fun staysWhole(own: List<com.styleconverter.runtime.core.ir.IRProperty>, around: List<com.styleconverter.runtime.core.ir.IRProperty>): Boolean =
        listOf(own, around).firstNotNullOfOrNull { list -> com.styleconverter.runtime.typography.inline.LineBoxChildMetrics.keyword(list, "WhiteSpace") }?.uppercase() in setOf("NOWRAP", "PRE")

    /** Greedy lines of [boxes]; [anchor] 0 start, 0.5 centre, 1 end, against [available]. */
    fun place(boxes: List<Box>, available: Float, strut: Strut, anchor: Float, indent: Float = 0f, rtl: Boolean = false, justify: Boolean = false): Placed {
        val x = FloatArray(boxes.size)
        val y = FloatArray(boxes.size)
        var top = 0f
        var widest = 0f
        val line = mutableListOf<Int>()
        val lines = mutableListOf<Line>()
        var cursor = 0f
        // A box's extent over the line's baseline.
        fun up(i: Int) = when (boxes[i].align) {
            Align.MIDDLE -> boxes[i].height / 2f + strut.halfX
            Align.TEXT_TOP -> strut.size * HalfLeadingBaseline.ASCENT_EM
            Align.TEXT_BOTTOM -> boxes[i].height - strut.size * HalfLeadingBaseline.DESCENT_EM
            else -> boxes[i].baseline + boxes[i].raise
        }
        fun isEdge(i: Int) = boxes[i].align == Align.TOP || boxes[i].align == Align.BOTTOM
        fun close(wrapped: Boolean = false) {
            if (line.isEmpty()) return
            var above = strut.up
            var below = strut.down
            for (i in line) if (!isEdge(i)) {
                above = maxOf(above, up(i))
                below = maxOf(below, boxes[i].height - up(i))
            }
            // §10.8.1: `top` and `bottom` boxes only make the line higher.
            val tall = line.filter(::isEdge)
                .maxOfOrNull { boxes[it].height } ?: 0f
            val height = maxOf(above + below, tall)
            // Room that a high `bottom` box needs is over the text, for a `top` one below it.
            if (line.any { boxes[it].align == Align.BOTTOM && boxes[it].height == tall }) above = maxOf(above, height - below)
            val used = x[line.last()] + boxes[line.last()].width - boxes[line.last()].hang
            val order = seen(line, boxes, rtl)
            // css-text-3 §6.4: the free room goes to the word spaces, not on the last line.
            val spaces = line.dropLast(1).count { boxes[it].stretches }
            val more = if (justify && wrapped && spaces > 0 && available.isFinite()) maxOf(0f, available - used) / spaces else 0f
            if (order !== line || more > 0f) {
                var at = x[line[0]]
                for (i in order) { x[i] = at; at += boxes[i].width + if (boxes[i].stretches) more else 0f }
            }
            val shift = if (available.isFinite()) maxOf(0f, available - used) * anchor else 0f
            for (i in line) {
                x[i] += shift
                y[i] = when (boxes[i].align) {
                    Align.TOP -> top
                    Align.BOTTOM -> top + height - boxes[i].height
                    else -> top + above - up(i)
                }
            }
            widest = maxOf(widest, used)
            top += height
            lines += Line(line.last() + 1, height)
            line.clear()
            cursor = 0f
        }
        boxes.forEachIndexed { i, box ->
            val space = if (i > 0 && line.isNotEmpty() && boxes[i - 1].spaceAfter) strut.space else 0f
            // What cannot be parted from it has to fit as well.
            var last = i
            var need = box.width
            while (last + 1 < boxes.size && boxes[last + 1].glued) need += boxes[++last].width
            // Behind the first letter of a word that may be cut, each letter goes alone.
            if (box.soft) { last = i; need = box.width }
            if (line.isNotEmpty() && (!box.glued || box.soft) && cursor + space + need - boxes[last].hang > available + 0.5f) close(wrapped = true)
            x[i] = if (line.isEmpty()) (if (i == 0) indent else 0f) else cursor + space
            line += i
            cursor = x[i] + box.width
            if (box.breaks) close()
        }
        close()
        return Placed(x.toList(), y.toList(), widest, top, lines)
    }
}

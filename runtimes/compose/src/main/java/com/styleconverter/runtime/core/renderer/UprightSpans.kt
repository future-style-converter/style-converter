package com.styleconverter.runtime.core.renderer

// Wave 59 (lane L5, U2) — `<span style="text-orientation: upright">` in a line.
//
// The property turns the glyphs of a `vertical-*` line only; in a horizontal and
// in a `sideways-*` line it does nothing (css-writing-modes-4 §5.1). The runtime
// folds inline children into their line when it knows all they declare, and it did
// not know this one: css-writing-modes/direction-upright-001 stood as a tower of
// one-letter blocks. Here the line is made whole:
//  - horizontal and sideways: the spans are plain text, and a `<br>` ends a line;
//  - vertical: nothing to do but to name them; [VerticalBoxLine] places each span
//    as one upright atom.
// A `<bdo>` that holds the whole line of its box is that line. It overrides the
// direction of every letter (css-writing-modes-4 §2.4.2), which the text says
// with the control characters made for it (UAX #9 §2.2): the whole of a horizontal
// or sideways line, each word of a vertical one, whose words are placed one by one.
// Not modelled: a `<bdo dir=rtl>` in a vertical line; it keeps its boxes (logged).
// SwiftUI twin: Renderer/UprightSpans.swift.

import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonPrimitive

internal object UprightSpans {

    private const val OVERRIDE_LTR = '\u202D'
    private const val OVERRIDE_RTL = '\u202E'
    private const val END_OVERRIDE = '\u202C'

    /** [component] with its spans in its line, or the same instance.
     *  [inherited]: what its parent hands down. */
    fun resolve(component: IRComponent, inherited: List<IRProperty>, enabled: Boolean): IRComponent {
        if (!enabled || component.children.isNullOrEmpty()) return component
        val used = inherited + component.properties
        val bdo = component.children.singleOrNull()?.takeIf { holdsTheLine(component, it, used) }
        val line = if (bdo == null) component
            else component.copy(children = bdo.children, runs = bdo.runs, _text = bdo._text)
        val mode = keyword(used, "WritingMode")
        // A `<br>` alone keeps its own path, but no sideways one knows it.
        if (!isLine(line) && !(mode.startsWith("SIDEWAYS") && isText(line))) return component
        val rtl = keyword(used, "Direction") == "RTL"
        if (mode == "VERTICAL_RL" || mode == "VERTICAL_LR") {
            if (bdo == null) return line
            // A vertical rtl line orders whole words, which an override would break up.
            if (rtl) {
                PropertyTracker.markUnhandled("UprightSpans:bdo-rtl-in-a-vertical-line")
                return component
            }
            return line.copy(_text = line._text?.let(::ltrWords),
                runs = line.runs?.map { it.copy(text = it.text?.let(::ltrWords)) })
        }
        val spans = line.children.orEmpty().associateBy { it.name } + line.children.orEmpty().associateBy { it.id }
        val text = line.runs.orEmpty().joinToString("") { run ->
            val child = run.child?.let(spans::get)
            when {
                child == null -> run.text.orEmpty()
                isLineBreak(child) -> "\n"
                else -> child._text.orEmpty()
            }
        }
        // White space collapses and is dropped around a break (css-text-3 §4.1); a
        // no-break space is none of it.
        val lines = text.split('\n').map { it.trim(' ', '\t', '\r').replace(Regex("[ \\t\\r]+"), " ") }
        val painted = if (bdo == null) lines
            else lines.map { (if (rtl) OVERRIDE_RTL else OVERRIDE_LTR) + it + END_OVERRIDE }
        return line.copy(_text = painted.joinToString("\n"), runs = null, children = null,
            properties = if (rtl) line.properties.map(::startAligned) else line.properties)
    }

    /** What is drawn as one piece: a word, or a part of it up to a soft hyphen. */
    private val PIECE = Regex("[^ \\t\\n\\r\\u000C\\u00AD]+")

    /** [text] with every right-to-left word in a left-to-right override of its
     *  own. The upright spans need none: their letters read down as written. */
    private fun ltrWords(text: String): String = PIECE.replace(text) { piece ->
        val word = piece.value
        // One letter alone has no order.
        if (word.length > 1 && VerticalLineBidi.hasRightToLeft(word)) OVERRIDE_LTR + word + END_OVERRIDE else word
    }

    /** `text-align: right` is the START of an rtl line; the label takes it for
     *  its end (TextStyleApplier), which only shows when a line is shorter. */
    private fun startAligned(p: IRProperty): IRProperty =
        if (p.type == "TextAlign" && keyword(listOf(p), "TextAlign") == "RIGHT") IRProperty("TextAlign", JsonPrimitive("START"))
        else p

    /** An inline element of text whose only word is `text-orientation: upright`. */
    fun isSpan(child: IRComponent): Boolean =
        child._tag?.lowercase() == "span" && child.children.isNullOrEmpty() && !child._text.isNullOrBlank() &&
            isPlain(child) && child.runs == null && child.properties.isNotEmpty() &&
            child.properties.all { it.type == "TextOrientation" } &&
            keyword(child.properties, "TextOrientation") == "UPRIGHT"

    /** A box or `<bdo>` whose whole content is one paragraph of text with such spans. */
    fun isLine(box: IRComponent): Boolean = isText(box) && box.children.orEmpty().any(::isSpan)

    /** Text, such spans and forced line breaks, nothing else. */
    private fun isText(box: IRComponent): Boolean {
        val children = box.children.orEmpty()
        val runs = box.runs ?: return false
        if (!isPlain(box) || children.isEmpty()) return false
        if (!children.all { isSpan(it) || isLineBreak(it) }) return false
        // Every child is in the line exactly once.
        val named = runs.mapNotNull { it.child }
        return named.size == children.size && children.all { it.name in named || it.id in named }
    }

    /** Is [box] text whose lines are known: such a paragraph, one with line breaks
     *  alone, or the first through a `<bdo>` around it? (For the floats.) */
    fun fillsBox(box: IRComponent, used: List<IRProperty>): Boolean {
        val only = box.children?.singleOrNull()
        return isText(box) || (only != null && holdsTheLine(box, only, used) && isLine(only))
    }

    /** Is [child] a `<bdo>` that is all of [box] and has its direction? */
    private fun holdsTheLine(box: IRComponent, child: IRComponent, used: List<IRProperty>): Boolean =
        child._tag?.lowercase() == "bdo" && box._text.isNullOrBlank() && box.runs == null && isPlain(box) &&
            isPlain(child) && child.properties.all { it.type == "Direction" } &&
            (keyword(child.properties, "Direction") == "RTL") == (keyword(used, "Direction") == "RTL")

    private fun isPlain(box: IRComponent): Boolean =
        box.pseudos == null && box.decorations.isNullOrEmpty() && box.textStyles.isNullOrEmpty()

    private fun isLineBreak(child: IRComponent): Boolean =
        child.role == "line-break" && child.children.isNullOrEmpty() && child._text.isNullOrEmpty()

    private fun keyword(properties: List<IRProperty>, type: String): String =
        ValueExtractors.extractKeyword(properties.lastOrNull { it.type == type }?.data)
            .orEmpty().uppercase().replace('-', '_')
}

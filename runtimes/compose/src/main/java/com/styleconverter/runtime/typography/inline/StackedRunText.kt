package com.styleconverter.runtime.typography.inline

// StackedRunText — wave 56, lane L12 (U5): the text of one `meta.runs` entry
// when the renderer paints it as its own stacked box.
//
// A host whose runs do not fold into one paragraph (InlineRunFold refuses, e.g.
// "br-stacked-equivalent") paints every text entry as a separate text box, one
// below the other. After a `<br>` or a block child that is right: the text does
// start a new line there, and css-text-3 §4.1.2 removes collapsible spaces at
// the beginning of a line. The entry text was passed on as it stands on the
// wire, so " (Note: …)" after a `<br>` was painted one space (4-5px) too far to
// the right.
//
// Measured on Android: css-text-decor/text-decoration-skip-spaces-001 (second
// line at x 21 where Chrome has 16) and -propagation-04 (three words). SwiftUI
// does not show the defect: its label drops the space itself.
//
// Text after an INLINE member is left alone: in a browser it continues the
// line, so its space is real. Stacking it is wrong anyway, and taking the space
// away would only move the error.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.types.ValueExtractors

object StackedRunText {

    // `white-space` / `white-space-collapse` values that keep spaces as they
    // are written (css-text-3 §3): nothing is collapsible, nothing is removed.
    private val PRESERVING =
        setOf("PRE", "PRE_WRAP", "BREAK_SPACES", "PRESERVE", "PRESERVE_SPACES")

    // Tags that are block-level by default. The extractor omits the tag of a
    // plain `<div>`, so a missing tag counts as one of these too.
    private val BLOCK_TAGS = setOf(
        "div", "p", "section", "article", "header", "footer", "main", "nav",
        "aside", "h1", "h2", "h3", "h4", "h5", "h6", "blockquote", "pre", "ul",
        "ol", "menu", "dir", "li", "dl", "dt", "dd", "table", "form", "fieldset", "legend", "figure",
        "details", "summary", "hr",
    )

    // Declared `display` values that keep a box block-level (css-display-3 §2.1).
    private val BLOCK_DISPLAYS =
        setOf("BLOCK", "FLOW_ROOT", "LIST_ITEM", "FLEX", "GRID", "TABLE")

    /**
     * What the text entry at [position] paints: its text, without the leading
     * collapsible spaces when it starts a line.
     *
     * @param entries the resolved plan, in document order.
     * @param children the host's children, which the plan's entries index.
     * @param properties the host's inheritance-merged list: `white-space`
     *   inherits, so an ancestor's `pre` arrives here too.
     */
    fun painted(
        text: String,
        position: Int,
        entries: List<InlineRunPlan.Entry>,
        children: List<IRComponent>,
        properties: List<IRProperty>,
    ): String =
        if (startsLine(position, entries, children)) atLineStart(text, properties) else text

    /** Is there nothing on the line before the entry at [position]? */
    private fun startsLine(
        position: Int,
        entries: List<InlineRunPlan.Entry>,
        children: List<IRComponent>,
    ): Boolean {
        for (i in position - 1 downTo 0) {
            // Text directly before it is on the same line.
            val entry = entries[i] as? InlineRunPlan.Entry.Child ?: return false
            val child = children[entry.index]
            // A forced break ends the line.
            if (child._tag?.lowercase() == "br" || child.role == "line-break") return true
            // Out-of-flow and floated boxes put nothing on it: look further.
            if (isOutOfLine(child)) continue
            // A block-level box ends it (CSS 2.1 §9.2.1.1); anything else may
            // be inline, and then the space is not at a line start.
            return isBlockLevel(child)
        }
        // First on the first line.
        return true
    }

    private fun isOutOfLine(c: IRComponent): Boolean = keyword(c, "Position") in setOf("ABSOLUTE", "FIXED") ||
        keyword(c, "Float").let { it != null && it != "NONE" }

    /**
     * What the text entry at [position] is drawn with (wave 61): only the first line of the block hangs out
     * (css-text-3 §8.1 without `each-line`), not the text behind a `<br>`, a paragraph of its own here.
     * A positive indent stays as it was.
     */
    fun withIndent(position: Int, entries: List<InlineRunPlan.Entry>, children: List<IRComponent>, properties: List<IRProperty>): List<IRProperty> {
        val hangs = properties.lastOrNull { it.type == "TextIndent" }?.let { ValueExtractors.extractDp(it.data) }?.let { it.value < 0 } == true
        val isFirst = (0 until position).all { i -> (entries[i] as? InlineRunPlan.Entry.Child)?.let { isOutOfLine(children[it.index]) } == true }
        return if (!hangs || isFirst) properties else properties.filter { it.type != "TextIndent" }
    }

    /** Is [c] block-level by its tag and its declared `display`? */
    internal fun isBlockLevel(c: IRComponent): Boolean {
        val tag = c._tag?.lowercase()
        return (tag == null || tag in BLOCK_TAGS) &&
            keyword(c, "Display").let { it == null || it in BLOCK_DISPLAYS }
    }

    /** Does the host's `white-space` keep spaces as they are written? */
    internal fun preservesSpaces(properties: List<IRProperty>): Boolean = properties.any { p ->
        (p.type == "WhiteSpace" || p.type == "WhiteSpaceCollapse") &&
            ValueExtractors.extractKeyword(p.data)?.uppercase()?.replace('-', '_') in PRESERVING
    }

    /** [text] as it reads at the start of a line (css-text-3 §4.1.2). */
    private fun atLineStart(text: String, properties: List<IRProperty>): String {
        // Only U+0020: the extractor already turned collapsible tabs and line
        // feeds into spaces, and U+3000 or U+00A0 are not collapsible.
        val trimmed = text.trimStart(' ')
        // Unchanged, or nothing but spaces. The latter stays as it is: an empty
        // string would make the label fall back to painting the box's name.
        if (trimmed.length == text.length || trimmed.isEmpty()) return text
        return if (preservesSpaces(properties)) text else trimmed
    }

    /** A property's keyword, upper-cased with underscores, or null. */
    private fun keyword(c: IRComponent, type: String): String? =
        c.properties.firstOrNull { it.type == type }?.data
            ?.let { ValueExtractors.extractKeyword(it) }?.uppercase()?.replace('-', '_')
}

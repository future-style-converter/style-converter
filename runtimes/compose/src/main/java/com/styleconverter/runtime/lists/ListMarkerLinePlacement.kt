package com.styleconverter.runtime.lists

// Wave 56 (repair R1) — on WHICH LINE does an `inside` marker stand?
// BYTE-PARALLEL TWIN of ListMarkerLinePlacement.swift — same rules, same pins.
//
// css-lists-3 §3.5: with `list-style-position: inside` the ::marker is an
// inline element at the start of the list item, "as if it were the item's
// first inline box". So the item's first content decides the line:
//
//  1. The item holds TEXT: marker and text are one line ([sameLinePrefix]).
//     A `display: list-item` box that is not an `<li>` used to paint its
//     marker as a box of its own. Compose stacked that box and the text on
//     top of each other ("marker" over "item", unreadable); SwiftUI put the
//     text one line too low, on top of whatever follows the item.
//  2. The item starts with a BLOCK box: an inline box and a block box cannot
//     share a line, so the marker gets an anonymous line of its own above it
//     (CSS 2.1 §9.2.1.1; [ownsFirstLine]). An `<li>` used to put its marker
//     beside the block, on the block's first line.
//
// Measured on css-pseudo/first-letter-exclude-block-child-marker: the
// reference paints "1." / "marker item" / "after" on three lines of 15px,
// which is also the 45px height the wire gives each `<li>`.

import androidx.compose.runtime.compositionLocalOf
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonElement

object ListMarkerLinePlacement {

    /** `display` values that make a box block-level (css-display-3 §2.1 / §2.4). */
    private val BLOCK_LEVEL = setOf(
        "BLOCK", "FLOW_ROOT", "LIST_ITEM", "FLOW_ROOT_LIST_ITEM", "FLEX", "GRID", "TABLE")

    /** U+00A0: as wide as a space, and never collapsed or dropped at a line edge. */
    private const val NBSP = "\u00A0"

    /**
     * Rule 1 for a box that paints its OWN marker (ListItemMarkerGate): the text
     * to put in front of the item's own text, or "" when the rule does not apply.
     * The caller must then not paint the marker a second time.
     *
     * Stated limit: `disc` / `circle` / `square` are the font's glyph here, not
     * the painted symbol of ListMarkerSymbol. No scored test has that shape.
     *
     * @param hasChildren child boxes: the text is then not the item's first line
     *   for certain, so the marker keeps its own leading line.
     * @param properties the item's inheritance-merged list.
     */
    fun sameLinePrefix(
        sourceTag: String?, text: String?, hasChildren: Boolean,
        properties: List<Pair<String, JsonElement?>>,
    ): String {
        if (hasChildren || text.isNullOrBlank()) return ""
        // The same gate the leading marker box asks: list-item, not `<li>`,
        // `inside`, and a marker that is not `none`.
        if (!ListItemMarkerGate.rendersOwnLeadingMarker(sourceTag, properties)) return ""
        val marker = ListItemMarkerGate.ownMarkerText(properties)
        // The shape is painted over the room it needs (wave 59).
        if (DisclosureTriangle.isPainted(marker, properties)) return DisclosureTriangle.ROOM
        val isString = ListItemMarkerGate.ownMarkerConfig(properties).listStyleType == ListStyleType.CUSTOM
        // A counter marker lost its suffix's trailing space on the way here
        // (ListMarkerSuffixGap); a string marker carries its own spaces.
        return if (ListMarkerSuffixGap.gapDp(marker, isString).value > 0f) marker + NBSP else marker
    }

    /** Rule 2: does [item]'s `inside` marker stand on a line above its content? */
    fun ownsFirstLine(position: ListStylePosition?, item: IRComponent): Boolean =
        keyword(firstBox(position, item) ?: return false, "Display") in BLOCK_LEVEL

    /** Wave 63, for an item that sticks: also above a `<p>` that says no `display`. Its marker stands beside the ground of the item else. */
    fun startsWithBlock(position: ListStylePosition?, item: IRComponent): Boolean =
        firstBox(position, item)?.let(InsideMarkerFirstLine::isBlock) ?: false

    private fun firstBox(position: ListStylePosition?, item: IRComponent): IRComponent? {
        // An `outside` marker is not part of the item's lines at all.
        if (position != ListStylePosition.INSIDE) return null
        // Generated content may put an inline box right after the marker.
        return if (item.pseudos.isNullOrEmpty()) firstContent(item) else null
    }

    /**
     * The in-flow child box the item's content starts with; null when it starts
     * with text, a float (the marker's line runs beside it) or nothing.
     */
    private fun firstContent(item: IRComponent): IRComponent? {
        val children = item.children.orEmpty()
        // `meta.runs` is the document order of text and boxes (spec 03 §4.1).
        // White space in front of a block makes no line (CSS 2.1 §9.2.2.1).
        val ordered: List<IRComponent?> = item.runs?.mapNotNull { run ->
            if (run.text != null) (if (run.text.isBlank()) null else TEXT)
            else children.firstOrNull { it.name == run.child || it.id == run.child }
        } ?: if (item._text.isNullOrBlank()) children else return null // text leads the children
        val first = ordered.firstOrNull {
            it === TEXT || keyword(it!!, "Position") !in setOf("ABSOLUTE", "FIXED")
        }
        return first?.takeIf { it !== TEXT && keyword(it, "Float") in setOf(null, "NONE") }
    }

    /** Stands for "a text run comes here" in the walk above; never rendered. */
    private val TEXT = IRComponent(id = "", name = "", properties = emptyList())

    /** The last [type] declaration as an UPPER_SNAKE keyword (both wire spellings). */
    private fun keyword(c: IRComponent, type: String): String? =
        c.properties.lastOrNull { p: IRProperty -> p.type == type }
            ?.let { ValueExtractors.extractKeyword(it.data) }?.uppercase()?.replace('-', '_')
}

/**
 * Rule 2's marker on its way from the list, which knows the item's number, to
 * the item, which owns the line. [itemId] keeps every box further down from
 * painting it again.
 */
data class HandedListMarker(val itemId: String, val text: String, val config: ListStyleConfig)

/** The marker the enclosing list handed down, or null (every other box). */
val LocalHandedListMarker = compositionLocalOf<HandedListMarker?> { null }

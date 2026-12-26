// typography/inline — wave 57 (lane L3): the underline of a folded member.
//
// TWIN of runtimes/swiftui/…/typography/inline/MemberDecorationLines.swift.
//
// The fold turned a member's underline into a span attribute, and the platform
// drew it: 1 px instead of Chrome's 2 at 22 px, in the span's text colour,
// broken into steps by every raised or lowered word, and without
// `text-decoration-inset` (css-text-decor/text-decoration-inset-005 and -006).
// Now each member hands over the lines of its own box with their range, and
// the paragraph's own painter (DecorationRanges) draws them.
package com.styleconverter.runtime.typography.inline

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.typography.DecorationColorOps
import com.styleconverter.runtime.typography.DecorationExtent
import com.styleconverter.runtime.typography.DecorationLength
import com.styleconverter.runtime.typography.DecorationOps
import com.styleconverter.runtime.typography.DecorationWire
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

object MemberDecorationLines {

    /** True when the member's own list says no more than "my whole box, with
     *  this inset" — the only list the fold can take over. A list with a range
     *  or several boxes belongs to a flattened run, which stays unfolded. */
    fun isWholeBox(member: IRComponent): Boolean =
        member.decorations.orEmpty().all { it.start == null && it.end == null && it.inset != null }

    /**
     * The lines [member] itself draws over [start]..[end] of the merged text.
     *
     * @param style the member's folded style: its ink is the `currentColor` of
     *   its lines, its size and shift are the ones of its box.
     */
    fun of(member: IRComponent, style: InlineSpanRing.Style, start: Int, end: Int): List<DecorationColorOps.DecorationLine> {
        val declared = declared(member._tag, member.properties, style, start, end)
        // The member's own list carries the inset, which has no property on
        // the wire; it repeats the member's lines and wins over them.
        val listed = DecorationWire.toDecorationLines(member.decorations) ?: return declared
        val (color, box) = box(member.properties, style, start, end)
        return ErrorMarkerLine.lines(member.properties, box) + listed.map {
            it.copy(
                color = it.color ?: color,
                extent = box.copy(
                    insetStart = it.extent?.insetStart ?: DecorationLength.ZERO,
                    insetEnd = it.extent?.insetEnd ?: DecorationLength.ZERO,
                ),
            )
        }
    }

    /** The lines an element's own properties declare. Without [start] and
     *  [end] they cover the whole text (DecorationPropagation). */
    fun declared(
        tag: String?, properties: List<IRProperty>, style: InlineSpanRing.Style, start: Int? = null, end: Int? = null,
    ): List<DecorationColorOps.DecorationLine> {
        val (color, box) = box(properties, style, start, end)
        // The marker is the whole `text-decoration-line` of its box, a `u`'s too.
        return ErrorMarkerLine.lines(properties, box).ifEmpty { kinds(tag, properties).map { DecorationColorOps.DecorationLine(it, color, box) } }
    }

    /** Colour and extent every line of one box shares. */
    private fun box(
        properties: List<IRProperty>, style: InlineSpanRing.Style, start: Int?, end: Int?,
    ): Pair<DecorationColorOps.Rgba?, DecorationExtent> {
        // §2.2: the box's `text-decoration-color`, else its own text colour;
        // null leaves the paragraph's text colour.
        val color = value(properties, "TextDecorationColor")?.let(InlineSpanRing::inkOf) ?: style.ink
        val rgba = color?.let { DecorationColorOps.Rgba(it.r, it.g, it.b, it.a) }
        val box = DecorationExtent(
            start = start,
            end = end,
            // Not inherited, so a member without a declaration has the initial
            // value and never the paragraph's.
            style = value(properties, "TextDecorationStyle")?.let(ValueExtractors::extractKeyword)
                ?.let { kw -> DecorationOps.LineStyle.entries.firstOrNull { it.name.equals(kw, ignoreCase = true) } }
                ?: DecorationOps.LineStyle.SOLID,
            thickness = value(properties, "TextDecorationThickness")?.let(::length) ?: DecorationLength.AUTO,
            // Inherited (css-text-decor-4 §2.5): null reads the paragraph's.
            underlineOffset = value(properties, "TextUnderlineOffset")?.let(::length),
            fontSizePx = style.fontSizePx,
            fontSizeEm = style.fontSizeEm ?: 1f,
            shift = style.shift,
            clone = value(properties, "BoxDecorationBreak")?.let(ValueExtractors::extractKeyword)
                .equals("clone", ignoreCase = true),
        )
        return rgba to box
    }

    /** The lines the member declares, in the painter's fixed order. */
    private fun kinds(tag: String?, properties: List<IRProperty>): List<DecorationColorOps.LineKind> {
        val declared = value(properties, "TextDecorationLine")
        // An author declaration replaces the UA rule for `u` (HTML §15.3.3).
            ?: return if (tag?.lowercase() == "u") listOf(DecorationColorOps.LineKind.UNDERLINE) else emptyList()
        val tokens = when (declared) {
            is JsonArray -> declared.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            else -> listOfNotNull(ValueExtractors.extractKeyword(declared))
        }
        // A list CSS rejects (`none underline`) declares nothing.
        if (!DecorationColorOps.lineListIsValid(tokens)) return emptyList()
        val found = tokens.mapNotNull(DecorationColorOps::lineKindFrom).toSet()
        return DecorationColorOps.LineKind.entries.filter { it in found }
    }

    /** The member's last declaration of [type], as every extractor reads it. */
    private fun value(properties: List<IRProperty>, type: String): JsonElement? =
        properties.lastOrNull { it.type == type }?.data

    /** A length property; keywords (`auto`, `from-font`) are the automatic value. */
    private fun length(data: JsonElement): DecorationLength =
        ValueExtractors.extractDp(data)?.let { DecorationLength(px = it.value) } ?: DecorationLength.AUTO
}

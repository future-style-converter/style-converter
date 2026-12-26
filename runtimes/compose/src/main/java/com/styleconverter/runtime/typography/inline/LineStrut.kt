// typography/inline — wave 59 (lane L7): an empty inline-block on a line of text.
package com.styleconverter.runtime.typography.inline

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.types.extractLength

/**
 * LineStrut — `Filler Text<span style="display: inline-block; width: 1px; height: 50px">`.
 *
 * The box has no line boxes, so its baseline is its bottom margin edge (CSS 2.1 §10.8.1): it
 * stands on the text's baseline and the line grows upwards until it fits. The fold refused such a
 * member, and it was stacked under the text as a block of its own
 * (css-lists/content-property/marker-text-matches-armenian).
 *
 * In the fold it is one transparent strip of its width ([MemberSideSpace.atom]) with a span that
 * carries its height ([InlineSpanRing.Style.strutPx]); [ShiftedSpanLineGrowth] makes the line taller.
 * Only a box that paints nothing, sized in px. Twin: LineStrut.swift.
 */
object LineStrut {

    /** The size of the box, px. */
    data class Size(val widthPx: Float, val heightPx: Float)

    /** The size of [member] when it is such a box, or null for every other member. */
    fun of(member: IRComponent, hostProperties: List<IRProperty>): Size? {
        if (member._tag?.lowercase() !in InlineRunFold.EMPTY_MEMBER_TAGS) return null
        if (!member._text.isNullOrEmpty() || !member.children.isNullOrEmpty() || !member.runs.isNullOrEmpty() ||
            !member.pseudos.isNullOrEmpty() || !member.decorations.isNullOrEmpty() || member.markerText != null
        ) return null
        val display = member.properties.lastOrNull { it.type == "Display" }?.data ?: return null
        if (ValueExtractors.extractKeyword(display)?.uppercase()?.replace('-', '_') != "INLINE_BLOCK") return null
        // A strip is written in string order, like the ones of MemberSideSpace.
        if (MemberSideSpace.isRightToLeft(hostProperties)) return null
        // Anything else may paint, or move the box off the baseline.
        if (member.properties.any {
                it.type !in OWN_TYPES && it.type !in InlineRunFold.EMPTY_MEMBER_INERT_TYPES && !InertInitialValue.holds(it)
            }) return null
        return Size(px(member, "Width") ?: return null, px(member, "Height") ?: return null)
    }

    private val OWN_TYPES = setOf("Display", "Width", "Height")

    private fun px(member: IRComponent, type: String): Float? =
        member.properties.lastOrNull { it.type == type }
            ?.let { (extractLength(it.data) as? LengthValue.Exact)?.px?.toFloat() }?.takeIf { it >= 0f }

    /**
     * True when [item] holds one text and nothing but struts after it, so a marker may be
     * written in front of that text ([com.styleconverter.runtime.lists.InsideMarkerText]).
     */
    fun followsOneText(item: IRComponent): Boolean {
        val runs = item.runs.orEmpty()
        val children = item.children.orEmpty()
        return children.isNotEmpty() && runs.size == children.size + 1 && runs.first().text != null &&
            runs.drop(1).all { it.child != null } && children.all { of(it, item.properties) != null }
    }
}

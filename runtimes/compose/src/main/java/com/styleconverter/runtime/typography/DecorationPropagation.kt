// DecorationPropagation.kt — the lines of a box that its child boxes draw
// (wave 57, lane L3; css-text-decor-3 §2.1).
//
// TWIN of runtimes/swiftui/…/typography/decoration/DecorationPropagation.swift.
//
// `text-decoration-line` is not inherited, but the line of a block runs under
// all the text inside it, also under the text of its child blocks, in the
// block's own colour. Compose never handed a line down, so
// `<div style="text-decoration: underline"><p>…</p></div>` had none
// (css-text-decor/text-decoration-subelements-003, propagation-05).
package com.styleconverter.runtime.typography

import androidx.compose.runtime.compositionLocalOf
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.typography.inline.InlineSpanRing
import com.styleconverter.runtime.typography.inline.MemberDecorationLines

object DecorationPropagation {

    /** What a component hands to its children: its own lines and those it got. */
    val LocalHandedDown = compositionLocalOf<List<DecorationColorOps.DecorationLine>> { emptyList() }

    /** What the component itself got from above, and its UA line ([uaLine]).
     *  Its own text draws these in addition to the lines of its properties. */
    val LocalReceived = compositionLocalOf<List<DecorationColorOps.DecorationLine>> { emptyList() }

    /** Elements that are atomic inline boxes by the UA sheet (HTML §15.5),
     *  and the ruby annotation, which Chrome leaves without the line. */
    private val ATOMIC_TAGS = setOf("button", "input", "select", "textarea", "rt")

    /**
     * True for a box no line enters: "not propagated to floating and
     * absolutely positioned descendants, nor to the contents of atomic
     * inline-level descendants such as inline blocks and inline tables".
     */
    fun stops(tag: String?, properties: List<IRProperty>): Boolean {
        fun keyword(type: String): String? = properties.lastOrNull { it.type == type }?.data
            ?.let(ValueExtractors::extractKeyword)?.lowercase()?.replace('_', '-')
        if (keyword("Position") in setOf("absolute", "fixed")) return true
        if ((keyword("Float") ?: "none") != "none") return true
        // An author's `display` replaces the UA's.
        val display = keyword("Display") ?: return tag?.lowercase() in ATOMIC_TAGS
        return display.startsWith("inline-")
    }

    /**
     * The UA line of a `<u>` that no fold took over (HTML §15.3.3). It is on
     * no property, so the element's own text never drew it
     * (css-text-decor/text-decoration-decorating-box-001). Empty when the
     * author declared a line or the wire lists the element's lines itself.
     */
    fun uaLine(component: IRComponent): List<DecorationColorOps.DecorationLine> =
        if (component.decorations != null || component.properties.any { it.type == "TextDecorationLine" }) emptyList()
        else MemberDecorationLines.declared(component._tag, component.properties, InlineSpanRing.Style())

    /**
     * The lines [component] hands to its children.
     *
     * @param properties its computed list, inherited values included: a box
     *   without `text-decoration-color` draws in its own text colour (§2.2),
     *   and that stays the PARENT's colour under a child with another one.
     */
    fun handedDown(
        component: IRComponent,
        properties: List<IRProperty>,
        received: List<DecorationColorOps.DecorationLine>,
    ): List<DecorationColorOps.DecorationLine> {
        val ink = properties.lastOrNull { it.type == "Color" }?.let { InlineSpanRing.inkOf(it.data) }
        // No range: the line covers the whole text of whatever child draws it.
        // No size either: a block child's own line box is the decorating box
        // (§2.1), so thickness and position follow the child's font.
        val own = MemberDecorationLines.declared(component._tag, properties, InlineSpanRing.Style(ink = ink))
        // Wave 58: a wire line over the whole text carries the box's own
        // `text-decoration-color` (§2.2); it goes down with the line.
        val wire = DecorationWire.toDecorationLines(
            component.decorations?.filter { it.start == null && it.end == null }).orEmpty()
        return received + own.map { line ->
            wire.lastOrNull { it.kind == line.kind }?.color?.let { line.copy(color = it) } ?: line
        }
    }
}

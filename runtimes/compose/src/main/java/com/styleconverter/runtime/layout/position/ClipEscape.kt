package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * `overflow` clips a box's content, but not a positioned descendant whose
 * containing block is OUTSIDE the clipping box (CSS 2.1 §11.1.1). A native clip
 * takes the whole subtree. The page lift gets a box out when the page contains
 * it; a box at its static position, or one that a transform further up
 * contains, stayed inside and was cut (css-color/clip-opacity-out-of-flow: the
 * blue and the green area end at 200 px, not at 250).
 *
 * Lifting such a box out would take it out of an opacity group between the clip
 * and the box as well. So the clip moves DOWN instead: the clipping box and the
 * first box in it stay as they are, without clip and paint, and hold
 *   - an absolute box with the clip's size and clip, around a copy of the painted
 *     flow content, and
 *   - the positioned boxes after it, no longer inside a clip.
 * This is exact while every box from the clip down to the positioned ones sits
 * at the clip's corner: first and only child, px size, no margin, border or
 * padding. Anything else is left alone. Twin: SwiftUI ClipEscape.swift.
 */
object ClipEscape {

    fun rewrite(roots: List<IRComponent>): List<IRComponent> = roots.map(::deep)

    private fun deep(c: IRComponent): IRComponent {
        clipMovedDown(c)?.let { return it }
        val kids = c.children?.map(::deep) ?: return c
        return if (kids.indices.all { kids[it] === c.children[it] }) c else c.copy(children = kids)
    }

    private fun clipMovedDown(clip: IRComponent): IRComponent? {
        // The body's overflow is the viewport's, not a clip of its box (css-overflow-3 §3.3).
        if (clip.role == "body-root" || !clips(clip) || !isPlainBox(clip, CLIP)) return null
        val group = clip.children?.singleOrNull() ?: return null
        // The boxes from the first one in the clip to the parent of the positioned ones.
        val chain = mutableListOf(group)
        while (chain.last().children?.singleOrNull()?.let { !outOfFlow(it) } == true) chain += chain.last().children!!.single()
        val escaping = chain.last().children.orEmpty()
        if (escaping.isEmpty() || !escaping.all(::isAtItsStaticPosition)) return null
        // Only the first box may be a group: its opacity then covers both halves.
        if (!chain.withIndex().all { (i, box) -> isPlainBox(box, if (i == 0) BOX + "Opacity" else BOX) }) return null

        var painted: IRComponent? = null
        for (box in chain.reversed()) {
            painted = box.copy(id = box.id + "#clipped", isMade = true, children = painted?.let(::listOf),
                properties = box.properties.filter { it.type != "Opacity" })
        }
        val layer = IRComponent(id = clip.id + "#clip", name = clip.name, isMade = true, children = listOfNotNull(painted),
            properties = clip.properties.filter { it.type in CLIP } + IRProperty("Position", JsonPrimitive("ABSOLUTE")))
        val open = group.copy(children = listOf(layer) + escaping,
            properties = group.properties.filterNot { it.type.startsWith("Background") })
        return clip.copy(children = listOf(open), properties = clip.properties.filterNot { it.type.startsWith("Overflow") })
    }

    /** Size and background only. No text, nothing generated, no state or media bucket. */
    private fun isPlainBox(c: IRComponent, allowed: Set<String>): Boolean =
        c._text.isNullOrEmpty() && c.pseudos == null && c.selectors.isEmpty() && c.media.isEmpty() && c._tag in setOf(null, "div") &&
            hasPx(c, "Width") && hasPx(c, "Height") && c.properties.all { it.type in allowed || it.type.startsWith("Background") }

    private val BOX = setOf("Width", "Height")
    private val CLIP = BOX + setOf("OverflowX", "OverflowY")

    /** A clip with no scroll range, on both axes. */
    private fun clips(c: IRComponent): Boolean =
        keyword(c, "OverflowX") in setOf("HIDDEN", "CLIP") && keyword(c, "OverflowY") in setOf("HIDDEN", "CLIP")

    /** No inset is declared, so the box stands at the corner of its (empty) parent. */
    private fun isAtItsStaticPosition(c: IRComponent): Boolean =
        outOfFlow(c) && !OutOfFlowContainingBlock.declaresAnyInset(c.properties)

    private fun outOfFlow(c: IRComponent) = keyword(c, "Position") in setOf("ABSOLUTE", "FIXED")

    private fun hasPx(c: IRComponent, type: String) =
        (c.properties.lastOrNull { it.type == type }?.data as? JsonObject)?.containsKey("px") == true

    private fun keyword(c: IRComponent, type: String): String? =
        (c.properties.lastOrNull { it.type == type }?.data as? JsonPrimitive)?.contentOrNull?.uppercase()
}

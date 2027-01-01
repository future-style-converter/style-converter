package com.styleconverter.runtime.layout.position

// Wave 59 (lane L1) — a box that is lifted to the page keeps what it inherits.
//
// Inheritance goes by the tree, not by the containing block (css-cascade-4
// §7.1). CanvasRootHoist draws a nested box outside its parents, where their
// declarations are not in force: the green bar of
// css-anchor-position/anchor-position-multicol-008 lost `writing-mode:
// vertical-rl` and stood at the wrong edge. So the lifted box brings them along.
// SwiftUI twin: AbsposPageHoist.swift (`below`, `properties`).

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.renderer.ComputedFont
import com.styleconverter.runtime.core.renderer.ContentsUnboxing
import com.styleconverter.runtime.core.renderer.InheritKeyword
import com.styleconverter.runtime.core.renderer.LengthText
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.typography.UAElementFontRule
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * What holds round a box that may be lifted.
 * @param inherited the inheritable declarations in force.
 * @param font Wave 63: the computed font size above. The tree gives `font-size: .8em` its pixels only while it is drawn
 *   (ComputedLengths), and the page would count them from its own size.
 */
internal data class HoistedInheritance(val inherited: List<IRProperty> = emptyList(), val font: ComputedFont = ComputedFont.ROOT) {

    /** What the children of [node] see. */
    fun below(node: IRComponent): HoistedInheritance =
        HoistedInheritance(ContentsUnboxing.inheritableSubset(inForce(node, inherited)), fontOf(node))

    /**
     * [node] with the inherited declarations under its own; the same instance when
     * there are none. `direction` stays behind: the page places by physical insets,
     * and a mirrored mount would count them from the other side.
     */
    fun carrying(node: IRComponent): IRComponent {
        val brought = inherited.filter { it.type != "Direction" }
        return if (brought.isEmpty()) node else node.copy(properties = inForce(node, brought, isLifted = true))
    }

    private fun fontOf(box: IRComponent) = font.of(box, LengthText.Bases(font.px))

    /**
     * What holds on [box] (css-cascade-4 §7.1): its own declarations and the inherited ones; its font size in pixels
     * (css-fonts-4 §2.5); the weight and the slant that the browser's sheet gives its tag.
     * @param isLifted the renderer still puts the sheet's style on the box itself, but not over a declaration, and what the
     *   box inherits looks like one now.
     */
    private fun inForce(box: IRComponent, inherited: List<IRProperty>, isLifted: Boolean = false): List<IRProperty> {
        val own = box.properties
        var out = ComponentRenderer.mergeInherited(own, inherited)
        fun isNeeded(type: String) = !isLifted || inherited.any { it.type == type }
        fun put(entry: IRProperty) { out = out.filter { it.type != entry.type } + entry }
        val sheet = UAElementFontRule.apply(box._tag, own, out)
        for (type in listOf("FontWeight", "FontStyle")) if (isNeeded(type))
            sheet.lastOrNull { it.type == type }?.takeIf { it != out.lastOrNull { o -> o.type == type } }?.let(::put)
        val size = fontOf(box)
        val px = size.px
        val declared = own.lastOrNull { it.type == "FontSize" && !InheritKeyword.takes(it) }
        val isKnown = if (declared == null) px == font.px else (declared.data as? JsonObject)?.containsKey("px") == true
        if (!isNeeded("FontSize") || px == null || isKnown) return out
        val length = mapOf("px" to JsonPrimitive(px))
        put(IRProperty("FontSize", JsonObject(if (size.isAbsolute) length + ("original" to JsonObject(length + ("type" to JsonPrimitive("length")))) else length)))
        return out
    }

    companion object {
        /** `display: none` whatever holds: no media block and no state says another one. */
        fun isGone(box: IRComponent): Boolean =
            ValueExtractors.extractKeyword(box.properties.lastOrNull { it.type == "Display" }?.data)?.uppercase() == "NONE" &&
                (box.media.map { it.properties } + box.selectors.map { it.properties }).none { rule -> rule.any { it.type == "Display" } }
    }
}

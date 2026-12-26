package com.styleconverter.runtime.layout

// Wave 58 (lane L8, U3) — a float that hangs below its page-level parent narrows
// the flow-root of the NEXT page-level box. Twin of SwiftUI StyleEngine/layout/
// RootFloatOverhang.swift.
//
// CSS 2.1 §10.6.3: a float does not count for its parent's auto height, so it can
// reach below the parent. §9.5: the border box of a box that establishes a block
// formatting context must not overlap the margin box of a float of the same
// context, so such a box in the next page-level box stands beside the float.
// css-display/display-flow-root-001: a 40px float in a box of 18px content, a 1px
// border and a 20px bottom margin hangs 1px into the next box, whose grey
// flow-root therefore starts 21px to the right.
//
// The canvas stacks page-level boxes and hands no measured height from one to the
// next, so the overhang is PROVED from the wire or the page is left alone: the
// parent's only in-flow child is a flow-root of one unbreakable line whose
// `line-height` is a number (line box = number x font-size, §10.8.1). In memory
// the next flow-root gets the float's right edge as its left margin: with an auto
// width that is the same rectangle as the narrowed border box.
// NOT modelled: a float that reaches past the next box, right floats, a flow-root
// too wide to fit beside the float (it would move below it, §9.5).

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put

object RootFloatOverhang {

    /** [roots] with every proved overhang applied, or [roots] itself when none is proved. */
    fun rewrite(roots: List<IRComponent>): List<IRComponent> {
        var out: MutableList<IRComponent>? = null
        for (i in 0 until roots.size - 1) {
            val reach = reach(roots[i]) ?: continue                 // (px below the parent's margin edge, left inset)
            val next = narrowed(roots[i + 1], reach.first, reach.second) ?: continue
            if (out == null) out = roots.toMutableList()
            out[i + 1] = next
        }
        return out ?: roots
    }

    /**
     * How far the float of [a] hangs below [a]'s bottom margin edge (> 0), and the float's
     * right edge measured from [a]'s left border edge; null when either is not provable.
     */
    internal fun reach(a: IRComponent): Pair<Double, Double>? {
        if (!pageLevel(a) || !a._text.isNullOrEmpty() || !a.properties.all { it.type in PARENT_WIRES }) return null
        val kids = a.children ?: return null
        if (kids.size != 2) return null
        val float = kids[0]; val line = kids[1]
        // The float: childless, px-sized, no margins (whitelist), left.
        if (!leaf(float) || !float._text.isNullOrEmpty() || keyword(float, "Float") != "LEFT") return null
        if (!float.properties.all { it.type in FLOAT_WIRES }) return null
        val floatW = sizePx(float, "Width") ?: return null
        val floatH = sizePx(float, "Height") ?: return null
        // The only in-flow child: a flow-root of ONE line (it stands beside the float, wave 56).
        if (!leaf(line) || keyword(line, "Display") !in FLOW_ROOTS) return null
        if (!FloatAvoidInlineTail.unbreakable(line._text) || !line.properties.all { it.type in LINE_WIRES }) return null
        val font = px(a, "FontSize") ?: return null
        val number = number(a, "LineHeight") ?: return null       // a NUMBER: the line box is number x font-size
        // Every band must be a px value: an em, percentage or keyword band proves nothing (null).
        val top = band(line, "BorderTopWidth") ?: return null
        val bottom = band(line, "BorderBottomWidth") ?: return null
        val ownBottom = band(a, "BorderBottomWidth") ?: return null
        val margin = band(a, "MarginBottom") ?: return null
        val ownLeft = band(a, "BorderLeftWidth") ?: return null
        val below = floatH - (top + font * number + bottom) - ownBottom - margin
        if (!(below > 0.0) || !(margin >= 0.0)) return null
        return below to ownLeft + floatW
    }

    /** [b] with its flow-root moved right by [inset], when that box provably is at least [below] tall. */
    internal fun narrowed(b: IRComponent, below: Double, inset: Double): IRComponent? {
        if (!pageLevel(b) || !b._text.isNullOrEmpty() || !b.properties.all { it.type in INHERITED }) return null
        val root = b.children?.singleOrNull() ?: return null
        if (!quiet(root) || !root._text.isNullOrEmpty() || keyword(root, "Display") !in FLOW_ROOTS) return null
        if (!root.properties.all { it.type in ROOT_WIRES }) return null
        // The float must end inside this box: an in-flow text child keeps its two margins apart (§8.3.1).
        val text = root.children?.singleOrNull() ?: return null
        if (!leaf(text) || text._text.isNullOrEmpty() || !text.properties.all { it.type in TEXT_WIRES }) return null
        val above = band(text, "MarginTop") ?: return null           // px only, as in reach()
        val under = band(text, "MarginBottom") ?: return null
        if (!(above >= 0.0) || !(under >= 0.0) || !(above + under >= below)) return null
        val margin = IRProperty("MarginLeft", buildJsonObject { put("px", inset) })
        return b.copy(children = listOf(root.copy(properties = root.properties + margin)))
    }

    private fun pageLevel(c: IRComponent): Boolean = c.role != "body-root" && c.slot?.parent == null && quiet(c)

    /** No runs, generated content or live state. */
    private fun quiet(c: IRComponent): Boolean =
        c.runs.isNullOrEmpty() && c.pseudos == null && c.selectors.isEmpty() && c.media.isEmpty()

    private fun leaf(c: IRComponent): Boolean = quiet(c) && c.children.isNullOrEmpty()

    private fun keyword(c: IRComponent, type: String): String? =
        c.properties.lastOrNull { it.type == type }?.data?.let { ValueExtractors.extractKeyword(it)?.uppercase()?.replace('-', '_') }

    private fun field(c: IRComponent, type: String, key: String): Double? =
        ((c.properties.lastOrNull { it.type == type }?.data as? JsonObject)?.get(key) as? JsonPrimitive)?.doubleOrNull

    private fun px(c: IRComponent, type: String): Double? = field(c, type, "px")
    private fun number(c: IRComponent, type: String): Double? = field(c, type, "multiplier")

    /** `{"type":"length","px":n}` only: a percentage or keyword size is not provable here. */
    private fun sizePx(c: IRComponent, type: String): Double? {
        val data: JsonElement? = c.properties.lastOrNull { it.type == type }?.data
        if (((data as? JsonObject)?.get("type") as? JsonPrimitive)?.content != "length") return null
        return px(c, type)
    }

    /** A margin or border width in px; absent is 0; null for a value without px (em, percentage, keyword). */
    private fun band(c: IRComponent, type: String): Double? =
        if (c.properties.none { it.type == type }) 0.0 else px(c, type)?.takeIf { it.isFinite() }

    private val FLOW_ROOTS = setOf("FLOW_ROOT", "FLOW_ROOT_LIST_ITEM")
    /** Inherited wires: they give a box no size of its own. */
    private val INHERITED = setOf("Color", "FontSize", "FontFamily", "LineHeight")
    private val BORDERS = listOf("Top", "Right", "Bottom", "Left").flatMap { listOf("Border${it}Width", "Border${it}Style", "Border${it}Color") }.toSet()
    private val PARENT_WIRES = INHERITED + BORDERS + "MarginBottom"
    private val FLOAT_WIRES = setOf("Float", "Width", "Height", "BackgroundColor")
    private val LINE_WIRES = BORDERS + setOf("Display", "BackgroundColor", "Color")
    private val ROOT_WIRES = setOf("Display", "BackgroundColor")
    private val TEXT_WIRES = setOf("MarginTop", "MarginRight", "MarginBottom", "MarginLeft", "Color")
}

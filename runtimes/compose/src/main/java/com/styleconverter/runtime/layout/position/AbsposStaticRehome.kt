package com.styleconverter.runtime.layout.position

// Wave 58 (lane L30, U3) — an absolute box inside a flex box that is NOT its
// containing block.
//
// The renderer mounts such a box from its flex parent. Two things go wrong
// then: an inset counts from the flex parent instead of the positioned
// ancestor (css-position-3 §3.1), and the box cannot be painted above an
// absolute box of that ancestor that comes earlier in the page (CSS 2.1
// Appendix E step 8 paints all positioned boxes in document order). In
// css-position/position-absolute-center-001…004 red showed for both reasons.
//
// The way out, where every number is known without layout: compute the static
// position of the box (css-flexbox-1 §4.1: as if it were the only item) and
// make it a direct child of the positioned box, with px insets. The rest of
// the renderer then handles an ordinary absolute box.
//
// Only a horizontal left-to-right tree, px sizes, and a flex parent that
// declares nothing but size, margin, flex and a background are read; every
// other shape is refused and stays as it was. Corpus carriers: those four and
// css-flexbox/abspos/position-absolute-010, where the picture does not change.
// Twin: StyleEngine/layout/position/AbsposStaticRehome.swift, same rules.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.extractLength
import com.styleconverter.runtime.layout.position.AbsposRatioShrinkToFit.isAuto
import com.styleconverter.runtime.layout.position.AbsposRatioShrinkToFit.keyword
import com.styleconverter.runtime.layout.position.AbsposRatioShrinkToFit.last
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put

object AbsposStaticRehome {

    /** One axis of a box: where it starts in the positioned box, and how long it is. */
    data class Span(val start: Double, val size: Double)

    /** [root] with every box this file can answer moved to its positioned ancestor. */
    fun applied(root: IRComponent): IRComponent = walk(root, plainFlow = true, isItem = false)

    /** [plainFlow]: no box above declares another writing mode or right-to-left text. */
    private fun walk(c: IRComponent, plainFlow: Boolean, isItem: Boolean): IRComponent {
        val plain = plainFlow && keyword(c.properties, "WritingMode") in setOf(null, "HORIZONTAL_TB") &&
            keyword(c.properties, "Direction") in setOf(null, "LTR")
        val children = c.children ?: return c
        val display = keyword(c.properties, "Display")
        val kidsAreItems = if (display == "CONTENTS") isItem else display in setOf("FLEX", "INLINE_FLEX")
        val walked = children.map { walk(it, plain, kidsAreItems) }
        val host = if (walked.indices.all { walked[it] === children[it] }) c else c.copy(children = walked)
        if (!plain || keyword(c.properties, "Position") !in setOf("RELATIVE", "ABSOLUTE", "FIXED")) return host
        if (isItem && keyword(c.properties, "Position") == "RELATIVE") return host
        return moved(host)
    }

    /** The positioned box [host] with the absolute boxes of its flex children beside them. */
    private fun moved(host: IRComponent): IRComponent {
        val children = host.children.orEmpty()
        val out = children.flatMap { flex ->
            val spans = flexSpans(host, flex) ?: return@flatMap listOf(flex)
            val (gone, kept) = flex.children.orEmpty().map { it to rehomed(it, flex, host, spans) }
                .partition { it.second != null }
            if (gone.isEmpty()) listOf(flex)
            else listOf(flex.copy(children = kept.map { it.first }.ifEmpty { null })) + gone.map { it.second!! }
        }
        if (out.size == children.size) return host
        return if (keyword(host.properties, "Display") == "FLEX") pinned(host, out) else host.copy(children = out)
    }

    /**
     * The flex box [host] as a plain block with every item where the line puts it.
     * The line is solved here already, and a block mounts absolute boxes alike on
     * both runtimes; a flex line gives them a slot. The items come first: they
     * were not positioned, so every absolute box is painted above them.
     */
    private fun pinned(host: IRComponent, out: List<IRComponent>): IRComponent {
        val flow = host.children.orEmpty()
        if (flow.any(::isAbsolute)) return host
        val items = flow.map { item ->
            val (x, y) = flexItemSpans(host, flow, item) ?: return host
            val now = out.first { it.id == item.id }
            if (!now.children.isNullOrEmpty()) return host      // it lays something out itself
            fun px(type: String, v: Double) = IRProperty(type, buildJsonObject { put("type", "length"); put("px", v) })
            now.copy(properties = now.properties.filterNot { it.type in PLACING } + listOf(
                IRProperty("Position", JsonPrimitive("ABSOLUTE")),
                px("Left", x.start), px("Top", y.start), px("Width", x.size), px("Height", y.size)))
        }
        return host.copy(
            properties = host.properties.filterNot { it.type in setOf("Display", "FlexDirection") } +
                IRProperty("Display", JsonPrimitive("BLOCK")),
            children = items + out.filter(::isAbsolute))
    }

    /** The flex child's two axes inside [host], or null when they need layout. */
    private fun flexSpans(host: IRComponent, flex: IRComponent): Pair<Span, Span>? {
        val p = flex.properties
        if (keyword(p, "Display") != "FLEX" || !flex._text.isNullOrBlank()) return null
        if (flex.children.orEmpty().none { isAbsolute(it) }) return null
        if (p.any { it.type !in READ && it.type !in ComponentRenderer.INHERITED_PROPERTY_TYPES }) return null
        if (keyword(p, "Position") !in setOf(null, "STATIC")) return null
        // The numbers are baked before media and selector buckets are folded in,
        // and a generated box is an item the line below does not count.
        if (!fixed(host) || host.runs != null || host.children.orEmpty().any { !fixed(it) }) return null
        // A minimum or maximum, or a logical size, can make the used size another one.
        if (host.properties.any { it.type in SIZE_LIMITS }) return null
        if (!host._text.isNullOrBlank() || host.properties.any { it.type.startsWith("Padding") }) return null
        val flow = host.children.orEmpty().filterNot(::isAbsolute)
        return when (keyword(host.properties, "Display")) {
            // The first in-flow child of a block starts in its corner.
            null, "BLOCK", "FLOW_ROOT" -> {
                if (flow.firstOrNull() !== flex || p.any { it.type.startsWith("Margin") }) return null
                Span(0.0, px(p, "Width") ?: return null) to Span(0.0, px(p, "Height") ?: return null)
            }
            "FLEX" -> flexItemSpans(host, flow, flex)
            else -> null
        }
    }

    /** css-flexbox-1 §9.7 for px items on one line, all growing or none. */
    private fun flexItemSpans(host: IRComponent, flow: List<IRComponent>, target: IRComponent): Pair<Span, Span>? {
        val h = host.properties
        if (h.any { it.type in UNREAD_CONTAINER } || h.any { it.type.startsWith("Border") }) return null
        val row = when (keyword(h, "FlexDirection")) { null, "ROW" -> true; "COLUMN" -> false; else -> return null }
        val mainType = if (row) "Width" else "Height"
        val crossType = if (row) "Height" else "Width"
        val sides = if (row) listOf("Left", "Right", "Top", "Bottom") else listOf("Top", "Bottom", "Left", "Right")
        val main = px(h, mainType) ?: return null
        val cross = px(h, crossType) ?: return null
        class Item(val base: Double, val grow: Double, val before: Double, val after: Double)
        val items = flow.map { c ->
            val q = c.properties
            if (q.any { it.type !in READ && it.type !in ComponentRenderer.INHERITED_PROPERTY_TYPES }) return null
            // An empty box is 0 long before it grows; any content needs layout.
            val base = if (!isAuto(q, mainType)) px(q, mainType) ?: return null
                else if (c._text.isNullOrBlank() && c.children.orEmpty().all(::isAbsolute)) 0.0 else return null
            Item(base, grow(q) ?: return null, margin(q, sides[0]) ?: return null, margin(q, sides[1]) ?: return null)
        }
        val free = main - items.sumOf { it.base + it.before + it.after }
        val factor = items.sumOf { it.grow }
        if (free < 0 || (factor > 0 && factor < 1)) return null
        var at = 0.0
        for ((c, item) in flow.zip(items)) {
            val size = item.base + if (factor > 0) free * item.grow / factor else 0.0
            if (c === target) {
                val lead = margin(c.properties, sides[2]) ?: return null
                val trail = margin(c.properties, sides[3]) ?: return null
                val across = if (isAuto(c.properties, crossType)) cross - lead - trail
                    else px(c.properties, crossType) ?: return null
                val m = Span(at + item.before, size)
                val x = Span(lead, across)
                return if (row) m to x else x to m
            }
            at += item.before + size + item.after
        }
        return null
    }

    /** [box] as a child of [host] with px insets, or null when it stays where it is. */
    private fun rehomed(box: IRComponent, flex: IRComponent, host: IRComponent, spans: Pair<Span, Span>): IRComponent? {
        if (keyword(box.properties, "Position") != "ABSOLUTE" || !fixed(box)) return null
        val p = box.properties
        if (p.any { it.type in UNREAD_BOX || it.type.startsWith("Padding") || it.type.startsWith("Border") }) return null
        val column = keyword(flex.properties, "FlexDirection") == "COLUMN"
        if (keyword(flex.properties, "FlexDirection") !in setOf(null, "ROW", "COLUMN")) return null
        val justify = fraction(keyword(flex.properties, "JustifyContent")) ?: return null
        val align = fraction(keyword(flex.properties, "AlignItems")) ?: return null
        val added = mutableListOf<IRProperty>()
        for (horizontal in listOf(true, false)) {
            val (startType, endType) = if (horizontal) "Left" to "Right" else "Top" to "Bottom"
            // A declared inset already counts from the positioned box.
            if (!isAuto(p, startType) || !isAuto(p, endType)) continue
            val sizeType = if (horizontal) "Width" else "Height"
            val f = if (horizontal != column) justify else align
            val span = if (horizontal) spans.first else spans.second
            val anchor = span.start + span.size * f
            val margins = (margin(p, startType) ?: return null) + (margin(p, endType) ?: return null)
            val size = if (!isAuto(p, sizeType)) px(p, sizeType) ?: return null
            else {
                // Shrink to fit in the room around the static position (css-position-3 §3.5.1).
                if (margins != 0.0) return null
                if (host.properties.any { it.type.startsWith("Border") }) return null
                val room = px(host.properties, sizeType) ?: return null
                val used = shrinkToFit(box, horizontal, available(anchor, f, room)) ?: return null
                added += IRProperty(sizeType, buildJsonObject { put("type", "length"); put("px", used) })
                used
            }
            added += IRProperty(startType, buildJsonObject { put("px", anchor - (size + margins) * f) })
        }
        if (added.isEmpty()) return null
        // Inheritance still runs through the flex box (css-cascade-4 §7.1).
        val inherited = flex.properties.filter { it.type in ComponentRenderer.INHERITED_PROPERTY_TYPES }
        val types = added.map { it.type }.toSet()
        return box.copy(properties =
            ComponentRenderer.mergeInherited(p.filterNot { it.type in types } + added, inherited))
    }

    /** The room on both sides of a centred box, or on the open side of the others. */
    fun available(anchor: Double, fraction: Double, room: Double): Double = when (fraction) {
        0.0 -> room - anchor
        1.0 -> anchor
        else -> 2 * minOf(anchor, room - anchor)
    }

    /** One line of inline-blocks: known when the room is no larger than their sum. */
    private fun shrinkToFit(box: IRComponent, horizontal: Boolean, room: Double): Double? {
        val vertical = keyword(box.properties, "WritingMode") !in setOf(null, "HORIZONTAL_TB")
        if (horizontal == vertical || !box._text.isNullOrBlank()) return null    // the block axis needs layout
        val sizes = box.children.orEmpty().map { atom ->
            if (keyword(atom.properties, "Display") != "INLINE_BLOCK" || !atom._text.isNullOrBlank() || !fixed(atom) ||
                atom.properties.any { it.type !in ATOM }) return null
            px(atom.properties, "InlineSize") ?: px(atom.properties, if (vertical) "Height" else "Width") ?: return null
        }
        // The spaces between the atoms only add to the longest line.
        if (sizes.isEmpty() || sizes.sum() < room) return null
        return maxOf(sizes.max(), room)
    }

    // ── readers ──────────────────────────────────────────────────────────

    /** The static position as a part of the free room; null for a keyword not read here. */
    private fun fraction(keyword: String?): Double? = when (keyword) {
        null, "NORMAL", "STRETCH", "FLEX_START", "START" -> 0.0
        "CENTER" -> 0.5
        "FLEX_END", "END" -> 1.0
        else -> null
    }

    /**
     * Nothing conditional or generated: a `media` or `selectors` bucket changes
     * the properties after this rewrite, and a pseudo-element or a marker is a
     * box the solver does not see. The same refusal as MulticolBoxTree.plain.
     */
    private fun fixed(c: IRComponent) =
        c.selectors.isEmpty() && c.media.isEmpty() && c.pseudos == null && c.markerText == null

    private fun isAbsolute(c: IRComponent) = keyword(c.properties, "Position") in setOf("ABSOLUTE", "FIXED")

    private fun px(p: List<IRProperty>, type: String): Double? =
        (last(p, type)?.let { extractLength(it) } as? LengthValue.Exact)?.px

    /** The px margin of a side, 0 when undeclared, null when it is no px value. */
    private fun margin(p: List<IRProperty>, side: String): Double? =
        if (last(p, "Margin$side") == null) 0.0 else px(p, "Margin$side")

    private fun grow(p: List<IRProperty>): Double? {
        val data = last(p, "FlexGrow") ?: return 0.0
        return runCatching { data.jsonObject["normalizedValue"]?.jsonPrimitive?.doubleOrNull }.getOrNull()
    }

    /** What a flex item may declare besides inherited properties. */
    private val READ = setOf("Display", "Position", "Width", "Height", "BoxSizing", "BackgroundColor",
        "MarginTop", "MarginRight", "MarginBottom", "MarginLeft",
        "FlexGrow", "FlexDirection", "JustifyContent", "AlignItems")
    private val PLACING = setOf("Position", "Width", "Height", "FlexGrow",
        "MarginTop", "MarginRight", "MarginBottom", "MarginLeft")
    private val UNREAD_CONTAINER = setOf("FlexWrap", "JustifyContent", "AlignItems", "AlignContent", "RowGap", "ColumnGap")
    private val UNREAD_BOX = setOf("AlignSelf", "JustifySelf", "InlineSize", "BlockSize", "AspectRatio",
        "InsetBlockStart", "InsetBlockEnd", "InsetInlineStart", "InsetInlineEnd", "MinWidth", "MaxWidth", "MinHeight", "MaxHeight")
    private val SIZE_LIMITS = setOf("MinWidth", "MaxWidth", "MinHeight", "MaxHeight",
        "MinInlineSize", "MaxInlineSize", "MinBlockSize", "MaxBlockSize", "InlineSize", "BlockSize")
    private val ATOM = setOf("Display", "InlineSize", "BlockSize", "Width", "Height", "BackgroundColor")
}

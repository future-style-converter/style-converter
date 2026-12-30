package com.styleconverter.runtime.core.renderer

// ── Wave 61 — `block-size: inherit` ──────────────────────────────────────
//
// Sizes, margins, paddings and insets are not inherited, but `inherit` takes the parent's computed value all the same
// (css-cascade-4 §7.2). No reader of a length knows the parent, so here the parent's value takes the place of the word,
// once, on the composed tree. em, rem and calc() of the parent have their pixels by now (ComputedLengths); a percentage
// is inherited as a percentage.
//
// `block-size: inherit` reads the parent's `height` as well as its `block-size`: they are one property (css-logical-1 §4).
// A parent without a declaration has the initial value, and so has `initial` and `unset` (§7.1, §7.3): no size, a margin
// of 0. LIMIT: what the browser's sheet gives the parent (`ul { padding-left: 40px }`) is not seen here. The sides of a
// vertical flow are taken by name only.
//
// Twin: Renderer/InheritedSizes.swift on SwiftUI.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object InheritedSizes {

    private val SIZES = listOf("", "Min", "Max").flatMap { listOf("${it}Width", "${it}Height", "${it}InlineSize", "${it}BlockSize") }.toSet()
    private val EDGES = listOf("Margin", "Padding").flatMap { p -> SIDES.map { p + it } }.toSet()
    private val INSETS = setOf("Top", "Right", "Bottom", "Left", "InsetInlineStart", "InsetInlineEnd", "InsetBlockStart", "InsetBlockEnd")
    private val RADII = listOf("TopLeft", "TopRight", "BottomRight", "BottomLeft", "StartStart", "StartEnd", "EndStart", "EndEnd").map { "Border${it}Radius" }.toSet()
    private val BORDERS = SIDES.map { "Border${it}Width" }.toSet()
    private val TAKEN = SIZES + EDGES + INSETS + RADII + BORDERS + setOf("FlexBasis", "RowGap", "ColumnGap", "ColumnWidth", "OutlineWidth", "OutlineOffset", "BoxSizing")
    private val WORDS = setOf("inherit", "initial", "unset", "revert", "revert-layer")
    private val ZERO = JsonObject(mapOf("px" to JsonPrimitive(0.0)))

    /** The way lines run: which physical side a logical one is. */
    private data class Flow(val vertical: Boolean = false, val rtl: Boolean = false) {
        fun of(own: List<IRProperty>) = Flow(
            word(own, "WritingMode")?.let { it != "HORIZONTAL_TB" } ?: vertical, word(own, "Direction")?.let { it == "RTL" } ?: rtl)

        /** [type] under its physical name. */
        fun physical(type: String): String {
            val inline = if (vertical) "Height" else "Width"
            val block = if (vertical) "Width" else "Height"
            return when {
                type in SIZES -> type.replace("InlineSize", inline).replace("BlockSize", block)
                vertical || (type !in EDGES && type !in INSETS && type !in BORDERS) -> type
                else -> type.removePrefix("Inset").replace("BlockStart", "Top").replace("BlockEnd", "Bottom")
                    .replace("InlineStart", if (rtl) "Right" else "Left").replace("InlineEnd", if (rtl) "Left" else "Right")
            }
        }
    }

    fun applied(root: IRComponent): IRComponent = walk(root, emptyList(), Flow())

    private fun walk(box: IRComponent, parent: List<IRProperty>, around: Flow): IRComponent {
        val own = if (box.properties.any { asked(it) != null }) box.properties.mapNotNull { taken(it, parent, around) } else box.properties
        val flow = around.of(own)
        val kids = box.children?.map { walk(it, own, flow) }
        // Most boxes say no such word: hand the same object on.
        val sameKids = kids == null || kids.indices.all { kids[it] === box.children!![it] }
        return if (own === box.properties && sameKids) box else box.copy(properties = own, children = if (sameKids) box.children else kids)
    }

    /** [p] with the parent's value in the place of the word; null where the initial value is no declaration at all. */
    private fun taken(p: IRProperty, parent: List<IRProperty>, flow: Flow): IRProperty? {
        val (type, word) = asked(p) ?: return p
        // The browser's own sheet decides: the box is as if nothing were written (§7.3.4).
        if (word.startsWith("revert")) return null
        val source = if (word == "inherit") parent.lastOrNull { flow.physical(it.type) == flow.physical(type) } else null
        return when {
            // A border without a style has no width (css-backgrounds-3 §4.3).
            type in BORDERS && word == "inherit" -> IRProperty(type, source?.data?.takeIf { hasLine(parent, type) } ?: ZERO)
            // The converter wrote the pixels of `medium`.
            type in BORDERS -> p
            // The data of a width and of an inline size have forms of their own: the name goes with the data.
            source != null -> IRProperty(if (type in SIZES) source.type else type, source.data)
            // Written down, because the browser's sheet may give the tag a margin.
            type in EDGES -> IRProperty(type, ZERO)
            else -> null
        }
    }

    private fun hasLine(parent: List<IRProperty>, width: String): Boolean =
        word(parent, width.removeSuffix("Width") + "Style").let { it != null && it != "NONE" && it != "HIDDEN" }

    /** The property and the CSS-wide word it holds; null for every other value. */
    private fun asked(p: IRProperty): Pair<String, String>? {
        val data = p.data as? JsonObject
        val named = if (p.type != "Generic") p.type
            else text(data?.get("propertyName"))?.split('-')?.joinToString("") { it.replaceFirstChar(Char::uppercase) }
        if (named == null || named !in TAKEN) return null
        val word = if (p.type == "Generic") text(data?.get("rawValue")) else text(p.data ?: return null) ?: text(data?.get("expr")) ?: text(data?.get("original"))
        return word?.trim()?.lowercase()?.takeIf { it in WORDS }?.let { named to it }
    }

    private fun text(e: JsonElement?): String? = (e as? JsonPrimitive)?.contentOrNull
    private fun word(own: List<IRProperty>, type: String): String? =
        ValueExtractors.extractKeyword(own.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')
}

private val SIDES = listOf("Top", "Right", "Bottom", "Left", "BlockStart", "BlockEnd", "InlineStart", "InlineEnd")

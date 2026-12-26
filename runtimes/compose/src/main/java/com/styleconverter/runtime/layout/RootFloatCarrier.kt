package com.styleconverter.runtime.layout

// Wave 58 (lane L8, U2) — RootFloatForest's shape E: page-level boxes that only
// CARRY a float join the body's float line. Twin of SwiftUI StyleEngine/layout/
// RootFloatCarrier.swift.
//
// CSS 2.1 §10.6.3: a block's auto height counts in-flow children only, so a
// block whose single child floats has height 0. §9.5.1: floats of one block
// formatting context share lines whatever their parents are. css-counter-styles/
// counter-style-at-rule/name-case-sensitivity is that page: twelve `<ol>`, each
// holding one `float: left` `<li>`, and two floated `<div>` — two lines in
// Chrome, fourteen rows natively, because the canvas stacks page-level boxes.
//
// A carrier with ONE float and no box of its own is, for layout and paint, the
// same as that float: so in memory the carrier itself floats left (it keeps its
// child, hence the inherited styles and the list it belongs to) and
// RootFloatForest puts the run in its float row.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

object RootFloatCarrier {

    /** Is [c] an in-flow block without a box of its own whose only child is a left float? */
    fun carries(c: IRComponent): Boolean {
        if (c.role == "body-root" || c.slot?.parent != null) return false
        if (!quiet(c) || !c._text.isNullOrEmpty()) return false
        if (c._tag != null && c._tag.lowercase() !in TAGS) return false
        if (!c.properties.all(::inert)) return false
        val kid = c.children?.singleOrNull() ?: return false
        // The child: a left float in flow (§9.7) whose size does not ask for the carrier's width.
        if (!quiet(kid) || keyword(kid, "Float") != "LEFT" || keyword(kid, "Position") !in STATIC) return false
        if (keyword(kid, "Display") == "NONE" || keyword(kid, "Clear").let { it != null && it != "NONE" }) return false
        return kid.properties.none { it.type in SIZES && percent(it.data) } &&
            axisIsPlain(kid)
    }

    /**
     * A float is placed by its CONTAINING BLOCK's writing mode (css-writing-modes-4 §7.5), so its own Direction does not
     * matter here. A vertical WritingMode makes an auto size a question of line length: both sizes must be known, the
     * rule RootFloatForest.hasOwnSize has.
     */
    private fun axisIsPlain(kid: IRComponent): Boolean =
        (keyword(kid, "WritingMode") ?: "HORIZONTAL_TB") == "HORIZONTAL_TB" ||
            (length(kid, "InlineSize") && length(kid, "BlockSize")) || (length(kid, "Width") && length(kid, "Height"))

    private fun length(c: IRComponent, type: String): Boolean =
        ((c.properties.lastOrNull { it.type == type }?.data as? JsonObject)?.get("px") as? JsonPrimitive)?.doubleOrNull != null

    /**
     * One past the last root of the run of carriers and [isFloat] roots that starts at [from];
     * null when the run is shorter than two or holds no carrier (the older shapes then decide).
     */
    fun runEnd(roots: List<IRComponent>, from: Int, isFloat: (IRComponent) -> Boolean): Int? {
        var end = from; var carriers = 0
        while (end < roots.size) {
            if (carries(roots[end])) carriers++ else if (!isFloat(roots[end])) break
            end++
        }
        return if (end - from >= 2 && carriers > 0) end else null
    }

    /** The row member standing for [c]: a carrier floats left in memory, a float is itself. */
    fun member(c: IRComponent): IRComponent =
        if (carries(c)) c.copy(properties = c.properties + IRProperty("Float", JsonPrimitive("LEFT"))) else c

    /** No runs, generated content or live state. */
    private fun quiet(c: IRComponent): Boolean =
        c.runs.isNullOrEmpty() && c.pseudos == null && c.selectors.isEmpty() && c.media.isEmpty()

    /** A wire that gives the carrier no box: inherited text and list style, 0 bands, initial placement. */
    private fun inert(p: IRProperty): Boolean = when {
        p.type in INHERITED -> true
        p.type == "BackgroundColor" -> transparent(p.data)                  // nothing to paint at height 0 anyway
        p.type.startsWith("Border") && !p.type.endsWith("Width") -> true     // style / colour of a 0 border
        BANDS.any { p.type.startsWith(it) } -> ((p.data as? JsonObject)?.get("px") as? JsonPrimitive)?.doubleOrNull == 0.0
        else -> INITIAL[p.type]?.let { keywordOf(p.data) in it } ?: false
    }

    /** `{"srgb":{…,"a":0}}`: the initial, fully transparent background. */
    private fun transparent(data: JsonElement): Boolean =
        (((data as? JsonObject)?.get("srgb") as? JsonObject)?.get("a") as? JsonPrimitive)?.doubleOrNull == 0.0

    private fun percent(data: JsonElement): Boolean =
        ((data as? JsonObject)?.get("type") as? JsonPrimitive)?.contentOrNull == "percentage"

    private fun keyword(c: IRComponent, type: String): String? =
        c.properties.lastOrNull { it.type == type }?.data?.let(::keywordOf)

    private fun keywordOf(data: JsonElement): String? =
        ValueExtractors.extractKeyword(data)?.uppercase()?.replace('-', '_')

    /** Block containers without replaced content or table parts. */
    private val TAGS = setOf("div", "ol", "ul", "p", "section", "article")
    private val STATIC = setOf(null, "STATIC", "RELATIVE")
    private val BANDS = listOf("Margin", "Padding", "Border")
    /** Inherited wires: they style the float inside and give the carrier nothing to paint. */
    private val INHERITED = setOf("Color", "FontSize", "FontFamily", "FontWeight", "FontStyle", "LineHeight",
        "ListStylePosition", "ListStyleType")
    /** Wires allowed only with a value that keeps the carrier a plain in-flow block. */
    private val INITIAL = mapOf(
        "Display" to setOf("BLOCK"), "Position" to setOf("STATIC"), "Float" to setOf("NONE"),
        "BoxSizing" to setOf("CONTENT_BOX", "BORDER_BOX"), "OverflowX" to setOf("VISIBLE"), "OverflowY" to setOf("VISIBLE"),
    )
    private val SIZES = setOf("Width", "MinWidth", "MaxWidth", "InlineSize", "MinInlineSize", "MaxInlineSize")
}

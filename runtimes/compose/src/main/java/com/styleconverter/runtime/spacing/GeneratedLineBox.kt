package com.styleconverter.runtime.spacing

// Wave 57, lane L9 (U5) - content that gives a box a line without being on the
// wire as its text or children: a list item's marker and ::before / ::after
// text. A line box between two margins keeps them apart (CSS 2.1 8.3.1), so
// NestedHoistChain has to see it: a list of items that hold nothing but their
// marker (css-counter-styles/counter-style-at-rule/access-from-shadow-dom)
// looked like an empty box, and its 16px browser margins were thrown away.
//
// Twin: runtimes/swiftui/.../StyleEngine/spacing/GeneratedLineBox.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.lists.ListItemMarkerGate
import com.styleconverter.runtime.lists.ListStyleApplier
import com.styleconverter.runtime.lists.ListStyleExtractor
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object GeneratedLineBox {

    /** Does [c], a child of [parent], hold a line made of a marker or generated text? */
    fun isIn(c: IRComponent, parent: IRComponent?): Boolean =
        paintsMarker(c, parent) || hasInFlowText(c, "before") || hasInFlowText(c, "after")

    /** The renderer's own marker decision: a baked string, else the list's style. */
    private fun paintsMarker(c: IRComponent, parent: IRComponent?): Boolean {
        // The extractor bakes a marker only where the browser generated one.
        if (!c.markerText.isNullOrEmpty()) return true
        val own = c.properties.map { it.type to it.data }
        // Only an `<li>` that is still a list item gets one from its list.
        if (c._tag?.lowercase() != "li" || ListItemMarkerGate.displayTakesMarkerAway(own)) return false
        // Null: the parent is no list container. "" : `list-style-type: none`.
        val config = ListStyleExtractor.resolveMarkerConfig(
            parent?._tag, parent?.properties.orEmpty().map { it.type to it.data }, own
        ) ?: return false
        return ListStyleApplier.getMarker(0, config).isNotEmpty()
    }

    /** A baked pseudo text that is part of the flow (floats and abspos boxes are not). */
    private fun hasInFlowText(c: IRComponent, which: String): Boolean {
        val bucket = c.pseudos?.get(which) as? JsonObject ?: return false
        if ((bucket["_text"] as? JsonPrimitive)?.contentOrNull.isNullOrEmpty()) return false
        // The bucket carries raw CSS declarations, not typed ones.
        val css = bucket["properties"] as? JsonObject ?: return true
        fun value(name: String) = ValueExtractors.extractKeyword(css[name])?.trim()?.lowercase()
        return value("display") != "none" &&
            value("position") !in setOf("absolute", "fixed") &&
            value("float").let { it == null || it == "none" }
    }
}

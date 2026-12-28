package com.styleconverter.runtime.layout.position

// Wave 60, round 9: which boxes are a stacking context (css-position-3, "Painting order"; css-color-4 §3.3 for `opacity`,
// compositing-1 §3.2 for `isolation` and `mix-blend-mode`, css-transforms-1 §3 for transforms). Inside one, a child with a
// negative z-index is painted over the ground of the box and under its words (CSS 2.2 appendix E, step 3).
// Twin: StyleEngine/layout/position/StackingContext.swift.

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.placement.ItemPlacementExtractor
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object StackingContext {

    fun isRoot(properties: List<IRProperty>): Boolean {
        fun last(type: String) = properties.lastOrNull { it.type == type }
        fun word(type: String) = ValueExtractors.extractKeyword(last(type)?.data)?.uppercase()?.replace('-', '_')
        val position = word("Position")
        return position in setOf("FIXED", "STICKY") ||
            position in setOf("RELATIVE", "ABSOLUTE") && ItemPlacementExtractor.zIndex(properties) != null ||
            word("Isolation") == "ISOLATE" ||
            (word("MixBlendMode") ?: "NORMAL") != "NORMAL" ||
            (ValueExtractors.extractFloat(last("Opacity")?.data) ?: 1f) < 1f ||
            listOf("Filter", "BackdropFilter", "ClipPath", "MaskImage").any { type -> last(type)?.let { !isNone(it) } == true } ||
            TransformContainingBlock.establishes(properties)
    }

    /** `none` is written as a word, as `{type: none}` or as an empty list. */
    private fun isNone(p: IRProperty): Boolean = when (val d = p.data) {
        is JsonPrimitive -> d.contentOrNull?.lowercase() == "none"
        is JsonObject -> (d["type"] as? JsonPrimitive)?.contentOrNull?.lowercase() == "none"
        is JsonArray -> d.isEmpty() || d.singleOrNull()?.let { isNone(IRProperty(p.type, it)) } == true
        else -> false
    }
}

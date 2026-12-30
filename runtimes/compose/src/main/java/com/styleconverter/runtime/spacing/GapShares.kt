package com.styleconverter.runtime.spacing

// ── Wave 61 — a gap with a percentage (repair R2) ────────────────────────
//
// `gap: calc(0.5em + 1%)`, `column-gap: max(3ch, 5%)`, `gap: 5%`: the percentage counts from
// the content box of the container (css-align-3 §8), and every reader of a gap takes pixels.
// So the gap becomes pixels here, once, before the first of them. Where the box's own size hangs
// on its content the percentage counts from zero (css-align-3 §8); the pixels beside it stay.
//
// `text-indent: 10%` counts from the same width (css-text-3 §8.1). Where nobody knows it before the
// layout, the containing block's stands for it.
//
// Twin: StyleEngine/spacing/GapShares.swift on SwiftUI.

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.variables.LengthShare
import com.styleconverter.runtime.core.variables.SideShare
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

internal object GapShares {

    private val GAPS = setOf("RowGap", "ColumnGap", "Gap")
    private const val INDENT = "TextIndent"

    fun waits(properties: List<IRProperty>): Boolean = properties.any { (it.type in GAPS || it.type == INDENT) && share(it.data) != null }

    /** [properties] with pixels for their gaps in a content box of [width] x [height] CSS px; null is not known. */
    fun settled(properties: List<IRProperty>, width: Float?, height: Float?, line: Float? = null): List<IRProperty> = properties.map { p ->
        if (p.type == INDENT) return@map share(p.data)?.let { LengthShare.px(it, width ?: line ?: 0f) }?.let { pixels(p, it) } ?: p
        val text = if (p.type in GAPS) share(p.data) else null
        // A gap below zero counts as zero (css-values-4 §10.12).
        val px = text?.let { LengthShare.px(it, (if (p.type == "RowGap") height else width) ?: 0f) }?.coerceAtLeast(0f)
        if (px == null) p else pixels(p, px)
    }

    private fun pixels(p: IRProperty, px: Float) =
        IRProperty(p.type, JsonObject(mapOf("type" to JsonPrimitive("length"), "px" to JsonPrimitive(px.toDouble()))))

    /** `5%` as the converter types it, or math with a percentage. */
    private fun share(data: JsonElement?): String? {
        val obj = data as? JsonObject ?: return null
        if ((obj["type"] as? JsonPrimitive)?.contentOrNull == "percentage")
            return ((obj["value"] ?: obj["percentage"]) as? JsonPrimitive)?.doubleOrNull?.let { "$it%" }
        return SideShare.readable(obj)?.takeIf { '%' in it }
    }
}

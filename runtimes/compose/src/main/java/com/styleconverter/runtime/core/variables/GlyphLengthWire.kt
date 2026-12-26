package com.styleconverter.runtime.core.variables

// Wave 58 (lane L5, U3) — insets, paddings and margins in `ch` and `ex`.
//
// The converter keeps them without pixels, because they need the used font:
//     { "type": "Top", "data": { "original": { "v": 1.0, "u": "CH" } } }
// DynamicValueResolver converts em, rem and viewport units only. So such an
// inset was read as `auto` (the box stayed at its static position,
// css-writing-modes/available-size-005), and a padding became half an em of
// the 16 px default (8 px instead of 13 in available-size-001).
//
// SwiftUI twins: RelativeInsetWire.swift for insets; its paddings and margins
// are resolved with the measured glyph already (StyleBuilder, `usesCh`).

import com.styleconverter.runtime.StyleApplier
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.spacing.ChUnitMetrics
import com.styleconverter.runtime.typography.text.VerticalInlineAxis
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

internal object GlyphLengthWire {

    /** The four physical and four flow-relative insets (css-position-3 §3). */
    private val INSETS = setOf(
        "Top", "Right", "Bottom", "Left",
        "InsetBlockStart", "InsetBlockEnd", "InsetInlineStart", "InsetInlineEnd")

    private val SIDES = setOf(
        "Top", "Right", "Bottom", "Left", "BlockStart", "BlockEnd", "InlineStart", "InlineEnd")

    /** Every declaration this file reads. */
    private val TYPES = INSETS + SIDES.map { "Padding$it" } + SIDES.map { "Margin$it" }

    /**
     * [child] with pixels on its `ch`/`ex` insets, for the slot of an absolute
     * box, which reads the declarations before the child resolves them. The
     * same instance when it has none.
     */
    fun withReadableInsets(child: IRComponent, inherited: List<IRProperty>): IRComponent {
        if (child.properties.none { it.type in INSETS && unitOf(it) != null }) return child
        val merged = ComponentRenderer.mergeInherited(child.properties, inherited)
        val size = DynamicValueResolver.fontSizePxOf(merged) ?: DynamicValueResolver.DEFAULT_FONT_SIZE_PX
        return child.copy(properties = child.properties.map { p ->
            (if (p.type in INSETS) resolve(p, merged, size) else null) ?: p
        })
    }

    /** The unit of a `ch` or `ex` length without pixels, else null. */
    private fun unitOf(p: IRProperty): String? {
        val data = p.data as? JsonObject ?: return null
        // Pixels already on the wire are authoritative.
        if ((data["px"] as? JsonPrimitive)?.doubleOrNull != null) return null
        val unit = ((data["original"] as? JsonObject)?.get("u") as? JsonPrimitive)?.contentOrNull?.uppercase()
        return unit?.takeIf { it == "CH" || it == "EX" }
    }

    /**
     * [p] with its pixels added, or null when it is no such length.
     * [merged]: the element's declarations with the inherited ones, which name
     * the font; [fontSizePx]: its own computed font size.
     */
    fun resolve(p: IRProperty, merged: List<IRProperty>, fontSizePx: Float): IRProperty? {
        if (p.type !in TYPES) return null
        val unit = unitOf(p) ?: return null
        val data = p.data as JsonObject
        val v = ((data["original"] as? JsonObject)?.get("v") as? JsonPrimitive)?.doubleOrNull ?: return null
        val px = when (unit) {
            // Rounded like every other `ch` length (SpacingResolve).
            "CH" -> ChUnitMetrics.fitSafePx((v * zeroAdvancePx(merged, fontSizePx)).toFloat()).toDouble()
            // css-values-4 §6.1.1: half an em when the x-height is not measured.
            else -> v * 0.5 * fontSizePx
        }
        return IRProperty(p.type, JsonObject(data + ("px" to JsonPrimitive(px))))
    }

    /** The advance of "0" along the element's inline axis, else half an em. */
    private fun zeroAdvancePx(merged: List<IRProperty>, fontSizePx: Float): Float {
        val config = StyleApplier.extractConfig(merged.map { it.type to it.data })
        return ChUnitMetrics.measure(
            config.typography.fontFamily, fontSizePx,
            VerticalInlineAxis.chAdvanceIsVertical(
                config.writingMode.writingMode, config.writingMode.textOrientation),
        ) ?: (0.5f * fontSizePx)
    }
}

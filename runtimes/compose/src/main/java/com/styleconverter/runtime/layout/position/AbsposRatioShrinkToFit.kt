package com.styleconverter.runtime.layout.position

// Wave 56 (lane L11, U1-ratio) — the used size of an absolutely positioned
// box that has an `aspect-ratio`, an `auto` width AND an `auto` height, and
// no inset pair that could stretch either axis.
//
// AbsposInsetStretch (rule S4) returns nothing for such a box, and its ratio
// was left to the toolkit modifier. The toolkit knows neither half of the CSS
// answer, so css-sizing/aspect-ratio painted (reference: a 100×100 square):
//   abspos-007 — nothing (a childless-looking box has no size of its own);
//   abspos-008/014 — 358×390 (the ratio of the biggest constraint offered).
//
// The CSS answer, in two steps:
//   1. width = shrink-to-fit of the content (css-position-3 §4.1), clamped by
//      the box's own min/max width and by min/max HEIGHT transferred through
//      the ratio (css-sizing-4 §4.1 "transferred" limits): max-height 100px
//      at 1/1 caps the width at 100px;
//   2. height = width / ratio, never below the content height, which is itself
//      capped by a definite max-height (css-sizing-4 automatic minimum size).
//
// This is a static reading of the IR, so it REFUSES (null = the old render)
// every content whose extent needs text layout. Corpus carriers: exactly
// abspos-007, -008 and -014. Twin: AbsposRatioShrinkToFit.swift, same rules.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.LengthUnit
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.extractLength
import com.styleconverter.runtime.core.variables.ContainingBlock
import com.styleconverter.runtime.sizing.extractAspectRatio
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

object AbsposRatioShrinkToFit {

    /**
     * What the content asks for, in px. [widthIsFloor] marks an inline row:
     * the spaces between its atoms are glyphs this file cannot measure, so
     * [widthPx] is only a lower bound of the max-content width and
     * [heightPx] (which depends on wrapping) is not read.
     */
    data class Content(val widthPx: Double, val heightPx: Double, val widthIsFloor: Boolean = false)

    /** The used size, px. */
    data class Size(val widthPx: Double, val heightPx: Double)

    /**
     * The arithmetic (mirrored on iOS line for line). Every limit is null
     * when it is not declared. [autoMinHeight] is true when the box takes the
     * automatic minimum height, i.e. `min-height` is not declared.
     */
    fun resolve(
        ratio: Double, content: Content, availableW: Double?,
        minW: Double?, maxW: Double?, minH: Double?, maxH: Double?,
        autoMinHeight: Boolean,
    ): Size? {
        if (ratio <= 0.0) return null
        // max-height seen through the ratio is a width limit (step 1).
        val transferredMax = maxH?.let { it * ratio }
        var w = content.widthPx
        if (content.widthIsFloor) {
            // Only a lower bound is known, so the answer is known only when
            // even that bound reaches the transferred limit: the limit wins
            // whatever the spaces add. An own max-width tighter than it would
            // leave the wrapped height unknown — refuse that too.
            val floor = if (availableW != null) minOf(w, availableW) else w
            if (transferredMax == null || floor < transferredMax) return null
            if (maxW != null && maxW < transferredMax) return null
            w = transferredMax
        }
        // Limits in CSS order: max first, then min (the min wins a conflict).
        if (transferredMax != null) w = minOf(w, transferredMax)
        if (maxW != null) w = minOf(w, maxW)
        if (minH != null) w = maxOf(w, minH * ratio)
        if (minW != null) w = maxOf(w, minW)
        var h = w / ratio
        // Step 2 — the automatic minimum. Skipped for an inline row: there
        // the height already equals max-height, the cap of that minimum.
        if (autoMinHeight && !content.widthIsFloor) {
            h = maxOf(h, if (maxH != null) minOf(content.heightPx, maxH) else content.heightPx)
        }
        return Size(w, h)
    }

    /**
     * Rewrite an OUT-OF-FLOW box's property list with its used size, as the
     * typed px wire SizingExtractor reads. Runs before
     * [AbsposInsetStretch.inject], which then sees two definite axes and does
     * nothing. A percentage min/max-height is replaced by its px value in the
     * same step: the sizing chain has no containing-block height and resolves
     * that percentage against the 390px viewport width instead.
     * Returns the same list instance for every box this file does not answer.
     */
    fun inject(properties: List<IRProperty>, cb: ContainingBlock, component: IRComponent): List<IRProperty> {
        val ratio = last(properties, "AspectRatio")?.let { extractAspectRatio(it) }?.ratio ?: return properties
        // Any declared size, or an inset pair, belongs to AbsposInsetStretch.
        if (listOf("Width", "InlineSize", "Height", "BlockSize").any { !isAuto(properties, it) }) return properties
        fun side(a: String, b: String) = !isAuto(properties, a) || !isAuto(properties, b)
        if (side("Left", "InsetInlineStart") && side("Right", "InsetInlineEnd")) return properties
        if (side("Top", "InsetBlockStart") && side("Bottom", "InsetBlockEnd")) return properties
        if (!isPlainBox(properties, component._tag, BLOCK_CONTAINERS)) return properties
        val cbW = cb.widthPx?.toDouble()
        val cbH = cb.heightPx?.toDouble()
        // One min/max limit; `known` is false when it is declared but cannot
        // be read as px here, which refuses the whole box.
        var known = true
        fun limit(type: String, base: Double?): Double? {
            val data = last(properties, type) ?: return null
            return when (val v = extractLength(data)) {
                is LengthValue.Exact -> v.px
                LengthValue.None, LengthValue.Auto -> null
                is LengthValue.Relative ->
                    if (v.unit == LengthUnit.PERCENT && base != null) v.value * base / 100.0
                    // Percent of an unknown base computes to none / auto (CSS 2.1 §10.7).
                    else if (v.unit == LengthUnit.PERCENT) null
                    else { known = false; null }
                else -> { known = false; null }
            }
        }
        val minW = limit("MinWidth", cbW); val maxW = limit("MaxWidth", cbW)
        val minH = limit("MinHeight", cbH); val maxH = limit("MaxHeight", cbH)
        // The logical spellings are not modelled; none in the corpus.
        if (!known || LOGICAL_LIMITS.any { last(properties, it) != null }) return properties
        val content = contentOf(properties, component) ?: return properties
        val size = resolve(
            ratio, content, cbW, minW, maxW, minH, maxH,
            autoMinHeight = isAuto(properties, "MinHeight"),
        ) ?: return properties
        fun px(type: String, v: Double) =
            IRProperty(type, buildJsonObject { put("type", "length"); put("px", v) })
        return properties.map { p ->
            when {
                p.type == "MaxHeight" && maxH != null -> px(p.type, maxH)
                p.type == "MinHeight" && minH != null -> px(p.type, minH)
                else -> p
            }
        } + px("Width", size.widthPx) + px("Height", size.heightPx)
    }

    /** The content size, or null when it needs text layout or an unmodelled box. */
    internal fun contentOf(properties: List<IRProperty>, component: IRComponent): Content? {
        // Size containment: the content counts as empty and
        // contain-intrinsic-size stands in for it (css-sizing-4 §5).
        if ((last(properties, "Contain") as? JsonArray).orEmpty().any {
                (it as? JsonPrimitive)?.contentOrNull in setOf("SIZE", "STRICT") }) {
            val cis = last(properties, "ContainIntrinsicSize") ?: return Content(0.0, 0.0)
            val w = extractLength((cis as? JsonObject)?.get("width")) as? LengthValue.Exact ?: return null
            val h = extractLength((cis as? JsonObject)?.get("height")) as? LengthValue.Exact ?: return null
            return Content(w.px, h.px)
        }
        if (hasOwnInk(component)) return null
        val flow = component.children.orEmpty().filter {
            keyword(it.properties, "Position") !in setOf("ABSOLUTE", "FIXED")
        }
        // No in-flow content: the box really is empty and stays as it was.
        if (flow.isEmpty()) return null
        var sumW = 0.0; var maxW = 0.0; var sumH = 0.0; var atoms = 0
        for (c in flow) {
            // Leaves only: a nested tree's extent is a layout question.
            if (hasOwnInk(c) || !c.children.isNullOrEmpty()) return null
            if (!isPlainBox(c.properties, c._tag, setOf("BLOCK", "INLINE_BLOCK"))) return null
            if (LIMITS.any { last(c.properties, it) != null }) return null
            // `auto` on an empty leaf is 0; any other non-px size refuses.
            fun extent(type: String): Double? =
                if (isAuto(c.properties, type)) 0.0
                else (last(c.properties, type)?.let { extractLength(it) } as? LengthValue.Exact)?.px
            val w = extent("Width") ?: return null
            val h = extent("Height") ?: return null
            if (keyword(c.properties, "Display") == "INLINE_BLOCK") atoms++
            sumW += w; sumH += h; maxW = maxOf(maxW, w)
        }
        return when (atoms) {
            0 -> Content(maxW, sumH)                               // stacked blocks
            flow.size -> Content(sumW, 0.0, widthIsFloor = true)   // one inline row
            else -> null                                           // mixed flow
        }
    }

    // ── readers ──────────────────────────────────────────────────────────

    private val BLOCK_CONTAINERS = setOf("BLOCK", "FLOW_ROOT", "INLINE_BLOCK")
    private val LIMITS = listOf("MinWidth", "MaxWidth", "MinHeight", "MaxHeight")
    private val LOGICAL_LIMITS =
        listOf("MinInlineSize", "MaxInlineSize", "MinBlockSize", "MaxBlockSize")
    /** Bands that would separate the content box from the border/margin box. */
    private val BAND = Regex("(Margin|Padding)(Top|Right|Bottom|Left|(Block|Inline)(Start|End))" +
        "|Border(Top|Right|Bottom|Left|(Block|Inline)(Start|End))Width")

    /** Text, inline runs or generated boxes: extents this file cannot know. */
    private fun hasOwnInk(c: IRComponent) =
        !c._text.isNullOrEmpty() || !c.runs.isNullOrEmpty() || c.pseudos != null

    /** An ordinary horizontal box of one of [displays], no float, no bands. */
    private fun isPlainBox(p: List<IRProperty>, tag: String?, displays: Set<String>): Boolean {
        // Tables, controls and images bring UA sizing of their own.
        if (tag != null && tag.lowercase() != "div") return false
        if (keyword(p, "Display")?.let { it !in displays } == true) return false
        if (keyword(p, "Float")?.let { it != "NONE" } == true) return false
        if (keyword(p, "WritingMode")?.let { it != "HORIZONTAL_TB" } == true) return false
        // Clipping switches the automatic minimum off (css-sizing-4 §4.1).
        if (listOf("OverflowX", "OverflowY").any { keyword(p, it) !in setOf(null, "VISIBLE") }) return false
        return p.none { BAND.matches(it.type) && (extractLength(it.data) as? LengthValue.Exact)?.px != 0.0 }
    }

    /** Last declaration of [type] (the converter emits post-cascade lists). */
    internal fun last(p: List<IRProperty>, type: String) = p.lastOrNull { it.type == type }?.data

    /** The declaration as an UPPER-CASE keyword, or null. */
    internal fun keyword(p: List<IRProperty>, type: String): String? =
        (last(p, type) as? JsonPrimitive)?.takeIf { it.isString }?.content?.uppercase()?.replace('-', '_')

    /** Absent or the `auto` keyword, bare or wrapped (as AbsposInsetStretch reads it). */
    internal fun isAuto(p: List<IRProperty>, type: String): Boolean {
        val d = last(p, type) ?: return true
        val kw = (d as? JsonPrimitive)?.contentOrNull
            ?: ((d as? JsonObject)?.get("keyword") as? JsonPrimitive)?.contentOrNull
        return kw.equals("auto", ignoreCase = true)
    }
}

package com.styleconverter.runtime.sizing

// Wave 58 (lane L30, U1) — the used size of a box with an `aspect-ratio` and
// ONE definite axis, in the two cases the toolkit's exact ratio gets wrong.
//
// 1. PADDING OR BORDER (css-sizing-4 §4.1). The ratio works on the box that
//    `box-sizing` names; `auto <ratio>` always works on the CONTENT box. The
//    toolkit modifier works on the frame, which already holds the padding.
// 2. CONTENT LARGER THAN THE RATIO SIZE (css-sizing-4 §4.4). `min-width` /
//    `min-height: auto` on the axis that comes from the ratio is the
//    min-content size, so the box grows — unless it clips (overflow not
//    visible), the author wrote a minimum, or a definite maximum caps it.
//
// The answer is written into the property list as a px size, so every later
// reader sees two definite axes. Anything not known statically (percent, calc,
// text content) is refused: the list comes back unchanged and the box renders
// as before. A box in neither case is never touched.
// Twin: StyleEngine/sizing/RatioUsedSize.swift, same rules.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.extractLength
import com.styleconverter.runtime.layout.position.AbsposRatioShrinkToFit
import com.styleconverter.runtime.layout.position.AbsposRatioShrinkToFit.isAuto
import com.styleconverter.runtime.layout.position.AbsposRatioShrinkToFit.keyword
import com.styleconverter.runtime.layout.position.AbsposRatioShrinkToFit.last
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object RatioUsedSize {

    /**
     * The size on the axis the ratio decides, in the coordinates of the
     * declared sizes (the content box, or the border box when [borderBox]).
     * [factor] turns a size on the known axis into one on the other axis;
     * [content] is the content's extent there, null when no minimum applies.
     */
    fun missingAxis(
        known: Double, factor: Double, autoRatio: Boolean, borderBox: Boolean,
        bandKnown: Double, bandMissing: Double, content: Double?, max: Double?,
    ): Double {
        // A border box is never smaller than its own band (css-ui-3 §3.1).
        val from = if (borderBox) maxOf(known, bandKnown) else known
        val fromRatio =
            // `auto <ratio>`: take the band off, apply the ratio, add the other band.
            if (borderBox && autoRatio) (from - bandKnown) * factor + bandMissing
            else from * factor
        if (content == null) return fromRatio
        val floor = content + if (borderBox) bandMissing else 0.0
        return maxOf(fromRatio, if (max != null) minOf(floor, max) else floor)
    }

    /** [properties] with the missing axis filled in, or the same list instance. */
    fun inject(properties: List<IRProperty>, component: IRComponent, wptCaptureMode: Boolean): List<IRProperty> {
        val ar = last(properties, "AspectRatio")?.let { extractAspectRatio(it) } ?: return properties
        if (ar.ratio <= 0.0) return properties
        // A replaced element or a control has a natural size of its own.
        if (component._tag?.lowercase() in NATURAL_SIZE) return properties
        val display = keyword(properties, "Display")
        if (display != null && display !in SIZED) return properties
        // The logical spellings are not modelled; none of them meets a ratio in the corpus.
        if (properties.any { it.type in LOGICAL }) return properties
        val wAuto = isAuto(properties, "Width")
        if (wAuto == isAuto(properties, "Height")) return properties          // both axes, or neither
        val (knownType, missingType) = if (wAuto) "Height" to "Width" else "Width" to "Height"
        val factor = if (wAuto) ar.ratio else 1.0 / ar.ratio
        // One px value; `ok` turns false when it is declared but not readable as px.
        var ok = true
        fun px(type: String): Double? = when (val v = last(properties, type)?.let { extractLength(it) }) {
            null, LengthValue.None, LengthValue.Auto -> null
            is LengthValue.Exact -> v.px
            else -> { ok = false; null }
        }
        var known = px(knownType) ?: return properties
        px("Max$knownType")?.let { known = minOf(known, it) }
        px("Min$knownType")?.let { known = maxOf(known, it) }
        val max = px("Max$missingType")
        px("Min$missingType")
        if (!ok) return properties
        val (bandX, bandY) = SizingExtractor.contentBoxInflation(properties.map { it.type to it.data })
        val (bandKnown, bandMissing) = if (wAuto) bandY to bandX else bandX to bandY
        val content = if (isAuto(properties, "Min$missingType")) contentExtent(properties, component, wAuto) else null
        val sizing = SizingApplier.effectiveBoxSizing(
            when (keyword(properties, "BoxSizing")) {
                "CONTENT_BOX" -> BoxSizingKeyword.CONTENT_BOX
                "BORDER_BOX" -> BoxSizingKeyword.BORDER_BOX
                else -> null
            }, wptCaptureMode)
        val used = missingAxis(
            known, factor, ar.isAuto, borderBox = sizing != BoxSizingKeyword.CONTENT_BOX,
            bandKnown.toDouble(), bandMissing.toDouble(), content, max)
        // Neither case of the header: the toolkit's own ratio is already right.
        if (bandX == 0f && bandY == 0f && used <= known * factor) return properties
        return properties.filterNot { it.type == missingType } +
            IRProperty(missingType, buildJsonObject { put("type", "length"); put("px", used) })
    }

    /** The content's extent on the ratio's axis, or null when no automatic minimum applies. */
    private fun contentExtent(p: List<IRProperty>, component: IRComponent, width: Boolean): Double? {
        if (keyword(p, "Display") !in setOf(null, "BLOCK", "FLOW_ROOT", "INLINE_BLOCK")) return null
        // A box that clips takes no automatic minimum (css-sizing-4 §4.4).
        if (listOf("OverflowX", "OverflowY").any { keyword(p, it) !in setOf(null, "VISIBLE") }) return null
        val content = AbsposRatioShrinkToFit.contentOf(p, component) ?: return null
        if (content.widthIsFloor) return null                                 // an inline row needs line layout
        // contentOf stacks top to bottom; in a vertical box more than one child stacks sideways.
        val vertical = keyword(p, "WritingMode") !in setOf(null, "HORIZONTAL_TB")
        if (vertical && component.children.orEmpty().size > 1) return null
        return if (width) content.widthPx else content.heightPx
    }

    private val NATURAL_SIZE = setOf("img", "svg", "canvas", "video", "object", "embed", "iframe",
        "input", "select", "textarea", "button", "progress", "meter")
    private val SIZED = setOf("BLOCK", "FLOW_ROOT", "INLINE_BLOCK", "LIST_ITEM",
        "FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID")
    private val LOGICAL = setOf("InlineSize", "BlockSize",
        "MinInlineSize", "MaxInlineSize", "MinBlockSize", "MaxBlockSize")
}

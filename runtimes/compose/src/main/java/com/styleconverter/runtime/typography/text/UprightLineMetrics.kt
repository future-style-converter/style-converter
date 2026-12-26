package com.styleconverter.runtime.typography.text

// Wave 56 (lane L16, U2) — the two numbers an upright vertical line needs.
//
// In a horizontal line the line box is `line-height` tall and a glyph advances
// by its own width. An UPRIGHT vertical line (css-writing-modes-4 §5.1) turns
// both: the line box is `line-height` WIDE and a glyph advances DOWN by its
// em box (ascent + descent, the length the `ch` unit measures there too). The
// upright flow used to read both off a horizontally laid-out glyph — its width
// for the column, its line box for the advance — so `line-height: 5ch` made
// ch-units-vrl-001's green cell 6 px wide instead of 120, and five digits
// stacked to 125 px instead of 120.
//
// Swift twin: StyleEngine/typography/writing/UprightLineMetrics.swift.

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.spacing.ChUnitMetrics
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull

/**
 * @param advancePx how far one glyph moves the line down, or null to keep
 *   reading it off the glyph's own box
 * @param lineBoxPx how wide one column is, or null to keep the widest glyph
 */
internal data class UprightLineMetrics(val advancePx: Int? = null, val lineBoxPx: Int? = null) {

    companion object {
        /** Nothing known: the flow measures its glyphs, as it always did. */
        val NONE = UprightLineMetrics()

        /**
         * The metrics of a run, or [NONE] unless the author asked for upright
         * glyphs. A `mixed` run is upright only because of its characters
         * (CJK, fullwidth); those come from a fallback face whose advance the
         * primary font cannot answer, so they keep measuring themselves.
         *
         * @param emBoxPx     the primary font's upright advance, or null
         * @param lineHeightPx the used line height, 0 or less when there is none
         */
        fun of(config: WritingModeConfig, emBoxPx: Float?, lineHeightPx: Float): UprightLineMetrics {
            // The same condition under which `ch` measures the em box.
            if (!VerticalInlineAxis.chAdvanceIsVertical(config.writingMode, config.textOrientation)) return NONE
            return UprightLineMetrics(
                // A missing or degenerate measurement falls back per field.
                advancePx = emBoxPx?.takeIf { it.isFinite() && it > 0f }?.let { Math.round(it) },
                lineBoxPx = lineHeightPx.takeIf { it.isFinite() && it > 0f }?.let { Math.round(it) },
            )
        }

        /**
         * Wave 57 (L6 U2) — the metrics of a `text-orientation: mixed` run whose
         * glyphs are upright by nature (CJK, kana): each advances by 1em, and
         * the line is `line-height` wide (css-writing-modes-4 §5.1.2). Null for
         * any other run, and for one with white space in it: that is set
         * sideways and does not advance by 1em. The caller has already
         * established that the run is upright.
         */
        fun ofMixed(config: WritingModeConfig, text: String, emPx: Float, lineHeightPx: Float): UprightLineMetrics? {
            if (config.textOrientation != TextOrientationValue.MIXED || text.any(Char::isWhitespace)) return null
            // Wave 59: a shape comes from a face without vertical metrics; [ofShape] has it.
            if (text.any { VerticalTextFlow.isShape(it.code) }) return null
            return UprightLineMetrics(
                advancePx = emPx.takeIf { it.isFinite() && it > 0f }?.let { Math.round(it) },
                lineBoxPx = lineHeightPx.takeIf { it.isFinite() && it > 0f }?.let { Math.round(it) },
            )
        }

        /**
         * Wave 59 (L5 U1) — the metrics of geometric shapes under
         * `text-orientation: mixed`: upright (UAX #50 `U`), but their face has
         * no vertical metrics, so each advances by the em box of the line's
         * font, as every glyph does under `upright`. Null for any other run.
         */
        fun ofShape(config: WritingModeConfig, text: String, emBoxPx: () -> Float?, lineHeightPx: Float): UprightLineMetrics? {
            if (config.textOrientation != TextOrientationValue.MIXED || text.isEmpty()) return null
            if (!text.all { VerticalTextFlow.isShape(it.code) }) return null
            return UprightLineMetrics(
                advancePx = emBoxPx()?.takeIf { it.isFinite() && it > 0f }?.let { Math.round(it) },
                lineBoxPx = lineHeightPx.takeIf { it.isFinite() && it > 0f }?.let { Math.round(it) },
            )
        }

        /**
         * The magnitude of a `line-height: <n>ch` wire, or null for any other
         * shape. The wire nests the length one level deeper than other
         * properties: `{"original":{"type":"length","original":{"v":5,"u":"CH"}}}`.
         */
        fun chLineHeight(data: JsonElement?): Float? {
            val length = (data as? JsonObject)?.get("original") as? JsonObject ?: return null
            // Only the length envelope is ours; numbers and `normal` are not.
            if ((length["type"] as? JsonPrimitive)?.contentOrNull != "length") return null
            val pair = length["original"] as? JsonObject ?: return null
            if ((pair["u"] as? JsonPrimitive)?.contentOrNull?.uppercase() != "CH") return null
            return (pair["v"] as? JsonPrimitive)?.floatOrNull
        }

        /**
         * [style] with a `ch` line-height filled in. Every other unit is
         * already resolved upstream; `ch` was dropped because it needs the
         * font AND the inline axis (css-values-4 §6.1.1), which only the label
         * holds together. The same instance comes back when nothing applies.
         */
        fun withChLineHeight(
            style: TextStyle,
            properties: List<IRProperty>,
            // Read only once a `ch` line-height is actually there.
            config: () -> WritingModeConfig,
            // The runtime's one `ch` measurement; injectable for the JVM tests.
            measure: (sizePx: Float, upright: Boolean) -> Float? =
                { size, upright -> ChUnitMetrics.measure(style.fontFamily, size, upright) },
        ): TextStyle {
            // An already resolved line-height is never second-guessed.
            if (style.lineHeight != TextUnit.Unspecified) return style
            // Last declaration wins, like every other extractor.
            val factor = chLineHeight(properties.lastOrNull { it.type == "LineHeight" }?.data) ?: return style
            // 16 px is the harness root size, the label's own fallback.
            val size = if (style.fontSize.isSp) style.fontSize.value else 16f
            val axis = config()
            val upright = VerticalInlineAxis.chAdvanceIsVertical(axis.writingMode, axis.textOrientation)
            // css-values-4 §6.1.1: 0.5em stands in for an unmeasurable face.
            val ch = measure(size, upright) ?: (size * 0.5f)
            return style.copy(lineHeight = (factor * ch).sp)
        }
    }
}

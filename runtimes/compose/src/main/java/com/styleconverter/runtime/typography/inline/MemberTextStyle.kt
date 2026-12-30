package com.styleconverter.runtime.typography.inline

// ── Wave 60 — text properties of an inline member ────────────────────────
//
// The declarations of an inline member the styled-span ring refused by name, so
// that one of them cost the whole sentence its line: `letter-spacing`,
// `font-variant-caps`, `line-height`, `font-family`, and everything that does
// nothing on an inline box or only repeats what the line has.
//
// Three answers (InlineSpanRing.admit asks before its own table):
//  - INERT: the value the line has anyway (css-cascade-5 §7.1), or a property an
//    inline box does not take: sizes (CSS 2.1 §10.2, §10.5), `overflow` and
//    `text-align` (block containers), `direction` without `unicode-bidi` (§9.10);
//  - READ: it goes into the span's style and the label draws it;
//  - null: not known here, the ring decides.
//
// Twin: typography/inline/MemberTextStyle.swift on SwiftUI, same lists.

import com.styleconverter.runtime.typography.DrawnSmallCaps
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.typography.FontVariantApplier
import com.styleconverter.runtime.typography.TypographyExtractor
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull

object MemberTextStyle {

    /** A member's own `line-height`: a factor of its own size, or px. */
    data class Line(val factor: Float? = null, val px: Float? = null) {
        fun usedPx(sizePx: Float): Float = px ?: (factor ?: 1f) * sizePx
    }

    /** What a member declares beyond the ring's older fields. */
    data class Values(
        val line: Line? = null,
        /** Letter spacing, px plus a factor of the PARAGRAPH's font size. */
        val trackPx: Float? = null,
        val trackEm: Float? = null,
        val smallCaps: DrawnSmallCaps.Letters? = null,
        /** `font-family`, as declared. */
        val family: IRProperty? = null,
        /** The font features of `font-variant-*` and `font-feature-settings`, as OpenType settings. */
        val features: String? = null,
    ) {
        /** Do these change how wide the member is drawn? */
        val changesWidth: Boolean get() = trackPx != null || trackEm != null || smallCaps != null || family != null || features != null

        /** A nested member's values over those of the member around it. */
        fun over(outer: Values): Values {
            val tracked = trackPx != null || trackEm != null
            return Values(
                line = line ?: outer.line,
                trackPx = if (tracked) trackPx else outer.trackPx,
                trackEm = if (tracked) trackEm else outer.trackEm,
                smallCaps = smallCaps ?: outer.smallCaps,
                family = family ?: outer.family,
                features = listOfNotNull(outer.features, features).joinToString(", ").ifEmpty { null },
            )
        }

        fun trackingPx(paragraphPx: Float): Float? =
            if (trackPx == null && trackEm == null) null else (trackPx ?: 0f) + (trackEm ?: 0f) * paragraphPx
    }

    sealed interface Answer {
        data object Inert : Answer
        data class Read(val values: Values) : Answer
        data class Refused(val reason: String) : Answer
    }

    /** Sizes and overflow: no effect on a box that is `display: inline`. */
    private val NOT_FOR_INLINE = setOf(
        "Width", "Height", "MinWidth", "MinHeight", "MaxWidth", "MaxHeight",
        "BlockSize", "InlineSize", "MinBlockSize", "MinInlineSize", "MaxBlockSize", "MaxInlineSize",
        "OverflowX", "OverflowY", "TextAlign", "TextAlignLast", "TextIndent", "Cursor", "TextOverflow",
    )

    /** Inherited values that say the same on a member as on its line. Not the size
     *  (relative) nor the slant and weight (the tag's own rule is below them). */
    private val SAME_AS_LINE = setOf(
        "FontFamily", "LetterSpacing", "WordSpacing", "LineHeight", "WhiteSpace", "TextTransform",
        "FontVariantCaps", "Direction", "WordBreak", "OverflowWrap", "TextWrap", "Color",
    )

    /** Tags that HTML's sheet gives no font (§15.3). */
    private val PLAIN = setOf("span", "a", "label", "time", "data", "abbr", "u", "s", "mark")

    /** What [prop] of a member with the list [all] is; [values] is what was read so far. */
    fun answer(prop: IRProperty, all: List<IRProperty>, tag: String, host: List<IRProperty>, values: Values): Answer? {
        if (prop.type in NOT_FOR_INLINE) return Answer.Inert
        // `font: inherit` is what a member has anyway, but not one whose tag has a style (`b { font-weight: inherit }`).
        if (com.styleconverter.runtime.core.renderer.InheritKeyword.takes(prop) &&
            (tag in PLAIN || prop.type in SAME_AS_LINE && prop.type != "FontFamily")) return Answer.Inert
        if (prop.type in SAME_AS_LINE && host.lastOrNull { it.type == prop.type }?.data == prop.data &&
            !(PhraseMember.isMono(tag) && prop.type == "FontFamily")
        ) return Answer.Inert
        val data = prop.data
        return when (prop.type) {
            // `inherit` and `currentcolor` are the line's own ink.
            "Color" -> if ((data as? JsonObject)?.get("srgb") == null &&
                text((data as? JsonObject)?.get("original")) in setOf("inherit", "unset", "currentcolor")
            ) Answer.Inert else null
            // The fold writes the letters (MemberCase).
            "TextTransform" -> if (MemberCase.of(listOf(prop)) == MemberCase.REFUSED) null else Answer.Inert
            "Direction" -> if (all.any { it.type == "UnicodeBidi" }) null else Answer.Inert
            "LetterSpacing" -> letterSpacing(data, all, values)
            "FontVariantCaps" -> MemberSmallCaps.letters(listOf(prop))?.let { Answer.Read(values.copy(smallCaps = it)) }
                // In a line of small capitals the fold writes those of the line itself then (MemberSmallCaps.withLine).
                ?: if (ValueExtractors.extractKeyword(data)?.uppercase() != "NORMAL") null
                else if (MemberSmallCaps.letters(host) == null) Answer.Inert
                else Answer.Read(values.copy(smallCaps = DrawnSmallCaps.Letters.NONE))
            // css-fonts-4 §6: a span carries features as well as the line does.
            "FontVariantPosition", "FontVariantNumeric", "FontVariantLigatures", "FontFeatureSettings" ->
                FontVariantApplier.buildFontFeatureSettings(TypographyExtractor.extractFontVariantConfig(listOf(prop.type to data)))
                    .let { if (it.isEmpty()) Answer.Inert else Answer.Read(values.copy(features = listOfNotNull(values.features, it).joinToString(", "))) }
            "LineHeight" -> {
                // One that is higher than the line makes the line higher; the fold keeps the paragraph's.
                if (isHigher(data, all, host)) return Answer.Refused("member-prop:LineHeight-higher")
                val line = factor(data)?.let { Line(factor = it) } ?: px(data)?.let { Line(px = it) } ?: return null
                Answer.Read(values.copy(line = line))
            }
            "FontFamily" -> if (PhraseMember.isMono(tag) && PhraseMember.namesMono(prop)) null
                else Answer.Read(values.copy(family = prop))
            else -> null
        }
    }

    /** px, or an em of the element's own size kept as a share of the line's. An em
     *  arrives with `px: 0` beside it, so the original is read first. */
    private fun letterSpacing(data: JsonElement, all: List<IRProperty>, values: Values): Answer {
        val em = ClampReads.unit(data, "EM")
        if (em != null) {
            val size = InlineSpanRing.fontSize(all)
            return Answer.Read(if (size.first != null) values.copy(trackPx = em * size.first!!, trackEm = null)
                else values.copy(trackPx = null, trackEm = em * (size.second ?: 1f)))
        }
        val px = px(data) ?: return Answer.Refused("member-prop:LetterSpacing-unresolved")
        return Answer.Read(values.copy(trackPx = px, trackEm = null))
    }

    private fun isHigher(own: JsonElement, all: List<IRProperty>, host: List<IRProperty>): Boolean {
        fun used(line: JsonElement, sizePx: Float) = px(line) ?: factor(line)?.let { it * sizePx }
        val hostPx = ClampReads.fontPx(host, 16f) ?: 16f
        val size = InlineSpanRing.fontSize(all)
        val mine = used(own, size.first ?: ((size.second ?: 1f) * hostPx)) ?: return false
        val line = host.lastOrNull { it.type == "LineHeight" }?.let { used(it.data, hostPx) } ?: return false
        return mine > line + 0.5f
    }

    private fun px(data: JsonElement): Float? = ValueExtractors.extractDp(data)?.value

    private fun factor(data: JsonElement): Float? =
        ((data as? JsonObject)?.get("multiplier") as? JsonPrimitive)?.floatOrNull

    private fun text(data: JsonElement?): String? = (data as? JsonPrimitive)?.contentOrNull?.lowercase()
}

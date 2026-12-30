package com.styleconverter.runtime.core.renderer

// ── Wave 61 — what `ch`, `ex`, `cap`, `ic` and `lh` come to, and the root's five ──
//
// (css-values-4 §6.1.1.) One place for the pass over all lengths and for the readers that
// see what the pass had to leave.
//
// They are measured in the face that is painted, not in the first name of the list: a box
// of `20ch` has to hold twenty of the digits that stand in it. An ideograph is one em in
// every face that has some, and the fallback where there is none.
//
// Not known, null, and the unit stays as it was written: a face that a font file of the
// document brings (the file is read after the document was composed; DynamicValueResolver
// asks again when it is there), and a size or a line height that is not known.
//
// Twin: Renderer/FontUnits.swift on SwiftUI.

import androidx.compose.ui.text.font.FontFamily
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.spacing.ChUnitMetrics
import com.styleconverter.runtime.typography.CssFontFamilyResolver
import com.styleconverter.runtime.typography.LineHeightNormal
import com.styleconverter.runtime.typography.text.TextExtractor
import com.styleconverter.runtime.typography.text.VerticalInlineAxis
import kotlinx.serialization.json.JsonObject

/**
 * @param size the font size, null when it is not known: no unit of the font is then.
 * @param style the declarations of [TYPES] that hold here, inherited ones too; others do no harm.
 * @param around on `line-height` itself `lh` is the parent's.
 */
internal class FontUnits(
    private val size: Double?, private val style: List<IRProperty> = emptyList(),
    private val host: Host = Host(), private val around: FontUnits? = null,
) {
    /** Where the box stands.
     *  @param isPage a page (StylePageRules): text without a line height has the page's.
     *   Null when nobody said it: units that differ wait for LateLengths.
     *  @param fontFiles families with a font file of the document, lower case; null once DocumentFontRegistry has them. */
    data class Host(val isPage: Boolean? = null, val fontFiles: Set<String>? = emptySet())

    /** The units on `line-height` itself, in a box whose parent has the line of [parent]. */
    fun onLineHeight(parent: FontUnits?) = FontUnits(size, style, host, parent)

    /** The units of a box below with this font size and these declarations of its own. */
    fun below(px: Double?, own: List<IRProperty>): FontUnits {
        val declared = own.filter { it.type in TYPES && !InheritKeyword.takes(it) }
        if (declared.isEmpty() && px == size && style.none { it.type == "LineHeight" }) return this
        val names = declared.map { it.type }.toSet()
        // A number is inherited as it is, a share of the font as the pixels it came to (css-inline-3 §4.2).
        val handed = style.filter { it.type !in names }.map { p ->
            val written = (p.data as? JsonObject)?.get("original") as? JsonObject
            if (p.type == "LineHeight" && written != null && LengthWire.text(written, "type") == "percentage") line?.let { ComputedLine.wire(it) }?.let { IRProperty(p.type, it) } ?: p else p
        }
        return FontUnits(px, handed + declared, host)
    }

    /** Pixels of one [unit] (lower case), null when it is no unit of a font or not known. */
    fun pixelsPer(unit: String): Double? = when (unit) {
        "ch" -> onFace { zeroAdvance(it, size!!) ?: (0.5 * size) }
        "ex" -> onFace { GlyphHeights.xHeight(it)?.times(size!!) ?: (0.5 * size!!) }
        "cap" -> onFace { GlyphHeights.capHeight(it)?.times(size!!) }
        "ic" -> size
        "lh" -> (around ?: this).line
        else -> ROOT[unit]
    }

    private fun zeroAdvance(family: FontFamily?, px: Double): Double? {
        if (!ChUnitMetrics.paintsInter(family)) return ChUnitMetrics.measure(family, px.toFloat(), isUpright)?.toDouble()
        return if (isUpright) ChUnitMetrics.Inter.line(px) else px * ChUnitMetrics.Inter.zero(ValueExtractors.extractFontWeight(last("FontWeight")))
    }

    private inline fun onFace(measure: (FontFamily?) -> Double?): Double? = if (size == null || !face.isKnown) null else measure(face.family)

    // ── The face ──

    private class Face(val family: FontFamily?, val isKnown: Boolean = true)

    private fun last(type: String) = style.lastOrNull { it.type == type }?.data

    private val face: Face by lazy(LazyThreadSafetyMode.NONE) {
        val data = last("FontFamily")
        val files = host.fontFiles ?: return@lazy Face(CssFontFamilyResolver.resolve(data))
        // The registry still holds the files of the document before this one.
        for (name in CssFontFamilyResolver.families(data) ?: return@lazy Face(null)) {
            if (name.trim().trim('"', '\'').lowercase() in files) return@lazy Face(null, isKnown = false)
            CssFontFamilyResolver.resolveInstalled(name)?.let { return@lazy Face(it) }
        }
        Face(if (CssFontFamilyResolver.families(data).isNullOrEmpty()) null else FontFamily.Default)
    }

    private val isUpright: Boolean by lazy(LazyThreadSafetyMode.NONE) {
        val config = TextExtractor.extractWritingModeConfig(style.map { it.type to it.data })
        VerticalInlineAxis.chAdvanceIsVertical(config.writingMode, config.textOrientation)
    }

    // ── The line ──

    /** The used line height (css-inline-3 §4.2), null when it is not known here. */
    private val line: Double? by lazy(LazyThreadSafetyMode.NONE) {
        val px = size ?: return@lazy null
        val data = last("LineHeight") as? JsonObject
        if (host.isPage == null && (data == null || LineHeightNormal.isDeclaredNormal(data))) return@lazy null
        // A page paints `normal` with the metrics of the face; everywhere else a multiple stands for it.
        if (data != null && host.isPage == true && LineHeightNormal.isDeclaredNormal(data)) return@lazy onFace {
            // Ascent and descent, each a whole number, as Chrome adds them.
            if (ChUnitMetrics.paintsInter(it)) ChUnitMetrics.Inter.line(px) else ChUnitMetrics.measure(it, px.toFloat(), inlineAxisUpright = true)?.toDouble() ?: (1.2 * px)
        }
        if (data != null) return@lazy ValueExtractors.extractDp(data)?.value?.toDouble()
            ?: LengthWire.number(data, "multiplier")?.times(px) ?: (data["original"] as? JsonObject)?.let { LengthWire.number(it, "px") }
        (if (host.isPage == true) REF_DEFAULT_FONT_LINE_HEIGHT_RATIO.toDouble() else 1.2) * px
    }

    companion object {
        /** The declarations that say which face and which line; what a box hands to its children. */
        val TYPES = setOf("FontFamily", "FontWeight", "FontStyle", "FontStretch", "LineHeight", "WritingMode", "TextOrientation")

        /** Chrome's own font at `medium`: Times, 16px, with a line of 18. The page never styles its root here
         *  (ComputedLengths.ROOT_PX), so these are numbers. */
        private val ROOT = mapOf("rch" to 8.0, "rex" to 7.1796875, "rcap" to 10.5859375, "ric" to 16.0, "rlh" to 18.0)

        fun rootPixels(unit: String): Double? = ROOT[unit]
    }
}

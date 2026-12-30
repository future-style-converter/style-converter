package com.styleconverter.runtime.core.renderer

// ── Wave 61 — what `em` counts from ──────────────────────────────────────
// (a size in em draws what the same size in px draws)
//
// The computed font size of a box, found while the composed tree is walked. Beside the
// pixels it carries what the browser needs to step a monospaced size: whether the size
// is an absolute one (FontSizeOrigin) and whether the box is set in the generic
// `monospace` (MonospaceUAFontSize).
//
// The tags whose size the browser's sheet sets are known here (HTML §15.3.4, §15.3.6,
// §15.5): headings, small, big, sub, sup, rt by a share of the inherited size; code and
// its kind by the 13/16 step; controls by a size of their own.
//
// Not known, `px` is null and `em` keeps its wire shape until DynamicValueResolver asks
// again: a size in vw and the like. A size that a state or a media query changes is that block's
// (ComputedLengthsOfStates); this one is the size without them.
//
// Twin: Renderer/ComputedFont.swift on SwiftUI, same rules, same refusals.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.variables.CssVariableResolver
import com.styleconverter.runtime.core.variables.CssVariableScope
import com.styleconverter.runtime.spacing.UaBlockMarginFontBasis
import com.styleconverter.runtime.typography.FontSizeOrigin
import com.styleconverter.runtime.typography.MonospaceUAFontSize
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

/** @param px pixels, null when the size is not known on the composed tree. */
internal data class ComputedFont(val px: Double?, val isAbsolute: Boolean = false, val isMono: Boolean = false) {

    /** The font of [box], whose parent has this one and [bases]: a font size in `ch` counts from the font around it.
     *  [block] are declarations of a state that win over its own. */
    fun of(box: IRComponent, bases: LengthText.Bases, block: List<IRProperty> = emptyList()): ComputedFont {
        val properties = if (block.isEmpty()) box.properties else box.properties + block
        val tag = box._tag?.lowercase()
        val own = ComputedFont(null, isAbsolute, monospaced(properties, tag))
        val declared = properties.lastOrNull { it.type == "FontSize" }
        if (declared == null || InheritKeyword.takes(declared)) {
            if (declared == null && tag in CONTROLS) return own.copy(px = CONTROL_PX, isAbsolute = true)
            val share = if (declared == null) SHEET_SHARE[tag] ?: 1.0 else 1.0
            return own.copy(px = px?.let { it * share * step(own) })
        }
        val size = declared.data as? JsonObject
        (size?.get("px") as? JsonPrimitive)?.doubleOrNull?.takeIf { it >= 0 }?.let { return own.copy(px = it, isAbsolute = FontSizeOrigin.isAbsolute(size)) }
        val sized = own.copy(isAbsolute = isAbsolute || FontSizeOrigin.isAbsolute(size))
        return sized.copy(px = relative(declared, bases)?.let { it * step(sized) })
    }

    /** A size that is a share of the parent's, or an expression. */
    private fun relative(declared: IRProperty, bases: LengthText.Bases): Double? {
        expression(declared.data)?.let { written ->
            val text = CssVariableResolver.resolve(written, CssVariableScope(bases.variables)) ?: return px
            return LengthText.fontSize(text, px, bases)
        }
        LengthText.fontUnitSize(declared.data, bases)?.let { return it }
        // An absolute size does not need the parent's, a share of an unknown one is unknown.
        return UaBlockMarginFontBasis.ownFontSizePx(listOf(declared), px?.toFloat() ?: Float.NaN)?.takeIf { it.isFinite() }?.toDouble()
    }

    private fun monospaced(properties: List<IRProperty>, tag: String?): Boolean {
        val family = properties.lastOrNull { it.type == "FontFamily" }
        return when {
            family != null -> if (InheritKeyword.takes(family)) isMono else MonospaceUAFontSize.appliesToFamily(family.data)
            tag in MONO || tag == "textarea" -> true
            else -> tag !in CONTROLS && isMono
        }
    }

    /** To or from `monospace` a size that is not absolute is stepped. */
    private fun step(own: ComputedFont): Double =
        if (own.isMono == isMono || own.isAbsolute) 1.0 else if (own.isMono) MONO_STEP else 1 / MONO_STEP

    companion object {
        /** The page's root: `medium`, which is no absolute size. */
        val ROOT = ComputedFont(ComputedLengths.ROOT_PX)

        /** Tags whose size the sheet gives as a share of the inherited one. */
        private val SHEET_SHARE = mapOf<String?, Double>(
            "h1" to 2.0, "h2" to 1.5, "h3" to 1.17, "h4" to 1.0, "h5" to 0.83, "h6" to 0.67,
            "small" to 1 / 1.2, "big" to 1.2, "sub" to 1 / 1.2, "sup" to 1 / 1.2, "rt" to 0.5)

        /** `font-family: monospace` in the sheet. */
        private val MONO = setOf<String?>("pre", "code", "kbd", "samp", "tt", "listing", "xmp", "plaintext")

        /** `font: -webkit-small-control`: 13.333px whatever is around the control. */
        private val CONTROLS = setOf<String?>("button", "input", "select", "textarea")
        private const val CONTROL_PX = 40.0 / 3

        /** Blink's two default sizes (FontBuilder::CheckForGenericFamilyChange). */
        private const val MONO_STEP = 13.0 / 16

        /** The text of `font-size: calc(…)` or `var(…)`, in any of its shapes. */
        fun expression(data: JsonElement?): String? {
            val size = data as? JsonObject ?: return null
            val original = size["original"]
            return text(size["expr"]) ?: text((original as? JsonObject)?.get("expr")) ?: text(original)?.takeIf { "var(" in it }
        }

        private fun text(e: JsonElement?) = (e as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
    }
}

package com.styleconverter.runtime.spacing

// Wave 57, lane L9 (U2) - what a box's ancestors contribute to its browser
// (UA sheet) block margins.
//
// WHY. HTML 15.3 writes those margins in em, and an em is the element's OWN
// font size (css-values-4 6.1.1), which may be relative to the inherited one.
// uaChildBlockEdges has taken that size since wave 46, but the collapse plan
// never passed it: css2/cascade/inherit-computed-002's `<p>` of 2em text got
// 16px margins where Chrome gives 32, so its box sat 16px too high.
//
// The plan and the nested-chain walk read a component tree, not the composed
// one, so the ancestors' part travels in this value.
//
// Twin: runtimes/swiftui/.../StyleEngine/spacing/UABlockEdgeContext.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.typography.UAElementFontRule

/** @property fontSizePx the font size a box in this context inherits. */
data class UaBlockEdgeContext(
    val fontSizePx: Float = UaBlockMarginFontBasis.UA_DEFAULT_FONT_SIZE_PX,
) {
    /** The context of [c]'s children. */
    fun inside(c: IRComponent): UaBlockEdgeContext = copy(fontSizePx = ownFontSizePx(c))

    /**
     * [c]'s static block margins with the UA defaults on undeclared edges, or
     * null when a declared one is not a plain non-negative length.
     *
     * @param enabled false hands back the declared edges (outside WPT capture).
     */
    fun edges(c: IRComponent, enabled: Boolean): CollapsedMargin? {
        // Auto, negative and relative margins are outside the collapse fold.
        val declared = BlockMarginCollapse.blockMarginsOrNull(
            MarginExtractor.extract(c.properties.map { it.type to it.data })
        ) ?: return null
        return uaChildBlockEdges(
            sourceTag = c._tag,
            propertyTypes = c.properties.map { it.type },
            declared = declared,
            enabled = enabled,
            ownFontSizePx = ownFontSizePx(c),
        )
    }

    /** [c]'s computed font size: declared, else the UA rule for its tag over the inherited one. */
    private fun ownFontSizePx(c: IRComponent): Float =
        UaBlockMarginFontBasis.ownFontSizePx(c.properties, fontSizePx, c._tag)
            // No readable declaration: h2 is 1.5em, plain blocks inherit.
            ?: ((UAElementFontRule.sizeMultiplier(c._tag)?.toFloat() ?: 1f) * fontSizePx)
}

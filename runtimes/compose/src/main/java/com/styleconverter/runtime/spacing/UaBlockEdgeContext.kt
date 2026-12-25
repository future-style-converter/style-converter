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

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.typography.UAElementFontRule

/**
 * @property fontSizePx the font size a box in this context inherits.
 * @property insideList some ancestor is a list (wave 57, L9 U5). HTML 15.3.7:
 *   `:is(ul, ol, dir, menu, dl) :is(ul, ol, ...)` has no block margins, at any
 *   depth below the outer list.
 */
data class UaBlockEdgeContext(
    val fontSizePx: Float = UaBlockMarginFontBasis.UA_DEFAULT_FONT_SIZE_PX,
    val insideList: Boolean = false,
) {
    /** The context of [c]'s children. */
    fun inside(c: IRComponent): UaBlockEdgeContext =
        UaBlockEdgeContext(ownFontSizePx(c), insideList || isList(c))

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
        // A nested list: the sheet's own rule is 0, so the declared edges stand.
        if (insideList && isList(c)) return declared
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

    companion object {
        /** The five list elements of the sheet's nesting rule. */
        private val LIST_TAGS = setOf("ul", "ol", "dir", "menu", "dl")

        /** Is [c] one of them? */
        fun isList(c: IRComponent): Boolean = c._tag?.lowercase() in LIST_TAGS

        /**
         * How many lists the composition is inside, the current element
         * included. A count, so that a list can take itself out again.
         */
        val LocalListDepth: ProvidableCompositionLocal<Int> = compositionLocalOf { 0 }

        /**
         * The context [c] itself sits in, for the renderer. [c]'s properties
         * are the merged ones there, resolved font size included, so only the
         * list ancestry has to come from the composition.
         *
         * @param depth [LocalListDepth] as read below [c]'s own provider.
         */
        fun above(c: IRComponent, depth: Int): UaBlockEdgeContext =
            UaBlockEdgeContext(insideList = depth > (if (isList(c)) 1 else 0))
    }
}

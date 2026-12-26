package com.styleconverter.runtime.content

// Wave 58 (L9 U8) — generated ::before text stands on its element's first line.
//
// CSS 2.1 §12.1 puts a ::before INSIDE the element, in front of its text and on
// the same line. ContentApplier composes it as a sibling in a Row, tops aligned.
// That is one line only while the element has no top margin: css-counter-styles/
// disclosure-styles has `p::before { content: "▸ " }`, a `<p>` has 1em of margin
// (HTML §15.3.3), and the triangle stood 16px above its paragraph. Aligned by
// baseline the two are one line, whatever stands above the text.
//
// iOS folds the ::before into the element's text (PseudoTextFold.swift), where the
// question does not come up; so this file has no Swift twin.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.spacing.UaBlockMarginFontBasis
import com.styleconverter.runtime.typography.text.TextExtractor

internal object PseudoFirstLine {

    /**
     * Must the wrapper align [component] and its ::before by baseline?
     *
     * Only when tops are not one line: the element has a top margin. The others
     * keep their Row as it is (the 28 passing cells named in BeforeAsOwnText).
     *
     * @param merged the inheritance-merged properties, for the writing mode.
     * @param uaMargins the UA sheet's margins are painted (WPT capture).
     */
    fun alignsByBaseline(component: IRComponent, merged: List<IRProperty>, uaMargins: Boolean): Boolean {
        // Without a line of its own there is no baseline to share.
        if (component._text.isNullOrEmpty() || !component.children.isNullOrEmpty()) return false
        // A Row's baseline runs across the page; a vertical line does not.
        val mode = TextExtractor.extractWritingModeConfig(merged.map { it.type to it.data })
        if (mode.isVertical) return false
        val declared = component.properties.lastOrNull { it.type in TOP_MARGINS }
        return if (declared != null) (ValueExtractors.extractDp(declared.data)?.value ?: 0f) > 0f
        else uaMargins && UaBlockMarginFontBasis.uaBlockMarginEm(component._tag) != null
    }

    private val TOP_MARGINS = setOf("MarginTop", "MarginBlockStart")
}

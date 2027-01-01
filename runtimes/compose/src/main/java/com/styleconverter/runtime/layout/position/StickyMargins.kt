package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.page.effectiveUaMargins
import com.styleconverter.runtime.spacing.MarginApplier
import com.styleconverter.runtime.spacing.MarginConfig
import com.styleconverter.runtime.spacing.MarginExtractor
import com.styleconverter.runtime.spacing.MarginInsets
import com.styleconverter.runtime.spacing.SpacingContext
import com.styleconverter.runtime.spacing.UaBlockEdgeContext
import com.styleconverter.runtime.spacing.declaresUaChildBottom
import com.styleconverter.runtime.spacing.declaresUaChildTop
import androidx.compose.ui.unit.dp

/**
 * Wave 63: the margins a sticky box has by CSS, also where they collapsed away: its margin box has to stay in its
 * block (css-position-3 §3.4). How the runtime draws them is another number (StickyNode).
 */
internal class StickyMargins private constructor(private val declared: MarginConfig, private val sheet: MarginInsets, private val rtl: Boolean) {
    private var width = Float.NaN
    private var last = MarginInsets.NONE

    /** In a block [width] css px wide, from which percentages count, those of the top too (CSS 2.2 §8.3); `auto` is 0. */
    fun of(width: Float): MarginInsets {
        if (width != this.width) {
            val own = MarginApplier.signedInsets(declared, SpacingContext(parentWidthPx = width), rtl)
            last = MarginInsets(own.left + sheet.left, own.top + sheet.top, own.right + sheet.right, own.bottom + sheet.bottom)
            this.width = width
        }
        return last
    }

    companion object {
        /** [fonts]: what its ancestors say about the browser's own margins, which are in em. */
        fun of(box: IRComponent, fonts: UaBlockEdgeContext, rtl: Boolean): StickyMargins {
            val types = box.properties.map { it.type }
            // A side without a declaration has the browser's margin: 16px round a `<p>`.
            val bare = fonts.edges(box.copy(properties = box.properties.filterNot { MarginExtractor.isMarginProperty(it.type) }), enabled = true)
            val across = effectiveUaMargins(box)
            return StickyMargins(MarginExtractor.extract(box.properties.map { it.type to it.data }), MarginInsets(
                left = across.left.dp, right = across.right.dp,
                top = (if (declaresUaChildTop(types)) 0f else bare?.topPx ?: 0f).dp,
                bottom = (if (declaresUaChildBottom(types)) 0f else bare?.bottomPx ?: 0f).dp), rtl)
        }
    }
}

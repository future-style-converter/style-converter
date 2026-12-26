package com.styleconverter.runtime.performance

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.styleconverter.runtime.borders.BordersFacade.BordersConfig
import com.styleconverter.runtime.borders.radius.EdgeBands
import com.styleconverter.runtime.borders.radius.RoundedBox
import com.styleconverter.runtime.borders.radius.clipToBox
import com.styleconverter.runtime.borders.sides.BorderSideConfig
import com.styleconverter.runtime.scrolling.OverflowConfig

/**
 * `contain: paint` (also in `content` and `strict`): nothing inside the box paints outside its
 * overflow clip edge (css-contain-2 §3.5). That edge is the padding edge, moved out by
 * `overflow-clip-margin` (css-overflow-4 §3.2) and curved with the border radius.
 *
 * WPT css-view-transitions/inline-child-with-filter: a blurred child ran on past the 40px margin of its
 * container, over the page. Chained inside the box's own background and border, so those are
 * not cut. Twin of iOS `StyleEngine/performance/PaintContainmentClip.swift`.
 */
internal object PaintContainmentClip {

    fun apply(
        modifier: Modifier, performance: PerformanceConfig, borders: BordersConfig, overflow: OverflowConfig,
    ): Modifier {
        if (!performance.contain.paint) return modifier
        return modifier.drawWithContent {
            val box = clipBox(size, this, layoutDirection, performance, borders, overflow)
            if (box == null) drawContent() else clipToBox(box) { this@drawWithContent.drawContent() }
        }
    }

    /** The clip edge of a [size] border box; null for a box that does not contain its paint. */
    fun clipBox(
        size: Size, density: Density, direction: LayoutDirection,
        performance: PerformanceConfig, borders: BordersConfig, overflow: OverflowConfig,
    ): RoundedBox? {
        if (!performance.contain.paint) return null
        val sides = borders.sides
        return with(density) {
            val margin = overflow.effectiveClipMargin.toPx()
            fun band(side: BorderSideConfig) =
                (if (side.hasBorder) side.width?.toPx() ?: 0f else 0f) - margin
            RoundedBox.borderBox(size, borders.radius, density, direction).inset(
                EdgeBands(band(sides.top), band(sides.end), band(sides.bottom), band(sides.start)))
        }
    }
}

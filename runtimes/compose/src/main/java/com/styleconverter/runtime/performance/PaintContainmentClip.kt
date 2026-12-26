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
import com.styleconverter.runtime.core.types.ValueExtractors.LineStyle
import com.styleconverter.runtime.scrolling.OverflowConfig

/**
 * `contain: paint` (also in `content` and `strict`): nothing inside the box paints outside its
 * overflow clip edge (css-contain-2 §3.5). That edge is the padding edge, moved out by
 * `overflow-clip-margin` (css-overflow-4 §3.2) and curved with the border radius.
 *
 * WPT css-view-transitions/inline-child-with-filter: a blurred child ran on past the 40px margin of its
 * container, over the page. Chained inside the box's own background and border, so those are
 * not cut. Twin of iOS `StyleEngine/performance/PaintContainmentClip.swift`.
 *
 * Wave 58 (L40): the same edge cuts the content of a box that clips its overflow. The runtime
 * cuts that at the border box and paints the border over it, which is enough until one can see
 * through the border: the child of WPT css-backgrounds/background-attachment-local/
 * attachment-local-clipping-color-6 stood between the two lines of its double border.
 */
internal object PaintContainmentClip {

    fun apply(
        modifier: Modifier, performance: PerformanceConfig, borders: BordersConfig, overflow: OverflowConfig,
    ): Modifier {
        if (!cuts(performance, borders, overflow)) return modifier
        return modifier.drawWithContent {
            val box = clipBox(size, this, layoutDirection, performance, borders, overflow)
            if (box == null) drawContent() else clipToBox(box) { this@drawWithContent.drawContent() }
        }
    }

    private fun cuts(performance: PerformanceConfig, borders: BordersConfig, overflow: OverflowConfig): Boolean =
        performance.contain.paint || (overflow.clipsBothAxes && overflow.effectiveClipMargin.value == 0f &&
            borders.sides.run { listOf(top, end, bottom, start) }.any(::showsWhatIsBehind))

    /** A border with gaps, or a colour that is not opaque. */
    private fun showsWhatIsBehind(side: BorderSideConfig): Boolean = side.hasBorder &&
        (side.style in GAPPED || (side.color?.alpha ?: 1f) < 1f)

    private val GAPPED = setOf(LineStyle.DOUBLE, LineStyle.DASHED, LineStyle.DOTTED)

    /** The clip edge of a [size] border box; null for a box whose content is not cut here. */
    fun clipBox(
        size: Size, density: Density, direction: LayoutDirection,
        performance: PerformanceConfig, borders: BordersConfig, overflow: OverflowConfig,
    ): RoundedBox? {
        if (!cuts(performance, borders, overflow)) return null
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

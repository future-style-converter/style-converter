package com.styleconverter.runtime.layout.grid

// Wave 61 (repair R2) — a stretched grid item stops at its `max-height`, which counts from its area
// (css-align-3 §6.1: the stretched size is clamped; css-grid-1 §9: the area is the containing block).
// The fill hands the box a fixed height, and the limit inside it could not cut that any more. The twin for the
// width is BlockFillMaxWidth; SwiftUI cuts in SizeApplier.

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.LengthUnit
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.variables.LengthShare
import com.styleconverter.runtime.sizing.BoxSizingKeyword
import com.styleconverter.runtime.sizing.SizingApplier
import com.styleconverter.runtime.sizing.SizingExtractor
import com.styleconverter.runtime.spacing.MarginApplier
import com.styleconverter.runtime.spacing.MarginExtractor
import com.styleconverter.runtime.spacing.SpacingContext
import kotlin.math.roundToInt

internal object GridAreaMaxHeight {

    /** The highest an item is in an area of [area] CSS px, its margins included; null without a limit. */
    fun limit(properties: List<IRProperty>, area: Float): Float? {
        val written = properties.filter { it.type == "MaxHeight" || it.type == "MaxBlockSize" }.ifEmpty { return null }
        val pairs = properties.map { it.type to it.data }
        val sizing = SizingExtractor.extractSizingConfig(pairs, wptCaptureMode = true)
        val max = sizing.maxHeight ?: sizing.maxBlockSize
        val px = when {
            max is LengthValue.Relative && max.unit == LengthUnit.PERCENT -> max.value.toFloat() / 100f * area
            max is LengthValue.Calc && '%' in max.expression -> LengthShare.px(max.expression, area)
            else -> SizingApplier.toDpOrNull(max, SpacingContext())?.value
        } ?: return null
        val margins = MarginApplier.resolvedInsets(MarginExtractor.extract(pairs))
        val band = if (sizing.boxSizing == BoxSizingKeyword.CONTENT_BOX) sizing.contentBoxInflateY else 0f
        // A least height wins (CSS 2.1 §10.7).
        val least = SizingApplier.toDpOrNull(sizing.minHeight ?: sizing.minBlockSize, SpacingContext())?.value ?: 0f
        return maxOf(px, least).coerceAtLeast(0f) + band + margins.top.value + margins.bottom.value
    }

    /** To chain before the fill. */
    fun modifier(properties: List<IRProperty>): Modifier {
        if (properties.none { it.type == "MaxHeight" || it.type == "MaxBlockSize" }) return Modifier
        return Modifier.layout { measurable, constraints ->
            val most = if (constraints.hasBoundedHeight) limit(properties, constraints.maxHeight / density) else null
            val cut = most?.let { (it * density).roundToInt().coerceAtLeast(constraints.minHeight) } ?: constraints.maxHeight
            val placeable = measurable.measure(if (cut < constraints.maxHeight) constraints.copy(maxHeight = cut) else constraints)
            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        }
    }
}

package com.styleconverter.runtime.images

// ── Wave 60 (U8) — a picture in the room it gets on a page ───────────────
//
// android-image-percent-max-width: `max-width: 100%` counts from the container, which
// is known only while measuring; the picture stayed as wide as its file. Here an
// auto-sized picture is cut to its share and keeps its ratio (CSS 2.1 §10.4).
// android-image-least-width: a picture sized in percent may be compressed to nothing
// (css-sizing-3 §5.2.2), so it asks for no least width; its widest is its own.
//
// Twin: ReplacedBoxSizing on SwiftUI, which knows the container before the layout.

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.types.LengthUnit
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.sizing.SizingConfig
import kotlin.math.roundToInt

/** The own size [used] (CSS px) of an auto-sized picture. With a [share] it is cut to the room, which the box has cut to that share. */
internal data class ReplacedPageSize(val used: ReplacedBoxSizing.UsedSize, val share: Float?) : LayoutModifier {

    private fun width(max: Int, density: Float): Int {
        val own = used.widthPx * density
        return (if (share == null || max == Constraints.Infinity) own else minOf(own, max.toFloat())).roundToInt()
    }

    private fun height(width: Int, density: Float): Int =
        (if (used.widthPx <= 0f) used.heightPx * density else width * used.heightPx / used.widthPx).roundToInt()

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        // A box that already has its width (it shrank to fit) hands it on as a fixed one.
        val w = if (constraints.hasFixedWidth && share != null) constraints.maxWidth.coerceAtMost((used.widthPx * density).roundToInt())
            else width(constraints.maxWidth, density)
        val h = height(w, density)
        val placeable = measurable.measure(Constraints.fixed(w, h))
        return layout(w.coerceIn(constraints.minWidth, constraints.maxWidth), h.coerceIn(constraints.minHeight, constraints.maxHeight)) {
            placeable.placeRelative(0, 0)
        }
    }

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int) = width(Constraints.Infinity, density)
    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int) =
        if (share != null) 0 else width(Constraints.Infinity, density)
    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int) = height(width(width, density), density)
    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int) = height(width(width, density), density)

    companion object {
        /** The percentage of `max-width`, 0..n, or null. */
        fun share(sizing: SizingConfig): Float? =
            ((sizing.maxWidth ?: sizing.maxInlineSize) as? LengthValue.Relative)
                ?.takeIf { it.unit == LengthUnit.PERCENT }?.let { it.value.toFloat() / 100f }

        /** Outside the box's own size: a width in percent asks for no least width. */
        fun yields(sizing: SizingConfig): Boolean =
            ((sizing.width ?: sizing.inlineSize) as? LengthValue.Relative)?.unit == LengthUnit.PERCENT || share(sizing) != null
    }
}

/** A percent-sized picture as wide as its file at most, and as slim as asked (css-sizing-3 §5.2.2). */
internal data class ReplacedYieldingWidth(val natural: ReplacedBoxSizing.UsedSize) : LayoutModifier {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
    }
    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int) = natural.widthPx.dp.roundToPx()
    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int) = 0
}

/** A picture with a height of its own is as wide as that makes it ([size]), also when it is asked without any height: a line
 *  took it for as wide as its file, and the next picture stood 50px too far to the right. */
internal data class ReplacedKnownWidth(val size: ReplacedBoxSizing.UsedSize) : LayoutModifier {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
    }
    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int) = size.widthPx.dp.roundToPx()
    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int) = size.widthPx.dp.roundToPx()
}

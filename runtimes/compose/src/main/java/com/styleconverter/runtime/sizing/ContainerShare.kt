package com.styleconverter.runtime.sizing

// ── Wave 60 — shares of the containing block, not of the room ────────────
//
// android-percent-width-minus-own-margin: `width: 46%` counts from the containing block
// (CSS 2.1 §10.2). The margins have already been taken off the constraints when the
// width is applied, so the box lost 46% of its own margins. [marginBand] gives them back.
//
// android-image-percent-max-width: `width: 240px; max-width: 100%` in a cell of 148px is
// 148px (§10.4). SizingApplier cuts a px width only by a px maximum, since the share is
// known while measuring. [ExactWidthUpTo] cuts it there.
//
// WPT capture only (SizingConfig.wptCaptureMode).

import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import com.styleconverter.runtime.core.types.LengthUnit
import com.styleconverter.runtime.core.types.LengthValue
import kotlin.math.roundToInt

internal object ContainerShare {

    /** The percentage of a `max-width: P%` beside a width in px, as 0..n; else null. */
    fun maximum(width: LengthValue?, max: LengthValue?, config: SizingConfig): Float? {
        if (!config.wptCaptureMode || width !is LengthValue.Exact) return null
        val share = (max as? LengthValue.Relative)?.takeIf { it.unit == LengthUnit.PERCENT } ?: return null
        return share.value.toFloat() / 100f
    }

    /** A percentage width as a part of what margins in per cent leave of the containing block. */
    fun ofRoom(width: LengthValue?, config: SizingConfig): LengthValue? =
        if (config.marginShare == 0f || width !is LengthValue.Relative || width.unit != LengthUnit.PERCENT) width
        else width.copy(value = width.value / (1 - config.marginShare))

    /** What a percentage width gets back of the box's own margins, in CSS px. */
    fun marginBand(width: LengthValue?, config: SizingConfig): Float {
        val share = (width as? LengthValue.Relative)?.takeIf { it.unit == LengthUnit.PERCENT } ?: return 0f
        return config.marginX * share.value.toFloat() / 100f
    }
}

/** [width], but at most [share] of the containing block, which is the room and the margins ([marginX]). */
internal data class ExactWidthUpTo(val width: Dp, val share: Float, val band: Dp, val marginX: Dp) : LayoutModifier {

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val limit = if (constraints.hasBoundedWidth) ((constraints.maxWidth + marginX.toPx()) * share + band.toPx()).roundToInt() else Int.MAX_VALUE
        val target = minOf(width.roundToPx(), limit).coerceAtLeast(0)
        val (child, reported) = ExactWidthOverflow.measureSpec(target, constraints.minWidth, constraints.maxWidth)
        val placeable = measurable.measure(constraints.copy(minWidth = child, maxWidth = child))
        return layout(reported, placeable.height) { placeable.placeRelative(0, 0) }
    }

    /** A picture asks for no least width (css-sizing-3 §5.2.2); it is the one content with a widest and no least one. */
    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int =
        if (measurable.minIntrinsicWidth(height) == 0 && measurable.maxIntrinsicWidth(height) > 0) 0 else width.roundToPx()

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int = width.roundToPx()
}

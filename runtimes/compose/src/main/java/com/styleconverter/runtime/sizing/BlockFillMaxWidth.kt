package com.styleconverter.runtime.sizing

// Wave 59 (lane L8, U2) — a block that fills its container stops at its `max-width`.
//
// CSS 2.1 §10.4: the used width is the tentative one, here the container's
// (§10.3.3), cut to `max-width`. The page's block fill hands the box a fixed width
// and SizingApplier's `widthIn` stands inside it, where it cannot cut any more, so
// a `max-width: 200px` block was as wide as the page, and an auto margin in it took
// free space that is not there. The cut has to come before the fill: this modifier
// lowers the room the fill sees, which holds the margins too. A block with a side
// margin `auto` keeps the old way: MarginApplier hugs it and places it in the whole
// container. SwiftUI resolves the fill and the maximum in one place (SizeApplier)
// and needs no twin.

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import com.styleconverter.runtime.core.types.LengthUnit
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.spacing.MarginApplier
import com.styleconverter.runtime.spacing.MarginExtractor
import com.styleconverter.runtime.spacing.MarginValue
import com.styleconverter.runtime.spacing.SpacingContext
import kotlinx.serialization.json.JsonElement
import kotlin.math.roundToInt

internal object BlockFillMaxWidth {

    /** The modifier to chain before the fill; the empty one without a maximum that is known here. */
    fun modifier(properties: List<Pair<String, JsonElement?>>): Modifier {
        if (properties.none { it.first == "MaxWidth" || it.first == "MaxInlineSize" }) return Modifier
        val sizing = SizingExtractor.extractSizingConfig(properties, wptCaptureMode = true)
        val max = sizing.maxWidth ?: sizing.maxInlineSize
        val percent = (max as? LengthValue.Relative)?.takeIf { it.unit == LengthUnit.PERCENT }
        val dp = if (percent == null) SizingApplier.toDpOrNull(max, SpacingContext()) ?: return Modifier else null
        val margins = MarginExtractor.extract(properties)
        if (listOf(margins.left, margins.right, margins.inlineStart, margins.inlineEnd).any { it == MarginValue.Auto }) return Modifier
        // The margins stand outside the maximum, and so do the padding and the border of a content box.
        val sides = MarginApplier.resolvedInsets(margins)
        val outside = sizing.contentBoxInflateX + sides.left.value + sides.right.value
        return Modifier.layout { measurable, constraints ->
            val limit = dp?.toPx() ?: roomOf(constraints)?.let { it * percent!!.value.toFloat() / 100f }
            val placeable = measurable.measure(cut(constraints, limit?.plus(outside * density)))
            layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
        }
    }

    private fun roomOf(c: Constraints): Int? = c.maxWidth.takeIf { c.hasBoundedWidth }

    /** [c] with at most [limit] px of width; a minimum from outside still wins. */
    internal fun cut(c: Constraints, limit: Float?): Constraints {
        val max = (limit ?: return c).roundToInt().coerceAtLeast(c.minWidth)
        return if (max >= c.maxWidth) c else c.copy(maxWidth = max)
    }
}

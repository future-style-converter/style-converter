package com.styleconverter.runtime.sizing

// Wave 59 (lane L8, U2) — a block that fills its container stops at its `max-width`.
//
// CSS 2.1 §10.4: the used width is the tentative one, here the container's
// (§10.3.3), cut to `max-width`. The page's block fill hands the box a fixed width
// and SizingApplier's `widthIn` stands inside it, where it cannot cut any more, so
// a `max-width: 200px` block was as wide as the page, and an auto margin in it took
// free space that is not there. The cut has to come before the fill: this modifier
// lowers the room the fill sees, which holds the margins too. A block with a side
// margin `auto` whose caller names no side keeps the old way: MarginApplier hugs it
// and places it in the whole container. With one (wave 60, KnownWidth) the free room
// goes to that side, after the box has filled up to its maximum. SwiftUI resolves the fill and the maximum in one place (SizeApplier)
// and needs no twin.

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import com.styleconverter.runtime.core.types.LengthUnit
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.variables.LengthShare
import com.styleconverter.runtime.spacing.MarginApplier
import com.styleconverter.runtime.spacing.MarginExtractor
import com.styleconverter.runtime.spacing.MarginValue
import com.styleconverter.runtime.spacing.SpacingContext
import kotlinx.serialization.json.JsonElement
import kotlin.math.roundToInt

internal object BlockFillMaxWidth {

    /** The same in front of a box that shrinks to its content, for a maximum in per cent: only the container knows it. */
    fun share(properties: List<Pair<String, JsonElement?>>): Modifier {
        val max = properties.lastOrNull { it.first == "MaxWidth" || it.first == "MaxInlineSize" } ?: return Modifier
        val isShare = (SizingExtractor.extractSizingConfig(listOf(max), wptCaptureMode = true).let { it.maxWidth ?: it.maxInlineSize } as? LengthValue.Relative)?.unit == LengthUnit.PERCENT
        return if (isShare) modifier(properties, autoSide = 0f) else Modifier
    }

    /** The modifier to chain before the fill; the empty one without a maximum that is known here. */
    fun modifier(properties: List<Pair<String, JsonElement?>>, autoSide: Float? = null): Modifier {
        if (properties.none { it.first == "MaxWidth" || it.first == "MaxInlineSize" }) return Modifier
        val sizing = SizingExtractor.extractSizingConfig(properties, wptCaptureMode = true)
        val max = sizing.maxWidth ?: sizing.maxInlineSize
        val percent = (max as? LengthValue.Relative)?.takeIf { it.unit == LengthUnit.PERCENT }
        // Wave 61: an expression with a share is one of the room too; without a container it counted from the page.
        val mixed = (max as? LengthValue.Calc)?.expression?.takeIf { '%' in it }
        val dp = if (percent == null && mixed == null) SizingApplier.toDpOrNull(max, SpacingContext()) ?: return Modifier else null
        val margins = MarginExtractor.extract(properties)
        val auto = listOf(margins.left, margins.right, margins.inlineStart, margins.inlineEnd).any { it == MarginValue.Auto }
        if (auto && autoSide == null) return Modifier
        // The margins stand outside the maximum, and so do the padding and the border of a content box.
        val sides = MarginApplier.resolvedInsets(margins)
        val outside = sizing.contentBoxInflateX + sides.left.value + sides.right.value
        return Modifier.layout { measurable, constraints ->
            val limit = dp?.toPx() ?: roomOf(constraints)?.let { room ->
                if (mixed != null) LengthShare.px(mixed, room / density)?.times(density) else room * percent!!.value.toFloat() / 100f
            }
            val placeable = measurable.measure(cut(constraints, limit?.plus(outside * density)))
            // Wave 60: what the maximum leaves goes to the `auto` margins (§10.3.3), if there are any.
            // At side 0 too: in a right-to-left block a box without the room would stand at the right.
            val free = if (auto && constraints.hasBoundedWidth)
                (constraints.maxWidth - placeable.width).coerceAtLeast(0) else 0
            layout(placeable.width + free, placeable.height) { placeable.place((free * (autoSide ?: 0f)).roundToInt(), 0) }
        }
    }

    private fun roomOf(c: Constraints): Int? = c.maxWidth.takeIf { c.hasBoundedWidth }

    /** [c] with at most [limit] px of width; a minimum from outside still wins. */
    internal fun cut(c: Constraints, limit: Float?): Constraints {
        val max = (limit ?: return c).roundToInt().coerceAtLeast(c.minWidth)
        return if (max >= c.maxWidth) c else c.copy(maxWidth = max)
    }
}

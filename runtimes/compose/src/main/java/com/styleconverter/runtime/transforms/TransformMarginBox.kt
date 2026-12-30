package com.styleconverter.runtime.transforms

// Wave 58 (lane L24, U3) — transform-origin counts from the BORDER box
// (css-transforms-1 §4), but the transform node also holds the margins, which
// the layout step chains inside it. So `margin: 200px; rotate(...)` turned
// around the middle of box + margins, and that box was also cut to the width of
// the parent (WPT background-attachment-fixed-inside-transform-1: 20px right
// and 150px down). This closes the MARGIN limit TransformPivot named.
//
// Values only, no Modifier: every route of TransformApplier already reads the
// origin and the shift, so correcting those two corrects all of them.

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.spacing.MarginInsets

internal object TransformMarginBox {

    /**
     * [config] and [shift] with the pivot moved from the margin box to the
     * border box. [margins] are the applied margins WITH their sign, [width] the
     * border-box width when the sizing step paints an exact one (it may be wider
     * than the node, which stops at the parent's width). Unchanged without margins,
     * and when nothing turns, scales or moves by a share of the box.
     */
    fun conjugate(
        config: TransformConfig, shift: DpOffset, margins: MarginInsets, width: Dp?,
    ): Pair<TransformConfig, DpOffset> {
        if (margins.isZero) return config to shift
        return pivoted(moved(config, margins, width), shift, margins, width)
    }

    /**
     * Wave 61 — `translate(50%)` is half of the border box too (css-transforms-1 §8), but every route takes
     * the fraction of the node. The part of the margins goes into the pixels beside it.
     */
    private fun moved(config: TransformConfig, margins: MarginInsets, width: Dp?): TransformConfig {
        val across = margins.left.coerceAtLeast(0.dp) + margins.right.coerceAtLeast(0.dp)
        val down = margins.top.coerceAtLeast(0.dp) + margins.bottom.coerceAtLeast(0.dp)
        // With an exact width the share is pixels already: nothing is left for the node.
        fun x(part: Float): Pair<Dp, Float> = if (width != null) width * part to 0f else across * -part to part
        fun moved(fn: TransformFunction): TransformFunction {
            if (fn !is TransformFunction.Translate || fn.xFraction == 0f && fn.yFraction == 0f) return fn
            val (px, part) = if (fn.xText != null) 0.dp to fn.xFraction else x(fn.xFraction)
            return fn.copy(x = fn.x + px, y = if (fn.yText != null) fn.y else fn.y - down * fn.yFraction, xFraction = part,
                xText = fn.xText?.let { without(across, width, it) }, yText = fn.yText?.let { without(down, null, it) })
        }
        val own = config.translateXFraction?.takeIf { config.translateXText == null }?.let(::x)
        return config.copy(
            functions = config.functions.map(::moved),
            translateX = own?.let { (config.translateX ?: 0.dp) + it.first } ?: config.translateX,
            translateXFraction = if (own != null) own.second else config.translateXFraction,
            translateXText = config.translateXText?.let { without(across, width, it) },
            translateY = config.translateYFraction?.takeIf { config.translateYText == null }?.let { (config.translateY ?: 0.dp) - down * it } ?: config.translateY,
            translateYText = config.translateYText?.let { without(down, null, it) })
    }

    private val SHARE = Regex("-?[0-9]*\\.?[0-9]+%")

    /** `clamp(1ch, 50%, 3ch)` of a node that is [margins] larger than the box: every share gives its part of them back.
     *  With the [exact] size of the box the shares are pixels already. */
    private fun without(margins: Dp, exact: Dp?, text: String): String = SHARE.replace(text) {
        val part = it.value.dropLast(1).toFloat() / 100
        if (exact != null) "${plain(exact.value * part)}px" else "(${it.value} - ${plain(margins.value * part)}px)"
    }

    private fun plain(v: Float): String = v.toBigDecimal().toPlainString()

    private fun pivoted(config: TransformConfig, shift: DpOffset, margins: MarginInsets, width: Dp?): Pair<TransformConfig, DpOffset> {
        if (!pivots(config)) return config to shift
        val x = axis(config.originXDp, config.originX, margins.left, margins.right, width)
        // A negative BLOCK margin lies outside the transform node (MarginApplier.applyBlockPull): only positive ones count.
        val top = margins.top.coerceAtLeast(0.dp)
        val y = axis(config.originYDp, config.originY, top, margins.bottom.coerceAtLeast(0.dp), null)
        return config.copy(originXDp = x.first, originYDp = y.first) to
            DpOffset(shift.x + x.second, shift.y + y.second)
    }

    /** One axis: the length origin (null = keep the fraction of the node) and the extra shift. */
    private fun axis(originDp: Dp?, fraction: Float, start: Dp, end: Dp, exact: Dp?): Pair<Dp?, Dp> {
        fun pos(v: Dp) = v.coerceAtLeast(0.dp)
        // MarginApplier: a positive margin pads, a negative one is an offset.
        val left = pos(start) + (start - pos(start)) - (end - pos(end))
        return when {
            originDp != null -> originDp to left
            exact != null -> exact * fraction to left
            // The node is border box + both pads, and the pivot takes `fraction` of it.
            else -> null to left - (pos(start) + pos(end)) * fraction
        }
    }

    /** Does any part of the transform depend on where the origin is? */
    private fun pivots(c: TransformConfig): Boolean =
        c.rotate != null || c.rotateX != null || c.rotateY != null || c.rotate3d != null || c.hasScale || c.hasSkew ||
            c.functions.any {
                it !is TransformFunction.Translate && it !is TransformFunction.TranslateX &&
                    it !is TransformFunction.TranslateY && it !is TransformFunction.TranslateZ &&
                    it !is TransformFunction.None
            }
}

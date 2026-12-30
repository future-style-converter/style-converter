package com.styleconverter.runtime.borders.radius

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.variables.SideShare

/**
 * Configuration for border radius on all four corners.
 *
 * CSS border-*-radius accepts *two* values per corner — an x-axis radius
 * followed by a y-axis radius — producing elliptical corners. The IR
 * encodes each corner as {"horizontal": IRLength, "vertical": IRLength}
 * (parsed in src/main/kotlin/app/parsing/css/properties/longhands/borders/radius/).
 *
 * We store each corner as an (x, y) pair of Dp. When x == y the corner is
 * circular (the common case), and [isCircular] is true so the applier can
 * take the fast path using [androidx.compose.foundation.shape.RoundedCornerShape].
 * When x != y the applier uses a custom Shape that draws elliptical corners.
 *
 * Start/end naming aligns with Compose's corner naming: topStart = top-left, topEnd = top-right,
 * bottomEnd = bottom-right, bottomStart = bottom-left. Only when [flowRelative] do left and
 * right swap in RTL. Painters ask [startIsLeft] and never the layout direction itself.
 */
data class BorderRadiusConfig(
    // Each corner is a (horizontal, vertical) radius pair. x==y means a
    // circular corner; x!=y means elliptical. Defaults are 0 (square).
    val topStart: Pair<Dp, Dp> = 0.dp to 0.dp,
    val topEnd: Pair<Dp, Dp> = 0.dp to 0.dp,
    val bottomEnd: Pair<Dp, Dp> = 0.dp to 0.dp,
    val bottomStart: Pair<Dp, Dp> = 0.dp to 0.dp,
    // PERCENTAGE radii, one nullable fraction (0..1) per axis per corner.
    // css-backgrounds-3 §4.4: a percentage horizontal radius refers to the
    // WIDTH of the border box and a vertical one to its HEIGHT — both only
    // known at paint time, so percentages ride along as fractions and the
    // applier's Shape resolves them against the laid-out size. When an
    // axis fraction is non-null it WINS over the Dp in the pair above
    // (the extractor writes a 0.dp placeholder there). This is what makes
    // `border-radius: 50%` on an unsized box render as a full ellipse
    // (Borders_Decorated: web ellipse vs Android's old plain rectangle,
    // SSIM 0.7746 — percent radii used to be dropped entirely when the IR
    // carried no Width/Height to resolve against). Wave 61: a share beside a
    // length (`calc(50% - 8px)`) rides along the same way (SideShare).
    val topStartFraction: Pair<SideShare?, SideShare?> = null to null,
    val topEndFraction: Pair<SideShare?, SideShare?> = null to null,
    val bottomEndFraction: Pair<SideShare?, SideShare?> = null to null,
    val bottomStartFraction: Pair<SideShare?, SideShare?> = null to null,
    // css-borders-4 `corner-*-shape`: how each of those corners is bent.
    val shapes: CornerShapes = CornerShapes(),
    /**
     * Wave 58 (L44): the corners were declared with the flow-relative names only
     * (`border-start-start-radius`, css-logical-1 §4.5). `border-top-left-radius` rounds the
     * top LEFT corner in right-to-left text too (css-backgrounds-3 §4.1).
     */
    val flowRelative: Boolean = false,
) {
    /** Does `start` mean left for a box laid out in this direction? */
    fun startIsLeft(ltr: Boolean): Boolean = ltr || !flowRelative

    /** Some corner is not a quarter ellipse, so no rounded rectangle can draw the box. */
    val isShaped: Boolean
        get() = hasRadius && !shapes.isRound

    /** True when any corner carries a paint-time percentage axis. */
    val hasFraction: Boolean
        get() = listOf(topStartFraction, topEndFraction, bottomEndFraction, bottomStartFraction)
            .any { it.first != null || it.second != null }

    /**
     * True if any corner has a non-zero radius on either axis (fixed Dp or
     * percentage). The applier short-circuits when this is false so we
     * don't allocate a Shape for square-cornered elements.
     */
    val hasRadius: Boolean
        get() = topStart.first > 0.dp || topStart.second > 0.dp ||
                topEnd.first > 0.dp || topEnd.second > 0.dp ||
                bottomEnd.first > 0.dp || bottomEnd.second > 0.dp ||
                bottomStart.first > 0.dp || bottomStart.second > 0.dp ||
                hasFraction

    /**
     * True when every corner is circular (x == y on every corner). When
     * true (and no percentage axes are present) the applier can use
     * RoundedCornerShape instead of a custom Shape.
     */
    val isCircular: Boolean
        get() = topStart.first == topStart.second &&
                topEnd.first == topEnd.second &&
                bottomEnd.first == bottomEnd.second &&
                bottomStart.first == bottomStart.second

    companion object {
        val NONE = BorderRadiusConfig()
    }
}

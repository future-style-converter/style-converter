// typography/inline — wave 59 (lane L3): `backdrop-filter` on an inline box.
package com.styleconverter.runtime.typography.inline

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.LayoutDirection
import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.borders.radius.BorderRadiusConfig
import com.styleconverter.runtime.borders.radius.CornerShapeOutline
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.effects.backdrop.BackdropBorderBox
import com.styleconverter.runtime.effects.backdrop.BackdropChain
import com.styleconverter.runtime.effects.backdrop.BackdropClipGeometry
import com.styleconverter.runtime.effects.backdrop.BackdropPainter
import com.styleconverter.runtime.effects.backdrop.BackdropPass
import com.styleconverter.runtime.effects.backdrop.BackdropPassCoordinator
import com.styleconverter.runtime.effects.filter.FilterExtractor
import com.styleconverter.runtime.effects.filter.FilterFunction

/**
 * filter-effects-2 §2 filters what lies under the border box. For a box in
 * several pieces Chrome takes the one rectangle around all of them, with the
 * corners of that rectangle: in its picture of filter-effects/backdrop-filter-
 * border-radius-change the letter beside the short first line is blurred too.
 *
 * Limit: the first pass leaves out the whole paragraph, not only this box, so a
 * box over its own neighbours' letters would not filter them.
 * Twin: InlineBackdrop.swift.
 */
internal object InlineBackdrop {

    /** One box: its [chain], and the rectangle around its pieces in the text's own px. */
    class Patch(val chain: BackdropChain, val radius: BorderRadiusConfig, val around: Rect)

    /** The filter [properties] declare, or null for none and for one the pass cannot draw. */
    fun chain(properties: List<IRProperty>): BackdropChain? {
        val pairs = properties.filter { it.type == "BackdropFilter" }.map { it.type to it.data }
        if (pairs.isEmpty()) return null
        val filters = FilterExtractor.extractFilterConfig(pairs).backdropFilters
        val chain = BackdropChain.of(filters)
        // opacity(), drop-shadow() and url() have no step; BackdropChain then refuses the whole list.
        val refused = chain == null && filters.any { it is FilterFunction.Opacity || it is FilterFunction.DropShadow || it is FilterFunction.Url }
        if (refused) PropertyTracker.markUnhandled("BackdropFilter::inline box (a function without a step)")
        return chain
    }

    /** The rectangle around [pieces], each `left, top, width`, all [height] high. */
    fun around(pieces: List<Triple<Float, Float, Float>>, height: Float): Rect? =
        if (pieces.isEmpty()) null else Rect(
            pieces.minOf { it.first }, pieces.minOf { it.second },
            pieces.maxOf { it.first + it.third }, pieces.maxOf { it.second } + height)

    /** Draws the patches under the text, in the second pass of BackdropPassCoordinator. */
    fun behind(patches: DrawScope.() -> List<Patch>): Modifier {
        val coordinator = BackdropPassCoordinator.current
        // Outside of a two-pass picture nothing can be sampled, as in FilterApplier.
        if (!coordinator.enabled) return Modifier
        var at = Offset.Unspecified
        return Modifier
            .onGloballyPositioned { at = it.positionInWindow() }
            .drawWithContent {
                val pass = coordinator.pass
                val image = coordinator.backdrop
                if (pass == BackdropPass.SAMPLE) return@drawWithContent
                val origin = at - coordinator.canvasOriginInWindow
                if (image != null && at != Offset.Unspecified) for (p in patches()) {
                    val box = BackdropBorderBox(p.around.left, p.around.top, p.around.width, p.around.height)
                    BackdropPainter.paint(
                        scope = this, backdrop = image,
                        elemLeftPx = Math.round(origin.x + box.localLeft), elemTopPx = Math.round(origin.y + box.localTop),
                        box = box, chain = p.chain, framePx = coordinator.framePx,
                        radii = BackdropClipGeometry.resolve(
                            p.radius, box.width, box.height, dpToPx = { it.toPx() }, isLtr = layoutDirection == LayoutDirection.Ltr),
                        // A scooped or bevelled corner cuts the patch as it cuts the box.
                        shapedBox = if (!p.radius.isShaped) null else CornerShapeOutline.path(
                            p.radius, p.around, inset = 0f, density = this, ltr = layoutDirection == LayoutDirection.Ltr),
                    )
                }
                drawContent()
            }
    }
}

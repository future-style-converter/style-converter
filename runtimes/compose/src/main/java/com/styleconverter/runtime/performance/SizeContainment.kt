package com.styleconverter.runtime.performance

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * SizeContainment — css-contain-2 §3.1 "Size Containment" for `contain: size`
 * and `contain: strict` (wave-56 lane L19, unit U3), and css-contain-3 §2.2
 * for `contain: inline-size` (wave-57 lane L10, unit U3).
 *
 * The spec: a size-contained box is sized "as if it had no contents". The
 * contents are still laid out and still painted (they may overflow); they just
 * stop counting towards the box's automatic size. So a box with
 * `position: absolute; contain: strict; border: 50px solid` and any text in it
 * is a 100×100 square, whatever the text measures
 * (css-contain/contain-animation-001).
 *
 * How: one layout modifier at the INNERMOST end of the box's chain (inside
 * padding and borders). It measures the content normally and reports the
 * smallest size its constraints allow — 0 for a shrink-wrapped axis, and still
 * the full size for an axis the chain has already fixed or stretched.
 *
 * `contain: inline-size` does the same on the inline axis alone: a
 * `width: fit-content` flex box with 50px side borders is a 100px square however
 * wide its item is (css-contain/contain-inline-size-flex, -grid). In a vertical
 * writing mode that axis is the HEIGHT. `contain-intrinsic-inline-size` replaces
 * the 0 (css-sizing-4 §5.1): contain-inline-size-intrinsic's two boxes are 100
 * and 50 px long whatever is in them.
 *
 * Byte-parallel twin of Swift StyleEngine/performance/SizeContainment.swift.
 *
 * Deliberately NOT handled here, so those boxes keep their old behaviour:
 *  - `contain-intrinsic-*` with `size`, and `aspect-ratio` — both give a
 *    contained box a size other than 0 (css-sizing-4 §5.1, §4);
 *  - the line breaks of inline-size-contained TEXT: the content is measured with
 *    the room it had before, not re-broken at the contained width;
 *  - an INHERITED vertical writing mode: only the box's own is read;
 *  - the width of a box that is not shrink-to-fit (see [shrinksToFit]).
 */
object SizeContainment {

    /** Which axes ignore the content, and the size (css px) each reports in its
     *  place. Never both false: [axes] answers null. */
    data class Axes(
        val width: Boolean,
        val height: Boolean,
        val widthPx: Double = 0.0,
        val heightPx: Double = 0.0,
    )

    /**
     * Wave 60 — the size a contained box takes its content to have (css-sizing-4 §5.2 `contain-intrinsic-*`), in css
     * px: across, then down; 0 without a declaration. `auto <length>` is the length: nothing was drawn before.
     */
    internal fun intrinsic(props: List<IRProperty>): Pair<Double, Double> {
        fun px(data: JsonElement?): Double? = ValueExtractors.extractDp(data)?.value?.toDouble()
            ?: ((data as? JsonObject)?.get("length"))?.let { ValueExtractors.extractDp(it)?.value?.toDouble() }
        val vertical = (keyword(props, "WritingMode") ?: "HORIZONTAL_TB") != "HORIZONTAL_TB"
        var across = 0.0
        var down = 0.0
        props.forEach { p ->
            when (p.type) {
                "ContainIntrinsicSize" -> {
                    val o = p.data as? JsonObject
                    across = px(o?.get("width") ?: o) ?: 0.0
                    down = px(o?.get("height") ?: o?.get("width") ?: o) ?: 0.0
                }
                "ContainIntrinsicWidth" -> across = px(p.data) ?: 0.0
                "ContainIntrinsicHeight" -> down = px(p.data) ?: 0.0
                "ContainIntrinsicInlineSize" -> px(p.data).let { if (vertical) down = it ?: 0.0 else across = it ?: 0.0 }
                "ContainIntrinsicBlockSize" -> px(p.data).let { if (vertical) across = it ?: 0.0 else down = it ?: 0.0 }
            }
        }
        return across to down
    }

    /** css-contain-2 §4.1: the content of such a box is skipped, neither measured nor painted. */
    internal fun skips(props: List<IRProperty>): Boolean = keyword(props, "ContentVisibility") == "HIDDEN"

    /** The atomic inline-level displays, which CSS 2.1 §10.3.9 shrinks to fit. */
    private val ATOMIC_INLINE = setOf("INLINE_BLOCK", "INLINE_FLEX", "INLINE_GRID")

    /** Sizing keywords that ask for the content's own width. */
    private val CONTENT_WIDTHS = setOf("FIT_CONTENT", "MIN_CONTENT", "MAX_CONTENT")

    /**
     * The contained axes of [component], or null when nothing changes. PURE,
     * so the JVM suite pins it against real converted documents.
     *
     * Null for a box with no content: its content size is 0 already, and
     * leaving its chain alone keeps every such capture byte-identical.
     */
    fun axes(component: IRComponent): Axes? {
        val props = component.properties
        // Cheap exit first: almost no component declares `contain`.
        val skipped = skips(props)
        if (!skipped && props.none { it.type == "Contain" }) return null
        // One owner for the token table (strict → size + layout + paint + style).
        val contain = PerformanceExtractor
            .extractPerformanceConfig(props.map { it.type to it.data }).contain
        // `size` already covers the inline axis, so the narrower token is asked second.
        if (!contain.size && !skipped) return if (contain.inlineSize) inlineAxis(component) else null
        // The ratio of the box answers for its automatic size.
        if (props.any { it.type == "AspectRatio" }) return null
        val (across, down) = intrinsic(props)
        if (across == 0.0 && down == 0.0 && component._text.isNullOrEmpty() && component.children.isNullOrEmpty()) return null
        // A definite axis is sized by its declaration, not by its content.
        val height = !ComponentRenderer.hasDefiniteSize(props, widthAxis = false)
        val width = !ComponentRenderer.hasDefiniteSize(props, widthAxis = true) && shrinksToFit(props)
        return if (width || height) Axes(width, height, across, down) else null
    }

    /**
     * css-contain-3 §2.2 — the one axis `contain: inline-size` contains.
     * A horizontal box: its width, when that is shrink-to-fit. A vertical box:
     * its height, when that is a content keyword (an auto height is the
     * orthogonal flow's fill, not a content size).
     */
    private fun inlineAxis(component: IRComponent): Axes? {
        val props = component.properties
        if (props.any { it.type == "AspectRatio" || it.type == "ContainIntrinsicSize" }) return null
        val vertical = (keyword(props, "WritingMode") ?: "HORIZONTAL_TB") != "HORIZONTAL_TB"
        val contained = if (vertical) keyword(props, "Height", "BlockSize") in CONTENT_WIDTHS
            else !ComponentRenderer.hasDefiniteSize(props, widthAxis = true) && shrinksToFit(props)
        if (!contained) return null
        // §5.1: the declared intrinsic size stands in for the content; without one, 0.
        val physical = if (vertical) "ContainIntrinsicHeight" else "ContainIntrinsicWidth"
        val declared = props.lastOrNull { it.type == "ContainIntrinsicInlineSize" || it.type == physical }
        val px = if (declared == null) 0.0
            else ValueExtractors.extractDp(declared.data)?.value?.toDouble() ?: return null
        // An empty box is 0 long already: no node, so its capture cannot move.
        val empty = component._text.isNullOrEmpty() && component.children.isNullOrEmpty()
        if (empty && px == 0.0) return null
        return if (vertical) Axes(width = false, height = true, heightPx = px)
            else Axes(width = true, height = false, widthPx = px)
    }

    /** The LAST declaration of any of [types] as an upper-case, underscore keyword. */
    private fun keyword(props: List<IRProperty>, vararg types: String): String? =
        props.lastOrNull { it.type in types }
            ?.let { ValueExtractors.extractKeyword(it.data)?.uppercase()?.replace('-', '_') }

    /** Is the automatic width of this box taken from its content? A block-level
     *  box in normal flow fills its container instead (CSS 2.1 §10.3.3), so its
     *  width must not be contained. Covers out-of-flow boxes (§10.3.7), floats
     *  (§10.3.5), atomic inlines (§10.3.9) and the content-sizing keywords; a
     *  flex or grid ITEM is not recognised and keeps its content width. */
    private fun shrinksToFit(props: List<IRProperty>): Boolean =
        keyword(props, "Position") in setOf("ABSOLUTE", "FIXED") ||
            (keyword(props, "Float") ?: "NONE") != "NONE" ||
            keyword(props, "Display") in ATOMIC_INLINE ||
            keyword(props, "Width", "InlineSize") in CONTENT_WIDTHS

    /** The size the box is told its content has. `constrain*` lifts 0 to the
     *  axis minimum, which is what keeps a stretched or floored axis at its
     *  size. [containedW] / [containedH] are the contained sizes in device px.
     *  Split out of the modifier so the JVM suite can pin it. */
    internal fun reportedSize(axes: Axes, constraints: Constraints, contentW: Int, contentH: Int,
                              containedW: Int = 0, containedH: Int = 0): IntSize =
        IntSize(
            if (axes.width) constraints.constrainWidth(containedW) else contentW,
            if (axes.height) constraints.constrainHeight(containedH) else contentH,
        )

    /** The modifier for [component]'s content end; the empty [Modifier] — no
     *  node at all — when no axis is contained. */
    fun contentModifier(component: IRComponent): Modifier {
        val skipped = if (skips(component.properties)) Modifier.drawWithContent { } else Modifier
        val axes = axes(component) ?: return skipped
        return skipped.layout { measurable, constraints ->
            // The content is laid out exactly as before; only the REPORTED size
            // changes.
            val placeable = measurable.measure(constraints)
            val size = reportedSize(axes, constraints, placeable.width, placeable.height,
                // One css px is one dp in this runtime.
                axes.widthPx.dp.roundToPx(), axes.heightPx.dp.roundToPx())
            // Content starts at the box's top-left corner and may overflow.
            layout(size.width, size.height) { placeable.place(0, 0) }
        }
    }
}

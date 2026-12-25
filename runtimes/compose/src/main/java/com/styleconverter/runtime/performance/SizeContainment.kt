package com.styleconverter.runtime.performance

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.types.ValueExtractors

/**
 * SizeContainment — css-contain-2 §3.1 "Size Containment" for `contain: size`
 * and `contain: strict` (wave-56 lane L19, unit U3).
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
 * Byte-parallel twin of Swift StyleEngine/performance/SizeContainment.swift.
 *
 * Deliberately NOT handled here, so those boxes keep their old behaviour:
 *  - `contain: inline-size` — two passing css-contain tests show a wrong
 *    picture that this would change; it needs its own measurement;
 *  - `contain-intrinsic-*` and `aspect-ratio` — both give a contained box a
 *    size other than 0 (css-sizing-4 §5.1, §4), which this file does not know;
 *  - the width of a box that is not shrink-to-fit (see [shrinksToFit]).
 */
object SizeContainment {

    /** Which axes ignore the content. Never both false: [axes] answers null. */
    data class Axes(val width: Boolean, val height: Boolean)

    /** Properties that give a contained box a non-zero automatic size. */
    private val SIZE_GIVING_TYPES = setOf(
        "ContainIntrinsicSize", "ContainIntrinsicWidth", "ContainIntrinsicHeight",
        "ContainIntrinsicInlineSize", "ContainIntrinsicBlockSize", "AspectRatio",
    )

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
        if (props.none { it.type == "Contain" }) return null
        // One owner for the token table (strict → size + layout + paint + style).
        val contain = PerformanceExtractor
            .extractPerformanceConfig(props.map { it.type to it.data }).contain
        if (!contain.size) return null
        if (component._text.isNullOrEmpty() && component.children.isNullOrEmpty()) return null
        if (props.any { it.type in SIZE_GIVING_TYPES }) return null
        // A definite axis is sized by its declaration, not by its content.
        val height = !ComponentRenderer.hasDefiniteSize(props, widthAxis = false)
        val width = !ComponentRenderer.hasDefiniteSize(props, widthAxis = true) && shrinksToFit(props)
        return if (width || height) Axes(width, height) else null
    }

    /** Is the automatic width of this box taken from its content? A block-level
     *  box in normal flow fills its container instead (CSS 2.1 §10.3.3), so its
     *  width must not be contained. Covers out-of-flow boxes (§10.3.7), floats
     *  (§10.3.5), atomic inlines (§10.3.9) and the content-sizing keywords; a
     *  flex or grid ITEM is not recognised and keeps its content width. */
    private fun shrinksToFit(props: List<IRProperty>): Boolean {
        // The LAST declaration wins, as in the rest of the runtime.
        fun kw(vararg types: String): String? = props.lastOrNull { it.type in types }
            ?.let { ValueExtractors.extractKeyword(it.data)?.uppercase()?.replace('-', '_') }
        return kw("Position") in setOf("ABSOLUTE", "FIXED") ||
            (kw("Float") ?: "NONE") != "NONE" ||
            kw("Display") in ATOMIC_INLINE ||
            kw("Width", "InlineSize") in CONTENT_WIDTHS
    }

    /** The size the box is told its content has. `constrain*` lifts 0 to the
     *  axis minimum, which is what keeps a stretched or floored axis at its
     *  size. Split out of the modifier so the JVM suite can pin it. */
    internal fun reportedSize(axes: Axes, constraints: Constraints, contentW: Int, contentH: Int): IntSize =
        IntSize(
            if (axes.width) constraints.constrainWidth(0) else contentW,
            if (axes.height) constraints.constrainHeight(0) else contentH,
        )

    /** The modifier for [component]'s content end; the empty [Modifier] — no
     *  node at all — when no axis is contained. */
    fun contentModifier(component: IRComponent): Modifier {
        val axes = axes(component) ?: return Modifier
        return Modifier.layout { measurable, constraints ->
            // The content is laid out exactly as before; only the REPORTED size
            // changes.
            val placeable = measurable.measure(constraints)
            val size = reportedSize(axes, constraints, placeable.width, placeable.height)
            // Content starts at the box's top-left corner and may overflow.
            layout(size.width, size.height) { placeable.place(0, 0) }
        }
    }
}

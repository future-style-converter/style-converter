package com.styleconverter.runtime.lists

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt

/**
 * The GEOMETRY of a `disc` / `circle` / `square` marker — wave 30, lane 3
 * (fix B6). BYTE-PARALLEL TWIN of
 * runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/lists/
 * ListMarkerSymbol.swift.
 *
 * ## The defect (measured on the LIVE wave29-final css-lists section)
 * Both natives paint the three UA symbol markers as TEXT: `•`,
 * `○`, `■` through the marker `Text` (see
 * [ListStyleApplier.getMarker]). A browser paints a SHAPE instead —
 * Chromium's `ListMarker::RelativeSymbolMarkerRect` sizes it
 * `(ascent * 2 / 3 + 1) / 2`, which at the ref's 16px root font
 * (ascent 15) is 5.5px — and the glyph is 2.2–2.6× larger than that.
 * Ink extents of the `square` marker of
 * `wpt__css-lists__change-list-style-type-001` (`font-size: 16px`):
 *
 * | platform | marker ink   | ratio vs web |
 * |----------|--------------|--------------|
 * | web      | x 56–60, y 41–45 (**5×5**) | 1.00 |
 * | Android  | x 17–27, y 36–46 (**11×11**) | 2.20 |
 * | iOS      | x 17–29, y 36–48 (**13×13**) | 2.60 |
 *
 * The two natives do not even agree with EACH OTHER, because a glyph's
 * size is a property of whichever fallback face resolved it. A painted
 * shape is font-independent, so this closes the native-parity gap in the
 * same edit as the web gap.
 *
 * ## Size, height and advance (wave 56, lane L4 U5)
 * All three come from the FONT ASCENT, as Chromium computes them — see
 * [ListMarkerSymbolMetrics]. Until wave 56 the side was 0.35em, the shape was
 * centred in the line box, and the marker box kept the glyph's own advance: the
 * square sat 2px high and the text after an `inside` symbol 3px (square) to 9px
 * (disc) too far left. [paint] now pins the box width too, so the text moves.
 *
 * Pure and JVM-pinned (ListMarkerSymbolTest); the painting itself is the
 * `Modifier.drawWithContent` at the renderer's two marker call sites.
 */
object ListMarkerSymbol {

    /**
     * The three UA symbol markers css-counter-styles-3 §6.3 defines and
     * a browser PAINTS rather than sets in a font.
     */
    enum class Shape {
        /** `disc` — filled circle. */
        FILLED_CIRCLE,
        /** `circle` — hollow circle, stroked at [STROKE_EM]. */
        HOLLOW_CIRCLE,
        /** `square` — filled square. */
        FILLED_SQUARE
    }

    /**
     * Stroke width of the hollow `circle`, as a fraction of the font
     * size. Chromium strokes it at 1 device pixel at the 16px root; 1/16
     * of the em keeps that at the ref root and thickens proportionally
     * on a larger item, which is what the glyph it replaces did.
     */
    const val STROKE_EM: Float = 1f / 16f

    /**
     * Which shape (if any) this counter style paints.
     *
     * Everything else returns null and keeps its TEXT rendering — that
     * includes every numeric/alphabetic style AND every counter style
     * this runtime failed to resolve, which is the important case: the
     * live `marker-text-matches-disc` / `-circle` fixtures declare
     * `list-style-type: my-disc` / `my-circle` (custom `@counter-style`
     * names the IR wire cannot carry), so
     * [ListStyleExtractor.typeFromKeyword] returns null for them and the
     * container's `<ol>` UA `decimal` stands. They therefore paint `1.`
     * as text on all three runtimes (0.99 across every pair in
     * wave29-final) and this table must not reach them.
     */
    fun shapeFor(type: ListStyleType): Shape? = when (type) {
        ListStyleType.DISC -> Shape.FILLED_CIRCLE
        ListStyleType.CIRCLE -> Shape.HOLLOW_CIRCLE
        ListStyleType.SQUARE -> Shape.FILLED_SQUARE
        else -> null
    }

    /**
     * [shapeFor] narrowed by the string the marker box is ACTUALLY about
     * to paint — null unless that string is exactly the symbol glyph this
     * runtime's own table produces for [type].
     *
     * The guard exists for `meta.markerText`: wave 27 made a BAKED marker
     * win outright over the local table (it carries the converter's full
     * css-counter-styles-3 §6 resolution, including the `<ol start>`
     * ordinal), and a producer is free to bake ANY string onto an item
     * whose resolved `list-style-type` still reads `disc`. Replacing that
     * string's ink with a painted circle would silently delete content the
     * wire asked for, so the shape only fires when the two agree.
     */
    fun shapeFor(type: ListStyleType, markerText: String): Shape? {
        val shape = shapeFor(type) ?: return null
        val ownGlyph = ListStyleApplier.getMarker(0, ListStyleConfig(listStyleType = type))
        return if (markerText == ownGlyph) shape else null
    }

    /** Stroke width in px for [Shape.HOLLOW_CIRCLE] at [fontSizePx]. */
    fun strokePx(fontSizePx: Float): Float =
        if (fontSizePx <= 0f) 0f else fontSizePx * STROKE_EM

    /**
     * Replace a marker `Text`'s INK with the painted shape, keeping the
     * box it measured.
     *
     * `drawWithContent` without calling `drawContent()` removes the glyph's
     * pixels while its line box and first baseline still drive the row. The
     * box WIDTH is the symbol's own ([ListMarkerSymbolMetrics]) when the
     * marker sits beside text: the glyph's advance is a font's, not CSS's.
     *
     * @param type the item's RESOLVED counter style. A non-symbol style
     *   (or an unresolved custom `@counter-style` name, which resolves to
     *   the container's UA default) returns [Modifier] itself and paints
     *   the glyph exactly as before.
     * @param markerText the string the box would otherwise paint — see
     *   the baked-marker guard on [shapeFor].
     * @param fontSizePx the marker run's resolved font size in DEVICE px.
     * @param color the ink the glyph would have used, resolved by the
     *   caller — a draw scope cannot read `LocalContentColor`.
     * @param hangsOutside where the marker sits beside the item's text: true =
     *   hanging before it, false = leading the line; null = alone on its line
     *   (nothing follows it, so the box keeps its width).
     */
    fun paint(
        type: ListStyleType,
        markerText: String,
        fontSizePx: Float,
        color: Color,
        hangsOutside: Boolean? = null
    ): Modifier {
        val shape = shapeFor(type, markerText) ?: return Modifier
        // An unresolved font size paints nothing rather than an inverted rect.
        if (fontSizePx <= 0f) return Modifier
        val ink = Modifier.drawWithContent {
            // Chromium rounds in CSS px, so the font size leaves device px first.
            val m = ListMarkerSymbolMetrics.of(fontSizePx / density)
            // NO drawContent() — the glyph is deliberately not painted.
            val side = m.side * density
            val top = m.topIn(size.height / density) * density
            // The ink sits at the box's START edge (css-lists-3 §3.5), the physical
            // right in an rtl list. Draw coordinates are never mirrored by Compose,
            // so the flip is spelled here; SwiftUI's `.leading` does it by itself.
            val left = if (layoutDirection == LayoutDirection.Rtl) size.width - side else 0f
            when (shape) {
                // css-counter-styles-3 §6.3 `disc`: a filled circle
                // inscribed in the side×side box.
                Shape.FILLED_CIRCLE -> drawCircle(
                    color = color,
                    radius = side / 2f,
                    center = Offset(left + side / 2f, top + side / 2f)
                )
                // `circle`: the same circle, stroked. The stroke is
                // centred on the path, so the drawn extent still spans
                // `side` — matching the filled disc's footprint, which is
                // what a browser does with the two styles.
                Shape.HOLLOW_CIRCLE -> drawCircle(
                    color = color,
                    radius = (side - strokePx(fontSizePx)) / 2f,
                    center = Offset(left + side / 2f, top + side / 2f),
                    style = Stroke(width = strokePx(fontSizePx))
                )
                // `square`: the box itself, filled.
                Shape.FILLED_SQUARE -> drawRect(
                    color = color,
                    topLeft = Offset(left, top),
                    size = Size(side, side)
                )
            }
        }
        // Alone on its line: nothing follows the marker, so its width is moot.
        if (hangsOutside == null) return ink
        // Height, baselines and placement stay the glyph's; only the width is ours.
        return ink.layout { measurable, constraints ->
            val glyph = measurable.measure(constraints)
            val width = ListMarkerSymbolMetrics.of(fontSizePx / density).boxWidth(hangsOutside)
            layout((width * density).roundToInt(), glyph.height) { glyph.place(0, 0) }
        }
    }
}

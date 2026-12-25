package com.styleconverter.runtime.typography.ruby

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import com.styleconverter.runtime.typography.DecorationColorOps
import com.styleconverter.runtime.typography.TextStyleApplier
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * RubyLine.kt
 * typography/ruby — wave 57 (lane L4, unit U5-ruby).
 *
 * Paints one [RubyPairs.Line]. The caller hands in the two text emitters (the
 * renderer's ordinary labels, so font, colour and line box stay theirs); this
 * layout only places them: one column per pair as wide as its wider text, both
 * texts centred in it (css-ruby-1 §4.2), bases on one baseline, readings above.
 * Twin: RubyLineLayout.swift.
 */
@Composable
internal fun RubyLine(
    line: RubyPairs.Line,
    basePx: Float,
    readingPx: Float,
    ink: Color,
    base: @Composable (String) -> Unit,
    reading: @Composable (String) -> Unit,
) {
    // `text-decoration-thickness: auto`, the rule every other underline uses.
    val thickness = TextStyleApplier.decorationThicknessPx(basePx)
    Layout(content = {
        // One box per text, so every measurable below is exactly one label.
        line.pairs.forEach { pair ->
            Box { base(pair.base) }
            Box { if (pair.reading.isNotEmpty()) reading(pair.reading) }
        }
        // The underline is one bar under the whole line of bases.
        if (line.underlined) Box(Modifier.background(ink))
    }) { measurables, constraints ->
        // Each text keeps its own width: a pair is an unbreakable box (css-ruby-1 §3.1).
        val texts = measurables.take(line.pairs.size * 2).map { it.measure(Constraints()) }
        val columns = texts.chunked(2)
        val widths = columns.map { (b, r) -> max(b.width, r.width) }
        // The strut's baseline: every base shares the block's font and line height.
        val baseline = columns.maxOf { (b, _) -> b[FirstBaseline] }
        val readingBaseline = baseline - RubyPairs.readingRise(basePx, readingPx)
        // A reading that rises above the line box makes the line taller (css-ruby-1 §4.3).
        val grow = max(0, RubyPairs.readingAscent(readingPx) - readingBaseline)
        val used = widths.sum()
        val height = columns.maxOf { (b, _) -> b.height } + grow
        val bar = measurables.getOrNull(texts.size)
            ?.measure(Constraints.fixed(used, thickness.roundToInt()))
        layout(constraints.constrainWidth(used), constraints.constrainHeight(height)) {
            var x = 0
            columns.forEachIndexed { i, (b, r) ->
                // Centred on whole pixels, like Blink's snapped inline boxes.
                b.place(x + (widths[i] - b.width) / 2, baseline - b[FirstBaseline] + grow)
                // A base without a reading emits an empty box: nothing to place.
                if (line.pairs[i].reading.isNotEmpty())
                    r.place(x + (widths[i] - r.width) / 2, readingBaseline - r[FirstBaseline] + grow)
                x += widths[i]
            }
            // The shared underline rule, from the baseline the bases sit on.
            bar?.place(0, grow + DecorationColorOps.bandTop(
                DecorationColorOps.LineKind.UNDERLINE, baseline.toFloat(), basePx, thickness, explicit = false,
            ).roundToInt())
        }
    }
}

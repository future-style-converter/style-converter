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
import com.styleconverter.runtime.typography.DecorationLineRules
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
    val thickness = DecorationLineRules.autoThickness(basePx)
    Layout(content = {
        // One box per text, so every measurable below is exactly one label; a reading that is spread has one per letter.
        line.pairs.forEach { pair ->
            Box { base(pair.base) }
            RubyPairs.letters(pair.reading, line.start).forEach { part -> Box { if (part.isNotEmpty()) reading(part) } }
        }
        // The underline is one bar under the whole line of bases.
        if (line.underlined) Box(Modifier.background(ink))
    }) { measurables, constraints ->
        // Each text keeps its own width: a pair is an unbreakable box (css-ruby-1 §3.1).
        val counts = line.pairs.map { RubyPairs.letters(it.reading, line.start).size }
        val texts = measurables.take(counts.sum() + counts.size).map { it.measure(Constraints()) }
        var at = 0
        val columns = counts.map { n -> texts.subList(at, at + 1 + n).also { at += 1 + n } }
        val widths = columns.map { c -> max(c[0].width, c.drop(1).sumOf { it.width }) }
        // The strut's baseline: every base shares the block's font and line height.
        val baseline = columns.maxOf { it[0][FirstBaseline] }
        // The placement is in the pixels of the screen, so the two sizes are too.
        val (em, small) = basePx * density to readingPx * density
        val readingBaseline = if (line.under) baseline + RubyPairs.readingDrop(em, small)
            else baseline - RubyPairs.readingRise(em, small)
        // A reading that rises above the line box makes the line taller (css-ruby-1 §4.3).
        val grow = max(0, RubyPairs.readingAscent(small) - readingBaseline)
        val used = widths.sum()
        // A reading under the bases may reach out of their line box as well.
        val height = max(columns.maxOf { it[0].height },
            if (line.under) readingBaseline + (small * 0.12f).roundToInt() else 0) + grow
        val bar = measurables.getOrNull(texts.size)
            ?.measure(Constraints.fixed(used, thickness.toInt()))
        layout(constraints.constrainWidth(used), constraints.constrainHeight(height)) {
            var x = 0
            columns.forEachIndexed { i, column ->
                val b = column[0]
                // Centred on whole pixels, like Blink's snapped inline boxes.
                b.place(x + (widths[i] - b.width) / 2, baseline - b[FirstBaseline] + grow)
                // A base without a reading emits an empty box: nothing to place.
                if (line.pairs[i].reading.isNotEmpty()) {
                    val letters = column.drop(1)
                    RubyPairs.places(letters.map { it.width }, widths[i], line.start).forEachIndexed { k, left ->
                        letters[k].place(x + left, readingBaseline - letters[k][FirstBaseline] + grow) }
                }
                x += widths[i]
            }
            // The shared underline rule, from the baseline the bases sit on.
            bar?.place(0, grow + DecorationColorOps.bandTop(
                DecorationColorOps.LineKind.UNDERLINE, baseline.toFloat(), basePx, thickness,
            ).roundToInt())
        }
    }
}

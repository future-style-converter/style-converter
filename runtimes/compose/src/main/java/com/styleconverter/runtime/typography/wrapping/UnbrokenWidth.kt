package com.styleconverter.runtime.typography.wrapping

// Wave 60, round 7. How wide a clamped text wants to be. The two lines of `line-clamp: 2` are cut before the text
// is drawn, and then its widest line was the shortened one. In a flex row that made the text a small item: the
// picture beside it shrank less, and the lines, cut for the wider box of the first pass, ran past the card's edge.
// The max-content width is that of the text without its breaks (css-sizing-3 §2.1).

import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import kotlin.math.ceil

internal data class UnbrokenWidth(private val px: Int) : LayoutModifier {

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int =
        maxOf(px, measurable.maxIntrinsicWidth(height))

    companion object {
        /** For [text] whose lines were [cut]; null for one that still says its own width. [measure]: of one line, px. */
        fun of(text: String, cut: Boolean, clamped: Boolean, measure: (String) -> Float): UnbrokenWidth? =
            if (!cut || !clamped) null else UnbrokenWidth(ceil(text.split('\n').maxOf(measure)).toInt())
    }
}

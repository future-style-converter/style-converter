package com.styleconverter.runtime.table

// Wave 59 (lane L8, U3) — the width of a text that makes a table column.
//
// CSS 2.1 §17.5.2.2: a column is as wide as its content. A Compose Text is
// rounded UP to whole px, so two columns of 26.2 px of text made the table of
// css-values/calc-height-table-1 70 px wide; Chrome draws 68, its edges at the
// nearest px. The box here reports the nearest px, and so do its intrinsics,
// which TableCellHug reads.
//
// The advance must come from the caret after the last character: the paragraph's
// own maxIntrinsicWidth and line width are whole px already (Android's
// BoringLayout keeps an int), so rounding those changes nothing.
//
// SCOPE. The generated boxes of CalcHeightCells only. Twin: SwiftUI
// CalcHeightCells.ColumnText.

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

object ColumnText {

    /** The whole px of a column that holds [advance] px of text. */
    fun columnWidth(advance: Float): Int = advance.roundToInt()

    /** The box for [text] when [name] is a generated box of CalcHeightCells; nothing anywhere else. */
    @Composable
    fun modifier(name: String, text: AnnotatedString, style: TextStyle): Modifier {
        if (!CalcHeightCells.isGenerated(name)) return Modifier
        val measurer = rememberTextMeasurer()
        val width = remember(text, style) {
            columnWidth(measurer.measure(text, style, softWrap = false)
                .getHorizontalPosition(text.length, usePrimaryDirection = true))
        }
        return Modifier.layout { measurable, _ ->
            // One line at its own size: a px less would break the word.
            val line = measurable.measure(Constraints())
            layout(minOf(line.width, width), line.height) { line.place(0, 0) }
        }
    }
}

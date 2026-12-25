package com.styleconverter.runtime.table

// Wave 56 (lane L14, U4) — what a table ROW owes the picture although Compose
// never renders it as a component.
//
// RenderTableContent turns children into rows and grandchildren into cells and
// renders the CELLS only, so everything the row box itself says was lost:
//
//  1. `display: none` — css-display-3 §2.5: no box at all. The cells were drawn
//     anyway. selectors/invalidation/nth-child-of-attr-largedom hides 105 of
//     its 147 rows; Android drew every one of them.
//  2. `background-color` — CSS 2.1 §17.5.1 layer 5: the row's background lies
//     under its cells. The same test marks 20 rows light grey, and
//     css-tables/anonymous-table-cell-margin-collapsing covers a red table
//     with two green rows.
//
// iOS renders the row component itself and gets both for free: Compose only.

import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.color.CurrentColorBackground
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.ValueExtractors

object TableRowBoxes {

    /** The rows that generate a box: everything but `display: none`. */
    fun boxed(rows: List<IRComponent>): List<IRComponent> =
        // Same list back when nothing is hidden: no allocation, no recomposition key change.
        if (rows.none(::isHidden)) rows else rows.filterNot(::isHidden)

    /** Is this row `display: none`? The last declaration wins, as in the cascade. */
    private fun isHidden(row: IRComponent): Boolean =
        ValueExtractors.extractKeyword(row.properties.lastOrNull { it.type == "Display" }?.data)
            ?.uppercase() == "NONE"

    /** The row's own visible background colour, or null when it paints none. */
    fun backgroundColor(row: IRComponent): Color? {
        val data = row.properties.lastOrNull { it.type == "BackgroundColor" }?.data ?: return null
        // The resolver every component background uses, so currentColor agrees too.
        return CurrentColorBackground.resolve(data, row.properties.map { it.type to it.data })
            ?.takeIf { it.alpha > 0f }                                  // `transparent` paints nothing
    }

    /** The paint the row box adds below its cells; the identity for a plain row. */
    fun paint(row: IRComponent): Modifier {
        // §17.5.1 layers images too. No scored test has one on a row: say so, do not hide it.
        if (row.properties.any { it.type == "BackgroundImage" }) {
            PropertyTracker.logUnhandled("BackgroundImage", "table row (CSS 2.1 §17.5.1)")
        }
        val color = backgroundColor(row) ?: return Modifier             // nothing to paint
        return Modifier.background(color)                               // the full row track, under the cells
    }
}

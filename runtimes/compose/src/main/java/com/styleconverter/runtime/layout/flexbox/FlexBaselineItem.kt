package com.styleconverter.runtime.layout.flexbox

// Wave 58 (lane L25, U2) — `align-items: baseline` in a single-line row.
//
// css-flexbox-1 §9.4 step 8 and §9.6 step 14: the items that ask for baseline
// alignment are placed so that their first baselines meet. FlexboxApplier maps
// the keyword to the top edge, which is the same picture only while every item
// starts with its first line: WPT css-multicol/baseline-004 and -006 have an
// item whose first line stands below its top edge.
//
// A Compose layout passes the first baseline of its placed children on, so the
// Row can do it: no new measure pass.

import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.types.ValueExtractors

object FlexBaselineItem {

    /** Is this item aligned by its baseline: its own `align-self`, or the
     *  container's `align-items` when that is auto (css-align-3 §6.2)? */
    fun aligns(
        container: List<IRProperty>,
        alignSelf: ComponentRenderer.AlignSelf,
        isOutOfFlow: Boolean,
    ): Boolean = !isOutOfFlow && when (alignSelf) {
        ComponentRenderer.AlignSelf.BASELINE -> true
        ComponentRenderer.AlignSelf.AUTO -> container.lastOrNull { it.type == "AlignItems" }
            ?.let { ValueExtractors.extractKeyword(it.data) }?.uppercase() == "BASELINE"
        else -> false
    }

    /** The item's baseline from its top; an item without text gets one from its
     *  bottom edge (css-align-3 §9.1, "synthesize"). */
    internal fun baselineOf(firstBaseline: Int, height: Int): Int =
        if (firstBaseline == AlignmentLine.Unspecified) height else firstBaseline

    /** The Row's placement of such an item. */
    fun RowScope.alignFirstBaseline(modifier: Modifier): Modifier =
        modifier.alignBy { baselineOf(it[FirstBaseline], it.measuredHeight) }
}

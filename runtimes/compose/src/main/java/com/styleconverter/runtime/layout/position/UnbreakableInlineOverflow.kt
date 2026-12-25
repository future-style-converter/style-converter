// layout/position — wave 57 (lane L4, unit U3-unbreakable-inline): a painted
// inline box keeps the full width of a run that cannot wrap, even when its
// parent is narrower.
//
// THE DEFECT. InlineTagShrinkToFit gives such a box its text's width, but a
// Compose child may never be wider than the constraint its parent hands down.
// css-view-transitions/inline-child-with-overflow-shadow puts five no-break
// spaces at 100px in a 100px box: the reference paints a 141px green box (and
// its yellow shadow) sticking out on the right, Android stopped at 100.
//
// THE RULE. CSS 2.1 §9.4.2: an inline box that cannot be split and is wider
// than its line box overflows it. css-text-3 §5.5: with `overflow-wrap:
// normal` a run without a soft wrap opportunity is such a box.
//
// iOS needs nothing: a SwiftUI `.fixedSize` label already reports its own width.
package com.styleconverter.runtime.layout.position

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainWidth
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.typography.DecorationOps
import com.styleconverter.runtime.typography.TextStyleApplier

object UnbreakableInlineOverflow {

    /**
     * True when the box — already claimed by [InlineTagShrinkToFit.hugs] — is
     * one unbreakable run and nothing else. A `<br>` child makes several lines,
     * and an `overflow-wrap: anywhere|break-word` run does break at the edge.
     */
    fun applies(component: IRComponent, effective: List<IRProperty>): Boolean =
        component.children.isNullOrEmpty() &&
            !DecorationOps.hasSoftWrapOpportunity(component._text.orEmpty()) &&
            !TextStyleApplier.extractTextWrapConfig(effective).allowMidWordBreak

    /**
     * Measure the box without a width limit, but tell the parent no more than
     * it allowed. Reporting the full width instead would make Compose centre
     * the box over the parent; the overflow belongs on the end side only.
     */
    val modifier: Modifier = Modifier.layout { measurable, constraints ->
        val box = measurable.measure(constraints.copy(maxWidth = Constraints.Infinity))
        layout(constraints.constrainWidth(box.width), box.height) {
            // Left edge of the parent: `hugs` admits start-aligned LTR lines only.
            box.place(0, 0)
        }
    }
}

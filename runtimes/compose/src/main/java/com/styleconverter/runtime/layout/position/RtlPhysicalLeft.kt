package com.styleconverter.runtime.layout.position

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout

/**
 * `left` of an absolute box in a right-to-left RELATIVE container (wave 58, lane L44).
 *
 * `left` counts from the containing block's left edge whatever its `direction` (css-position-3
 * §3.1). The Box that holds these children aligns them to its start, which is the RIGHT edge under
 * rtl, and the child's own physical offset was then added there: `left: 10px` ended 10px past the
 * right edge. Here the slot takes the whole width, so that there is nothing left to align, and
 * places the child at its left edge. The Column of an absolute container has a slot of its own,
 * [PositionedParentRtlOrigin].
 */
internal object RtlPhysicalLeft {

    /**
     * Only a physical `left` on its own. `right` is anchored by [PositionedAncestorAnchor], a box
     * without an inset stands at its static position, which IS the start, and `left` with `right`
     * is over-constrained (CSS 2.1 §10.3.7) and keeps today's place.
     */
    fun applies(config: PositionConfig, containerRtl: Boolean): Boolean =
        containerRtl && config.start != null && config.end == null

    fun modifier(config: PositionConfig, containerRtl: Boolean): Modifier =
        if (!applies(config, containerRtl)) Modifier else Modifier.layout { measurable, constraints ->
            val box = measurable.measure(constraints)
            val width = if (constraints.hasBoundedWidth) constraints.maxWidth else box.width
            // `place`, not placeRelative: the left edge is physical.
            layout(width, box.height) { box.place(0, 0) }
        }
}

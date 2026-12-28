package com.styleconverter.runtime.layout

// Wave 60 (floats, step S3). Block layout with floats (CSS 2.1 §9.4.1, §9.5): one walk down
// the children that places floats, blocks and boxes. Sizes come from the caller, so the same
// walk serves the layout and a parent that only asks how high the box would be.
//
// Twin: layout/FloatFlowWalk.swift on SwiftUI, same names.

internal object FloatFlowWalk {

    /** @property floats what the item hands out: floats that may reach past its end, from its content corner. */
    data class Size(val width: Double, val height: Double, val floats: List<FloatBand.Rect> = emptyList())

    /**
     * One child's border box, from the host's content corner. [band] is what the child sees of the floats, from
     * its own content corner; null when none reaches it.
     */
    data class Placed(val id: String, val x: Double, val y: Double, val width: Double, val height: Double, val band: FloatBand?)

    /**
     * @property heldMargin the bottom margin of the last block, part of [height].
     * @property flowHeight the height without the floats (§10.6.3), for a block that does not hold them.
     * @property band every float of the host and those handed in: what a box after the host still sees.
     */
    data class Result(val placed: List<Placed>, val height: Double, val heldMargin: Double, val band: FloatBand, val flowHeight: Double = height)

    /**
     * @param measure the border-box size of an item offered this width, with the floats that reach below its top;
     *   only a `Block` draws with them.
     */
    fun walk(plan: FloatFlowPlan, start: FloatBand, measure: (FloatItem, Double?, FloatBand?) -> Size): Result {
        var band = start
        val out = mutableListOf<Placed>()
        var bottom = 0.0                 // of the last block's border box
        var held = plan.heldMargin       // its bottom margin, not spent yet
        if (plan.topIsOpen) plan.items.firstOrNull { !it.isFloat }?.let { held = maxOf(held, it.margins.top) }

        for (item in plan.items) {
            val kind = item.kind
            if (kind is FloatItem.Kind.Float) {
                val size = units(measure(item, item.width, null))
                val margins = units(item.margins)
                // §9.5.1: not above the block before it (rule 6); its own margins never collapse.
                val top = maxOf(bottom + held, band.clearLine(item.clear) ?: 0.0)
                val rect = band.placed(kind.edge, size.width + margins.across, size.height + margins.down, top)
                    .let { it.copy(shape = item.shape?.over(it.x1 - it.x0, it.y1 - it.y0)) }
                band += rect
                out += Placed(item.id, rect.x0 + margins.left, rect.y0 + margins.top, size.width, size.height, null)
                continue
            }
            val cleared = band.clearLine(if (kind is FloatItem.Kind.Below) FloatClear.BOTH else item.clear)
            // §8.3.1: the margin is counted as if the floats were not there; §9.5.2: `clear` moves the box below them.
            var y = maxOf(bottom + maxOf(held, item.margins.top), cleared ?: Double.NEGATIVE_INFINITY)
            var x = item.margins.left
            var width = item.width ?: maxOf(0.0, band.width - item.margins.across)
            if (kind == FloatItem.Kind.Box) beside(item, y, band).let { (left, top, across) -> x = left; y = top; width = across }
            // §10.3.3: `auto` side margins share what is left; a formatting context has only the room beside the floats.
            else x += maxOf(0.0, band.width - width - item.margins.across) * item.side

            val inner = band.inside(x + item.insets.left, y + item.insets.top, width - item.insets.across)
            val seen = inner.takeIf { it.rects.isNotEmpty() }
            val size = measure(item, width, seen)
            out += Placed(item.id, x, y, size.width, size.height, seen.takeIf { kind == FloatItem.Kind.Block })
            // §9.5: a float that is higher than its block stands beside what follows the block.
            for (r in size.floats) band += r.copy(x0 = r.x0 + x + item.insets.left, y0 = r.y0 + y + item.insets.top,
                x1 = r.x1 + x + item.insets.left, y1 = r.y1 + y + item.insets.top)
            if (size.height == 0.0 && cleared == null && kind == FloatItem.Kind.Block) {
                // §8.3.1: the margins of an empty block collapse through it.
                held = maxOf(held, item.margins.top, item.margins.bottom)
            } else {
                bottom = y + size.height
                held = item.margins.bottom
            }
        }
        return Result(out, maxOf(bottom + held, floatBottom(band, start)), held, band, bottom + held)
    }

    /**
     * §9.5: the border box of a formatting context must not overlap a float's margin box. Its own margin may lie
     * under the float. With a width of its own it goes down until it fits.
     */
    private fun beside(item: FloatItem, start: Double, band: FloatBand): Triple<Double, Double, Double> {
        var y = start
        item.width?.let { width ->
            while (!band.fits(width, y)) y = band.nextLine(y, 0.0) ?: break
            val room = band.room(y, 0.0)
            val x = maxOf(item.margins.left, room.left)
            return Triple(x + maxOf(0.0, minOf(room.right, band.width - item.margins.right) - x - width) * item.side, y, width)
        }
        val room = band.room(y, 0.0)
        val x = maxOf(item.margins.left, room.left)
        return Triple(x, y, maxOf(0.0, minOf(room.right, band.width - item.margins.right) - x))
    }

    /** The host is as high as its own floats (CSS 2.1 §10.6.7); those handed in are the parent's. */
    private fun floatBottom(band: FloatBand, start: FloatBand): Double =
        band.rects.drop(start.rects.size).maxOfOrNull { it.y1 } ?: 0.0

    private fun units(size: Size) = Size(FloatBand.units(size.width), FloatBand.units(size.height))

    private fun units(edges: FloatFlowEdges) = FloatFlowEdges(FloatBand.units(edges.top), FloatBand.units(edges.right),
        FloatBand.units(edges.bottom), FloatBand.units(edges.left))
}

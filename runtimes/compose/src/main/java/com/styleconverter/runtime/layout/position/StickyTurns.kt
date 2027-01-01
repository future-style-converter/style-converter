package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.borders.radius.BorderRadiusExtractor
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.layout.KnownFloatContext
import com.styleconverter.runtime.scrolling.OverflowBehavior
import com.styleconverter.runtime.scrolling.OverflowExtractor
import com.styleconverter.runtime.table.TableOverflow

/**
 * Wave 63: a card with `position: relative` in a plain block after a sticky header belongs over that header, when
 * neither says a `z-index` (CSS 2.2 appendix E, step 8: document order, however deep). Compose paints the plain block with
 * all that is in it, under the header. So the block that holds the header draws such boxes again at their turn, from a
 * recording (PaintedLater, StickyTurnsLayer), with all that comes after them. Pure.
 */
internal class StickyTurns private constructor(
    /** What is drawn again, in paint order. */
    val items: List<Item>,
    /** How many boxes stay under a sticky one because they cannot be. */
    val misplaced: Int,
) {
    /** A box and what cuts it off between the block and itself, from the outside in. */
    class Item(val id: String, val cuts: List<StickyCut>)

    private class Found(val box: IRComponent, val level: Float, val path: List<IRComponent>, val isDirect: Boolean)

    companion object {
        /**
         * @param host the block that holds a sticky box, a table for its cells and rows; null for the body.
         * @param lifting the ids of the children that stick or bring a sticky box over the others (StickyPaint.lifting).
         * @param reaching sticky boxes in the plain children whose shadow falls on a later child (StickyPaint.reaching).
         * @param drawn has a box a node that can be recorded? Asked with the boxes round it, the host first.
         */
        fun of(host: IRComponent?, children: List<IRComponent>, lifting: Set<String>, reaching: Set<String> = emptySet(),
               drawn: (IRComponent, List<IRComponent>) -> Boolean): StickyTurns? {
            // Stable: equal levels keep document order.
            val all = buildList { walk(children, listOfNotNull(host), isDirect = true, this) }.sortedBy { it.level }
            val first = all.indexOfFirst { it.isDirect && it.box.id in lifting || it.box.id in reaching }.takeIf { it >= 0 } ?: return null
            // The grid orders its rows and cells, but not with a caption, which stands outside of it (CSS 2.1 §17.4, TableCaptionWrapper).
            val isCaption = StickyLimit.isCaption(all[first].box)
            fun isOrdered(it: Found) = it.isDirect && (!isCaption || StickyLimit.isCaption(it.box))
            val from = all.withIndex().firstOrNull { (i, it) -> (i > first || i == first && it.box.id in reaching) && !isOrdered(it) }?.index ?: return null
            val after = all.drop(from).map { found -> found to found.path.drop(if (host == null) 0 else 1).let { inner ->
                if (inner.any(StickyRefusal::bends) || !drawn(found.box, found.path)) null else inner.mapNotNull { c -> if (cuts(c)) StickyCut.of(c) ?: return@let null else null } } }
            val items = after.mapNotNull { (found, cuts) -> cuts?.let { Item(found.box.id, it) } }
            return StickyTurns(items, after.count { (found, cuts) -> cuts == null && !isOrdered(found) })
        }

        private fun walk(siblings: List<IRComponent>, path: List<IRComponent>, isDirect: Boolean, out: MutableList<Found>) {
            val isItem = path.lastOrNull()?.let(StickyRefusal::holdsItems) ?: false
            StickyDrawn.beside(siblings).forEach { c ->
                // An absolute box is painted by the layer that places it.
                if (KnownFloatContext.keyword(c, "Position") in StickyPaint.FREE) return@forEach
                val level = StickyPaint.level(c, isItem)
                if (level != 0f) out += Found(c, level, path, isDirect)
                else walk(c.children.orEmpty(), path + c, isDirect && StickyTable.isTrack(c), out)
            }
        }

        private fun cuts(c: IRComponent) = overflow(c).let { it.usedOverflowX != OverflowBehavior.VISIBLE || it.usedOverflowY != OverflowBehavior.VISIBLE }
        /** As it is used: `auto` on a table or a row cuts nothing off (TableOverflow). */
        internal fun overflow(c: IRComponent) = OverflowExtractor.extractOverflowConfig(TableOverflow.resolve(c).properties.map { it.type to it.data })
    }
}

/** The edge at which a box cuts what is in it: its padding edge with the inner corners (css-overflow-3 §3, css-backgrounds-3 §4.2). */
internal class StickyCut private constructor(val id: String, val x: Boolean, val y: Boolean, val padding: StickyTable.Edges,
    /** Across and down, in css px: top left, top right, bottom right, bottom left. */
    val corners: List<Pair<Float, Float>>) {
    companion object {
        /** Null when the edge is not known before the layout. No box of a page scrolls in itself here, so the edge is all there is to it. */
        fun of(c: IRComponent): StickyCut? {
            val overflow = StickyTurns.overflow(c)
            if (StickyLimit.isTable(c) || StickyLimit.isTablePart(c)) return null
            val radius = BorderRadiusExtractor.extractRadiusConfig(c.properties.map { it.type to it.data })
            if (radius.hasRadius && (radius.hasFraction || radius.isShaped || radius.flowRelative)) return null
            val all = StickyTable.edges(c)
            val padding = StickyTable.edges(c.copy(properties = c.properties.filterNot { it.type.startsWith("Border") }))
            fun inner(corner: Pair<androidx.compose.ui.unit.Dp, androidx.compose.ui.unit.Dp>, across: Double, down: Double) =
                maxOf(0f, corner.first.value - across.toFloat()) to maxOf(0f, corner.second.value - down.toFloat())
            val (left, top) = all.left - padding.left to all.top - padding.top
            val (right, bottom) = all.right - padding.right to all.bottom - padding.bottom
            return StickyCut(c.id, overflow.usedOverflowX != OverflowBehavior.VISIBLE, overflow.usedOverflowY != OverflowBehavior.VISIBLE, padding, listOf(
                inner(radius.topStart, left, top), inner(radius.topEnd, right, top), inner(radius.bottomEnd, right, bottom), inner(radius.bottomStart, left, bottom)))
        }
    }
}

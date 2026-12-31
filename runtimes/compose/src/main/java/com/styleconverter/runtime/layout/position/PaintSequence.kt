package com.styleconverter.runtime.layout.position

// Wave 62 — in which order the positioned boxes of a host are painted.
//
// CSS 2.2 appendix E, steps 8 and 9: positioned boxes, and boxes that are stacking
// contexts, come after all plain content, by `z-index` and then in document order. The
// absolute children are drawn over the flow of the host as one layer (AbsoluteLayer), so
// a shade over a picture also covered the `position: relative` text that comes after it.
// Here that text is known, however deep in plain wrappers, and PaintedLater draws it
// above the shade.
//
// SwiftUI twin: PaintSequence.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.placement.ItemPlacementExtractor
import com.styleconverter.runtime.core.types.ValueExtractors

/** One box that is painted by itself: [flow] when it stands in the flow, else it is absolute. */
data class PaintedItem(val id: String, val level: Int, val flow: Boolean) {
    companion object {
        private val ITEMS = setOf("FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID")

        /** The boxes below [host] that are painted by themselves, in document order. Read before any of them is lifted. */
        internal fun inOrder(host: IRComponent): List<PaintedItem> = buildList {
            // The page draws a fixed box with an inset above all of this, and it stays in the tree (CanvasRootHoist); without one it is drawn here.
            val pages = if (CanvasRootHoist.establishesTransformContainingBlock(host.properties)) emptySet() else pageBoxes(host)
            walk(host, this)
            removeAll { it.id in pages }
        }

        private fun pageBoxes(c: IRComponent): Set<String> = c.children.orEmpty().flatMapTo(HashSet()) { child ->
            // Below a transform it belongs to that box (css-transforms-1 §3).
            if (CanvasRootHoist.establishesTransformContainingBlock(child.properties)) emptySet()
            else pageBoxes(child) + listOfNotNull(child.id.takeIf { word(child, "Position") == "FIXED" && CanvasRootHoist.hasAnyInset(child.properties) })
        }

        private fun walk(parent: IRComponent, out: MutableList<PaintedItem>) {
            val hasItems = word(parent, "Display") in ITEMS
            parent.children.orEmpty().forEach { c ->
                val z = ItemPlacementExtractor.zIndex(c.properties)
                val position = word(c, "Position")
                when {
                    word(c, "Display") == "NONE" -> Unit
                    position == "ABSOLUTE" || position == "FIXED" -> out += PaintedItem(c.id, z ?: 0, flow = false)
                    position == "RELATIVE" || position == "STICKY" -> out += PaintedItem(c.id, z ?: 0, flow = true)
                    hasItems && z != null || StackingContext.isRoot(c.properties) || OutOfFlowContainingBlock.establishes(c.properties) -> {
                        out += PaintedItem(c.id, z?.takeIf { hasItems } ?: 0, flow = true)
                        // (`contain: paint`, `filter` and `will-change` make one too, css-contain-2 §3.3.)
                        // An absolute box in it leaves it all the same, but not its level (AncestorLift).
                        absolute(c, out, z?.takeIf { hasItems } ?: 0)
                    }
                    // Drawn elsewhere it would lose the edge that cuts it.
                    cuts(c) -> absolute(c, out)
                    else -> walk(c, out)
                }
            }
        }

        private fun absolute(parent: IRComponent, out: MutableList<PaintedItem>, level: Int? = null) {
            out += buildList { walk(parent, this) }.filter { !it.flow }.map { if (level == null) it else it.copy(level = level) }
        }

        /** So do the pieces of a box that is broken over columns. */
        private fun cuts(c: IRComponent) = listOf("Overflow", "OverflowX", "OverflowY").any { type -> word(c, type).let { it != null && it != "VISIBLE" } } ||
            c.properties.any { it.type == "ColumnCount" || it.type == "ColumnWidth" }

        private fun word(c: IRComponent, type: String): String? =
            ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')

        /**
         * [items] in paint order from the lowest of the [boxes] on, or null when nothing of the flow comes after one:
         * then the layer over the flow is right as it is.
         */
        internal fun above(items: List<PaintedItem>, boxes: Set<String>): List<PaintedItem>? {
            // Stable: equal levels stay in document order.
            // An absolute box that stayed in its wrapper is drawn with the flow: what it must cover stays there too.
            fun covered(i: Int) = items.withIndex().any { (j, it) -> !it.flow && it.id !in boxes &&
                (it.level > items[i].level || j > i && it.level == items[i].level) }
            val painted = items.filterIndexed { i, it -> if (it.flow) !covered(i) else it.id in boxes }.sortedBy { it.level }
            val from = painted.indexOfFirst { !it.flow }.takeIf { it >= 0 } ?: return null
            return painted.drop(from).takeIf { rest -> rest.any { it.flow } }
        }
    }
}

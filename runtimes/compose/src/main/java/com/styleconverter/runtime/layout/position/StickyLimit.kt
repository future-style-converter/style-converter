package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.renderer.ContentsUnboxing
import com.styleconverter.runtime.table.TableBoxTree

/**
 * Wave 63: which box a sticky box may not leave: its containing block, the content box of the nearest block container
 * (css-position-3 §2.1, §3.4). Pure. Twin: SwiftUI StickyLimit.swift.
 *
 * A grid item has the content box of its GRID, not its area: Chrome does so, and both phones follow it.
 */
internal sealed interface StickyLimit {
    /** The content box of the component [id]. */
    data class Block(val id: String) : StickyLimit

    /** The table [id] round a cell, a row or a row group. */
    data class Table(val id: String) : StickyLimit

    /** The body, whose component stands beside its blocks and not round them. */
    data object Body : StickyLimit

    companion object {
        /** @param around the ancestors of [box], from the page inwards. */
        fun of(box: IRComponent, around: List<IRComponent>): StickyLimit {
            if (isTablePart(box)) around.lastOrNull(::isTable)?.let { return Table(it.id) }
            return around.lastOrNull { !passesThrough(it) }?.let { Block(it.id) } ?: Body
        }

        /** Boxes that contain no block: made by the runtime (IRComponent.isMade), without a box of their own, in a line, or tracks of a table. */
        fun passesThrough(parent: IRComponent): Boolean = parent.isMade || ContentsUnboxing.isDisplayContents(parent.properties) ||
            InlineTagShrinkToFit.isInlineLevel(parent) || role(parent) in TRACKS

        fun isTablePart(box: IRComponent): Boolean = role(box).let { it == TableBoxTree.Role.CELL || it in TRACKS }

        fun isTable(box: IRComponent): Boolean = role(box) == TableBoxTree.Role.TABLE

        fun isCell(box: IRComponent): Boolean = role(box) == TableBoxTree.Role.CELL

        fun isCaption(box: IRComponent): Boolean = role(box) == TableBoxTree.Role.CAPTION

        private val TRACKS = setOf(TableBoxTree.Role.ROW, TableBoxTree.Role.ROW_GROUP)

        private fun role(c: IRComponent) = TableBoxTree.roleOf(c, useUaTagDefaults = true)
    }
}

// Wave 59 lane L1 — an absolute child of a multicol container goes to its containing block.
package com.styleconverter.runtime.columns

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.renderer.ContentsUnboxing
import com.styleconverter.runtime.layout.position.CanvasRootHoist
import com.styleconverter.runtime.layout.position.PositionExtractor
import com.styleconverter.runtime.layout.position.PositionType

/**
 * An absolute child of a multicol container that is not positioned itself hangs
 * on the box around it (CSS 2.1 §10.1): its insets count from THAT padding edge,
 * and it is not in the columns. The runtime places an absolute box from its
 * parent's corner, so the box stood the parent's padding too far in
 * (css-anchor-position/anchor-position-multicol-002). Here it becomes a child of
 * its containing block. SwiftUI twin: MulticolOverlayLift.swift.
 */
internal object MulticolOverlayLift {

    /**
     * [component] with the absolute children of its static multicol children as
     * its own; the same instance when there are none (almost every component).
     */
    fun resolve(component: IRComponent): IRComponent {
        val children = component.children.orEmpty()
        if (children.all { lifted(it).isEmpty() }) return component
        val transformed = CanvasRootHoist.establishesTransformContainingBlock(component.properties)
        if (!transformed && !CanvasRootHoist.establishesContainingBlock(component.properties)) return component
        var changed = false
        val out = children.flatMap { child ->
            // Only a transform (and its like) holds a fixed box (css-transforms-1 §3).
            val boxes = lifted(child).filter { transformed || position(it.properties) == PositionType.ABSOLUTE }
            if (boxes.isEmpty()) return@flatMap listOf(child)
            changed = true
            val ids = boxes.map { it.id }.toSet()
            // Inheritance goes by the tree, not by the containing block.
            val handed = ContentsUnboxing.inheritableSubset(child.properties)
            listOf(child.copy(children = child.children?.filter { it.id !in ids }?.ifEmpty { null })) +
                boxes.map { it.copy(properties = ComponentRenderer.mergeInherited(it.properties, handed)) }
        }
        return if (changed) component.copy(children = out) else component
    }

    /**
     * The boxes of [multicol] that hang on a box around it. One without an inset
     * on an axis stays at its static place, which only its parent knows.
     */
    private fun lifted(multicol: IRComponent): List<IRComponent> {
        if (multicol.properties.none { it.type == "ColumnCount" || it.type == "ColumnWidth" } ||
            CanvasRootHoist.establishesContainingBlock(multicol.properties) ||
            CanvasRootHoist.establishesTransformContainingBlock(multicol.properties)) return emptyList()
        return multicol.children.orEmpty().filter { box ->
            val at = config(box.properties)
            (at.type == PositionType.ABSOLUTE || at.type == PositionType.FIXED) &&
                (at.resolvedTop != null || at.resolvedBottom != null) &&
                (at.resolvedStart != null || at.resolvedEnd != null)
        }
    }

    private fun position(properties: List<IRProperty>): PositionType = config(properties).type

    private fun config(properties: List<IRProperty>) =
        PositionExtractor.extractPositionConfig(properties.map { it.type to it.data })
}

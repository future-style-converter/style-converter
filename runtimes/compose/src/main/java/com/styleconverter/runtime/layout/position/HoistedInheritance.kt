package com.styleconverter.runtime.layout.position

// Wave 59 (lane L1) — a box that is lifted to the page keeps what it inherits.
//
// Inheritance goes by the tree, not by the containing block (css-cascade-4
// §7.1). CanvasRootHoist draws a nested box outside its parents, where their
// declarations are not in force: the green bar of
// css-anchor-position/anchor-position-multicol-008 lost `writing-mode:
// vertical-rl` and stood at the wrong edge. So the lifted box brings them along.
// SwiftUI twin: AbsposPageHoist.swift (`below`, `properties`).

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.renderer.ContentsUnboxing

internal object HoistedInheritance {

    /** What the children of [node] inherit, when [inherited] reaches [node]. */
    fun below(node: IRComponent, inherited: List<IRProperty>): List<IRProperty> =
        ContentsUnboxing.inheritableSubset(ComponentRenderer.mergeInherited(node.properties, inherited))

    /**
     * [node] with the inherited declarations under its own; the same instance when
     * there are none. `direction` stays behind: the page places by physical insets,
     * and a mirrored mount would count them from the other side.
     */
    fun carrying(node: IRComponent, inherited: List<IRProperty>): IRComponent {
        val brought = inherited.filter { it.type != "Direction" }
        return if (brought.isEmpty()) node
        else node.copy(properties = ComponentRenderer.mergeInherited(node.properties, brought))
    }
}

package com.styleconverter.runtime.layout

// FloatClearanceChain — wave 58, lane L33.
//
// The margin-chain half of the CSS 2.2 §9.5.2 clearance emulation
// (FloatClearance.kt calls it; twin: SwiftUI layout/FloatClearanceChain.swift,
// same names, same numbers). Three questions, all on proven px boxes:
//   • descend — which top margins are adjoining to the cleared box's own
//     (§8.3.1), looking past floats and self-collapsing boxes;
//   • withoutClearance — where that margin group lands when the cleared box
//     is already past the floats and needs no clearance;
//   • avoid — how far a formatting context at the end of the chain must move
//     to stand beside or below the floats that are left (§9.5).

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

internal object FloatClearanceChain {

    /** The §8.3.1 group of the cleared box, top down. */
    class Group(cleared: ClearanceNode) {
        /** Every adjoining margin, the cleared box's own first. */
        val margins = mutableListOf(cleared.marginTopPx)
        /** The boxes below the cleared one whose margins the group took. */
        val absorbed = mutableListOf<ClearanceNode>()
        /** The box the chain ends at: the first one with an extent of its own. */
        var last = cleared
    }

    /** Where a formatting context goes among floats: extra px down, px right. */
    data class Shift(val down: Double, val right: Double)

    /** A float with the top of its border box. */
    class Placed(val node: ClearanceNode, val top: Double) {
        val bottom: Double get() = top + (node.heightPx ?: 0.0)
    }

    /** §8.3.1 collapsed value: largest positive plus most negative. */
    fun collapse(m: List<Double>): Double =
        (m.filter { it > 0 }.maxOrNull() ?: 0.0) + (m.filter { it < 0 }.minOrNull() ?: 0.0)

    /**
     * §8.3.1: a box whose own top and bottom margins are adjoining (no height,
     * padding or line, no formatting context, nothing in flow inside that has
     * an extent). Borders below the scope root bail in the model.
     */
    fun selfCollapsing(n: ClearanceNode): Boolean =
        n.floatSide == FloatValue.NONE && n.clear == ClearValue.NONE && (n.heightPx ?: 0.0) == 0.0 &&
            n.paddingTopPx == 0.0 && n.paddingBottomPx == 0.0 && !n.bfcRoot &&
            n.children.all { it.floatSide != FloatValue.NONE || selfCollapsing(it) }

    /**
     * The margins adjoining to [cleared]'s top margin. Floats are out of flow,
     * so they neither end the chain nor join it. Null: a bottom margin would
     * have to leave the cleared box, which the plan cannot say.
     */
    fun descend(cleared: ClearanceNode): Group? {
        val g = Group(cleared)
        var cur: ClearanceNode? = cleared
        while (true) {
            val box = cur ?: break
            if (box.bfcRoot || box.paddingTopPx != 0.0) break
            cur = null
            var throughBottom = false
            for (c in box.children) {
                if (c.floatSide != FloatValue.NONE) continue
                if (selfCollapsing(c)) {
                    // Its margins and its content's are all one set.
                    throughBottom = absorb(c, g) || throughBottom
                    continue
                }
                g.margins.add(c.marginTopPx)
                // A margin below the chain's end collapses with what follows.
                if (c.marginBottomPx != 0.0) return null
                g.absorbed.add(c); g.last = c; cur = c
                break
            }
            if (cur == null && throughBottom) return null
        }
        return g
    }

    /** Fold a self-collapsing subtree into [g]; true when a bottom margin joined. */
    private fun absorb(n: ClearanceNode, g: Group): Boolean {
        g.margins.add(n.marginTopPx); g.margins.add(n.marginBottomPx)
        g.absorbed.add(n)
        var bottom = n.marginBottomPx != 0.0
        for (c in n.children) if (c.floatSide == FloatValue.NONE) bottom = absorb(c, g) || bottom
        return bottom
    }

    /**
     * The cleared box needs no clearance (§9.5.2 "not past the float"): the
     * floats still leave the flow, and the group lands whole on the outermost
     * box it reaches. [reached] is that ascent, innermost first; it must end at
     * a held edge, never at the scope root. Null when any margin outside the
     * group exists: this plan switches the §8.3.1 plan off for the scope.
     */
    fun withoutClearance(
        boxes: List<ClearanceNode>, cleared: ClearanceNode, group: Group,
        reached: List<ClearanceNode>, total: Double,
    ): MutableMap<String, ClearanceAdjustment>? {
        val chain = listOf(cleared) + reached
        if (total < 0.0 || reached.any { it.parent == null }) return null
        for (b in boxes) {
            if (b.floatSide != FloatValue.NONE || b in group.absorbed) continue
            if (b.marginBottomPx != 0.0) return null
            if (b.marginTopPx != 0.0 && b !in chain) return null
        }
        val out = mutableMapOf<String, ClearanceAdjustment>()
        for (b in chain + group.absorbed) out[b.comp.id] = ClearanceAdjustment(appliedTopPx = 0.0, appliedBottomPx = 0.0)
        out[chain.last().comp.id] = ClearanceAdjustment(appliedTopPx = total, appliedBottomPx = 0.0)
        return out
    }

    /**
     * CSS 2.1 §9.5: the border box of a new formatting context must not overlap
     * a float's margin box; it stands beside the floats when it fits, else it
     * moves down. [top] is where [box] would start; [floats] are the placed
     * ones. Null: the boxes in the way are not all proven px.
     */
    fun avoid(box: ClearanceNode, top: Double, floats: List<Placed>): Shift? {
        if (!box.bfcRoot) return Shift(0.0, 0.0)
        // Only floats that reach below the box's top can be in its way.
        val near = floats.filter { it.bottom > top && (it.node.heightPx ?: 0.0) > 0.0 }
        if (near.isEmpty()) return Shift(0.0, 0.0)
        val band = bandWidth(box) ?: return null
        val width = widthPx(box) ?: return null
        val height = box.heightPx ?: return null
        val widths = near.map { f ->
            if (bandWidth(f.node) != band) return null
            widthPx(f.node) ?: return null
        }
        fun left(i: Int) = near[i].node.floatSide == FloatValue.LEFT
        // Two floats that share a height must fit side by side as drawn.
        for (i in near.indices) for (j in i + 1 until near.size) {
            if (near[i].top < near[j].bottom && near[j].top < near[i].bottom &&
                (left(i) == left(j) || widths[i] + widths[j] > band)
            ) return null
        }
        for (y in (listOf(top) + near.map { it.bottom }).sorted()) {
            val hit = near.indices.filter { near[it].top < y + height && near[it].bottom > y }
            val l = hit.filter { left(it) }.maxOfOrNull { widths[it] } ?: 0.0
            val r = hit.filter { !left(it) }.maxOfOrNull { widths[it] } ?: 0.0
            if (l + width + r <= band) return Shift(y - top, l)
        }
        return Shift(near.maxOf { it.bottom } - top, 0.0)
    }

    /**
     * The width every box of the band shares: the scope root's px width, when
     * no box between it and [n] narrows or shifts the band. Null otherwise.
     */
    private fun bandWidth(n: ClearanceNode): Double? {
        if (inlineBands(n)) return null
        var cur = n
        while (true) {
            val p = cur.parent ?: return null
            if (inlineBands(p)) return null
            if (p.parent == null) return widthPx(p)
            if (p.comp.properties.any { it.type == "Width" || it.type == "InlineSize" }) return null
            cur = p
        }
    }

    /** Any wire that moves or narrows a box on the inline axis. */
    private fun inlineBands(n: ClearanceNode): Boolean = n.comp.properties.any { p ->
        p.type in INLINE_BAIL ||
            ((p.type.startsWith("Margin") || p.type.startsWith("Padding")) &&
                BLOCK_AXIS.none { p.type.endsWith(it) })
    }

    /** Plain-px `Width`, or null. */
    private fun widthPx(n: ClearanceNode): Double? {
        val d = n.comp.properties.lastOrNull { it.type == "Width" }?.data as? JsonObject ?: return null
        if ((d["type"] as? JsonPrimitive)?.content == "percentage") return null
        return (d["px"] as? JsonPrimitive)?.doubleOrNull
    }

    private val INLINE_BAIL = setOf("BoxSizing", "MinWidth", "MaxWidth", "MinInlineSize", "MaxInlineSize")
    private val BLOCK_AXIS = listOf("Top", "Bottom", "BlockStart", "BlockEnd")
}

package com.styleconverter.runtime.layout

// FloatClearance — CSS 2.2 §9.5.2 clearance, the wave-42 lane-W5 pure
// twin (iOS: StyleEngine/layout/FloatClearance.swift, byte-parallel).
//
// What the natives got wrong (wave-41 T7 evidence, CSS2/floats-clear):
// single floats were laid as IN-FLOW stacked blocks, and a clearing
// sibling's margin-top applied in full — so adjoining-float-before-
// clearance rendered green/400px-red/green where Chromium's ref is one
// 100px green square. §9.5.2's actual contract:
//   • a float is out of flow: it takes NO block-axis space in its parent;
//   • an in-flow box with `clear` whose HYPOTHETICAL top border edge
//     (normal §8.3.1 collapsing, clear:none) is not past the relevant
//     float bottoms gets CLEARANCE: spacing above its margin-top sized so
//     its top border edge lands EXACTLY at the float's bottom outer edge
//     (the greater-of rule collapses to that when clearance triggers);
//   • clearance inhibits the cleared box's top margin from collapsing
//     with preceding/parent margins — the whole adjoining group (its own
//     margin-top plus the first-in-flow-descendant chain, e.g. the
//     -1000px child of clear-on-parent-with-margins) is ABSORBED;
//   • when the cleared box's margin group would collapse THROUGH ancestor
//     top edges (§8.3.1 adjoining chains), any float anchored inside a
//     crossed ancestor would be PULLED DOWN with the margin — so
//     clearance is forced no matter how large the margin is
//     (adjoining-float-before-clearance's assert text verbatim).
//
// The resolver simulates that model over the projected box tree
// (FloatClearanceModel) and emits per-component adjustments the two
// native renderers apply mechanically: zero flow height for floats, and
// an applied-margin override for the cleared box + its absorbed chain.
// A null resolve is the IDENTITY (frozen pre-wave-42 rendering).

import com.styleconverter.runtime.core.ir.IRComponent

/** Per-component §9.5.2 adjustment (consumed by both block child loops). */
data class ClearanceAdjustment(
    // True for floats: the box paints at its flow slot but reports ZERO
    // block-axis size to the stack (out-of-flow, §9.5/§9.5.2).
    val zeroFlowHeight: Boolean = false,
    // Non-null for the cleared box and its absorbed chain: the APPLIED
    // top margin replacing the declared one (clearance + absorbed group
    // folded in; 0 for absorbed descendants).
    val appliedTopPx: Double? = null,
    // The applied bottom margin riding the same override channel (the
    // declared value passes through unchanged — §9.5.2 only touches top).
    val appliedBottomPx: Double? = null,
    // Wave 58: a formatting context pushed right by the floats beside it.
    val shiftRightPx: Double = 0.0,
)

/** A whole scope's resolution, id-keyed (order-independent on purpose). */
data class FloatClearancePlan(
    // Every component id inside the scope (root included): gates the
    // §8.3.1 collapse-plan suppression so the two emulations never both
    // move the same margins.
    val scopeIds: Set<String>,
    // The per-component adjustments; ids absent here render untouched.
    val adjustments: Map<String, ClearanceAdjustment>,
    // Wave 58 (FloatClearedStack): containers whose floats also clear, by id,
    // and the context beside them whose own floats wrap at its width.
    val stacks: Map<String, FloatAvoidShape> = emptyMap(),
    val wrapRow: String? = null,
)

object FloatClearance {

    /**
     * Resolve a §9.5.2 plan for [root]'s subtree, or null (identity).
     * [root] must be a composed ROOT component (slot-parentless) or a BFC
     * root: the scope's floats and clear box then provably share [root]'s
     * block formatting context, so no out-of-scope float can matter.
     * Pure — the JVM/XCTest pin tables run it device-free.
     */
    fun resolve(root: IRComponent): FloatClearancePlan? {
        // Cheap pre-gate: without BOTH a Float and a Clear wire somewhere
        // in the subtree no scope can exist — skip the full projection
        // (this runs for every block container in WPT capture).
        if (!hasWire(root, "Float") || !hasWire(root, "Clear")) return null
        // Attach gate (see kdoc): without it a mid-tree resolve could miss
        // same-BFC floats above it and compute a short clear line.
        val tree = FloatClearanceModel.project(root, null) ?: return FloatClearedStack.plan(root)
        if (root.slot?.parent != null && !tree.bfcRoot) return null
        // Depth-first box list in document order — the order both natives
        // render block children (Order bails in the projection).
        val ordered = mutableListOf<ClearanceNode>()
        fun walk(n: ClearanceNode) { ordered.add(n); n.children.forEach(::walk) }
        walk(tree)
        // The scope's floats and clearing boxes.
        val floats = ordered.filter { it.floatSide != FloatValue.NONE }
        val clears = ordered.filter { it.clear != ClearValue.NONE }
        // Nothing to do without both actors; MULTIPLE clear boxes would
        // need sequential clearance state (the `<br clear>` ladders of
        // css-writing-modes abs-pos-border-offset-*) — out of scope.
        if (floats.isEmpty() || clears.size != 1) return null
        val cleared = clears.single()
        // Every float must PRECEDE the cleared box in document order or stand
        // INSIDE it. An inner float (wave 58, adjoining-float-nested-forced-
        // clearance) leaves the flow too, but it is placed after the clearance
        // and so never moves the clear line. One AFTER the box still bails.
        val clearedAt = ordered.indexOf(cleared)
        val (inner, before) = floats.partition { within(it, cleared) }
        if (before.any { ordered.indexOf(it) > clearedAt }) return null
        // Wave 58: a float below another formatting context belongs to that one.
        if (floats.any { f -> generateSequence(f.parent) { it.parent }.any { it !== tree && it.bfcRoot } }) return null
        // ≥2 consecutive same-side float siblings are the wave-19 RUN
        // shape — FloatRowPacking owns those; both models firing on one
        // container would place the floats twice.
        for (n in ordered) {
            for (i in 1 until n.children.size) {
                val a = n.children[i - 1]; val b = n.children[i]
                if (a.floatSide != FloatValue.NONE && a.floatSide == b.floatSide) return null
            }
        }
        // Floats need provable extents for the ledger: explicit px height
        // (margins already px-proven by the projection).
        if (floats.any { it.heightPx == null }) return null
        // …and those extents must be the WHOLE block-axis outer size. Under
        // the CSS initial `box-sizing: content-box` (css-sizing-3 §5.1) the
        // float's margin edge is marginTop + paddingTop + height +
        // paddingBottom + marginBottom, but floatBottomOuter below adds only
        // the margins and the height — a padded float would clear to a line
        // short by its padding band. A BoxSizing wire flips WHICH of the two
        // readings is right (border-box folds the padding into `height`), and
        // the projection cannot prove the used value either way. So bail the
        // whole scope, exactly like the projection's Border bail: the file
        // banner's contract is that the plan fires only when every simulated
        // position is exact, never as a guess.
        if (floats.any {
                it.paddingTopPx != 0.0 || it.paddingBottomPx != 0.0 ||
                    it.comp.properties.any { p -> p.type == "BoxSizing" }
            }
        ) return null
        // At most ONE float per side: two same-side floats stack per
        // §9.5.1 rules 2/3 (beside or below each other), geometry this
        // ledger does not model — opposite sides coexist at the top
        // (clear-on-child-with-margins-2's left/right pair).
        for (side in listOf(FloatValue.LEFT, FloatValue.RIGHT)) {
            if (before.count { it.floatSide == side } > 1) return null
            if (inner.count { it.floatSide == side } > 1) return null
        }
        // The cleared box's §8.3.1 top-margin GROUP: its own margin-top
        // plus the first-in-flow-descendant chain while nothing separates
        // the margins (no top padding, no BFC root).
        val group = FloatClearanceChain.descend(cleared) ?: return null
        val absorbed: List<ClearanceNode> = group.absorbed
        // FLOW DISCIPLINE — every box on a float's or the cleared box's
        // ancestor chain must be the first real in-flow content of its
        // parent (preceding siblings float or zero-outer): that pins every
        // anchor at its parent's content top, the only flow arithmetic
        // this lane implements (see zeroOuter below).
        val anchored = floats + cleared
        for (box in anchored) {
            var cur: ClearanceNode = box
            while (true) {
                val p = cur.parent ?: break
                // An inner float's chain ends at the cleared box, which has its
                // own turn; a wrapper whose margin the group took stands at 0.
                if (cur === cleared && box !== cleared) break
                val taken = cur in absorbed
                // An INTERMEDIATE wrapper (strictly between an anchored box
                // and the scope root) carrying a block-start margin is NOT
                // modelable by the literal contentTop ledger below: by the
                // first-in-flow rule this loop enforces, that margin is
                // adjoining to its parent's top margin (§8.3.1) and can
                // escape the scope root entirely, so adding it literally
                // would misplace the box. Bail instead. The anchored boxes'
                // OWN margins stay modeled (a float's in floatBottomOuter,
                // the cleared box's in the §8.3.1 group below). Wave 56 (L13
                // U3): a margin its parent HOLDS cannot escape — see heldMargin.
                if (cur !== box && cur.marginTopPx != 0.0 && !taken && !heldMargin(cur, cleared)) return null
                val idx = p.children.indexOf(cur)
                for (i in 0 until idx) {
                    val sib = p.children[i]
                    // Wave 58: a self-collapsing box the group took is 0 tall too.
                    if (sib.floatSide == FloatValue.NONE && !zeroOuter(sib) &&
                        !(FloatClearanceChain.selfCollapsing(sib) && sib in absorbed)
                    ) return null
                }
                cur = p
            }
        }
        // Absolute content-top positions (scope-root coordinates): with
        // the flow discipline above, a box's border top is its parent's
        // content top plus its own (literal) margin-top, and content top
        // adds the block-start padding (plus the root's own top border).
        fun contentTop(n: ClearanceNode): Double {
            val p = n.parent ?: return n.edgeTopPx // root border edge = 0
            return contentTop(p) + n.marginTopPx + n.paddingTopPx
        }
        // Float ledger: top = parent's content top + own margin-top;
        // bottom OUTER edge adds height + margin-bottom (§9.5.2 clears
        // past the bottom *outer* edge, i.e. the margin edge).
        fun floatBottomOuter(f: ClearanceNode): Double =
            contentTop(f.parent!!) + f.marginTopPx + f.heightPx!! + f.marginBottomPx
        // ASCENT — which ancestor top edges would the group collapse
        // through with clear:none? Crossing is blocked by top padding, by
        // a BFC root, or by preceding real in-flow content; a crossed
        // ancestor is DISPLACED by the margin in the hypothetical, pulling
        // every float inside it down with it (the forced-clearance case).
        val crossed = mutableListOf<ClearanceNode>()
        // Wave 58: the ancestor whose OWN margin joins the group, if any. Its
        // parent holds it, so the group stops there.
        var joined: ClearanceNode? = null
        var climb: ClearanceNode = cleared
        while (true) {
            val p = climb.parent ?: break
            // First-in-flow check for the climbing box (floats/zero-outer
            // siblings are margin-transparent per §8.3.1's adjoining rule).
            val idx = p.children.indexOf(climb)
            if ((0 until idx).any { p.children[it].floatSide == FloatValue.NONE && !zeroOuter(p.children[it]) }) break
            // Blockers: padding band or BFC edge stops the chain (§8.3.1).
            if (p.edgeTopPx != 0.0 || p.bfcRoot) break
            // A crossed ancestor's own margin joins the group. Modeled when
            // p's own parent holds the result and p holds no float the
            // displacement would pull along; else bail rather than misplace.
            if (p.marginTopPx != 0.0) {
                if (!heldMargin(p, cleared)) return null
                joined = p
                break
            }
            crossed.add(p); climb = p
        }
        // Relevant floats for this clear side (BOTH clears either side).
        val relevant = before.filter {
            cleared.clear == ClearValue.BOTH ||
                (cleared.clear == ClearValue.LEFT || cleared.clear == ClearValue.INLINE_START) == (it.floatSide == FloatValue.LEFT)
        }
        if (relevant.isEmpty()) return null
        // The clear line: lowest relevant bottom outer edge (§9.5.2).
        val clearLine = relevant.maxOf { floatBottomOuter(it) }
        // Hypothetical top border edge (clear:none, §8.3.1 collapsing):
        // the group anchors at the cleared box's flow slot.
        val anchor = contentTop(cleared.parent ?: return null)
        val total = FloatClearanceChain.collapse(group.margins + listOfNotNull(joined?.marginTopPx))
        val clearedHypothetical = (joined?.parent?.let { contentTop(it) } ?: anchor) + total
        // Forced case: a relevant float inside a crossed (displaced)
        // ancestor moves WITH the margin — it can never be passed.
        val pulled = relevant.any { f ->
            generateSequence(f.parent) { it.parent }.any { it in crossed }
        }
        val clearance = pulled || clearedHypothetical < clearLine
        val clearedTop = if (clearance) clearLine else clearedHypothetical
        // The cleared box's bottom margin passes through unchanged, but
        // rides the same override channel — negative would leave scope.
        if (cleared.marginBottomPx < 0.0) return null
        // Emit: every float zero-flows (out of flow), the cleared box gets
        // the clearance-adjusted margin, absorbed chain members get 0.
        val adjustments: MutableMap<String, ClearanceAdjustment>
        if (clearance) {
            // Applied top margin: places the top border edge exactly on the
            // clear line (greater-of rule under a triggered clearance). A
            // negative applied margin would need offset plumbing — bail.
            val appliedTop = clearLine - anchor
            if (appliedTop < 0.0) return null
            adjustments = mutableMapOf()
            adjustments[cleared.comp.id] =
                ClearanceAdjustment(appliedTopPx = appliedTop, appliedBottomPx = cleared.marginBottomPx)
            absorbed.forEach {
                adjustments[it.comp.id] = ClearanceAdjustment(appliedTopPx = 0.0, appliedBottomPx = 0.0)
            }
        } else {
            // Wave 58 (clear-on-parent-with-margins-no-clearance): the margins
            // alone carry the box past the floats.
            adjustments = FloatClearanceChain.withoutClearance(
                ordered, cleared, group, crossed + listOfNotNull(joined), total) ?: return null
        }
        // §9.5: a formatting context at the end of the chain keeps clear of the
        // floats that are left. Boxes of the group stand at `clearedTop`.
        val placed = before.map {
            FloatClearanceChain.Placed(it, floatBottomOuter(it) - it.heightPx!! - it.marginBottomPx)
        }.toMutableList()
        val mustEnclose = tree.bfcRoot && tree.heightPx == null
        if (group.last.bfcRoot || mustEnclose) for (f in inner) {
            // Only a float straight on the group's line has a proven top.
            val p = f.parent ?: return null
            if (f.marginTopPx != 0.0 || f.marginBottomPx != 0.0) return null
            if (p !== cleared && p !in absorbed) return null
            placed.add(FloatClearanceChain.Placed(f, clearedTop + p.paddingTopPx))
        }
        val shift = FloatClearanceChain.avoid(group.last, clearedTop, placed) ?: return null
        if (shift.down != 0.0 || shift.right != 0.0) {
            val id = group.last.comp.id
            adjustments[id]?.let {
                adjustments[id] = it.copy(
                    appliedTopPx = (it.appliedTopPx ?: 0.0) + shift.down, shiftRightPx = shift.right)
            }
        }
        // §10.6.7: an auto-height formatting context is as tall as its floats. The
        // stack is not, once they leave it, so what follows must reach that far.
        if (mustEnclose) {
            val flowBottom = clearedTop + shift.down + (group.last.heightPx ?: 0.0)
            if (placed.any { it.bottom + it.node.marginBottomPx > flowBottom }) return null
        }
        floats.forEach { adjustments[it.comp.id] = ClearanceAdjustment(zeroFlowHeight = true) }
        return FloatClearancePlan(ordered.map { it.comp.id }.toSet(), adjustments)
    }

    /**
     * Wave 56 (L13 U3) — [n]'s top margin stays INSIDE its parent: §8.3.1
     * margins are not adjoining across a top padding band or a BFC edge, so the
     * literal contentTop ledger is exact for it (CSS2/floats-clear/clear-after-
     * top-margin: 80px below a 10px padding). Refused while [n] holds a float:
     * a crossed box would pull that float along, which the ledger cannot say.
     * Floats inside [cleared] do not count: they follow it.
     */
    private fun heldMargin(n: ClearanceNode, cleared: ClearanceNode): Boolean {
        val p = n.parent ?: return false                           // the scope root has no holder in sight
        return (p.edgeTopPx != 0.0 || p.bfcRoot) && !holdsFloat(n, cleared)
    }

    /** Does [n]'s subtree, [cleared]'s left out, contain a float? */
    private fun holdsFloat(n: ClearanceNode, cleared: ClearanceNode): Boolean =
        n !== cleared && n.children.any { it.floatSide != FloatValue.NONE || holdsFloat(it, cleared) }

    /** Is [n] somewhere below [box]? */
    private fun within(n: ClearanceNode, box: ClearanceNode): Boolean =
        generateSequence(n.parent) { it.parent }.any { it === box }

    /** Any box in [comp]'s subtree declaring the [type] wire at all. */
    private fun hasWire(comp: IRComponent, type: String): Boolean =
        comp.properties.any { it.type == type } ||
            comp.children.orEmpty().any { hasWire(it, type) }

    /**
     * A margin-transparent zero box (§8.3.1 self-collapsing shape): no
     * explicit height, no margins/paddings, not a BFC root, and every
     * child a float or itself zero-outer — contributes exactly 0 to flow
     * and lets adjoining margins pass through (the `<div>` wrapper around
     * adjoining-float-before-clearance's float).
     */
    private fun zeroOuter(n: ClearanceNode): Boolean =
        n.floatSide == FloatValue.NONE && n.clear == ClearValue.NONE &&
            n.heightPx == null && n.marginTopPx == 0.0 && n.marginBottomPx == 0.0 &&
            n.paddingTopPx == 0.0 && n.paddingBottomPx == 0.0 && !n.bfcRoot &&
            n.children.all { it.floatSide != FloatValue.NONE || zeroOuter(it) }
}

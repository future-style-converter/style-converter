//
//  FloatClearance.swift
//  StyleEngine/layout — wave-42 lane W5.
//
//  CSS 2.2 §9.5.2 clearance, the pure math twin of Compose
//  layout/FloatClearance.kt (byte-parallel — the shared pin tables in
//  FloatClearanceTest.kt ↔ FloatClearanceTests.swift diff verbatim).
//
//  What the natives got wrong (wave-41 T7 evidence, CSS2/floats-clear):
//  single floats were laid as IN-FLOW stacked blocks and a clearing
//  sibling's margin-top applied in full — adjoining-float-before-
//  clearance rendered green/400px-red/green where Chromium's ref is one
//  100px green square. §9.5.2's actual contract:
//    • a float is out of flow: NO block-axis space in its parent;
//    • an in-flow box with `clear` whose HYPOTHETICAL top border edge
//      (normal §8.3.1 collapsing, clear:none) is not past the relevant
//      float bottoms gets CLEARANCE: its top border edge lands EXACTLY
//      at the float's bottom outer edge (the greater-of rule collapses
//      to that when clearance triggers);
//    • clearance inhibits the cleared box's top-margin group (its own
//      margin plus the first-in-flow-descendant chain, e.g. the -1000px
//      child of clear-on-parent-with-margins) — the group is ABSORBED;
//    • when that group would collapse THROUGH ancestor top edges, any
//      float anchored inside a crossed ancestor would be PULLED DOWN
//      with the margin — clearance is forced no matter how large the
//      margin is (adjoining-float-before-clearance's assert verbatim).
//
//  A nil resolve is the IDENTITY (frozen pre-wave-42 rendering).
//

// Foundation for Double math; the SwiftUI adapter lives in
// ClearanceZeroFlow.swift so XCTest runs this file view-free.
import Foundation

enum FloatClearance {

    /// Per-component §9.5.2 adjustment (consumed by the block child loop).
    struct Adjustment: Equatable {
        /// True for floats: paint at the flow slot, report ZERO height.
        var zeroFlowHeight: Bool = false
        /// Non-nil for the cleared box / absorbed chain: the APPLIED top
        /// margin replacing the declared one (clearance folded in).
        var appliedTopPx: Double? = nil
        /// The applied bottom margin riding the same override channel.
        var appliedBottomPx: Double? = nil
        /// Wave 58: a formatting context pushed right by the floats beside it.
        var shiftRightPx: Double = 0
    }

    /// A whole scope's resolution, id-keyed (order-independent).
    struct Plan: Equatable {
        /// Every component id in the scope (root included): gates the
        /// §8.3.1 collapse-plan suppression so the two emulations never
        /// both move the same margins.
        let scopeIds: Set<String>
        /// Per-component adjustments; absent ids render untouched.
        let adjustments: [String: Adjustment]
        /// Wave 58 (FloatClearedStack): containers whose floats also clear, by
        /// id, and the context beside them whose own floats wrap at its width.
        var stacks: [String: FloatAvoidPlan.Shape] = [:]
        var wrapRow: String? = nil
    }

    /// Resolve a §9.5.2 plan for `root`'s subtree, or nil (identity).
    /// `root` must be a composed ROOT (slot-parentless) or a BFC root:
    /// the scope's floats and clear box then provably share `root`'s
    /// block formatting context — no out-of-scope float can matter.
    static func resolve(_ root: IRComponent) -> Plan? {
        // Cheap pre-gate: without BOTH a Float and a Clear wire in the
        // subtree no scope can exist (this runs per block container).
        guard hasWire(root, "Float"), hasWire(root, "Clear") else { return nil }
        // Strict projection; any unproven box aborts (model file banner).
        guard let tree = FloatClearanceModel.project(root, parent: nil) else { return FloatClearedStack.plan(root) }
        // Attach gate (see above) — mid-tree non-BFC attach could miss
        // same-BFC floats above it and compute a short clear line.
        if root.slot?.parent != nil && !tree.bfcRoot { return nil }
        // Depth-first box list in document order (Order wires bailed).
        var ordered: [ClearanceNode] = []
        func walk(_ n: ClearanceNode) { ordered.append(n); n.children.forEach(walk) }
        walk(tree)
        // The scope's actors.
        let floats = ordered.filter { $0.floatSide != nil }
        let clears = ordered.filter { $0.clear != nil }
        // Nothing to do without both; MULTIPLE clear boxes would need
        // sequential clearance state (`<br clear>` ladders) — bail.
        guard !floats.isEmpty, clears.count == 1, let cleared = clears.first else { return nil }
        // Every float must PRECEDE the cleared box in document order or stand
        // INSIDE it. An inner float (wave 58, adjoining-float-nested-forced-
        // clearance) leaves the flow too, but it is placed after the clearance
        // and so never moves the clear line. One AFTER the box still bails.
        guard let clearedAt = ordered.firstIndex(where: { $0 === cleared }) else { return nil }
        let inner = floats.filter { within($0, cleared) }
        let before = floats.filter { !within($0, cleared) }
        for f in before where ordered.firstIndex(where: { $0 === f })! > clearedAt { return nil }
        // Wave 58: a float below another formatting context belongs to that one.
        for f in floats {
            var p = f.parent
            while let q = p, q !== tree { if q.bfcRoot { return nil }; p = q.parent }
        }
        // ≥2 consecutive same-side float siblings are the wave-19 RUN
        // shape — FloatRowPacking owns those (double placement otherwise).
        for n in ordered {
            for i in 1..<max(1, n.children.count) where
                n.children[i - 1].floatSide != nil &&
                n.children[i - 1].floatSide == n.children[i].floatSide { return nil }
        }
        // Floats need provable extents for the ledger.
        if floats.contains(where: { $0.heightPx == nil }) { return nil }
        // …and those extents must be the WHOLE block-axis outer size. Under
        // the CSS initial `box-sizing: content-box` (css-sizing-3 §5.1) the
        // float's margin edge is marginTop + paddingTop + height +
        // paddingBottom + marginBottom, but bottomOuter below adds only the
        // margins and the height — a padded float would clear to a line short
        // by its padding band. A BoxSizing wire flips WHICH of the two
        // readings is right (border-box folds the padding into `height`), and
        // the projection cannot prove the used value either way. So bail the
        // whole scope, exactly like the projection's Border bail: the model
        // banner's contract is that the plan fires only when every simulated
        // position is exact, never as a guess. (Byte-parallel with the
        // Compose twin's identical bail.)
        if floats.contains(where: {
            $0.paddingTopPx != 0 || $0.paddingBottomPx != 0 ||
                $0.comp.properties.contains { p in p.type == "BoxSizing" }
        }) { return nil }
        // At most ONE float per side: same-side pairs stack per §9.5.1
        // rules 2/3 — geometry this ledger does not model.
        for side in ["LEFT", "RIGHT"] {
            if before.filter({ $0.floatSide == side }).count > 1 { return nil }
            if inner.filter({ $0.floatSide == side }).count > 1 { return nil }
        }
        // The cleared box's §8.3.1 top-margin GROUP: its own margin plus
        // the first-in-flow-descendant chain while nothing separates the
        // margins (no top padding, no BFC root).
        guard let group = FloatClearanceChain.descend(cleared) else { return nil }
        let absorbed = group.absorbed
        // FLOW DISCIPLINE — every box on a float's or the cleared box's
        // ancestor chain must be the first real in-flow content of its
        // parent (preceding siblings float or zero-outer): that pins
        // every anchor at its parent's content top, the only flow
        // arithmetic this lane implements.
        for box in floats + [cleared] {
            var cur = box
            // An inner float's chain ends at the cleared box, which has its own
            // turn; a wrapper whose margin the group took stands at 0.
            while let p = cur.parent, !(cur === cleared && box !== cleared) {
                let taken = absorbed.contains { $0 === cur }
                // An INTERMEDIATE wrapper (strictly between an anchored box
                // and the scope root) carrying a block-start margin is NOT
                // modelable by the literal contentTop ledger below: by the
                // first-in-flow rule this loop enforces, that margin is
                // adjoining to its parent's top margin (§8.3.1) and can
                // escape the scope root entirely, so adding it literally
                // would misplace the box. Bail instead. The anchored boxes'
                // OWN margins stay modeled (a float's in bottomOuter, the
                // cleared box's in the §8.3.1 group below). Wave 56 (L13 U3):
                // a margin its parent HOLDS cannot escape — see heldMargin.
                if cur !== box && cur.marginTopPx != 0 && !taken && !heldMargin(cur, cleared) { return nil }
                guard let idx = p.children.firstIndex(where: { $0 === cur }) else { return nil }
                for i in 0..<idx where p.children[i].floatSide == nil && !zeroOuter(p.children[i]) {
                    // Wave 58: a self-collapsing box the group took is 0 tall too.
                    let sibling = p.children[i]
                    if !(FloatClearanceChain.selfCollapsing(sibling)
                         && absorbed.contains { $0 === sibling }) { return nil }
                }
                cur = p
            }
        }
        // Absolute content-top positions (scope-root coordinates): with
        // the flow discipline, a box's border top is its parent's
        // content top plus its own literal margin-top; content top adds
        // the block-start padding (plus the root's own top border).
        func contentTop(_ n: ClearanceNode) -> Double {
            guard let p = n.parent else { return n.edgeTopPx } // root border edge = 0
            return contentTop(p) + n.marginTopPx + n.paddingTopPx
        }
        // Float ledger: bottom OUTER edge = content top + own margin-top
        // + height + margin-bottom (§9.5.2 clears past the MARGIN edge).
        func bottomOuter(_ f: ClearanceNode) -> Double {
            contentTop(f.parent!) + f.marginTopPx + f.heightPx! + f.marginBottomPx
        }
        // ASCENT — which ancestor top edges would the group collapse
        // through with clear:none? Blocked by top padding, a BFC root,
        // or preceding real in-flow content; a crossed ancestor is
        // DISPLACED in the hypothetical, pulling its floats with it.
        var crossed: [ClearanceNode] = []
        // Wave 58: the ancestor whose OWN margin joins the group, if any. Its
        // parent holds it, so the group stops there.
        var joined: ClearanceNode? = nil
        var climb = cleared
        while let p = climb.parent {
            guard let idx = p.children.firstIndex(where: { $0 === climb }) else { return nil }
            // First-in-flow modulo floats/zero-outer (§8.3.1 adjoining).
            if (0..<idx).contains(where: { p.children[$0].floatSide == nil && !zeroOuter(p.children[$0]) }) { break }
            // Blockers: padding band or BFC edge stops the chain.
            if p.edgeTopPx != 0 || p.bfcRoot { break }
            // A crossed ancestor's own margin joins the group. Modeled when
            // p's own parent holds the result and p holds no float the
            // displacement would pull along; else bail rather than misplace.
            if p.marginTopPx != 0 {
                if !heldMargin(p, cleared) { return nil }
                joined = p
                break
            }
            crossed.append(p); climb = p
        }
        // Relevant floats for this clear side (BOTH clears either side).
        let clearsLeft = cleared.clear == "LEFT" || cleared.clear == "INLINE_START"
        let relevant = before.filter {
            cleared.clear == "BOTH" || clearsLeft == ($0.floatSide == "LEFT")
        }
        guard !relevant.isEmpty else { return nil }
        // The clear line: lowest relevant bottom outer edge (§9.5.2).
        let clearLine = relevant.map(bottomOuter).max()!
        // Hypothetical top border edge (clear:none, §8.3.1 collapsing).
        guard let clearedParent = cleared.parent else { return nil }
        let anchor = contentTop(clearedParent)
        let total = FloatClearanceChain.collapse(group.margins + (joined.map { [$0.marginTopPx] } ?? []))
        let clearedHypothetical = (joined?.parent.map { contentTop($0) } ?? anchor) + total
        // Forced case: a relevant float inside a crossed (displaced)
        // ancestor moves WITH the margin — it can never be passed.
        let pulled = relevant.contains { f in
            // Explicit ancestor walk (a lazy `sequence` of optionals
            // never terminates on nil — the double-optional pitfall).
            var anc = f.parent
            while let a = anc {
                if crossed.contains(where: { $0 === a }) { return true }
                anc = a.parent
            }
            return false
        }
        let clearance = pulled || clearedHypothetical < clearLine
        let clearedTop = clearance ? clearLine : clearedHypothetical
        // The cleared box's pass-through bottom must stay non-negative.
        if cleared.marginBottomPx < 0 { return nil }
        // Emit: floats zero-flow (out of flow), the cleared box gets the
        // clearance-adjusted margin, absorbed chain members get 0.
        var adjustments: [String: Adjustment] = [:]
        if clearance {
            // Applied top margin: places the top border edge exactly on the
            // clear line. A negative applied margin would need offset
            // plumbing this lane does not add — bail.
            let appliedTop = clearLine - anchor
            if appliedTop < 0 { return nil }
            adjustments[cleared.comp.id] =
                Adjustment(appliedTopPx: appliedTop, appliedBottomPx: cleared.marginBottomPx)
            for a in absorbed {
                adjustments[a.comp.id] = Adjustment(appliedTopPx: 0, appliedBottomPx: 0)
            }
        } else {
            // Wave 58 (clear-on-parent-with-margins-no-clearance): the margins
            // alone carry the box past the floats.
            guard let lone = FloatClearanceChain.withoutClearance(
                ordered, cleared: cleared, group: group,
                reached: crossed + (joined.map { [$0] } ?? []), total: total) else { return nil }
            adjustments = lone
        }
        // §9.5: a formatting context at the end of the chain keeps clear of the
        // floats that are left. Boxes of the group stand at `clearedTop`.
        var placed = before.map { (node: $0, top: bottomOuter($0) - $0.heightPx! - $0.marginBottomPx) }
        let mustEnclose = tree.bfcRoot && tree.heightPx == nil
        for f in inner where group.last.bfcRoot || mustEnclose {
            // Only a float straight on the group's line has a proven top.
            guard f.marginTopPx == 0, f.marginBottomPx == 0, let p = f.parent,
                  p === cleared || absorbed.contains(where: { $0 === p }) else { return nil }
            placed.append((node: f, top: clearedTop + p.paddingTopPx))
        }
        guard let shift = FloatClearanceChain.avoid(group.last, top: clearedTop, floats: placed) else { return nil }
        if shift.down != 0 || shift.right != 0 {
            let id = group.last.comp.id
            var moved = adjustments[id] ?? Adjustment()
            moved.appliedTopPx = (moved.appliedTopPx ?? 0) + shift.down
            moved.shiftRightPx = shift.right
            adjustments[id] = moved
        }
        // §10.6.7: an auto-height formatting context is as tall as its floats. The
        // stack is not, once they leave it, so what follows must reach that far.
        if mustEnclose {
            let flowBottom = clearedTop + shift.down + (group.last.heightPx ?? 0)
            if placed.contains(where: { $0.top + $0.node.heightPx! + $0.node.marginBottomPx > flowBottom }) { return nil }
        }
        for f in floats { adjustments[f.comp.id] = Adjustment(zeroFlowHeight: true) }
        return Plan(scopeIds: Set(ordered.map { $0.comp.id }), adjustments: adjustments)
    }

    /// Wave 56 (L13 U3) — `n`'s top margin stays INSIDE its parent: §8.3.1
    /// margins are not adjoining across a top padding band or a BFC edge, so
    /// the literal contentTop ledger is exact for it (CSS2/floats-clear/clear-
    /// after-top-margin: 80px below a 10px padding). Refused while `n` holds a
    /// float: a crossed box would pull that float along, which the ledger
    /// cannot say. Floats inside `cleared` do not count: they follow it.
    private static func heldMargin(_ n: ClearanceNode, _ cleared: ClearanceNode) -> Bool {
        guard let p = n.parent else { return false }               // the scope root has no holder in sight
        return (p.edgeTopPx != 0 || p.bfcRoot) && !holdsFloat(n, cleared)
    }

    /// Does `n`'s subtree, `cleared`'s left out, contain a float?
    private static func holdsFloat(_ n: ClearanceNode, _ cleared: ClearanceNode) -> Bool {
        n !== cleared && n.children.contains { $0.floatSide != nil || holdsFloat($0, cleared) }
    }

    /// Is `n` somewhere below `box`?
    private static func within(_ n: ClearanceNode, _ box: ClearanceNode) -> Bool {
        var cur = n.parent
        while let c = cur { if c === box { return true }; cur = c.parent }
        return false
    }

    /// Any box in `comp`'s subtree declaring the `type` wire at all.
    private static func hasWire(_ comp: IRComponent, _ type: String) -> Bool {
        comp.properties.contains { $0.type == type } ||
            (comp.children ?? []).contains { hasWire($0, type) }
    }

    /// A margin-transparent zero box (§8.3.1 self-collapsing shape): no
    /// explicit height, no margins/paddings, not a BFC root, every child
    /// a float or itself zero-outer — contributes exactly 0 to flow and
    /// lets adjoining margins pass through (the `<div>` wrapper around
    /// adjoining-float-before-clearance's float).
    static func zeroOuter(_ n: ClearanceNode) -> Bool {
        n.floatSide == nil && n.clear == nil &&
            n.heightPx == nil && n.marginTopPx == 0 && n.marginBottomPx == 0 &&
            n.paddingTopPx == 0 && n.paddingBottomPx == 0 && !n.bfcRoot &&
            n.children.allSatisfy { $0.floatSide != nil || zeroOuter($0) }
    }
}

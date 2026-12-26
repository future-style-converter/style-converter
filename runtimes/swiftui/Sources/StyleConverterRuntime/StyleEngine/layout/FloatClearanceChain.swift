//
//  FloatClearanceChain.swift
//  StyleEngine/layout — wave 58, lane L33.
//
//  The margin-chain half of the CSS 2.2 §9.5.2 clearance emulation
//  (FloatClearance.swift calls it; twin: Compose layout/FloatClearanceChain.kt,
//  same names, same numbers). Three questions, all on proven px boxes:
//    • descend — which top margins are adjoining to the cleared box's own
//      (§8.3.1), looking past floats and self-collapsing boxes;
//    • withoutClearance — where that margin group lands when the cleared box
//      is already past the floats and needs no clearance;
//    • avoid — how far a formatting context at the end of the chain must move
//      to stand beside or below the floats that are left (§9.5).
//

import Foundation

enum FloatClearanceChain {

    /// The §8.3.1 group of the cleared box, top down.
    struct Group {
        /// Every adjoining margin, the cleared box's own first.
        var margins: [Double]
        /// The boxes below the cleared one whose margins the group took.
        var absorbed: [ClearanceNode] = []
        /// The box the chain ends at: the first one with an extent of its own.
        var last: ClearanceNode
    }

    /// Where a formatting context goes among floats: extra px down, px right.
    struct Shift: Equatable { let down: Double; let right: Double }

    /// §8.3.1 collapsed value: largest positive plus most negative.
    static func collapse(_ m: [Double]) -> Double {
        (m.filter { $0 > 0 }.max() ?? 0) + (m.filter { $0 < 0 }.min() ?? 0)
    }

    /// §8.3.1: a box whose own top and bottom margins are adjoining (no
    /// height, padding or line, no formatting context, nothing in flow inside
    /// that has an extent). Borders below the scope root bail in the model.
    static func selfCollapsing(_ n: ClearanceNode) -> Bool {
        n.floatSide == nil && n.clear == nil && (n.heightPx ?? 0) == 0 &&
            n.paddingTopPx == 0 && n.paddingBottomPx == 0 && !n.bfcRoot &&
            n.children.allSatisfy { $0.floatSide != nil || selfCollapsing($0) }
    }

    /// The margins adjoining to `cleared`'s top margin. Floats are out of flow,
    /// so they neither end the chain nor join it. Nil: a bottom margin would
    /// have to leave the cleared box, which the plan cannot say.
    static func descend(_ cleared: ClearanceNode) -> Group? {
        var g = Group(margins: [cleared.marginTopPx], last: cleared)
        var cur: ClearanceNode? = cleared
        while let box = cur, !box.bfcRoot, box.paddingTopPx == 0 {
            cur = nil
            var throughBottom = false
            for c in box.children where c.floatSide == nil {
                if selfCollapsing(c) {
                    // Its margins and its content's are all one set.
                    throughBottom = absorb(c, into: &g) || throughBottom
                    continue
                }
                g.margins.append(c.marginTopPx)
                // A margin below the chain's end collapses with what follows.
                if c.marginBottomPx != 0 { return nil }
                g.absorbed.append(c); g.last = c; cur = c
                break
            }
            if cur == nil && throughBottom { return nil }
        }
        return g
    }

    /// Fold a self-collapsing subtree into `g`; true when a bottom margin joined.
    private static func absorb(_ n: ClearanceNode, into g: inout Group) -> Bool {
        g.margins += [n.marginTopPx, n.marginBottomPx]
        g.absorbed.append(n)
        var bottom = n.marginBottomPx != 0
        for c in n.children where c.floatSide == nil {
            bottom = absorb(c, into: &g) || bottom
        }
        return bottom
    }

    /// The cleared box needs no clearance (§9.5.2 "not past the float"): the
    /// floats still leave the flow, and the group lands whole on the outermost
    /// box it reaches. `reached` is that ascent, innermost first; it must end
    /// at a held edge, never at the scope root. Nil when any margin outside
    /// the group exists: this plan switches the §8.3.1 plan off for the scope.
    static func withoutClearance(_ boxes: [ClearanceNode], cleared: ClearanceNode, group: Group,
                                 reached: [ClearanceNode], total: Double) -> [String: FloatClearance.Adjustment]? {
        let chain = [cleared] + reached
        if total < 0 || reached.contains(where: { $0.parent == nil }) { return nil }
        for b in boxes where b.floatSide == nil && !group.absorbed.contains(where: { $0 === b }) {
            if b.marginBottomPx != 0 { return nil }
            if b.marginTopPx != 0 && !chain.contains(where: { $0 === b }) { return nil }
        }
        var out: [String: FloatClearance.Adjustment] = [:]
        for b in chain + group.absorbed {
            out[b.comp.id] = FloatClearance.Adjustment(appliedTopPx: 0, appliedBottomPx: 0)
        }
        out[chain[chain.count - 1].comp.id]?.appliedTopPx = total
        return out
    }

    /// CSS 2.1 §9.5: the border box of a new formatting context must not
    /// overlap a float's margin box; it stands beside the floats when it fits,
    /// else it moves down. `top` is where `box` would start; `floats` are the
    /// placed ones. Nil: the boxes in the way are not all proven px.
    static func avoid(_ box: ClearanceNode, top: Double,
                      floats: [(node: ClearanceNode, top: Double)]) -> Shift? {
        guard box.bfcRoot else { return Shift(down: 0, right: 0) }
        func bottom(_ f: (node: ClearanceNode, top: Double)) -> Double { f.top + (f.node.heightPx ?? 0) }
        // Only floats that reach below the box's top can be in its way.
        let near = floats.filter { bottom($0) > top && ($0.node.heightPx ?? 0) > 0 }
        if near.isEmpty { return Shift(down: 0, right: 0) }
        guard let band = bandWidth(box), let width = widthPx(box), let height = box.heightPx else { return nil }
        var rects: [(left: Bool, width: Double, top: Double, bottom: Double)] = []
        for f in near {
            guard bandWidth(f.node) == band, let w = widthPx(f.node) else { return nil }
            rects.append((f.node.floatSide == "LEFT", w, f.top, bottom(f)))
        }
        // Two floats that share a height must fit side by side as drawn.
        for (i, a) in rects.enumerated() {
            for b in rects[(i + 1)...] where a.top < b.bottom && b.top < a.bottom {
                if a.left == b.left || a.width + b.width > band { return nil }
            }
        }
        for y in ([top] + rects.map(\.bottom)).sorted() {
            let hit = rects.filter { $0.top < y + height && $0.bottom > y }
            let l = hit.filter(\.left).map(\.width).max() ?? 0
            let r = hit.filter { !$0.left }.map(\.width).max() ?? 0
            if l + width + r <= band { return Shift(down: y - top, right: l) }
        }
        return Shift(down: (rects.map(\.bottom).max() ?? top) - top, right: 0)
    }

    /// The width every box of the band shares: the scope root's px width, when
    /// no box between it and `n` narrows or shifts the band. Nil otherwise.
    private static func bandWidth(_ n: ClearanceNode) -> Double? {
        if inlineBands(n) { return nil }
        var cur = n
        while let p = cur.parent {
            if inlineBands(p) { return nil }
            if p.parent == nil { return widthPx(p) }
            if p.comp.properties.contains(where: { $0.type == "Width" || $0.type == "InlineSize" }) { return nil }
            cur = p
        }
        return nil
    }

    /// Any wire that moves or narrows a box on the inline axis.
    private static func inlineBands(_ n: ClearanceNode) -> Bool {
        n.comp.properties.contains { p in
            if inlineBail.contains(p.type) { return true }
            return (p.type.hasPrefix("Margin") || p.type.hasPrefix("Padding"))
                && !blockAxis.contains(where: { p.type.hasSuffix($0) })
        }
    }

    /// Plain-px `Width`, or nil.
    private static func widthPx(_ n: ClearanceNode) -> Double? {
        guard let d = n.comp.properties.last(where: { $0.type == "Width" })?.data,
              d["type"]?.stringValue != "percentage" else { return nil }
        return d["px"]?.doubleValue
    }

    private static let inlineBail: Set<String> = ["BoxSizing", "MinWidth", "MaxWidth", "MinInlineSize", "MaxInlineSize"]
    private static let blockAxis = ["Top", "Bottom", "BlockStart", "BlockEnd"]
}

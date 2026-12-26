//
//  NestedHoistChain.swift
//  StyleEngine/spacing — wave 56, lane L12 (U2).
//
//  Does a nested block container really let a margin out through one of its
//  edges? CSS 2.1 §8.3.1 margins collapse through any number of unpadded,
//  unbordered block edges. MarginCollapse.containerPlan models ONE level, so
//  it refuses (bails B10 / B11) every container holding such a nested
//  container. That refusal is only needed when the nested edge has a margin
//  to let out. Measured: css-cascade/scope-implicit-005-print is
//  `div > [p, div > template > div(100x100)]`. No box below the inner div has
//  a margin, yet the bail threw away the plan and with it the `<p>`'s 16px UA
//  margins, so text and square were painted 16-32px too high on both natives.
//
//  The walk answers "false" only for a chain it can PROVE margin-free; every
//  value or shape it cannot prove answers "true", which keeps the old bail.
//
//  Twin: runtimes/compose/.../runtime/spacing/NestedHoistChain.kt.
//

// CGFloat comparisons on the resolved edges.
import CoreGraphics

// Pure namespace — never instantiated.
enum NestedHoistChain {

    /// Block sizes that keep a box's two edges apart when they are positive
    /// (§8.3.1: "zero or auto computed height", "min-height of zero").
    private static let heightTypes: Set<String> =
        ["Height", "BlockSize", "MinHeight", "MinBlockSize"]

    /// Elements that paint their own content without any text or children on
    /// the wire: they have extent although the IR leaf looks empty.
    private static let replacedTags: Set<String> = [
        "img", "svg", "canvas", "video", "iframe", "object", "embed", "hr",
        "input", "button", "select", "textarea", "progress", "meter",
    ]

    /// Bails B10 / B11 as the planner asks them: is `child` an open-edged
    /// nested container whose edge may let a margin out? Outside WPT capture
    /// the mere shape bails, exactly as before wave 56, so no committed
    /// baseline can move; in WPT capture the walk clears margin-free chains.
    /// `within` is the context `child` itself sits in (wave 57, L9 U2).
    static func needsBail(_ child: IRComponent, edgeIsTop: Bool, wpt: Bool,
                          within: UABlockEdgeContext) -> Bool {
        MarginCollapse.isNestedHoistChainChild(child, edgeIsTop: edgeIsTop)
            && (!wpt || edgeCarriesMargin(child, edgeIsTop: edgeIsTop, within: within))
    }

    /// True unless every margin that could leave `container` through the
    /// given edge is provably zero. `within` is the context `container` sits
    /// in, for its UA margins' em.
    static func edgeCarriesMargin(_ container: IRComponent, edgeIsTop: Bool,
                                  within: UABlockEdgeContext) -> Bool {
        // The children inherit from the container, not from what is above it.
        let inner = within.inside(container)
        // Walk inwards from the edge: only boxes with nothing solid between
        // them and the edge have margins adjoining it. Render order, like the
        // planner's own first / last child.
        let sorted = FlexboxApplier.sorted(container.children ?? [])
        // The container's own text ends the walk where it stands (wave 57, L9
        // U7): a line box. Nil cannot happen here, the open-container test asked.
        guard let textAt = TextAmongBlocks.breaks(container) else { return true }
        let order = edgeIsTop ? Array(sorted.indices) : Array(sorted.indices.reversed())
        for i in order {
            // Text on the edge's side of this child: nothing further adjoins.
            if textAt.contains(edgeIsTop ? i : i + 1) { return false }
            let child = sorted[i]
            // A removed or out-of-flow box has no margin in this chain (§8.3.1
            // is about in-flow boxes) and separates nothing: look past it.
            if hasNoFlowBox(child) { continue }
            // The child's own two margins, UA defaults included. A value the
            // static fold cannot read (auto / negative / %) is unprovable.
            // enabled: this is only asked in WPT capture, where the plan folds
            // the same UA defaults.
            guard let own = inner.edges(child, enabled: true) else { return true }
            if (edgeIsTop ? own.top : own.bottom) > 0 { return true }
            // Follow the chain down through a further open-edged container.
            if MarginCollapse.isNestedHoistChainChild(child, edgeIsTop: edgeIsTop),
               edgeCarriesMargin(child, edgeIsTop: edgeIsTop, within: inner) { return true }
            // A solid child ends the walk: nothing beyond it touches the edge.
            if separatesEdges(child, parent: container) { return false }
            // A box that may be empty lets its far margin through as well.
            if own.top > 0 || own.bottom > 0 { return true }
        }
        // Nothing solid was found, so the whole container may be empty and the
        // OUTER siblings' margins would meet across it. The pairwise fold
        // cannot express that either: keep the bail.
        return true
    }

    /// `display: none`, a float, or an absolutely / fixed positioned box.
    static func hasNoFlowBox(_ c: IRComponent) -> Bool {
        MarginCollapse.rawDisplayKeyword(c) == "NONE"
            || MarginCollapse.childIsFloated(c)
            || ComponentRenderer.isOutOfFlow(c)
    }

    /// True when `c` provably has something between its top and bottom edge.
    private static func separatesEdges(_ c: IRComponent, parent: IRComponent?) -> Bool {
        // A line of text is a line box, which ends adjacency (§8.3.1).
        if c.text?.isEmpty == false { return true }
        // So is a list marker or generated text (wave 57, L9 U5).
        if GeneratedLineBox.isIn(c, parent: parent) { return true }
        // Replaced content and form controls have a box of their own.
        if let tag = c.meta?.sourceTag?.lowercased(), replacedTags.contains(tag) { return true }
        // A positive definite height or min-height.
        if c.properties.contains(where: { heightTypes.contains($0.type) && isPositivePx($0) }) {
            return true
        }
        // Padding, border or a formatting-context boundary. The height types
        // are left out of this question: they were judged by value above,
        // while the gate reads their mere presence.
        let style = StyleBuilder.build(
            from: c.properties.filter { !heightTypes.contains($0.type) })
        if !MarginCollapse.hoistAllowed(style: style, topEdge: true)
            || !MarginCollapse.hoistAllowed(style: style, topEdge: false) { return true }
        // Any in-flow descendant that does so.
        return (c.children ?? []).contains { !hasNoFlowBox($0) && separatesEdges($0, parent: c) }
    }

    /// An exact length above zero (percentages and calc prove nothing here).
    private static func isPositivePx(_ p: IRProperty) -> Bool {
        if case .exact(let px) = extractLength(p.data) { return px > 0 }
        return false
    }
}

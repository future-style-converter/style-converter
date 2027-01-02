//
//  HungFloats.swift
//  StyleEngine/layout — wave 64.
//
//  A block that is no formatting context of its own is as high as its flow, whatever its
//  floats (CSS 2.1 §10.6.3): `<div style="border: 4px solid"><img style="float: left"></div>`
//  is a bar 8px high with the picture hanging out of it. Where the block after it stands
//  beside these floats, FloatFlowLayout hands them on (FloatReport). Here is the rest: nobody
//  asks. Then the block ends with its flow, and the room its floats need stands below the
//  outermost such block, outside its border, so the formatting context around them still
//  holds them (§10.6.7).
//
//  Twin: layout/HungFloats.kt on Compose.
//

import SwiftUI

enum HungFloats {

    /// `hangs`: its own floats leave it. `room`: it keeps their place.
    struct Mark: Equatable { var hangs: Bool, room: Bool }

    private static let items: Set<String> = ["FLEX", "GRID", "INLINE_FLEX", "INLINE_GRID"]
    private static let heights: Set<String> = ["Height", "BlockSize", "MaxHeight", "MaxBlockSize"]
    private static let cells: Set<String> = ["td", "th", "caption", "tr", "tbody", "thead", "tfoot", "table"]

    static func marked(_ root: IRComponent) -> IRComponent { walk(root, isItem: false, passes: false) }

    /// `passes`: the block around it hangs too, and ends with this one: the room is kept further out.
    private static func walk(_ box: IRComponent, isItem: Bool, passes: Bool) -> IRComponent {
        guard let children = box.children, !children.isEmpty, FloatClearance.resolve(box) == nil else { return box }
        let out = !isItem && leaves(box)
        let own = hasOwn(box)
        let last = children.lastIndex(where: isInFlow)
        let holdsItems = items.contains(MarginCollapse.rawDisplayKeyword(box) ?? "")
        var inside: [IRComponent] = []
        for (i, child) in children.enumerated() {
            inside.append(walk(child, isItem: holdsItems, passes: out && !own && i == last))
        }
        let whole = box.withChildren(inside)
        guard out, own || !passes else { return whole }
        return whole.withMeta { $0.hungFloats = Mark(hangs: own, room: !passes) }
    }

    /// Do floats leave `box` at its end: its own, or those of the block that ends it?
    private static func leaves(_ box: IRComponent) -> Bool {
        guard isPlain(box) else { return false }
        if hasOwn(box) { return true }
        guard box.meta?.runs?.isEmpty != false, (box.text ?? "").allSatisfy(\.isWhitespace),
              let last = (box.children ?? []).last(where: isInFlow) else { return false }
        return leaves(last)
    }

    /// Floats among its own children, in one of the two layouts that can let them out.
    private static func hasOwn(_ box: IRComponent) -> Bool { box.meta?.floatFlow != nil || holdsOnlyFloats(box) }

    static func holdsOnlyFloats(_ box: IRComponent) -> Bool {
        guard (box.text ?? "").allSatisfy(\.isWhitespace) else { return false }
        let flow = (box.children ?? []).filter(isInFlow)
        return !flow.isEmpty && flow.allSatisfy(MarginCollapse.childIsFloated)
    }

    /// A block of the flow with an automatic height, and no formatting context.
    private static func isPlain(_ box: IRComponent) -> Bool {
        let display = MarginCollapse.rawDisplayKeyword(box)
        guard display == nil || display == "BLOCK" || display == "LIST_ITEM", !BlockMarginRun.isInline(box, display),
              box.pseudos == nil, box.meta?.floatsCleared != true, !MarginCollapse.childIsFloated(box),
              !ComponentRenderer.isOutOfFlow(box), !FloatFlowItems.isBox(box),
              !cells.contains(box.meta?.sourceTag?.lowercased() ?? "") else { return false }
        return !box.properties.contains { heights.contains($0.type) || $0.type == "WritingMode" }
    }

    private static func isInFlow(_ box: IRComponent) -> Bool {
        MarginCollapse.rawDisplayKeyword(box) != "NONE" && !ComponentRenderer.isOutOfFlow(box)
    }

    // MARK: - Where the floats end

    private enum End: AlignmentID {
        static func defaultValue(in context: ViewDimensions) -> CGFloat { context.height }
    }

    /// How far down the floats reach, in the coordinates of whatever box asks; only a box with such floats says it.
    static let end = VerticalAlignment(End.self)
}

/// A block of floats only: no height, and its floats drawn out of it.
struct FloatsLeave: Layout {
    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        CGSize(width: subviews.first?.sizeThatFits(proposal).width ?? 0, height: 0)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        subviews.first?.place(at: bounds.origin, proposal: proposal)
    }

    func explicitAlignment(of guide: VerticalAlignment, in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews,
                           cache: inout ()) -> CGFloat? {
        guard guide == HungFloats.end, let content = subviews.first else { return nil }
        return bounds.minY + content.sizeThatFits(proposal).height
    }
}

/// The room below the block: its margin may lie beside the floats.
struct FloatsRoom: Layout {
    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        guard let box = subviews.first else { return .zero }
        let size = box.dimensions(in: proposal)
        return CGSize(width: size.width, height: max(size.height, size[explicit: HungFloats.end] ?? 0))
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        subviews.first?.place(at: bounds.origin, proposal: proposal)
    }

    /// The end is said once: a box further out must not count it again.
    func explicitAlignment(of guide: VerticalAlignment, in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews,
                           cache: inout ()) -> CGFloat? {
        guard guide != HungFloats.end else { return nil }
        return subviews.first?.dimensions(in: proposal)[explicit: guide].map { bounds.minY + $0 }
    }
}

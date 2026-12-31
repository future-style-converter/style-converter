//
//  PaintSequence.swift
//  StyleEngine/layout/position — wave 62: in which order the positioned boxes of a
//  host are painted.
//
//  CSS 2.2 appendix E, steps 8 and 9: positioned boxes, and boxes that are stacking
//  contexts, come after all plain content, by `z-index` and then in document order.
//  The absolute children are drawn over the flow of the host as one layer, so a shade
//  over a picture also covered the `position: relative` text that comes after it. Here
//  that text is known, however deep in plain wrappers, and PaintedLater draws it above
//  the shade.
//
//  Compose twin: PaintSequence.kt.
//

import Foundation

/// One box that is painted by itself: `flow` when it stands in the flow, else it is absolute.
struct PaintedItem: Equatable {
    let id: String
    let level: Double
    let flow: Bool

    /// The boxes below `host` that are painted by themselves, in document order. Read before any of them is lifted.
    static func inOrder(_ host: IRComponent) -> [PaintedItem] {
        var out: [PaintedItem] = []
        for child in host.children ?? [] { walk(child, hasItems: hasItems(host), &out) }
        return out
    }

    private static func walk(_ c: IRComponent, hasItems isItem: Bool, _ out: inout [PaintedItem]) {
        // The marker of a box that left is nothing to paint.
        if word(c, "Display") == "NONE" || c.id.hasSuffix(AncestorLift.place) { return }
        let z = ItemPlacementExtractor.extract(from: c.properties).paint.zIndex.map { Double($0) }
        let position = word(c, "Position")
        if ComponentRenderer.isOutOfFlow(c) {
            out.append(PaintedItem(id: c.id, level: z ?? 0, flow: false))
        } else if position == "RELATIVE" || position == "STICKY" {
            out.append(PaintedItem(id: c.id, level: z ?? 0, flow: true))
        } else {
            var inside: [PaintedItem] = []
            for child in c.children ?? [] { walk(child, hasItems: hasItems(c), &inside) }
            if isItem && z != nil || StackingContext.establishes(c.properties) || OutOfFlowContainingBlock.establishes(c.properties) {
                let level = isItem ? z ?? 0 : 0
                out.append(PaintedItem(id: c.id, level: level, flow: true))
                // An absolute box in it leaves it all the same, but not its level (AncestorLift).
                out += inside.filter { !$0.flow }.map { PaintedItem(id: $0.id, level: level, flow: false) }
            } else {
                // One of the flow would lose the edge that cuts it.
                out += cuts(c) ? inside.filter { !$0.flow } : inside
            }
        }
    }

    private static func hasItems(_ c: IRComponent) -> Bool {
        ["FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID"].contains(word(c, "Display"))
    }

    /// So do the pieces of a box that is broken over columns.
    private static func cuts(_ c: IRComponent) -> Bool {
        ["Overflow", "OverflowX", "OverflowY"].contains { type in !["", "VISIBLE"].contains(word(c, type)) }
            || c.properties.contains { $0.type == "ColumnCount" || $0.type == "ColumnWidth" }
    }

    private static func word(_ c: IRComponent, _ type: String) -> String {
        (ValueExtractors.extractKeyword(c.properties.last { $0.type == type }?.data) ?? "").uppercased().replacingOccurrences(of: "-", with: "_")
    }

    /// `items` in paint order from the lowest of the `boxes` on, or nil when nothing of the flow comes after one:
    /// then the layer over the flow is right as it is.
    static func above(_ items: [PaintedItem], boxes: Set<String>) -> [PaintedItem]? {
        // Equal levels stay in document order (`sorted` alone does not promise it).
        // An absolute box that stayed in its wrapper is drawn with the flow: what it must cover stays there too.
        func covered(_ i: Int) -> Bool {
            items.enumerated().contains { j, it in
                !it.flow && !boxes.contains(it.id) && (it.level > items[i].level || j > i && it.level == items[i].level)
            }
        }
        let painted = items.enumerated().filter { $0.element.flow ? !covered($0.offset) : boxes.contains($0.element.id) }
            .sorted { ($0.element.level, $0.offset) < ($1.element.level, $1.offset) }.map(\.element)
        guard let from = painted.firstIndex(where: { !$0.flow }) else { return nil }
        let rest = Array(painted[from...])
        return rest.contains(where: \.flow) ? rest : nil
    }
}

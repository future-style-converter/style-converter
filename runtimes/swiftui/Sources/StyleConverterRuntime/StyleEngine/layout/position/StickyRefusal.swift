//
//  StickyRefusal.swift
//  StyleEngine/layout/position — wave 63: the sticky boxes that stay at their normal place, and why.
//
//  Decided once from the document, for the log and for the drawing, so that the two never disagree. The words are the
//  same on both phones. Twin: StickyRefusal.kt.
//

import CoreGraphics

enum StickyRefusal {
    static let appScrolls = "the app scrolls, the page does not know where"
    static let line = "part of a line of text"
    static let columns = "inside columns"
    static let vertical = "vertical writing"
    static let zoom = "zoom"
    static let space = "3D or perspective"
    static let table = "a table that cannot move its rows"
    static let inset = "an inset that cannot be read"
    static let noBox = "the page has no box for it"

    /// With several reasons the first of these is told, whatever box it is on.
    static let order = [appScrolls, line, columns, vertical, zoom, space, table, inset, noBox]

    /// The reason of each refused box, by its id. A box without an inset stays where it is anyway and is not in it.
    /// `pageScrolls` is false where the app scrolls: then no box sticks, whatever it looks like.
    static func found(in roots: [IRComponent], _ surface: MediaQueryEvaluator.Environment, pageScrolls: Bool) -> [String: String] {
        guard StickyLimit.anywhere(roots) else { return [:] }
        var walk = Walk(force: PlacedInForce(surface: surface), pageScrolls: pageScrolls)
        var above = Above()
        // The body stands for the box around its siblings.
        if let body = roots.first(where: { $0.meta?.role == "body-root" }) {
            above = above.inside(walk.force.of(body))
        }
        for root in roots { walk.visit(root, above) }
        return walk.refused
    }

    /// The line for the log, nil when every box sticks.
    static func message(_ refused: [String: String]) -> String? {
        guard !refused.isEmpty else { return nil }
        return "\(refused.count) sticky box(es) stay at their normal place: \(Set(refused.values).sorted().joined(separator: ", "))"
    }

    /// What the boxes around a box say.
    struct Above {
        var reasons: Set<String> = []
        var variables = VariableStore.empty
        var isRTL = false
        /// The children are items of a flexbox or a grid, and so blocks.
        var hasItems = false

        func inside(_ box: IRComponent) -> Above {
            var out = self
            out.reasons.formUnion(StickyRefusal.reasons(below: box))
            out.variables = VariableStore.merge(inherited: variables, own: box.variables)
            if let own = DirectionExtractor.extract(from: box.properties)?.direction { out.isRTL = own == .rightToLeft }
            // `display: contents` has no box: what is in it are the items of the box around (css-display-3 §2.5).
            if !ContentsUnboxing.isDisplayContents(box.properties) {
                out.hasItems = ["FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID"].contains(StickyRefusal.word(box, "Display"))
            }
            return out
        }
    }

    /// Why nothing below `box` can stick.
    private static func reasons(below box: IRComponent) -> Set<String> {
        let p = box.properties
        var out: Set<String> = []
        if WritingModeExtractor.extract(from: p)?.isVertical == true { out.insert(vertical) }
        if ZoomExtractor.extract(from: p)?.hasZoom == true { out.insert(zoom) }
        // It turns and splits nothing. Those two its children get from it all the same.
        if ContentsUnboxing.isDisplayContents(p) { return out }
        if p.contains(where: { ($0.type == "ColumnCount" || $0.type == "ColumnWidth") && word(box, $0.type) != "AUTO" }) { out.insert(columns) }
        if isSpace(box) { out.insert(space) }
        return out
    }

    private static let spaceTurns: Set<String> = [
        "rotatex", "rotatey", "rotate3d", "translatez", "translate3d", "scalez", "scale3d", "matrix3d", "perspective",
    ]

    /// The box is drawn from a point of view, or turned out of the page.
    private static func isSpace(_ box: IRComponent) -> Bool {
        if TransformContainingBlock.establishes(box.properties.filter { $0.type == "Perspective" || $0.type == "TransformStyle" }) { return true }
        let turns = box.properties.last { $0.type == "Transform" }?.data["list"]?.arrayValue ?? []
        return turns.contains { spaceTurns.contains($0["fn"]?.stringValue?.lowercased() ?? "") }
    }

    fileprivate static func word(_ box: IRComponent, _ type: String) -> String {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(box.properties.last { $0.type == type }?.data))
    }

    private struct Walk {
        let force: PlacedInForce
        let pageScrolls: Bool
        var refused: [String: String] = [:]

        mutating func visit(_ written: IRComponent, _ above: Above) {
            let box = force.of(written)
            guard StickyRefusal.word(box, "Display") != "NONE" else { return }
            if StickyRefusal.word(box, "Position") == "STICKY", !ContentsUnboxing.isDisplayContents(box.properties), let reason = reason(box, above) { refused[box.id] = reason }
            guard let children = box.children, !children.isEmpty else { return }
            let inner = above.inside(box)
            for child in children { visit(child, inner) }
        }

        /// nil: the box sticks, or has nothing to stick to.
        private func reason(_ box: IRComponent, _ above: Above) -> String? {
            let own = VariableStore.merge(inherited: above.variables, own: box.variables)
            let insets = StickyInsets.used(box, own, isRTL: DirectionExtractor.extract(from: box.properties)?.direction.map { $0 == .rightToLeft } ?? above.isRTL)
            guard insets.hasAny else { return nil }
            var all = above.reasons
            if !pageScrolls { all.insert(appScrolls) }
            if box.meta?.role == "body-root" { all.insert(noBox) }
            if !above.hasItems, StickyLimit.isPhrase(box) { all.insert(line) }
            if StickyLimit.isRowOrGroup(box), StickyTableParts.holdsAbsolute(box, force) { all.insert(table) }
            // Its own writing mode does not turn its insets, which are of the page's sides.
            if ZoomExtractor.extract(from: box.properties)?.hasZoom == true { all.insert(zoom) }
            if insets.isUnread { all.insert(inset) }
            return StickyRefusal.order.first(where: all.contains)
        }
    }
}

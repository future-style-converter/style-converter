//
//  MulticolGridRows.swift
//  StyleEngine/columns — wave 58 lane L4, finished in wave 59 (L2).
//
//  css-grid-1 §10: a grid container fragments between its rows. The rows of an
//  auto-placed grid become one grid each, and the measured rows are balanced as
//  boxes that stay whole. Two things the split does not do: a row whose content
//  is wider than its `fr` share sizes its tracks alone, and a row that is taller
//  than the balanced column is not cut, though a browser cuts inside it (its
//  columns are then shorter). Compose twin: MulticolGridRows.kt, same test rows.
//

import SwiftUI

enum MulticolGridRows {
    private static let container: Set<String> = ["ColumnCount", "ColumnGap", "Width", "BackgroundColor"]
    private static let grid: Set<String> = ["Display", "GridTemplateColumns", "GridAutoRows", "ColumnGap"]
    private static let placed: Set<String> = [
        "GridRowStart", "GridRowEnd", "GridColumnEnd", "GridArea", "Order", "Position", "Float"]

    /// One grid per row of the only child of `box`, or nil when it is another
    /// shape. `box.properties` are its own declarations.
    static func of(_ box: IRComponent) -> [IRComponent]? {
        let types = Set(box.properties.map(\.type))
        guard types.contains("ColumnCount"), let child = box.children?.first, box.children?.count == 1,
              types.subtracting(container).isSubset(of: InheritedText.inheritedTypes),
              box.text == nil, box.meta?.runs == nil,
              last(child, "Display")?.stringValue == "GRID", child.pseudos == nil,
              Set(child.properties.map(\.type)).isSubset(of: grid),
              // Named lines, `repeat()` and content-sized tracks need the whole grid.
              let tracks = last(child, "GridTemplateColumns")?.arrayValue,
              tracks.allSatisfy({ isPlainTrack($0) }) else { return nil }
        var rows: [[IRComponent]] = []
        // css-grid-1 §8.5, sparse row flow: a column at or before the last one starts a row.
        var column = tracks.count + 1
        for item in child.children ?? [] {
            if item.properties.contains(where: { placed.contains($0.type) }) { return nil }
            var start: Int?
            if let line = last(item, "GridColumnStart") {
                guard let n = line["number"]?.doubleValue, n >= 1, n <= Double(tracks.count) else { return nil }
                start = Int(n)
            }
            let wraps = start.map { $0 < column } ?? (column > tracks.count)
            if wraps { rows.append([]) }
            rows[rows.count - 1].append(item)
            column = (start ?? (wraps ? 1 : column)) + 1
        }
        if rows.count < 2 { return nil }
        // A block-level grid fills its column. Said aloud, or every row sizes its `fr` tracks by its own text.
        let full = IRProperty(type: "Width", data: .object(["type": .string("percentage"), "value": .int(100)]))
        let properties = child.properties + [full]
        return rows.enumerated().map { i, items in
            IRComponent(id: "\(child.id)-row\(i)", name: child.name, properties: properties,
                        selectors: child.selectors, media: child.media, children: items, slot: child.slot,
                        text: nil, pseudos: nil, meta: child.meta, variables: child.variables)
        }
    }

    /// Column and y of every row: contiguous, each whole, the columns as short as possible.
    static func slots(_ heights: [Double], count: Int) -> (slots: [(column: Int, y: Double)], height: Double) {
        let rows = heights.enumerated().map { i, h in MulticolBoxFlow.Box(id: String(i), height: h, whole: true) }
        // One unit per column: x is the column index.
        let columns = MulticolBoxFlow.Columns(widthPx: Double(count), count: count)
        guard let plan = try? MulticolBoxFlow.plan(.init(id: "root", children: rows), in: columns) else {
            // Whole boxes in balanced columns are never refused.
            return ([], 0)
        }
        return (plan.pieces.map { (Int($0.x.rounded()), $0.y) }, plan.heightPx)
    }

    private static func last(_ box: IRComponent, _ type: String) -> IRValue? {
        box.properties.last { $0.type == type }?.data
    }

    private static func isPlainTrack(_ track: IRValue) -> Bool {
        guard let keys = track.objectValue?.keys else { return false }
        return Array(keys) == ["fr"] || Array(keys) == ["px"]
    }
}

/// Places the row grids in the columns of their container.
struct MulticolGridRowsLayout: Layout {
    let count: Int
    let gapPx: CGFloat

    private func columnWidth(_ width: CGFloat) -> CGFloat {
        max(0, (width - gapPx * CGFloat(count - 1)) / CGFloat(count))
    }

    private func plan(_ width: CGFloat, _ subviews: Subviews) -> (slots: [(column: Int, y: Double)], height: Double) {
        let offer = ProposedViewSize(width: columnWidth(width), height: nil)
        return MulticolGridRows.slots(subviews.map { Double($0.sizeThatFits(offer).height) }, count: count)
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let width = proposal.replacingUnspecifiedDimensions().width
        return CGSize(width: width, height: plan(width, subviews).height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let width = columnWidth(bounds.width)
        let slots = plan(bounds.width, subviews).slots
        for (view, slot) in zip(subviews, slots) {
            let x = bounds.minX + CGFloat(slot.column) * (width + gapPx)
            view.place(at: CGPoint(x: x, y: bounds.minY + slot.y), anchor: .topLeading,
                       proposal: ProposedViewSize(width: width, height: nil))
        }
    }
}

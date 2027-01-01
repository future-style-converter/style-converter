//
//  FloatedTableSize.swift
//  Wave 58 (lane L7, U3) — the outer size of a floated table whose cells are all
//  empty, written on the table so that RootFloatForest can pack it.
//
//  A float row is packed only when every member's size is known without its
//  container. A table's size comes from its columns (CSS 2.1 §17.5.2), so the
//  sixteen floated tables of CSS2/borders/border-conflict-style-107 stood one below
//  the other instead of four in a row. For empty cells the columns are plain sums of
//  borders, padding and declared sizes.
//
//  Only a table CollapsedBorderConflict resolves: its lines are then whole px on
//  one side of each cell. Twin of the Compose FloatedTableSize.kt.
//

import Foundation

enum FloatedTableSize {

    /// `table` with resolved borders and its size in px, or nil when a cell has
    /// content or a size this sum does not know.
    static func measured(_ table: IRComponent) -> IRComponent? {
        // Own sizes, padding or margins of the table: not part of the sum.
        let own = ["Width", "Height", "MinWidth", "MinHeight", "MaxWidth", "MaxHeight"]
        guard !table.properties.contains(where: { own.contains($0.type) || $0.type.hasPrefix("Padding") || $0.type.hasPrefix("Margin") }),
              let resolved = CollapsedBorderConflict.resolve(table), let grid = TableSpanGrid.of(resolved) else { return nil }
        let sizes = grid.cells.map { emptySize($0.component) }
        guard sizes.allSatisfy({ $0 != nil }) else { return nil }
        let widths = TableSpanGrid.columnWidths(grid, natural: zip(sizes, grid.outerGaps).map { ($0?.width ?? 0) + $1.start + $1.end }, spacing: 0)
        let heights = TableSpanGrid.rowHeights(grid, natural: sizes.map { $0?.height ?? 0 }, spacing: 0)
        let size = { (type: String, px: [Double]) in
            IRProperty(type: type, data: .object(["type": .string("length"), "px": .double(px.reduce(0, +))]))
        }
        return resolved.with(properties: resolved.properties + [size("Width", widths), size("Height", heights)],
                             children: resolved.children)
    }

    /// Did `measured` write this table?
    static func isMeasured(_ c: IRComponent) -> Bool {
        CollapsedBorderConflict.isResolved(c) && c.properties.contains { $0.type == "Width" }
    }

    /// The border box of a cell without content, or nil when it has any.
    private static func emptySize(_ cell: IRComponent) -> (width: Double, height: Double)? {
        guard (cell.children ?? []).isEmpty, (cell.text ?? "").isEmpty, cell.pseudos == nil else { return nil }
        // Every declaration that changes a box's size must be one this sum reads.
        let limits = ["MinWidth", "MinHeight", "MaxWidth", "MaxHeight", "BoxSizing", "InlineSize", "BlockSize"]
        guard !cell.properties.contains(where: { limits.contains($0.type) }) else { return nil }
        // Absent: 0. A percentage, em or auto: unknown.
        let sum = { (types: [String]) -> Double? in
            var total = 0.0
            for type in types {
                guard let data = cell.properties.last(where: { $0.type == type })?.data else { continue }
                guard let px = ValueExtractors.extractPx(data) else { return nil }
                total += Double(px)
            }
            return total
        }
        guard let width = sum(["Width", "PaddingLeft", "PaddingRight", "BorderLeftWidth", "BorderRightWidth"]),
              let height = sum(["Height", "PaddingTop", "PaddingBottom", "BorderTopWidth", "BorderBottomWidth"]) else { return nil }
        return (width, height)
    }
}

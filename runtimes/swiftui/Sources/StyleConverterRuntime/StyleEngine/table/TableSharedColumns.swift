//
//  TableSharedColumns.swift
//  Wave 59 (lane L9) — which ordinary tables need columns: a grid of texts whose
//  widths no declaration gives.
//
//  Without it every row is laid out alone, cell after cell. The rows then disagree
//  about their columns, and a long text runs out of the page. Such a table goes on
//  the tracks of TableSpanGrid; one whose cells all declare their size, or hold no
//  text, keeps its path. Twin of the Compose TableSharedColumns.kt.
//

import Foundation

enum TableSharedColumns {

    /// Do the columns of `grid` come from the texts in its cells? Not under `table-layout: fixed`, and a
    /// declared height is shared among the rows, which the tracks do not do (FixedTableTracks has both).
    static func fromText(_ table: IRComponent, _ grid: TableSpanGrid.Grid) -> Bool {
        guard !table.properties.contains(where: { heights.contains($0.type) || isFixed($0) }) else { return false }
        guard grid.cols > 1, grid.cells.contains(where: { !$0.fixedWidth && holdsText($0.component) }) else { return false }
        // A percentage height counts from the row's, which the tracks do not hand down.
        guard !grid.cells.contains(where: { hasPercentHeight($0.component) }) else { return false }
        // Only a table whose cells can all be measured gets its columns fitted to the page
        // (TableColumnPlan). Compose asks the cells themselves and needs no such rule.
        return grid.cells.allSatisfy { TableCellExtents.measurable($0.component) }
    }

    private static func holdsText(_ c: IRComponent) -> Bool {
        let own = (c.text ?? "").contains { !$0.isWhitespace }
        return own || (c.children ?? []).contains(where: holdsText)
    }

    private static func hasPercentHeight(_ c: IRComponent) -> Bool {
        let own = c.properties.contains { heights.contains($0.type) && TableSpanGrid.isPercentage($0) }
        return own || (c.children ?? []).contains(where: hasPercentHeight)
    }

    private static func isFixed(_ p: IRProperty) -> Bool {
        p.type == "TableLayout" && ValueExtractors.extractKeyword(p.data)?.uppercased() == "FIXED"
    }

    private static let heights: Set<String> = ["Height", "BlockSize", "MinHeight", "MaxHeight"]
}

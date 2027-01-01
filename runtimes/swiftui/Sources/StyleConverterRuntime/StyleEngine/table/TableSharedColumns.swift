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

    /// Do the columns of `grid` come from the texts in its cells? Not when FixedTableTracks has the table.
    /// Wave 60: a height in px and `table-layout: fixed` with a width go on the tracks too (TableTrackSizes).
    static func fromText(_ table: IRComponent, _ grid: TableSpanGrid.Grid) -> Bool {
        guard !table.properties.contains(where: isUnknownHeight), FixedTableTracks.cell(of: table) == nil else { return false }
        if TableTrackSizes.isFixed(table.properties), !table.properties.contains(where: { $0.type == "Width" }) { return false }
        // Wave 60: a picture with `max-width: 100%` gives way to its column like a text.
        guard grid.cells.contains(where: { !$0.fixedWidth && (holdsText($0.component) || holdsYieldingImage($0.component)) }) else { return false }
        // A percentage height counts from the row's, which the tracks do not hand down.
        guard !grid.cells.contains(where: { hasPercentHeight($0.component) }) else { return false }
        // Only a table whose cells can all be measured gets its columns fitted to the page
        // (TableColumnPlan). Compose asks the cells themselves and needs no such rule.
        return grid.cells.allSatisfy { TableCellExtents.measurable($0.component) }
    }

    /// Wave 63: a part that sticks moves over the rows after it, and a sticky box in a cell goes as far as the row is high.
    /// Only the tracks have both. TWIN of TableSharedColumns.sticks on Compose.
    static func sticks(_ grid: TableSpanGrid.Grid, _ rows: [IRComponent]) -> Bool {
        StickyLimit.reaches(rows) || grid.cells.contains { StickyLimit.reaches($0.component.children ?? []) && !hasPercentHeight($0.component) }
    }

    private static func holdsText(_ c: IRComponent) -> Bool {
        let own = (c.text ?? "").contains { !$0.isWhitespace }
        return own || (c.children ?? []).contains(where: holdsText)
    }

    private static func holdsYieldingImage(_ c: IRComponent) -> Bool {
        let own = ReplacedImageContent.isCandidate(c)
            && c.properties.contains { ["Width", "MaxWidth"].contains($0.type) && TableSpanGrid.isPercentage($0) }
        return own || (c.children ?? []).contains(where: holdsYieldingImage)
    }

    private static func hasPercentHeight(_ c: IRComponent) -> Bool {
        let own = c.properties.contains { heights.contains($0.type) && TableSpanGrid.isPercentage($0) }
        return own || (c.children ?? []).contains(where: hasPercentHeight)
    }

    /// A height other than px on `height` itself: nothing here resolves it.
    private static func isUnknownHeight(_ p: IRProperty) -> Bool {
        heights.contains(p.type) && !(["Height", "MinHeight"].contains(p.type) && ValueExtractors.extractPx(p.data) != nil)
    }

    private static let heights: Set<String> = ["Height", "BlockSize", "MinHeight", "MaxHeight"]
}

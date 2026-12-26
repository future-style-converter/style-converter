//
//  TableColumnPlan.swift
//  Wave 59 (lane L9) — which tables get their column widths before the layout.
//
//  Until now a table on shared tracks (TableSpanGrid) gave every column the width
//  of its widest cell, and a cell's text was already broken at the page's width.
//  Here the columns are solved first (TableFittedColumns) and every cell is given
//  its width as an ordinary border box, so its text breaks where the column ends.
//
//  Engages where the cells do not simply fit: less room than they want, or a
//  declared width of the table or of a cell.
//

import Foundation

enum TableColumnPlan {

    typealias Plan = (grid: TableSpanGrid.Grid, widths: [Double]?)

    /// The slot table of `table` and, where they had to be solved, its column widths.
    static func of(_ table: IRComponent, properties: [IRProperty], style: ComponentStyle, spacing: Double,
                   text: @escaping TableCellExtents.Text) -> Plan? {
        guard let grid = TableSpanGrid.of(table) else { return nil }
        return solved(grid, properties, style, spacing, text) ?? (grid, nil)
    }

    /// The grid with a width on every cell, or nil: the table fits, or a cell cannot be measured.
    private static func solved(_ grid: TableSpanGrid.Grid, _ properties: [IRProperty], _ style: ComponentStyle,
                               _ spacing: Double, _ text: @escaping TableCellExtents.Text) -> Plan? {
        let handed = InheritedText.inheritable(from: properties)
        let extents = TableCellExtents(text: text)
        var cells: [TableFittedColumns.Want] = []
        for cell in grid.cells {
            // What a row or its group declares is handed down on the way.
            var inherited = handed
            for band in [grid.bands.groups.first { $0.range.contains(cell.row) }, grid.bands.rows.first { $0.range.contains(cell.row) }] {
                guard let band else { continue }
                inherited = InheritedText.inheritable(from: InheritedText.merge(own: band.box.properties, inherited: inherited))
            }
            guard let want = extents.of(cell.component, inherited: inherited) else { return nil }
            cells.append(want)
        }
        let gaps = spacing * Double(grid.cols + 1)
        let block = Double(style.spacing.context.containingBlockWidth)
        let bands = grid.resolved ? 0 : ownBands(style)
        let room = block - margins(properties) - bands - gaps
        let declared = tableWidth(grid, properties, block: block, bands: bands).map { $0 - gaps }
        let columns = TableFittedColumns.columns(grid, cells: cells, spacing: spacing)
        let asked = columns.reduce(0) { $0 + max($1.least, $1.line) }
        guard asked > room || declared != nil || columns.contains(where: { $0.percent != nil }) else { return nil }
        // A text must not break because of the last bit of its own width.
        let widths = TableFittedColumns.widths(columns, room: room, width: declared).map { ($0 * 64).rounded(.up) / 64 }
        return (grid.with(widths: widths, wants: cells, spacing: spacing), widths)
    }

    /// The declared width of the table's content box; a `<table>` counts its border and padding in.
    private static func tableWidth(_ grid: TableSpanGrid.Grid, _ properties: [IRProperty], block: Double, bands: Double) -> Double? {
        let data = properties.last { $0.type == "Width" || $0.type == "InlineSize" }?.data
        let inner = ValueExtractors.normalize(ValueExtractors.extractKeyword(
            properties.last { $0.type == "BoxSizing" }?.data)) == "CONTENT_BOX" ? 0 : bands
        if let px = grid.tableWidth { return px - inner }
        if data?["type"]?.stringValue == "percentage", let percent = data?["value"]?.doubleValue {
            return block * percent / 100 - inner
        }
        // The wire writes `inline-size: 100%` as a bare number.
        if grid.fills, let percent = data?.doubleValue { return block * percent / 100 - inner }
        return nil
    }

    /// The table's own padding and borders; a resolved table's borders belong to its cells.
    private static func ownBands(_ style: ComponentStyle) -> Double {
        var sum = Double(StyleBuilder.horizontalPaddingPx(style))
        for side in [style.borderSides?.start, style.borderSides?.end] {
            if let side, side.hasBorder { sum += Double(side.effectiveWidth ?? 0) }
        }
        return sum
    }

    private static func margins(_ properties: [IRProperty]) -> Double {
        ["MarginLeft", "MarginRight"].reduce(0) { sum, type in
            sum + Double(ValueExtractors.extractPx(properties.last { $0.type == type }?.data) ?? 0)
        }
    }
}

extension TableSpanGrid.Grid {

    private static let widthTypes: Set<String> =
        ["Width", "InlineSize", "MinWidth", "MaxWidth", "MinInlineSize", "MaxInlineSize"]

    /// Every cell with the width of the columns it covers, in the terms of its own box sizing.
    func with(widths: [Double], wants: [TableFittedColumns.Want], spacing: Double) -> TableSpanGrid.Grid {
        let sized = zip(cells, wants).map { cell, want -> TableSpanGrid.Cell in
            let columns = widths[cell.col..<(cell.col + cell.colSpan)].reduce(0, +)
            let used = columns + spacing * Double(cell.colSpan - 1) - want.band
            let width = IRValue.object(["type": .string("length"), "px": .double(max(0, used))])
            let kept = cell.component.properties.filter { !Self.widthTypes.contains($0.type) }
            let box = cell.component.with(properties: kept + [IRProperty(type: "Width", data: width)],
                                          children: cell.component.children)
            return TableSpanGrid.Cell(component: box, row: cell.row, col: cell.col, rowSpan: cell.rowSpan,
                                      colSpan: cell.colSpan, fixedWidth: true)
        }
        var grid = TableSpanGrid.Grid(cells: sized, rows: rows, cols: cols, tableWidth: tableWidth, bands: bands)
        grid.fills = fills
        grid.resolved = resolved
        return grid
    }
}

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

import CoreGraphics
import Foundation

enum TableColumnPlan {

    typealias Plan = (grid: TableSpanGrid.Grid, widths: [Double]?)

    /// The slot table of `table` and, where they had to be solved, its column widths.
    static func of(_ table: IRComponent, properties: [IRProperty], style: ComponentStyle, spacing: Double,
                   text: @escaping TableCellExtents.Text) -> Plan? {
        guard let grid = TableSpanGrid.of(table) else { return nil }
        return solved(grid, properties, table.meta?.sourceTag, style, spacing, text) ?? (grid, nil)
    }

    /// The grid with a width on every cell, or nil: the table fits, or a cell cannot be measured
    /// (only with a span or resolved borders, TableSharedColumns; the widest cells then make the columns).
    private static func solved(_ grid: TableSpanGrid.Grid, _ properties: [IRProperty], _ tag: String?, _ style: ComponentStyle,
                               _ spacing: Double, _ text: @escaping TableCellExtents.Text) -> Plan? {
        guard let cells = TableCellExtents(text: text).cells(grid, properties: properties) else { return nil }
        let gaps = spacing * Double(grid.cols + 1)
        let block = Double(style.spacing.context.containingBlockWidth)
        let bands = grid.resolved ? 0 : ownBands(style)
        let inner = TableBorderBox.holdsEdges(properties, tag: tag) ? bands : 0
        let outer = gaps + inner
        let limits = OwnLimits(least: size(properties, ["MinWidth", "MinInlineSize"], block).map { $0 - outer },
                               most: size(properties, ["MaxWidth", "MaxInlineSize"], block).map { $0 - outer })
        // Wave 63: what is shared out is the width of the columns (CollapsedLineShare); the tracks get their lines back below.
        let lines = grid.lineShares, held = lines.reduce(0, +)
        let room = min(block - margins(properties) - bands - gaps, limits.most ?? .infinity) - held
        let own = tableWidth(grid, properties, block: block, inner: inner).map { limits.used($0 - gaps) - held }
        if TableTrackSizes.isFixed(properties), let declared = own {
            let wants = zip(grid.cells, cells).map { $1.less(lines[$0.col..<($0.col + $0.colSpan)].reduce(0, +)) }
            let columns = TableTrackSizes.fixedWidths(grid, cells: wants, width: declared, spacing: spacing)
            let widths = zip(columns, lines).map { $0 + $1 }
            return (grid.with(widths: widths, wants: cells, spacing: spacing), widths)
        }
        let tracks = TableFittedColumns.columns(grid, cells: cells, spacing: spacing)
        let columns = TableTrackSizes.widened(zip(tracks, lines).map { $0.less($1) }, by: grid.bands)
        let asked = columns.reduce(0) { $0 + max($1.least, $1.line) }
        // css-tables-3 §3.9.1: the columns share the used width, the limits of the table applied.
        let declared = own ?? limits.least.map { $0 - held }.flatMap { min(asked, room) < $0 ? $0 : nil }
        guard asked > room || declared != nil || columns.contains(where: { $0.percent != nil })
                || grid.bands.columns.contains(where: { band in band.box.properties.contains { $0.type == "Width" } })
                || grid.cells.contains(where: { bounds($0.component) })
                || alignsText(grid, properties) else { return nil }
        // A text must not break because of the last bit of its own width.
        let widths = zip(TableFittedColumns.widths(columns, room: room, width: declared), lines).map { (($0 + $1) * 64).rounded(.up) / 64 }
        return (grid.with(widths: widths, wants: cells, spacing: spacing), widths)
    }

    /// Wave 60 (table-cell-text-align): a line is as wide as its cell (css-text-3 §7.1),
    /// so a text that does not stand at the start needs the width of the column.
    private static func alignsText(_ grid: TableSpanGrid.Grid, _ properties: [IRProperty]) -> Bool {
        func moves(_ list: [IRProperty]) -> Bool {
            guard let align = list.last(where: { $0.type == "TextAlign" }) else { return false }
            return ["CENTER", "RIGHT", "END"].contains(ValueExtractors.normalize(ValueExtractors.extractKeyword(align.data)))
        }
        return grid.cols > 1 && (moves(properties) || grid.cells.contains { moves($0.component.properties) })
    }

    /// Has the cell a least or a largest width? Its column is then not as wide as its text asks.
    private static func bounds(_ cell: IRComponent) -> Bool {
        cell.properties.contains { ["MinWidth", "MaxWidth"].contains($0.type) && ValueExtractors.extractPx($0.data) != nil }
    }

    /// The least and the largest width of the columns together.
    private struct OwnLimits {
        let least: Double?, most: Double?
        func used(_ width: Double) -> Double { max(min(width, most ?? .infinity), least ?? 0) }
    }

    /// The last of `types` in px, a percentage of `block` too; nil for a keyword.
    private static func size(_ properties: [IRProperty], _ types: Set<String>, _ block: Double) -> Double? {
        guard let p = properties.last(where: { types.contains($0.type) }) else { return nil }
        if let px = ValueExtractors.extractPx(p.data) { return Double(px) }
        if let text = TableSpanGrid.shareText(p) { return share(text, block) }
        guard TableSpanGrid.isPercentage(p), let share = p.data["value"]?.doubleValue ?? p.data.doubleValue else { return nil }
        return block * share / 100
    }

    /// Pixels of `calc(100% - 20px)`; below 0 they are 0 (css-values-4 §10.12).
    private static func share(_ text: String, _ block: Double) -> Double? {
        LengthShare.px(text, of: CGFloat(block)).map { max(0, Double($0)) }
    }

    /// The declared width of the table's content box; `inner` are the edges the declaration holds.
    private static func tableWidth(_ grid: TableSpanGrid.Grid, _ properties: [IRProperty], block: Double, inner: Double) -> Double? {
        let width = properties.last { $0.type == "Width" || $0.type == "InlineSize" }
        let data = width?.data
        if let px = grid.tableWidth { return px - inner }
        if data?["type"]?.stringValue == "percentage", let percent = data?["value"]?.doubleValue {
            return block * percent / 100 - inner
        }
        if let text = width.flatMap(TableSpanGrid.shareText) { return share(text, block).map { $0 - inner } }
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
        var grid = self
        grid.cells = sized
        return grid
    }
}

//
//  TableTrackSizes.swift
//  StyleEngine/table — wave 60 (heights-of-rows-and-widths-of-columns-are-ignored).
//
//  What a table says about its tracks beside its cells: `tr { height }`, `table { height }`
//  and `col { width }` (CSS 2.1 §17.5.3, §17.5.2), and the widths of `table-layout: fixed`
//  (§17.5.2.1). TableSpanGrid refused every table with one of them, and TableSharedColumns
//  every table with a height or a fixed layout, so such a table fell back to rows that do
//  not share columns.
//
//  Twin of table/TableTrackSizes.kt on Compose, if it has the same gap.
//

import Foundation

enum TableTrackSizes {

    /// Is `p` a track size of the row or column box `c`, which the slot table reads itself?
    static func isTrackSize(_ p: IRProperty, of c: IRComponent) -> Bool {
        if TableBoxTree.generatesNoBoxes(c.meta?.sourceTag) { return p.type == "Width" && columnSize(p) != nil }
        guard p.type == "Height", TableBoxTree.roleOf(c.properties, sourceTag: c.meta?.sourceTag) == .row,
              ValueExtractors.extractPx(p.data) != nil else { return false }
        // A height every cell repeats is a baked copy: the cells draw it.
        return !(c.children ?? []).allSatisfy { cell in cell.properties.contains { $0.type == "Height" } }
    }

    /// Does this `<col>`, or a `<col>` of this `<colgroup>`, say a width?
    static func sizesColumns(_ box: IRComponent) -> Bool {
        guard TableBoxTree.generatesNoBoxes(box.meta?.sourceTag) else { return false }
        return box.properties.contains { isTrackSize($0, of: box) } || (box.children ?? []).contains(where: sizesColumns)
    }

    private static func columnSize(_ p: IRProperty) -> TableFittedColumns.Want? {
        if let px = ValueExtractors.extractPx(p.data) {
            return .init(least: 0, line: Double(px), fixed: true)
        }
        guard TableSpanGrid.isPercentage(p), let share = p.data["value"]?.doubleValue else { return nil }
        return .init(percent: share)
    }

    // MARK: - Heights

    /// The least height of a row by its own declaration, 0 without one.
    static func floor(of row: IRComponent) -> Double {
        guard let p = row.properties.last(where: { $0.type == "Height" }), isTrackSize(p, of: row) else { return 0 }
        return ValueExtractors.extractPx(p.data).map(Double.init) ?? 0
    }

    /// A text cell with a height, as its text and a floor for its row: a cell is as high as the
    /// row, and its text stands in the middle of that (§17.5.3). nil: the cell stays as it is.
    static func floored(_ cell: IRComponent) -> (cell: IRComponent, floor: Double)? {
        // Wave 60: any content does, where the cell asks for a place of its own in the row.
        let isText = (cell.text ?? "").contains(where: { !$0.isWhitespace }) && cell.children?.isEmpty != false
            && ["td", "th"].contains(cell.meta?.sourceTag?.lowercased() ?? "")
        guard isText || TableCellLayers.share(cell) > 0,
              let px = ValueExtractors.extractPx(cell.properties.last { $0.type == "Height" }?.data) else { return nil }
        let sizing = ValueExtractors.normalize(ValueExtractors.extractKeyword(cell.properties.last { $0.type == "BoxSizing" }?.data))
        let kept = cell.properties.filter { $0.type != "Height" }
        let around = sizing == "BORDER_BOX" ? 0 : bands(cell.properties, ["Top", "Bottom"])
        return (cell.with(properties: kept, children: cell.children), Double(px) + around)
    }

    /// The rows' heights under their floors, and with the rest of the table's height. Browsers give
    /// the rest to the rows without a height of their own, by what they have.
    static func heights(_ natural: [Double], floors: [Double], inner: Double?, spacing: Double) -> [Double] {
        var out = zip(natural, floors).map { max($0, $1) }
        guard let inner else { return out }
        let lack = inner - out.reduce(0, +) - spacing * Double(out.count + 1)
        guard lack > 0 else { return out }
        let automatic = out.indices.filter { floors[$0] == 0 }
        let open = automatic.isEmpty ? Array(out.indices) : automatic
        let sum = open.reduce(0) { $0 + out[$1] }
        for r in open { out[r] += sum > 0 ? lack * out[r] / sum : lack / Double(open.count) }
        return out
    }

    /// The room a declared table height leaves for its rows; a `<table>` counts its border and padding in.
    static func innerHeight(_ properties: [IRProperty], resolved: Bool) -> Double? {
        // Wave 61: `min-height` too (css-tables-3 §3.10).
        let asked = ["Height", "MinHeight"].compactMap { type in ValueExtractors.extractPx(properties.last { $0.type == type }?.data) }
        guard let px = asked.max() else { return nil }
        let sizing = ValueExtractors.normalize(ValueExtractors.extractKeyword(properties.last { $0.type == "BoxSizing" }?.data))
        let around = resolved || sizing == "CONTENT_BOX" ? 0 : bands(properties, ["Top", "Bottom"])
        return max(0, Double(px) - around)
    }

    private static func bands(_ properties: [IRProperty], _ sides: [String]) -> Double {
        sides.reduce(0) { sum, side in
            let names = ["Padding\(side)", "Border\(side)Width"]
            return names.reduce(sum) { $0 + Double(px(properties, $1)) }
        }
    }

    private static func px(_ properties: [IRProperty], _ type: String) -> CGFloat {
        ValueExtractors.extractPx(properties.last { $0.type == type }?.data) ?? 0
    }

    // MARK: - Columns

    /// `columns` with the widths their `<col>` boxes declare: a wish like a cell's own (§17.5.2.2).
    static func widened(_ columns: [TableFittedColumns.Want], by bands: CollapsedTableBands) -> [TableFittedColumns.Want] {
        var out = columns
        for band in bands.columns {
            guard let size = band.box.properties.last(where: { $0.type == "Width" }).flatMap(columnSize) else { continue }
            for c in band.range where out.indices.contains(c) {
                out[c].line = max(out[c].least, out[c].line, size.line)
                out[c].fixed = out[c].fixed || size.fixed
                out[c].percent = [out[c].percent, size.percent].compactMap { $0 }.max()
            }
        }
        return out
    }

    /// Does the table fix its columns before it reads its cells? Only with a width of its own (§17.5.2.1).
    static func isFixed(_ properties: [IRProperty]) -> Bool {
        ValueExtractors.extractKeyword(properties.last { $0.type == "TableLayout" }?.data)?.uppercased() == "FIXED"
    }

    /// §17.5.2.1: the `<col>` boxes, then the cells of the first row; the other columns share the rest.
    /// `cells` are the cells' wants, whose `line` holds a declared width.
    static func fixedWidths(_ grid: TableSpanGrid.Grid, cells: [TableFittedColumns.Want],
                            width: Double, spacing: Double) -> [Double] {
        var known = [Double?](repeating: nil, count: grid.cols)
        for (cell, want) in zip(grid.cells, cells) where cell.row == 0 {
            let used: Double
            if let share = want.percent { used = width * share / 100 }
            else if want.fixed { used = want.declared }
            else { continue }
            let each = (used - spacing * Double(cell.colSpan - 1)) / Double(cell.colSpan)
            for c in cell.col..<(cell.col + cell.colSpan) { known[c] = each }
        }
        for band in grid.bands.columns {
            guard let size = band.box.properties.last(where: { $0.type == "Width" }).flatMap(columnSize) else { continue }
            for c in band.range where known.indices.contains(c) {
                known[c] = size.percent.map { width * $0 / 100 } ?? size.line
            }
        }
        let sum = known.reduce(0) { $0 + ($1 ?? 0) }
        let open = known.filter { $0 == nil }.count
        let rest = width - sum
        if open > 0 { return known.map { $0 ?? max(0, rest) / Double(open) } }
        // All widths are known: room beyond them goes to all, by their widths.
        guard rest > 0, sum > 0 else { return known.map { $0 ?? 0 } }
        return known.map { ($0 ?? 0) * width / sum }
    }
}

//
//  VerticalTableGrid.swift
//  StyleEngine/table — wave 58 (lane L6): the tracks of a table in a VERTICAL
//  writing mode.
//
//  css-tables-3 §3.8: a column has ONE size, the largest of its cells, and so has
//  a row; every cell then fills its slot. VerticalTableFlow lays each row out by
//  itself, so the 2 px cells of css-tables/collapsed-border-vertical-rtl-overflow
//  were 54 px long beside 130 px ones and stood at the end of the column.
//
//  All numbers here are along the FLOW axes: "inline" is the way the cells of a
//  row follow each other (down or up the page), "block" the way the rows do.
//  VerticalTableLayout turns them into x and y.
//
//  Compose twin: table/VerticalTableGrid.kt.
//

import Foundation

enum VerticalTableGrid {

    /// One cell, its slot, the track boxes painted behind it (CSS 2.1 §17.5.1), the
    /// lowest first, and where its content stands along the block axis: 0 at the
    /// start of its slot, 1 at the end.
    struct Cell {
        let component: IRComponent
        let row: Int, col: Int
        let behind: [IRComponent]
        let align: Double
    }

    /// The table: per row its box, its group (nil: none) and its declared px block size.
    struct Grid {
        let cells: [Cell]
        let cols: Int
        let rowBoxes: [IRComponent]
        let groupOf: [IRComponent?]
        let rowMin: [Double]
        let sides: VerticalFlowSides
        let collapsed: Bool

        var rows: Int { rowBoxes.count }
        func at(_ row: Int, _ col: Int) -> Cell? { cells.first { $0.row == row && $0.col == col } }
    }

    /// Where every track starts and how large it is, and the extent of the whole table on that axis.
    struct Tracks: Equatable {
        let starts: [Double], sizes: [Double]
        let extent: Double
        /// The line before track `i`; the one after the last track for i = count.
        func line(_ i: Int) -> Double { i < starts.count ? starts[i] : starts[i - 1] + sizes[i - 1] }
    }

    private static func role(_ c: IRComponent) -> TableBoxTree.Role {
        TableBoxTree.roleOf(c.properties, sourceTag: c.meta?.sourceTag)
    }

    /// The grid of `table`, whose used declarations are `properties`; nil when it
    /// is no vertical table or has a shape this path does not model.
    static func of(_ table: IRComponent, properties: [IRProperty]) -> Grid? {
        guard TableBoxTree.roleOf(properties, sourceTag: table.meta?.sourceTag) == .table,       // the cheap test first
              let sides = VerticalFlowSides.of(properties) else { return nil }
        var rows: [(box: IRComponent, group: IRComponent?)] = []
        for child in table.children ?? [] {
            switch role(child) {
            case .row: rows.append((child, nil))
            case .rowGroup: rows.append(contentsOf: (child.children ?? []).map { ($0, child) })
            default:
                // §2.1: a column box generates no box; its background is drawn behind the cells.
                if CollapsedTableGeometry.isDeclaredColumn(child) { continue }
                if TableBoxTree.generatesNoBoxes(child.meta?.sourceTag) { continue }
                return refused("a child that is no row")
            }
        }
        rows.removeAll { keyword($0.box.properties, "Display") == "NONE" }
        guard !rows.isEmpty else { return nil }
        let columns = TableBoxTree.columnChains(table.children)
        var cells: [Cell] = []
        for (r, row) in rows.enumerated() {
            guard role(row.box) == .row else { return refused("a stray box in a row group") }
            for (c, cell) in (row.box.children ?? []).enumerated() {
                guard role(cell) == .cell, !outOfFlow(cell) else { return refused("a stray box in a row") }
                if spans(cell.meta?.attrs?.colspan) || spans(cell.meta?.attrs?.rowspan) { return refused("a cell that spans") }
                // §17.5.1: column group, column, row group, row.
                var behind: [IRComponent] = c < columns.count ? columns[c].reversed() : []
                if let group = row.group { behind.append(group) }
                behind.append(row.box)
                // The row boxes are skipped, so the cell takes from them what it inherits.
                let above = (row.group?.properties ?? []) + row.box.properties
                let inherited = InheritedText.inheritable(from: above)
                cells.append(Cell(
                    component: cell.with(properties: inherited + cell.properties, children: cell.children),
                    row: r, col: c,
                    behind: behind.filter { b in b.properties.contains { $0.type == "BackgroundColor" } },
                    align: blockAlign(cell, above: above)))
            }
        }
        guard let lastCol = cells.map(\.col).max() else { return nil }
        return Grid(cells: cells, cols: lastCol + 1,
                    rowBoxes: rows.map(\.box), groupOf: rows.map(\.group),
                    rowMin: rows.map { declaredBlockSize($0.box) },
                    sides: sides, collapsed: keyword(properties, "BorderCollapse") == "COLLAPSE")
    }

    private static func refused(_ why: String) -> Grid? {
        _ = PropertyTracker.logOnce(key: "vertical-table:\(why)",
                                    message: "[WritingMode] vertical table without shared tracks: \(why)")
        return nil
    }

    /// §3.8 for one axis: each of `count` tracks is as large as its largest cell
    /// (`natural`, with `index` naming a cell's track) and its own `min`; `before`
    /// and `after` are the table's frame, `between` the border spacing.
    static func tracks(count: Int, natural: [Double], index: [Int], min: [Double],
                       before: Double, between: Double, after: Double) -> Tracks {
        var sizes = (0..<count).map { $0 < min.count ? min[$0] : 0 }
        for (i, n) in natural.enumerated() { sizes[index[i]] = max(sizes[index[i]], n) }
        var at = before
        var starts: [Double] = []
        for size in sizes {
            starts.append(at)
            at += size + between
        }
        return Tracks(starts: starts, sizes: sizes, extent: at - between + after)
    }

    /// `vertical-align` works along the block axis (§3.8.3), which is horizontal
    /// here. The HTML sheet has a row group `middle` and everything below it, down
    /// to `<td>` and `<th>`, inherit: `above` are the boxes the cell would ask.
    private static func blockAlign(_ cell: IRComponent, above: [IRProperty]) -> Double {
        var value = keyword(cell.properties, "VerticalAlign")
        let tag = cell.meta?.sourceTag?.lowercased()
        if value.isEmpty, tag == "td" || tag == "th" {
            value = keyword(above, "VerticalAlign")
            if value.isEmpty { value = "MIDDLE" }
        }
        switch value {
        case "MIDDLE": return 0.5
        case "BOTTOM": return 1
        // `top`, and the baseline kinds: one-line cells share it at the start.
        default: return 0
        }
    }

    /// The block size of a row is a width here.
    private static func declaredBlockSize(_ row: IRComponent) -> Double {
        ValueExtractors.extractPx(row.properties.last(where: { $0.type == "Width" })?.data).map(Double.init) ?? 0
    }

    private static func spans(_ text: String?) -> Bool {
        guard let text else { return false }
        return text.trimmingCharacters(in: .whitespaces) != "1"
    }

    private static func outOfFlow(_ c: IRComponent) -> Bool {
        let float = keyword(c.properties, "Float")
        return ["ABSOLUTE", "FIXED"].contains(keyword(c.properties, "Position")) || !(float.isEmpty || float == "NONE")
    }

    /// The last `type` keyword in upper-case underscore spelling; "" when absent.
    static func keyword(_ properties: [IRProperty], _ type: String) -> String {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(properties.last(where: { $0.type == type })?.data))
    }
}

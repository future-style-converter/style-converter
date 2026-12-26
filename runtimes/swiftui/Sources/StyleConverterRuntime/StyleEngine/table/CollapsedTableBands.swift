//
//  CollapsedTableBands.swift
//  Wave 58 (lane L7, U2) — the borders of rows, row groups, columns and column
//  groups in the collapsing model (CSS 2.1 §17.6.2: "borders can be specified on
//  cells, rows, row groups, columns, and column groups"). Each such box is a band
//  of rows or columns and asks for the lines around it.
//
//  Before, a row drew its own frame beside the cell's: CSS2/borders/
//  border-conflict-style-107 was red where the winner is green.
//  Twin of the Compose CollapsedTableBands.kt.
//

import Foundation

struct CollapsedTableBands {

    /// One box and the rows (or columns) it covers.
    struct Band {
        let box: IRComponent
        let range: Range<Int>
    }

    var rows: [Band] = []
    var groups: [Band] = []
    var columns: [Band] = []
    var columnGroups: [Band] = []

    /// `table` with a row around every cell that stands in the table or in a row
    /// group itself (CSS 2.1 §17.2.1 rule 2). The document has such cells because the
    /// extractor leaves a `<tr>` out that only the HTML parser wrote.
    static func withRows(_ table: IRComponent) -> IRComponent {
        guard let kids = table.children else { return table }
        let role = { (c: IRComponent) in TableBoxTree.roleOf(c.properties, sourceTag: c.meta?.sourceTag) }
        guard kids.contains(where: { role($0) == .cell || role($0) == .rowGroup }) else { return table }
        var out: [IRComponent] = []
        var run: [IRComponent] = []                                              // the open run of cells
        func close() {
            guard !run.isEmpty else { return }
            let name = "#row\(out.count)"
            out.append(IRComponent(id: table.id + name, name: table.name + name,
                                   properties: [IRProperty(type: "Display", data: .string("TABLE_ROW"))],
                                   selectors: nil, media: nil, children: run, slot: nil,
                                   text: nil, pseudos: nil, meta: nil))
            run.removeAll()
        }
        for kid in kids {
            if role(kid) == .cell { run.append(kid); continue }
            close()
            out.append(role(kid) == .rowGroup ? withRows(kid) : kid)
        }
        close()
        return table.with(properties: table.properties, children: out)
    }

    /// How many columns the column boxes describe.
    private var columnCount: Int { max(columns.last?.range.upperBound ?? 0, columnGroups.last?.range.upperBound ?? 0) }

    /// Takes a `<col>` or `<colgroup>`; false when `child` is no column box or
    /// carries more than `accepts` allows.
    mutating func addColumns(_ child: IRComponent, accepts: (IRComponent) -> Bool) -> Bool {
        guard TableBoxTree.generatesNoBoxes(child.meta?.sourceTag) || CollapsedTableGeometry.isDeclaredColumn(child),
              accepts(child) else { return false }
        let at = columnCount
        if child.meta?.sourceTag?.lowercased() == "col" {
            columns.append(.init(box: child, range: at..<(at + 1)))
            return true
        }
        let cols = child.children ?? []
        guard cols.allSatisfy(accepts) else { return false }
        for (i, col) in cols.enumerated() { columns.append(.init(box: col, range: (at + i)..<(at + i + 1))) }
        columnGroups.append(.init(box: child, range: at..<(at + max(1, cols.count))))    // an empty group: one column
        return true
    }

    /// What the row side of the table asks of the horizontal line above row
    /// `line` in column `col`, strongest first (§17.6.2.1 rule 4; the upper box
    /// before the lower one). `last` is the table's last line.
    func onHorizontal(_ line: Int, col: Int, last: Int) -> [(box: IRComponent, side: CollapsedBorderConflict.Side)] {
        along(rows, line, .bottom, .top) + along(groups, line, .bottom, .top)
            + ends(columns, col, line, last, .top, .bottom) + ends(columnGroups, col, line, last, .top, .bottom)
    }

    /// The same for the vertical line left of column `line` in row `row`.
    func onVertical(_ line: Int, row: Int, last: Int) -> [(box: IRComponent, side: CollapsedBorderConflict.Side)] {
        ends(rows, row, line, last, .left, .right) + ends(groups, row, line, last, .left, .right)
            + along(columns, line, .right, .left) + along(columnGroups, line, .right, .left)
    }

    /// Bands that end or start at `line`.
    private func along(_ bands: [Band], _ line: Int, _ end: CollapsedBorderConflict.Side,
                       _ start: CollapsedBorderConflict.Side) -> [(box: IRComponent, side: CollapsedBorderConflict.Side)] {
        bands.filter { $0.range.upperBound == line }.map { ($0.box, end) }
            + bands.filter { $0.range.lowerBound == line }.map { ($0.box, start) }
    }

    /// Bands across the line: they ask only for the table's first and last one.
    private func ends(_ bands: [Band], _ at: Int, _ line: Int, _ last: Int, _ first: CollapsedBorderConflict.Side,
                      _ end: CollapsedBorderConflict.Side) -> [(box: IRComponent, side: CollapsedBorderConflict.Side)] {
        guard line == 0 || line == last else { return [] }
        return bands.filter { $0.range.contains(at) }.map { ($0.box, line == 0 ? first : end) }
    }
}

//
//  TableSpanGrid.swift
//  Wave 57 (lane L11, U6) — which grid slots a table's cells cover, and how wide
//  and high the tracks are, when a cell spans (`colspan` / `rowspan`, HTML
//  §4.9.11). The nested row layout has no tracks: "hello" in
//  css-tables/border-conflict-resolution was one text wide instead of four
//  columns, and the green cell of css-tables/colspan-004 was 10 px too wide.
//
//  Pure: numbers in, numbers out. TableSpanLayout measures and places.
//  A table gets a plan when it has a real span, when CollapsedBorderConflict resolved
//  its borders (wave 58), or when its texts make its columns (TableSharedColumns, wave 59).
//  Twin of the Compose TableSpanGrid.kt.
//

import Foundation

enum TableSpanGrid {

    /// One cell and the slots it covers.
    struct Cell {
        let component: IRComponent
        let row: Int, col: Int              // its first slot
        let rowSpan: Int, colSpan: Int      // clamped to the table
        let fixedWidth: Bool                // declares a px width: its column does not take spare room
    }

    /// The slot table of HTML §4.9.12. `tableWidth` is the declared px width, if any.
    struct Grid {
        var cells: [Cell]
        let rows: Int, cols: Int
        var tableWidth: Double?
        /// The width is a percentage: only the layout knows it, as its proposal.
        var fills = false
        /// Rows, row groups and columns with borders of their own (§17.6.2.1).
        var bands = CollapsedTableBands()
        /// CollapsedBorderConflict resolved this table: its borders are whole lines
        /// painted in the background phase (CSS 2.1 Appendix E).
        var resolved = false
        /// Wave 60: the least height of every row, and the room a declared height gives them (TableTrackSizes).
        var floors: [Double] = []
        var innerHeight: Double?
    }

    /// One slot of the grid.
    struct Slot: Hashable { let row: Int, col: Int }

    /// HTML §4.9.11: a colspan above 1000 counts as 1000.
    private static let maxSpan = 1000

    /// The box's css-tables-3 §2.1 role, the HTML tag included.
    private static func role(_ c: IRComponent) -> TableBoxTree.Role {
        TableBoxTree.roleOf(c.properties, sourceTag: c.meta?.sourceTag)
    }

    /// The last `type` declaration as an upper-case keyword ("" = absent).
    private static func keyword(_ c: IRComponent, _ type: String) -> String {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(c.properties.last(where: { $0.type == type })?.data))
    }

    /// The declared px width, or nil (absent, %, auto).
    private static func widthPx(_ c: IRComponent) -> Double? {
        ValueExtractors.extractPx(c.properties.last(where: { $0.type == "Width" })?.data).map(Double.init)
    }

    /// A span attribute by HTML's rules: anything unreadable is 1.
    private static func span(_ text: String?, zero: Int) -> Int {
        guard let text, let n = Int(text.trimmingCharacters(in: .whitespaces)) else { return 1 }
        if n == 0 { return zero }           // rowspan="0": to the end of the group; colspan="0": 1
        return n < 0 ? 1 : min(n, maxSpan)
    }

    /// A box the slot table can take as it stands: no paint or size of its own.
    /// Wave 60: a row or a group has no margin and no padding (CSS 2.1 §8.3, §8.4)
    /// and, without a size, nothing for `box-sizing` to act on. `* { box-sizing;
    /// margin: 0; padding: 0 }` puts all three on every row of a page.
    private static func isPlainTrack(_ c: IRComponent) -> Bool {
        c.properties.allSatisfy { p in
            p.type == "Display" || InertInitialValue.isBoxSizing(p)
                || p.type.hasPrefix("Margin") || p.type.hasPrefix("Padding")
                || TableTrackSizes.isTrackSize(p, of: c) || TrackPaintsNothing.holds(p, on: c)
        }
            && (c.selectors ?? []).isEmpty && (c.media ?? []).isEmpty
    }

    /// An out-of-flow or floated "cell" is no cell (CSS 2.1 §9.7); an image or a
    /// clipped fill is no plain colour (contentLayer).
    private static func isPlainCell(_ c: IRComponent) -> Bool {
        role(c) == .cell && !ComponentRenderer.isOutOfFlow(c)
            && !c.properties.contains(where: { ["BackgroundImage", "BackgroundClip"].contains($0.type) })
            && ["", "NONE"].contains(keyword(c, "Float"))
    }

    /// The slot table of `table`, or nil: no span and no resolved borders, or a
    /// shape this path does not model.
    static func of(_ table: IRComponent) -> Grid? {
        let resolved = CollapsedBorderConflict.isResolved(table)
        guard var grid = slots(TableRowStyles.onCells(table), accepts: isPlainTrack) else { return nil }
        // Equal collapsed borders overlap between the rows; resolve() took the tables of text.
        let spans = grid.cells.contains { $0.rowSpan > 1 || $0.colSpan > 1 }
        // Wave 60: a text in a cell with a height of its own stands in the middle of it, too.
        let middle = grid.cells.contains { TableCellLayers.centresText($0.component) }
        guard resolved || spans || isMirrored(table) || ((middle || TableSharedColumns.fromText(table, grid)) && CollapsedTableGeometry.overlap(
            properties: table.properties, sourceTag: table.meta?.sourceTag, children: table.children) == nil) else { return nil }
        grid.resolved = resolved
        for i in grid.cells.indices where grid.cells[i].rowSpan == 1 {
            let cell = grid.cells[i]
            guard let (box, floor) = TableTrackSizes.floored(cell.component) else { continue }
            grid.floors[cell.row] = max(grid.floors[cell.row], floor)
            grid.cells[i] = Cell(component: box, row: cell.row, col: cell.col, rowSpan: 1, colSpan: cell.colSpan, fixedWidth: cell.fixedWidth)
        }
        grid.innerHeight = TableTrackSizes.innerHeight(table.properties, resolved: resolved)
        grid.fills = table.properties.last { $0.type == "Width" || $0.type == "InlineSize" }.map(isPercentage) ?? false
        return grid
    }

    /// The first column of a right-to-left table is the right one (CSS 2.1 §17.5); only this path knows that.
    static func isMirrored(_ table: IRComponent) -> Bool { keyword(table, "Direction") == "RTL" }

    /// Is the left border of every box of the table like its right one?
    private static func hasEqualSides(_ box: IRComponent) -> Bool {
        let same = ["Width", "Style", "Color"].allSatisfy { part in
            let side = { (name: String) in box.properties.last { $0.type == "Border\(name)\(part)" }?.data }
            return side("Left") == side("Right")
        }
        return same && (box.children ?? []).allSatisfy(hasEqualSides)
    }

    /// The wire writes `width: 100%` as an object and `inline-size: 100%` as a bare number.
    /// Wave 61: `calc(100% - 20px)` hangs on the same width.
    static func isPercentage(_ p: IRProperty) -> Bool {
        if p.data["type"]?.stringValue == "percentage" || shareText(p) != nil { return true }
        guard p.type == "InlineSize" || p.type == "BlockSize" else { return false }
        switch p.data {
        case .int, .double: return true
        default: return false
        }
    }

    /// The text of an expression with a share in it, when it can be read once the width around the table is known.
    static func shareText(_ p: IRProperty) -> String? {
        guard let text = p.data["expr"]?.stringValue, text.contains("%"), LengthShare.px(text, of: 100) != nil else { return nil }
        return text
    }

    /// The slot table of any horizontal table whose rows, groups and columns
    /// `accepts` takes; nil for every other shape.
    static func slots(_ table: IRComponent, accepts: (IRComponent) -> Bool) -> Grid? {
        guard let children = table.children, role(table) == .table else { return nil }
        // Sideways tracks are not modelled here. Mirrored ones are the layout's own (it places from the right in a
        // right-to-left table), but a border keeps its physical side, so the two of a cell have to be equal
        // (CollapsedBorderConflict turns its own).
        guard !isMirrored(table) || CollapsedBorderConflict.isResolved(table) || hasEqualSides(table),
              ["", "HORIZONTAL_TB"].contains(keyword(table, "WritingMode")) else { return nil }
        var rows: [IRComponent] = []
        var groupEnd: [Int] = []            // per row: one past its group's last row
        var bands = CollapsedTableBands()
        func close() { while groupEnd.count < rows.count { groupEnd.append(rows.count) } }
        for child in children {
            switch role(child) {
            case .row:
                rows.append(child)          // neighbouring bare rows: one group
            case .rowGroup:
                guard accepts(child) else { return nil }                         // its paint would be lost
                close()
                let first = rows.count
                rows.append(contentsOf: child.children ?? [])
                bands.groups.append(.init(box: child, range: first..<rows.count))
                close()                     // a rowspan stops here
            case .none:
                // A column box counts for its borders only (§17.3); a stray box is not modelled.
                guard bands.addColumns(child, accepts: accepts) else { return nil }
            default:
                return nil                  // a caption stands outside the grid (TableCaptionWrapper)
            }
        }
        close()
        guard !rows.isEmpty, rows.allSatisfy({ role($0) == .row && accepts($0) }) else { return nil }
        bands.rows = rows.enumerated().map { .init(box: $1, range: $0..<($0 + 1)) }
        bands.settle()
        var grid = place(rows, groupEnd, widthPx(table), bands)
        grid?.floors = rows.map(TableTrackSizes.floor)
        return grid
    }

    /// HTML §4.9.12: each cell takes the first free slot of its row.
    private static func place(_ rows: [IRComponent], _ groupEnd: [Int], _ tableWidth: Double?,
                              _ bands: CollapsedTableBands) -> Grid? {
        var taken = Set<Slot>()
        var cells: [Cell] = []
        for (r, row) in rows.enumerated() {
            var c = 0
            for cell in row.children ?? [] {
                guard isPlainCell(cell) else { return nil }
                while taken.contains(Slot(row: r, col: c)) { c += 1 }            // a rowspan from above holds it
                let cs = span(cell.meta?.attrs?.colspan, zero: 1)
                let rs = min(span(cell.meta?.attrs?.rowspan, zero: maxSpan), groupEnd[r] - r)
                for y in r..<(r + rs) { for x in c..<(c + cs) { taken.insert(Slot(row: y, col: x)) } }
                cells.append(Cell(component: cell, row: r, col: c, rowSpan: rs, colSpan: cs,
                                  fixedWidth: widthPx(cell) != nil))
                c += cs
            }
        }
        guard !cells.isEmpty else { return nil }
        let cols = cells.map { $0.col + $0.colSpan }.max() ?? 0
        return Grid(cells: cells, rows: rows.count, cols: cols, tableWidth: tableWidth, bands: bands)
    }

    /// CSS 2.1 §17.5.2.2 with room to spare: each column takes the max-content
    /// width of its one-column cells (`natural`, per cell), a spanning cell
    /// widens the columns it covers, and what a declared table width leaves over
    /// goes to the columns without a width. Shares go by content, as in browsers
    /// (css-tables-3 §3.9.3).
    static func columnWidths(_ grid: Grid, natural: [Double], spacing: Double) -> [Double] {
        var w = [Double](repeating: 0, count: grid.cols)
        var fixed = [Bool](repeating: false, count: grid.cols)
        // Share `lack` between the columns of `cols` that have no width, else all.
        func widen(_ cols: Range<Int>, _ lack: Double) {
            guard lack > 0 else { return }
            let free = cols.filter { !fixed[$0] }
            let open = free.isEmpty ? Array(cols) : free
            let sum = open.reduce(0) { $0 + w[$1] }
            for c in open { w[c] += sum > 0 ? lack * w[c] / sum : lack / Double(open.count) }
        }
        let order = grid.cells.indices.sorted {                                  // §17.5.2.2: narrow spans first
            (grid.cells[$0].colSpan, $0) < (grid.cells[$1].colSpan, $1)
        }
        for i in order {
            let cell = grid.cells[i]
            if cell.colSpan == 1 {
                w[cell.col] = max(w[cell.col], natural[i])
                fixed[cell.col] = fixed[cell.col] || cell.fixedWidth
            } else {
                let cols = cell.col..<(cell.col + cell.colSpan)
                let have = w[cols].reduce(0, +)
                widen(cols, natural[i] - have - spacing * Double(cell.colSpan - 1))
            }
        }
        if let table = grid.tableWidth {
            let have = w.reduce(0, +)
            widen(0..<grid.cols, table - have - spacing * Double(grid.cols + 1))
        }
        return w
    }

    /// §17.5.3: the highest one-row cell; a row span's excess goes to its last row.
    static func rowHeights(_ grid: Grid, natural: [Double], spacing: Double) -> [Double] {
        var h = [Double](repeating: 0, count: grid.rows)
        let order = grid.cells.indices.sorted {
            (grid.cells[$0].rowSpan, $0) < (grid.cells[$1].rowSpan, $1)
        }
        for i in order {
            let cell = grid.cells[i]
            let last = cell.row + cell.rowSpan - 1
            let above = h[cell.row..<last].reduce(0, +) + spacing * Double(cell.rowSpan - 1)
            h[last] = max(h[last], natural[i] - above)
        }
        return h
    }

    /// The start of every track, one border spacing before the first (§17.6.1),
    /// and the total extent.
    static func starts(_ tracks: [Double], spacing: Double) -> (starts: [Double], extent: Double) {
        var at = spacing
        var out: [Double] = []
        for t in tracks {
            out.append(at)
            at += t + spacing
        }
        return (out, at)
    }

    /// `transparent`, in the converter's own shape.
    static let transparent: IRValue = .object([
        "srgb": .object(["r": .double(0), "g": .double(0), "b": .double(0), "a": .double(0)]),
        "original": .string("transparent"),
    ])

    /// The cell as its content layer: a cell is as high as its row (§17.5.3), but
    /// its content is measured before the row height is known. So the background
    /// and the borders are painted by a box behind it that gets the final size,
    /// and the content keeps only their room.
    static func contentLayer(_ cell: IRComponent) -> IRComponent {
        let sides = ["Top", "Right", "Bottom", "Left"]
        let colours = Set(sides.map { "Border\($0)Color" })
        // Wave 58: an inset shadow lies on the background too (css-backgrounds-3 §6.1).
        let painted: Set<String> = ["BackgroundColor", "BoxShadow"]
        let kept = cell.properties.filter { !painted.contains($0.type) && !colours.contains($0.type) }
        let clear = sides
            .filter { side in cell.properties.contains(where: { $0.type == "Border\(side)Style" }) }
            .map { IRProperty(type: "Border\($0)Color", data: transparent) }
        return cell.with(properties: kept + clear, children: cell.children)
    }
}

extension IRComponent {
    /// This component with other declarations and children; all else as it was.
    func with(properties: [IRProperty], children: [IRComponent]?) -> IRComponent {
        IRComponent(id: id, name: name, properties: properties, selectors: selectors, media: media,
                    children: children, slot: slot, text: text, pseudos: pseudos, meta: meta,
                    variables: variables)
    }
}

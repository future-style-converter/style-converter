//
//  TableCellLayers.swift
//  Wave 58 (lane L7, U2) — in which order a TableSpanLayout table is painted, and
//  where a cell's content stands in a row that is higher.
//
//  Collapsed borders are painted in the background phase, AFTER the backgrounds of
//  the block boxes in the cells and before all inline content (CSS 2.1 Appendix E;
//  css-tables/collapsed-border-paint-phase-001: a green inline-block covers the red
//  border, -002: the green border covers a red block). A view cannot be cut in two
//  phases here, so a cell that holds block backgrounds only goes under the lines
//  and every other cell above them.
//
//  Twin of the Compose TableCellLayers.kt.
//

import Foundation

enum TableCellLayers {

    /// One view of the table, by the index of its cell.
    enum Layer: Equatable {
        case box(Int)           // background, inset shadow; in a separated table the borders too
        case lines(Int)         // the collapsed borders
        case content(Int)
        // Wave 63, in a table with sticky parts:
        case ground(Int)        // the colour of the row, where it does not go along with its cell
        case area(Int)          // the place of a part, by the index of the part
        case whole(Int)         // box and content in one, as high as the row (StickyTableParts.isWhole)

        /// The index in the case.
        var cell: Int {
            switch self {
            case .box(let i), .lines(let i), .content(let i), .ground(let i), .area(let i), .whole(let i): return i
            }
        }
    }

    /// Back to front.
    static func order(_ grid: TableSpanGrid.Grid) -> [Layer] {
        let all = Array(grid.cells.indices)
        guard grid.resolved else { return all.map { .box($0) } + all.map { .content($0) } }
        let under = all.filter { isBackgroundOnly(grid.cells[$0].component) }
        let below = Set(under)
        let above = all.filter { !below.contains($0) }
        return all.map { .box($0) } + under.map { .content($0) } + all.map { .lines($0) } + above.map { .content($0) }
    }

    /// Elements that are plain blocks in HTML's own style sheet.
    private static let blockTags: Set<String> = ["", "div", "p", "section", "article", "header", "footer", "main"]
    /// Declarations that lift a box out of the background phase (positioned, stacking context, float).
    private static let lifting: Set<String> =
        ["Position", "Float", "Opacity", "Transform", "Filter", "BackdropFilter", "MixBlendMode", "Isolation", "WillChange", "ZIndex"]

    /// Is everything below `box` a block with no text, image or stacking context?
    static func isBackgroundOnly(_ box: IRComponent) -> Bool {
        (box.children ?? []).allSatisfy { child in
            let display = ValueExtractors.normalize(ValueExtractors.extractKeyword(
                child.properties.last(where: { $0.type == "Display" })?.data))
            return ["", "BLOCK"].contains(display)
                && blockTags.contains(child.meta?.sourceTag?.lowercased() ?? "")
                && !child.properties.contains(where: { lifting.contains($0.type) })
                && isBackgroundOnly(child)
        } && (box.text ?? "").allSatisfy(\.isWhitespace) && box.pseudos == nil
    }

    /// How far each content moves down in its row (CSS 2.1 §17.5.3). `natural` are
    /// the cells' own heights, `heights` the rows'. Every collapsed line belongs whole
    /// to the cell above it, CSS counts half of it: the other half is no free room.
    static func offsets(_ grid: TableSpanGrid.Grid, natural: [Double], heights: [Double], spacing: Double) -> [Double] {
        let own = grid.cells.indices.map { i -> Double in
            natural[i] - (grid.resolved ? bottomLine(grid.cells[i].component) / 2 : 0)
        }
        // The highest one-row cell of every row, once for all cells.
        var highest = [Double](repeating: -.infinity, count: grid.rows)
        var highestOwn = highest
        for (i, cell) in grid.cells.enumerated() where cell.rowSpan == 1 {
            highest[cell.row] = max(highest[cell.row], natural[i])
            highestOwn[cell.row] = max(highestOwn[cell.row], own[i])
        }
        return grid.cells.indices.map { i in
            let cell = grid.cells[i]
            let share = share(cell.component)
            guard share > 0 else { return 0 }
            let free: Double
            if cell.rowSpan == 1 {
                // A row that a row span made higher than all its cells: the rest is free as well.
                let extra = heights[cell.row] - highest[cell.row]
                free = highestOwn[cell.row] - own[i] + extra
            } else {
                let rows = cell.row..<(cell.row + cell.rowSpan)
                let have = rows.map { heights[$0] }.reduce(0, +)
                free = have + spacing * Double(cell.rowSpan - 1) - natural[i]
            }
            return max(0, free) * share
        }
    }

    /// Is it a `td` or `th` with a text and a height, and nothing that keeps the text at the top?
    static func centresText(_ c: IRComponent) -> Bool {
        guard ["td", "th"].contains(c.meta?.sourceTag?.lowercased() ?? ""), (c.text ?? "").contains(where: { !$0.isWhitespace }),
              let px = ValueExtractors.extractPx(c.properties.last { $0.type == "Height" }?.data), px > 0 else { return false }
        return share(c) > 0
    }

    /// The px of the line below the cell.
    private static func bottomLine(_ c: IRComponent) -> Double {
        ValueExtractors.extractPx(c.properties.last(where: { $0.type == "BorderBottomWidth" })?.data).map(Double.init) ?? 0
    }

    /// The part of the free room above the content: `td` and `th` are centred by
    /// HTML's style sheet (§15.3.8), a CSS table cell stands on the baseline, which
    /// is the top here (cells of one row share their first line in this corpus).
    static func share(_ c: IRComponent) -> Double {
        let data = c.properties.last(where: { $0.type == "VerticalAlign" })?.data
        let word = ValueExtractors.normalize(data?["value"]?.stringValue ?? ValueExtractors.extractKeyword(data))
        switch word {
        case "MIDDLE": return 0.5
        case "BOTTOM": return 1
        case "": return ["td", "th"].contains(c.meta?.sourceTag?.lowercased() ?? "") ? 0.5 : 0
        default: return 0
        }
    }
}

//
//  TableSpanLayout.swift
//  Wave 57 (lane L11, U6) — the SwiftUI adapter over TableSpanGrid: it measures
//  the cells of a table with spans and places them on the shared tracks. Several
//  layers per cell: a box with the cell's background and borders in the final
//  size, and the cell's content (TableSpanGrid.contentLayer says why;
//  TableCellLayers has the order).
//  Twin of the Compose TableSpanLayout.kt.
//

import SwiftUI

/// Places one subview per layer, in the order of TableCellLayers.
@available(iOS 16.0, *)
struct TableSpanLayout: Layout {

    /// The slot table.
    let grid: TableSpanGrid.Grid
    /// The used border spacing (§17.6.1); zero after conflict resolution.
    let spacing: TableSeparatedTracks.Spacing
    /// Which cell and which part of it every subview is.
    let layers: [TableCellLayers.Layer]
    /// The used column widths, where TableColumnPlan solved them before the layout.
    var widths: [Double]?
    /// Wave 63: the tracks of the sticky parts (StickyTable).
    var areas: [StickyTableParts.Area] = []

    /// Every track of the table, from one measurement of the contents.
    private struct Tracks {
        let xs: [Double], widths: [Double], width: Double
        let ys: [Double], heights: [Double], height: Double
        let drops: [Double]                                                              // per cell: its content's way down
        let gaps: [(start: Double, end: Double)]                                         // per cell: beside a thicker outer line
    }

    private func tracks(_ subviews: Subviews, _ proposal: ProposedViewSize) -> Tracks {
        var grid = grid
        // `width: 100%`: the table's own frame proposes the used width.
        if grid.fills, let used = proposal.width, used.isFinite { grid.tableWidth = Double(used) }
        let gaps = grid.outerGaps
        var sizes = [CGSize](repeating: .zero, count: grid.cells.count)
        for (view, layer) in zip(subviews, layers) {
            switch layer {
            case .content(let i), .whole(let i): sizes[i] = view.sizeThatFits(.unspecified) // max-content, as in the row layout
            case .box, .lines, .ground, .area: break
            }
        }
        for (i, gap) in gaps.enumerated() { sizes[i].width += CGFloat(gap.start + gap.end) }
        let widths = widths ?? TableSpanGrid.columnWidths(grid, natural: sizes.map { Double($0.width) },
                                                          spacing: spacing.horizontalPx)
        let high = sizes.map { Double($0.height) }
        let own = TableSpanGrid.rowHeights(grid, natural: high, spacing: spacing.verticalPx)
        let heights = TableTrackSizes.heights(own, floors: grid.floors, inner: grid.innerHeight, spacing: spacing.verticalPx)
        let drops = TableCellLayers.offsets(grid, natural: high, heights: heights, spacing: spacing.verticalPx)
        let x = TableSpanGrid.starts(widths, spacing: spacing.horizontalPx)
        let y = TableSpanGrid.starts(heights, spacing: spacing.verticalPx)
        return Tracks(xs: x.starts, widths: widths, width: x.extent,
                      ys: y.starts, heights: heights, height: y.extent, drops: drops, gaps: gaps)
    }

    /// The first and the last row and column of a layer.
    private func tracks(of layer: TableCellLayers.Layer) -> (row: Int, col: Int, lastRow: Int, lastCol: Int) {
        if case .area(let n) = layer {
            let area = areas[n]
            return (area.rows.lowerBound, area.cols.lowerBound, area.rows.upperBound - 1, area.cols.upperBound - 1)
        }
        let cell = grid.cells[layer.cell]
        return (cell.row, cell.col, cell.row + cell.rowSpan - 1, cell.col + cell.colSpan - 1)
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let t = tracks(subviews, proposal)
        return CGSize(width: t.width, height: t.height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let t = tracks(subviews, proposal)
        for (view, layer) in zip(subviews, layers) {
            switch layer {
            case .content(let i):                                                        // keeps its own size
                let cell = grid.cells[i]
                let y = t.ys[cell.row] + t.drops[i]
                view.place(at: CGPoint(x: bounds.minX + CGFloat(t.xs[cell.col] + t.gaps[i].start), y: bounds.minY + CGFloat(y)),
                           anchor: .topLeading, proposal: .unspecified)
            case .box, .lines, .ground, .area, .whole:                                   // takes the whole area
                let (row, col, lastRow, lastCol) = tracks(of: layer)
                var gap = (start: 0.0, end: 0.0)
                if case .area = layer {} else { gap = t.gaps[layer.cell] }
                let left = t.xs[col] + gap.start, top = t.ys[row]
                let width = t.xs[lastCol] + t.widths[lastCol] - left - gap.end
                let height = t.ys[lastRow] + t.heights[lastRow] - top
                view.place(at: CGPoint(x: bounds.minX + CGFloat(left), y: bounds.minY + CGFloat(top)),
                           anchor: .topLeading,
                           proposal: ProposedViewSize(width: CGFloat(width), height: CGFloat(height)))
            }
        }
    }
}

/// The background and the borders of one cell; fills what it is proposed.
struct TableCellBox: View {
    let cell: IRComponent
    /// Collapsed borders are a layer of their own, above the blocks in the cells.
    var ground = true, borders = true
    /// A second copy of the table shows the ground of a positioned cell only (StickyTable).
    @Environment(\.stickyGhost) private var ghost
    private var isCopy: Bool { ghost?.isCopy == true }

    /// A line without a colour has the colour of the text (css-backgrounds-3 §3.1), which a cell mostly inherits.
    @Environment(\.inheritedTextProperties) private var inherited

    var body: some View {
        // The builder every component goes through, so colours resolve alike.
        let ink = cell.properties.contains { $0.type == "Color" } ? [] : inherited.filter { $0.type == "Color" }
        let style = StyleBuilder.build(from: ink + cell.properties)
        Color.clear
            .engineBackgroundColor(ground && !isCopy ? style.color : nil, radius: style.borderRadius)
            .engineBoxShadow(ground && !isCopy ? style.boxShadow : nil, radius: style.borderRadius,
                             borderBands: AllBordersConfig.bandInsets(style.borderSides))
            .engineBorderSides(borders && !isCopy ? style.borderSides : nil, radius: style.borderRadius,
                               currentColor: style.text.color)
    }
}

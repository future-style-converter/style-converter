//
//  TableSpanLayout.swift
//  Wave 57 (lane L11, U6) — the SwiftUI adapter over TableSpanGrid: it measures
//  the cells of a table with spans and places them on the shared tracks. Two
//  layers per cell: a box with the cell's background and borders in the final
//  size, and the cell's content above it (TableSpanGrid.contentLayer says why).
//  Twin of the Compose TableSpanLayout.kt.
//

import SwiftUI

/// Places 2·n subviews: first the n cell boxes, then the n cell contents.
@available(iOS 16.0, *)
struct TableSpanLayout: Layout {

    /// The slot table.
    let grid: TableSpanGrid.Grid
    /// The used border spacing (§17.6.1); zero after conflict resolution.
    let spacing: TableSeparatedTracks.Spacing

    /// Every track of the table, from one measurement of the contents.
    private struct Tracks {
        let xs: [Double], widths: [Double], width: Double
        let ys: [Double], heights: [Double], height: Double
    }

    private func tracks(_ subviews: Subviews) -> Tracks {
        let contents = subviews.dropFirst(grid.cells.count)
        let sizes = contents.map { $0.sizeThatFits(.unspecified) }                       // max-content, as in the row layout
        let widths = TableSpanGrid.columnWidths(grid, natural: sizes.map { Double($0.width) },
                                                spacing: spacing.horizontalPx)
        let heights = TableSpanGrid.rowHeights(grid, natural: sizes.map { Double($0.height) },
                                               spacing: spacing.verticalPx)
        let x = TableSpanGrid.starts(widths, spacing: spacing.horizontalPx)
        let y = TableSpanGrid.starts(heights, spacing: spacing.verticalPx)
        return Tracks(xs: x.starts, widths: widths, width: x.extent,
                      ys: y.starts, heights: heights, height: y.extent)
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let t = tracks(subviews)
        return CGSize(width: t.width, height: t.height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let t = tracks(subviews)
        for (i, cell) in grid.cells.enumerated() {
            let lastCol = cell.col + cell.colSpan - 1, lastRow = cell.row + cell.rowSpan - 1
            let origin = CGPoint(x: bounds.minX + CGFloat(t.xs[cell.col]),
                                 y: bounds.minY + CGFloat(t.ys[cell.row]))
            let right = t.xs[lastCol] + t.widths[lastCol]
            let bottom = t.ys[lastRow] + t.heights[lastRow]
            // The box takes the whole area; the content keeps its own size.
            subviews[i].place(at: origin, anchor: .topLeading,
                              proposal: ProposedViewSize(width: CGFloat(right - t.xs[cell.col]),
                                                         height: CGFloat(bottom - t.ys[cell.row])))
            subviews[i + grid.cells.count].place(at: origin, anchor: .topLeading, proposal: .unspecified)
        }
    }
}

/// The background and the borders of one cell; fills what it is proposed.
struct TableCellBox: View {
    let cell: IRComponent

    var body: some View {
        // The builder every component goes through, so colours resolve alike.
        let style = StyleBuilder.build(from: cell.properties)
        Color.clear
            .engineBackgroundColor(style.color)
            .engineBorderSides(style.borderSides, radius: style.borderRadius)
    }
}

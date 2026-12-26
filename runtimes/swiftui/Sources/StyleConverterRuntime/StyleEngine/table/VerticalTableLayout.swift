//
//  VerticalTableLayout.swift
//  StyleEngine/table — wave 58 (lane L6): the SwiftUI adapter over
//  VerticalTableGrid and VerticalTableLines. It measures the cells of a vertical
//  table once, gives every row and column one size, and places three layers — the
//  backgrounds and own borders in the size of the slot, the collapsed lines, the
//  contents (TableSpanGrid.contentLayer says why paint and content are apart).
//
//  Compose twin: table/VerticalTableLayout.kt.
//

import SwiftUI

/// Everything a vertical table draws, before any size is known.
struct VerticalTablePicture {
    let grid: VerticalTableGrid.Grid
    let lines: VerticalTableLines?
    /// The painted boxes in drawing order, each with the cell whose slot it fills.
    let boxes: [(cell: Int, component: IRComponent)]
    /// The lines' boxes, in the order of `VerticalTableLines.segments`.
    let lineBoxes: [IRComponent]
    /// The cells' contents, in the order of the cells.
    let contents: [IRComponent]

    /// Paint a bare box in the slot's size cannot repeat: such a cell keeps it on its content.
    private static let whole: Set<String> = ["BackgroundClip", "BackgroundImage", "BoxShadow", "Opacity", "Filter", "Transform"]

    /// `table` with its used declarations.
    init(_ grid: VerticalTableGrid.Grid, table: IRComponent) {
        self.grid = grid
        let lines = grid.collapsed ? VerticalTableLines(grid, table: table) : nil
        self.lines = lines
        var boxes: [(cell: Int, component: IRComponent)] = []
        var contents: [IRComponent] = []
        for (i, cell) in grid.cells.enumerated() {
            boxes += cell.behind.map { (i, Self.background($0)) }
            let own = lines?.inset(cell, grid.sides) ?? cell.component
            if own.properties.contains(where: { Self.whole.contains($0.type) || $0.type.hasSuffix("Radius") }) {
                contents.append(own)
                continue
            }
            // Collapsed borders are the lines' work; the inset ones only keep room.
            let painted = lines == nil ? own.properties : VerticalTableLines.withoutBorder(own.properties)
            boxes.append((i, own.with(properties: painted, children: nil)))
            contents.append(TableSpanGrid.contentLayer(own))
        }
        self.boxes = boxes
        self.contents = contents
        // The painted stretches do not depend on sizes, only their places do.
        let none = { (n: Int) in
            VerticalTableGrid.Tracks(starts: Array(repeating: 0, count: n), sizes: Array(repeating: 0, count: n), extent: 0)
        }
        let segments = lines?.segments(rowTracks: none(grid.rows), colTracks: none(grid.cols)) ?? []
        self.lineBoxes = segments.map { Self.lineBox(table, $0) }
    }

    /// A row or column box paints a background only; its border is a matter of the lines, or of nobody (§17.6.1).
    private static func background(_ track: IRComponent) -> IRComponent {
        track.with(properties: track.properties.filter { $0.type == "BackgroundColor" || $0.type == "Color" }, children: nil)
    }

    /// One line as a box with a single border: left for a standing line, top for a lying one.
    private static func lineBox(_ table: IRComponent, _ s: VerticalTableLines.Segment) -> IRComponent {
        let name = s.betweenRows ? "BorderLeft" : "BorderTop"
        // A border without a colour takes the table's text colour.
        var props = table.properties.filter { $0.type == "Color" }
        props.append(IRProperty(type: name + "Width", data: .object(["px": .double(s.edge.px)])))
        props.append(IRProperty(type: name + "Style", data: .string(s.edge.style)))
        if let color = s.edge.color { props.append(IRProperty(type: name + "Color", data: color)) }
        return table.with(properties: props, children: nil)
    }
}

/// Places the subviews of `VerticalTable`: boxes, lines, contents.
@available(iOS 16.0, *)
struct VerticalTableLayout: Layout {
    let picture: VerticalTablePicture
    let spacing: TableSeparatedTracks.Spacing

    private typealias Tracks = VerticalTableGrid.Tracks

    private func tracks(_ subviews: Subviews) -> (rows: Tracks, cols: Tracks) {
        let grid = picture.grid, lines = picture.lines
        let sizes = subviews.dropFirst(picture.boxes.count + picture.lineBoxes.count)
            .map { $0.sizeThatFits(.unspecified) }                                       // max-content, as in the row layout
        // CSS 2.1 §17.6.1's two lengths are logical: the first separates cells.
        let gapInline = lines == nil ? spacing.horizontalPx : 0
        let gapBlock = lines == nil ? spacing.verticalPx : 0
        let rows = VerticalTableGrid.tracks(
            count: grid.rows, natural: sizes.map { Double($0.width) }, index: grid.cells.map(\.row), min: grid.rowMin,
            before: lines?.blockStart ?? gapBlock, between: gapBlock, after: lines?.blockEnd ?? gapBlock)
        let cols = VerticalTableGrid.tracks(
            count: grid.cols, natural: sizes.map { Double($0.height) }, index: grid.cells.map(\.col), min: [],
            before: lines?.inlineStart ?? gapInline, between: gapInline, after: lines?.inlineEnd ?? gapInline)
        return (rows, cols)
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let t = tracks(subviews)
        return CGSize(width: t.rows.extent, height: t.cols.extent)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let t = tracks(subviews), grid = picture.grid
        /// The physical area of a stretch on the flow axes.
        func area(block: (Double, Double), inline: (Double, Double)) -> CGRect {
            let x = grid.sides.blockStartRight ? bounds.maxX - CGFloat(block.1) : bounds.minX + CGFloat(block.0)
            let y = grid.sides.inlineStartBottom ? bounds.maxY - CGFloat(inline.1) : bounds.minY + CGFloat(inline.0)
            return CGRect(x: x, y: y, width: CGFloat(max(0, block.1 - block.0)), height: CGFloat(max(0, inline.1 - inline.0)))
        }
        func fill(_ i: Int, _ r: CGRect) {
            subviews[i].place(at: r.origin, anchor: .topLeading, proposal: ProposedViewSize(r.size))
        }
        let slots = grid.cells.map { c in
            area(block: (t.rows.starts[c.row], t.rows.starts[c.row] + t.rows.sizes[c.row]),
                 inline: (t.cols.starts[c.col], t.cols.starts[c.col] + t.cols.sizes[c.col]))
        }
        for (i, box) in picture.boxes.enumerated() { fill(i, slots[box.cell]) }
        let segments = picture.lines?.segments(rowTracks: t.rows, colTracks: t.cols) ?? []
        for (i, s) in segments.enumerated() {
            fill(picture.boxes.count + i, area(block: (s.blockFrom, s.blockTo), inline: (s.inlineFrom, s.inlineTo)))
        }
        let first = picture.boxes.count + picture.lineBoxes.count
        for (i, slot) in slots.enumerated() {
            let content = subviews[first + i], size = content.sizeThatFits(.unspecified)
            let slack = (slot.width - size.width) * CGFloat(grid.cells[i].align)
            let x = grid.sides.blockStartRight ? slot.maxX - slack - size.width : slot.minX + slack
            let y = grid.sides.inlineStartBottom ? slot.maxY - size.height : slot.minY
            content.place(at: CGPoint(x: x, y: y), anchor: .topLeading, proposal: .unspecified)
        }
    }
}

/// `VerticalTableLayout` in physical coordinates: SwiftUI mirrors every `place()`
/// under a right-to-left environment, and the sides already say where rows and
/// cells start (VerticalBlockFlow does the same).
@available(iOS 16.0, *)
struct VerticalTable: View {
    let picture: VerticalTablePicture
    let spacing: TableSeparatedTracks.Spacing
    /// The ambient direction, handed back to the cells.
    @Environment(\.layoutDirection) private var direction

    var body: some View {
        VerticalTableLayout(picture: picture, spacing: spacing) {
            ForEach(picture.boxes.indices, id: \.self) { TableCellBox(cell: picture.boxes[$0].component) }
            ForEach(picture.lineBoxes.indices, id: \.self) { TableCellBox(cell: picture.lineBoxes[$0]) }
            ForEach(picture.contents.indices, id: \.self) {
                ComponentHost(component: picture.contents[$0]).environment(\.layoutDirection, direction)
            }
        }
        .environment(\.layoutDirection, .leftToRight)
    }
}

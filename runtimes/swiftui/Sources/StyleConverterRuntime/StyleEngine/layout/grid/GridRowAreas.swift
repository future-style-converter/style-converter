//
//  GridRowAreas.swift
//  StyleEngine/layout/grid — wave 61 (repair R2).
//
//  The rows whose height is known before the layout: px, a share of a definite height, and `fr` in one. The height
//  of a grid item in per cent counts from its area (css-grid-1 §9); it was drawn as high as its content, or counted
//  from the whole grid. A row as high as its content is not known here (LineShare).
//

import CoreGraphics

enum GridRowAreas {

    /// The height of every row, nil for one that hangs on its content. `height` is the inner height of the grid.
    /// - stretches: `align-content` gives `auto` rows what is left over (css-grid-1 §11.8).
    static func rows(_ layout: LayoutAggregate, count: Int, gap: CGFloat, height: CGFloat?, stretches: Bool) -> [CGFloat?] {
        let template = layout.gridTemplateRows?.tracks.map(\.kind) ?? []
        let automatic = layout.gridAutoRows?.tracks.first?.kind ?? .automatic
        let kinds = (0..<max(count, template.count)).map { ($0 < template.count ? template[$0] : automatic).resolved(in: height) }
        if let height, stretches, kinds == [.automatic] { return [height] }
        var rows = [CGFloat?](repeating: nil, count: kinds.count)
        var flexible: [Int: (weight: CGFloat, least: CGFloat)] = [:]
        for (i, kind) in kinds.enumerated() {
            switch kind {
            case .fixed(let px): rows[i] = px
            case .percent(let percent): rows[i] = height.map { $0 * percent / 100 }
            case .flexible(let weight): flexible[i] = (weight, 0)
            case .floored(let least, let weight): flexible[i] = (weight, least)
            case .automatic, .content, .minmax, .adaptive, .share: break
            }
        }
        // One `fr` is known when every other row is (§11.7).
        guard let height, !rows.indices.contains(where: { rows[$0] == nil && flexible[$0] == nil }) else { return rows }
        let fixed = rows.compactMap { $0 }.reduce(0, +) + gap * CGFloat(max(0, rows.count - 1))
        for (i, size) in GridTrackMath.shared(max(0, height - fixed), flexible) { rows[i] = size }
        return rows
    }

    /// The area of each of `cells`: the rows it covers and the gaps between them.
    static func areas(_ cells: [GridCell], rows: [CGFloat?], gap: CGFloat) -> [Int: CGFloat] {
        var out: [Int: CGFloat] = [:]
        for (i, cell) in cells.enumerated() where cell.row + cell.rowSpan <= rows.count {
            let covered = rows[cell.row..<(cell.row + cell.rowSpan)]
            guard !covered.contains(where: { $0 == nil }) else { continue }
            out[i] = covered.compactMap { $0 }.reduce(0, +) + gap * CGFloat(cell.rowSpan - 1)
        }
        return out
    }
}

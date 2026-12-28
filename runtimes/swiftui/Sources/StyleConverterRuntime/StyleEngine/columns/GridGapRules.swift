//
//  GridGapRules.swift
//  StyleEngine/columns — wave 60, round 8.
//
//  The lines in the gaps of a GRID (css-gaps-1): the flex rules (GapDecorationSegments) read lines of items, a grid has
//  tracks on both axes. One rule stands in the middle of every gap between two tracks and runs along the whole grid.
//  `rule-break: normal` cuts it only where an item spans over the gap; `intersection` also at every crossing gap.
//  Insets, styles and the paint order are those of the flex rules.
//
//  Twin: GridGapRules.kt on Compose.
//

import SwiftUI

enum GridGapRules {

    /// The places of `items` (in the order the grid takes them).
    static func cells(_ items: [IRComponent], _ grid: LayoutAggregate) -> [GridCell] {
        let areas = grid.gridTemplateAreas
        let rows = max(grid.gridTemplateRows?.tracks.count ?? 0, areas?.count ?? 0)
        let columns = grid.gridTemplateColumns?.tracks.count ?? max(1, areas?.map(\.count).max() ?? 1)
        let asked = items.map {
            GridPlacer.resolveNames(ItemPlacementExtractor.extract(from: $0.properties).grid.request,
                                    areas: areas, columnCount: columns, explicitRowCount: rows)
        }
        return GridPlacer.assign(asked, columnCount: columns).cells
    }

    static func segments(_ config: GapDecorationsConfig, frames: [CGRect], cells: [GridCell]) -> [GapRuleSegment] {
        guard frames.count == cells.count else { return [] }
        let columns = tracks(zip(frames, cells).map { (GapSpan(start: $0.minX, end: $0.maxX), $1.col, $1.colSpan) })
        let rows = tracks(zip(frames, cells).map { (GapSpan(start: $0.minY, end: $0.maxY), $1.row, $1.rowSpan) })
        let down = family(config.column, columns, along: rows) { gap in
            cells.filter { $0.col <= gap && $0.col + $0.colSpan > gap + 1 }.map { $0.row..<($0.row + $0.rowSpan) }
        }.map { GapRuleSegment(rect: GapIntervals.rect(horizontal: $0.band, vertical: $0.length), color: config.column.color,
                               style: config.column.style ?? .solid, isRowRule: false) }
        let across = family(config.row, rows, along: columns) { gap in
            cells.filter { $0.row <= gap && $0.row + $0.rowSpan > gap + 1 }.map { $0.col..<($0.col + $0.colSpan) }
        }.map { GapRuleSegment(rect: GapIntervals.rect(horizontal: $0.length, vertical: $0.band), color: config.row.color,
                               style: config.row.style ?? .solid, isRowRule: true) }
        return config.overlap == .rowOverColumn ? down + across : across + down
    }

    /// Where the tracks stand: from the first to the last edge of the items that begin or end in each.
    static func tracks(_ items: [(span: GapSpan, at: Int, count: Int)]) -> [GapSpan] {
        let count = items.map { $0.at + $0.count }.max() ?? 0
        let known = (0..<count).map { i -> GapSpan? in
            let starts = items.filter { $0.at == i }.map(\.span.start)
            let ends = items.filter { $0.at + $0.count == i + 1 }.map(\.span.end)
            guard let start = starts.min(), let end = ends.max(), end >= start else { return nil }
            return GapSpan(start: start, end: end)
        }
        // A track no item begins or ends in has no place we could tell.
        return known.contains { $0 == nil } ? [] : known.compactMap { $0 }
    }

    /// The rules between `tracks`, along the crossing ones; `covered`: the crossing tracks an item covers over a gap.
    private static func family(_ spec: GapRuleSpec, _ tracks: [GapSpan], along crossing: [GapSpan],
                               covered: (Int) -> [Range<Int>]) -> [(band: GapSpan, length: GapSpan)] {
        guard spec.paints, tracks.count > 1, let first = crossing.first, let last = crossing.last else { return [] }
        let span = GapSpan(start: first.start, end: last.end)
        let gaps = zip(crossing, crossing.dropFirst()).map { GapSpan(start: $0.end, end: $1.start) }
        var out: [(band: GapSpan, length: GapSpan)] = []
        for i in 0..<(tracks.count - 1) {
            let gap = GapSpan(start: tracks[i].end, end: tracks[i + 1].start)
            guard gap.isPositionable else { continue }
            // An item over the gap takes its own tracks and the gaps beside them: the rule ends at the crossing line.
            var cuts = covered(i).map { r -> GapSpan in
                let to = min(r.upperBound, crossing.count)
                return GapSpan(start: r.lowerBound == 0 ? span.start : crossing[r.lowerBound - 1].end,
                               end: to == crossing.count ? span.end : crossing[to].start)
            }
            if spec.breakMode == .intersection { cuts += gaps }
            let band = GapIntervals.band(gap: gap, widthPx: spec.effectiveWidthPx)
            for piece in GapIntervals.subtract(base: span, cuts: cuts) {
                let before = piece.start > span.start ? gaps.first { $0.end == piece.start } : nil
                let after = piece.end < span.end ? gaps.first { $0.start == piece.end } : nil
                let length = spec.insetPiece(piece, startGap: before.map { $0.end - $0.start }, endGap: after.map { $0.end - $0.start })
                if let length { out.append((band, length)) }
            }
        }
        return out
    }
}

/// Paints the rules under the items, whose frames they publish (GapItemFramesKey).
struct GridGapRulesView: ViewModifier {
    let config: GapDecorationsConfig?
    let cells: [GridCell]

    @ViewBuilder func body(content: Content) -> some View {
        if let config, config.isActive {
            content
                .backgroundPreferenceValue(GapItemFramesKey.self) { anchors in
                    GeometryReader { proxy in
                        let frames = anchors.keys.sorted().map { proxy[anchors[$0]!] }
                        GapDecorationsPainter(segments: GridGapRules.segments(config, frames: frames, cells: cells))
                    }
                    .allowsHitTesting(false)
                }
                .preference(key: GapItemFramesKey.self, value: [:])
        } else { content }
    }
}

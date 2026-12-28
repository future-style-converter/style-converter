//
//  GridImplicitColumns.swift
//  StyleEngine/layout/grid — wave 60 (grid-without-columns-does-not-stretch).
//
//  css-grid-1 §7.5: a grid without `grid-template-columns` still has columns, one or
//  as many as its items name, and they are automatic: they share the width of the
//  grid. The runtime stretched items only under a written template. With
//  `grid-auto-flow: column` and no rows either, every item gets a column of its own
//  (§8.5).
//
//  Written out as tracks before the layout, like a counted repeat (GridRepeatCount).
//
//  Twin: layout/grid/GridImplicitColumns.kt on Compose, if its grid has the same gap.
//

enum GridImplicitColumns {

    static func writeOut(_ layout: inout LayoutAggregate?, items: [IRComponent]) {
        guard let own = layout else { return }
        guard own.gridTemplateAreas == nil else { return underAreas(&layout, own, items: items) }
        if let written = own.gridTemplateColumns?.tracks { return extend(&layout, written, items: items) }
        let size = own.gridAutoColumns?.tracks.first ?? GridTrack(kind: .automatic)
        var count = 1
        for item in items {
            let claim = ItemPlacementExtractor.extract(from: item.properties).grid.request
            count = max(count, last(claim))
        }
        if own.gridAutoFlow == .column || own.gridAutoFlow == .columnDense {
            // With rows the items fill them one column after the other, which is another reader's work.
            guard own.gridTemplateRows == nil, count == 1 else { return }
            count = max(1, items.count)
            layout?.gridAutoFlow = .row
        }
        layout?.gridTemplateColumns = GridTrackList(tracks: Array(repeating: size, count: count))
    }

    /// §7.3 and §7.5: the columns `grid-template-areas` makes are automatic ones too, unless a template sizes them.
    private static func underAreas(_ layout: inout LayoutAggregate?, _ own: LayoutAggregate, items: [IRComponent]) {
        guard own.gridTemplateColumns == nil, let named = own.gridTemplateAreas?.map(\.count).max(), named > 0 else { return }
        let size = own.gridAutoColumns?.tracks.first ?? GridTrack(kind: .automatic)
        let count = max(named, items.map { last(ItemPlacementExtractor.extract(from: $0.properties).grid.request) }.max() ?? 0)
        layout?.gridTemplateColumns = GridTrackList(tracks: Array(repeating: size, count: min(count, 1000)))
    }

    /// §7.5: an item past the last written column adds columns. A line that counts from the end does so from the
    /// last written one, which the layout could not tell from ours: such a grid keeps its columns.
    private static func extend(_ layout: inout LayoutAggregate?, _ written: [GridTrack], items: [IRComponent]) {
        let claims = items.map { ItemPlacementExtractor.extract(from: $0.properties).grid.request }
        let isPlain = claims.allSatisfy { ($0.colStart ?? 1) > 0 && ($0.colEnd ?? 1) > 0 && $0.colStartName == nil && $0.colEndName == nil }
        // §8.3 lets a grid cut an absurd number.
        let count = min(claims.map(last).max() ?? 0, 1000)
        guard isPlain, count > written.count, layout?.gridAutoFlow != .column, layout?.gridAutoFlow != .columnDense else { return }
        let size = layout?.gridAutoColumns?.tracks.first ?? GridTrack(kind: .automatic)
        layout?.gridTemplateColumns = GridTrackList(tracks: written + Array(repeating: size, count: count - written.count))
    }

    /// The last column an item asks for by number; a name or a negative line needs a template.
    private static func last(_ r: GridItemRequest) -> Int {
        if let end = r.colEnd, end > 1 { return end - 1 }
        return max(0, (r.colStart ?? 1) - 1) + max(1, r.colSpan ?? 1)
    }
}

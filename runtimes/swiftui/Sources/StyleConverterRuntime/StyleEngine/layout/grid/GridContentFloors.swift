//
//  GridContentFloors.swift
//  StyleEngine/layout/grid — wave 61.
//
//  `minmax(min-content, 1fr)`: a flexible track that is never narrower than its content
//  (css-grid-2 §7.2.4, §12.7.1). It was read as `1fr`, and long words were cut. The least size
//  is the widest item of the column: its longest word for `min-content` and `auto`, its whole
//  line for `max-content`. Written out as `minmax(<px>, 1fr)` before the layout, like a counted
//  repeat (GridRepeatCount). Rows need nothing: a flexible row keeps its content (GridFlexRows).
//
//  An item over several columns gives a flexible one no least size, as on Compose.
//
//  Twin: GridTrack.Bound.MinContent, MaxContent and Auto in GridTrackSolver.kt on Compose.
//

import CoreGraphics

enum GridContentFloors {

    /// The low bound of `minmax()` when it is a word.
    enum Floor: String { case auto, minContent = "min-content", maxContent = "max-content" }

    /// - extent: the outer width of an item: its longest word and its line, nil when it cannot be told.
    static func writeOut(_ layout: inout LayoutAggregate?, items: [IRComponent], extent: (IRComponent) -> FlexItemExtent.Want?) {
        guard let own = layout, let tracks = own.gridTemplateColumns?.tracks, tracks.contains(where: { $0.floor != nil }) else { return }
        let rows = max(own.gridTemplateRows?.tracks.count ?? 0, own.gridTemplateAreas?.count ?? 0)
        let requests = items.map {
            GridPlacer.resolveNames(ItemPlacementExtractor.extract(from: $0.properties).grid.request, areas: own.gridTemplateAreas,
                                    columnCount: tracks.count, explicitRowCount: rows)
        }
        let cells = GridPlacer.assign(requests, columnCount: tracks.count).cells
        layout?.gridTemplateColumns = GridTrackList(tracks: tracks.enumerated().map { column, track in
            guard let floor = track.floor, case .flexible(let weight) = track.kind else { return track }
            let mine = zip(items, cells).filter { $1.col == column && $1.colSpan == 1 }.map(\.0)
            return GridTrack(kind: .floored(min: mine.map { least($0, floor, extent) }.max() ?? 0, weight: weight))
        })
    }

    private static func least(_ item: IRComponent, _ floor: Floor, _ extent: (IRComponent) -> FlexItemExtent.Want?) -> CGFloat {
        let around = FlexItemExtent.band(item) + (FlexItemExtent.margins(item) ?? 0)
        // §6.6: what scrolls or hides has no automatic least size.
        if floor == .auto, hides(item) { return around }
        /// `min-width` and `max-width` in px, as an outer width.
        func bound(_ type: String) -> CGFloat? {
            ValueExtractors.extractPx(item.properties.last { $0.type == type }?.data).map {
                CGFloat($0) + (FlexItemExtent.isBorderBox(item) ? FlexItemExtent.margins(item) ?? 0 : around)
            }
        }
        // The automatic least size is what `min-width: auto` means: a written one stands in its place (`min-width: 0`).
        if floor == .auto, let written = bound("MinWidth") { return max(written, around) }
        guard let want = extent(item) else {
            _ = PropertyTracker.logOnce(key: "grid:content-floor", message: "minmax(): the width of an item is not known, its column has no least size from it")
            return 0
        }
        let content = CGFloat(floor == .maxContent ? max(want.least, want.line) : want.least)
        return max(min(content, bound("MaxWidth") ?? .infinity), bound("MinWidth") ?? 0)
    }

    private static func hides(_ item: IRComponent) -> Bool {
        item.properties.contains { p in
            ["OverflowX", "Overflow"].contains(p.type) && !["VISIBLE", "CLIP"].contains(ValueExtractors.normalize(ValueExtractors.extractKeyword(p.data)))
        }
    }
}

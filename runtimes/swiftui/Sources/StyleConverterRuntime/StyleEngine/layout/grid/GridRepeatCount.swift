//
//  GridRepeatCount.swift
//  StyleEngine/layout/grid — wave 60 (grid-track-forms-not-read).
//
//  css-grid-1 §7.2.3.2: `repeat(auto-fill | auto-fit, minmax(240px, 1fr))` makes as
//  many columns as fit into the grid's width at their minimum, and at least one;
//  `auto-fit` then drops the columns without an item. The layout read the repeat as
//  ONE column of 240px. The width is known before the layout in a capture.
//

import CoreGraphics

enum GridRepeatCount {

    static func writeOut(_ layout: inout LayoutAggregate?, contentWidth: CGFloat?, gap: CGFloat, items: Int) {
        guard let contentWidth, let tracks = layout?.gridTemplateColumns?.tracks, tracks.count == 1,
              case .adaptive(let low?, let high) = tracks[0].kind, low > 0 else { return }
        var count = max(1, Int(((contentWidth + gap) / (low + gap)).rounded(.down)))
        if tracks[0].collapses { count = min(count, max(1, items)) }
        // §7.2.4: a minimum above the maximum wins, and so does one above the width of the grid.
        let kind = GridTrack.Kind.minmax(min: low, max: high.map { max(low, $0) })
        layout?.gridTemplateColumns = GridTrackList(tracks: Array(repeating: GridTrack(kind: kind), count: count))
    }
}

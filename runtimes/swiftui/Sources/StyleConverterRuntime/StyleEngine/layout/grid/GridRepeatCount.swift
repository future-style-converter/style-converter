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
        // Wave 61: the shares get their points first, one that repeats as its least width.
        if let contentWidth, let written = layout?.gridTemplateColumns?.tracks {
            layout?.gridTemplateColumns = GridTrackList(tracks: written.map { track in
                var known = track
                known.kind = track.kind.resolved(in: contentWidth)
                guard track.repeats else { return known }
                switch known.kind {
                case .fixed(let px): known.kind = .adaptive(min: px, max: px)
                case .minmax(let low, let high): known.kind = .adaptive(min: low, max: high)
                default: break
                }
                return known
            })
        }
        guard let contentWidth, let tracks = layout?.gridTemplateColumns?.tracks, tracks.count == 1,
              case .adaptive(let low?, let high) = tracks[0].kind, low > 0 else { return }
        var count = max(1, Int(((contentWidth + gap) / (low + gap)).rounded(.down)))
        if tracks[0].collapses { count = min(count, max(1, items)) }
        // §7.2.4: a minimum above the maximum wins, and so does one above the width of the grid.
        let kind = GridTrack.Kind.minmax(min: low, max: high.map { max(low, $0) })
        layout?.gridTemplateColumns = GridTrackList(tracks: Array(repeating: GridTrack(kind: kind), count: count))
    }
}

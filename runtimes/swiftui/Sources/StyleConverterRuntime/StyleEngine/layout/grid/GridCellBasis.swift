//
//  GridCellBasis.swift
//  StyleEngine/layout/grid — wave 59 lane L2.
//
//  css-grid-1 §9: the containing block of a grid item is its grid area. A text
//  item broke its lines at the width of the whole grid and ran over the next
//  cell. Only for tracks that are equal without measuring; Compose gets the
//  width of the cell from its constraints.
//

import CoreGraphics

enum GridCellBasis {
    /// An end line, a named area or `span n` may make an item wider than one track.
    private static func maySpan(_ p: IRProperty) -> Bool {
        if p.type == "GridColumnEnd" || p.type == "GridArea" { return true }
        let isNamed = p.data["type"]?.stringValue != "number"
        return isNamed && (p.type == "GridColumnStart" || p.type == "GridRowStart")
    }

    /// The width of every cell of a grid of equal `fr` tracks, `contentWidth`
    /// wide, or nil when the tracks or an item need more than this.
    static func width(tracks: GridTrackList?, contentWidth: CGFloat?, gapPx: CGFloat,
                      items: [IRComponent]) -> CGFloat? {
        guard let kinds = tracks?.tracks.map(\.kind), let contentWidth, kinds.count > 1,
              case .flexible(let weight)? = kinds.first, weight >= 1,
              kinds.allSatisfy({ $0 == .flexible(weight: weight) }) else { return nil }
        if items.contains(where: { item in item.properties.contains(where: maySpan) }) { return nil }
        let free = contentWidth - gapPx * CGFloat(kinds.count - 1)
        return free > 0 ? free / CGFloat(kinds.count) : nil
    }
}

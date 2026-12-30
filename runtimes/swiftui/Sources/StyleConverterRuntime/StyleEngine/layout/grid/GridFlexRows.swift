//
//  GridFlexRows.swift
//  StyleEngine/layout/grid — wave 60, round 7 (min-height-as-the-used-size).
//
//  `grid-template-rows: auto 1fr auto` in a box with a height, or a least height: the
//  flexible rows share what the others leave over (css-grid-1 §11.7).
//

import CoreGraphics

enum GridFlexRows {

    /// The row heights, or nil when no row is flexible or nothing is left to give.
    static func grown(_ heights: [CGFloat], template: [GridTrack.Kind]?, gap: CGFloat, height: CGFloat?) -> [CGFloat]? {
        guard let height, let template else { return nil }
        // A row keeps the height of its content, or the least one it names (§11.7.1).
        var rows: [Int: (weight: CGFloat, least: CGFloat)] = [:]
        for (row, kind) in template.enumerated() where row < heights.count {
            switch kind {
            case .flexible(let fr) where fr > 0, .floored(_, let fr) where fr > 0: rows[row] = (fr, heights[row])
            default: break
            }
        }
        let room = height - gap * CGFloat(max(0, heights.count - 1))
        guard !rows.isEmpty, room > heights.reduce(0, +) else { return nil }
        let fixed = heights.indices.reduce(CGFloat(0)) { rows[$1] == nil ? $0 + heights[$1] : $0 }
        let used = GridTrackMath.shared(room - fixed, rows)
        return heights.indices.map { used[$0] ?? heights[$0] }
    }
}

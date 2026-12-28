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
        var shares: [Int: CGFloat] = [:]
        for (row, kind) in template.enumerated() where row < heights.count {
            if case .flexible(let fr) = kind, fr > 0 { shares[row] = CGFloat(fr) }
        }
        let room = height - gap * CGFloat(max(0, heights.count - 1))
        guard !shares.isEmpty, room > heights.reduce(0, +) else { return nil }
        // §11.7.1: a row whose content is higher than its share keeps its height and leaves the sharing.
        while !shares.isEmpty {
            let fixed = heights.indices.filter { shares[$0] == nil }.reduce(0) { $0 + heights[$1] }
            let unit = (room - fixed) / max(1, shares.values.reduce(0, +))
            let high = shares.filter { heights[$0.key] > unit * $0.value }.keys
            if high.isEmpty { return heights.indices.map { row in shares[row].map { $0 * unit } ?? heights[row] } }
            for row in high { shares[row] = nil }
        }
        return nil
    }
}

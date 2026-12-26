//
//  VerticalLineLimit.swift
//  Renderer — wave 58 (lane L5, U1): the height of the nearest scroll
//  container, for the lines of a vertical paragraph.
//
//  css-writing-modes-4 §7.3.1: the lines of an orthogonal flow wrap at the
//  height (else the max-height) of the containing block; when that is `auto`,
//  at the fixed height (else max-height) of the nearest scroll container; else
//  at the height of the initial containing block. `VerticalWrapLimit` is the
//  first clause; this is the second (css-writing-modes/available-size-003,
//  -005, -013, -014). A sized box that does not scroll ends the search
//  (available-size-002, -004).
//
//  Compose twin: core/renderer/VerticalLineLimit.kt, which says whether the
//  height constraint counts instead of handing the length.
//

import SwiftUI

enum VerticalLineLimit {

    /// What the children of a box read: its own limit when it scrolls, nothing
    /// when it is sized without scrolling, else what the box itself read.
    static func forChildren(own: CGFloat?, properties: [IRProperty], inherited: CGFloat?) -> CGFloat? {
        guard let own else { return inherited }
        return isScroller(properties) ? own : nil
    }

    /// css-overflow-3 §3: every value but `visible` and `clip` makes a scroll container.
    static func isScroller(_ properties: [IRProperty]) -> Bool {
        ["OverflowY", "OverflowX"].contains { type in
            guard let data = properties.last(where: { $0.type == type })?.data else { return false }
            let word = ValueExtractors.normalize(ValueExtractors.extractKeyword(data))
            return !word.isEmpty && word != "VISIBLE" && word != "CLIP"
        }
    }
}

private struct VerticalScrollerLimitKey: EnvironmentKey {
    static let defaultValue: CGFloat? = nil
}

extension EnvironmentValues {
    /// `VerticalLineLimit.forChildren`, handed down through auto-height boxes.
    var verticalScrollerLimit: CGFloat? {
        get { self[VerticalScrollerLimitKey.self] }
        set { self[VerticalScrollerLimitKey.self] = newValue }
    }
}

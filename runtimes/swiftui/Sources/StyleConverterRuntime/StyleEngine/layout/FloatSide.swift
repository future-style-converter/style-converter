//
//  FloatSide.swift
//  Wave 59 (lane L9) — at which edge of its containing block a lone float stands
//  (CSS 2.1 §9.5.1 rule 1). `left` and `right` are physical; `inline-start` and
//  `inline-end` follow the containing block's direction (css-logical-1 §2.1).
//
//  SwiftUI's leading and trailing turn with the layout direction, so the old
//  wrapper put a right float of a right-to-left block at the left, and a left
//  float, which had no wrapper, at the right. Twin of the Compose FloatSide.kt.
//

import SwiftUI

enum FloatSide {
    /// The alignment inside a frame as wide as the containing block, or nil: the box
    /// is no float, or block flow puts it there anyway.
    static func alignment(_ float: FloatKeyword?, rtl: Bool) -> Alignment? {
        switch float {
        case .inlineEnd: return .topTrailing
        case .right: return rtl ? nil : .topTrailing      // rtl: the start edge, where blocks stand
        case .left: return rtl ? .topTrailing : nil
        default: return nil
        }
    }
}

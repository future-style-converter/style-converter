//
//  FloatMirror.swift
//  StyleEngine/layout — wave 60, round 7 (floats-in-a-right-to-left-block).
//
//  `float: left` is the left side in every direction (CSS 2.1 §9.5.1), while the lines of
//  a right-to-left block start at the right. SwiftUI turns a whole layout around in such a
//  block, so the float calculator keeps counting from the start of the line: only the names
//  of the sides change on the way in.
//

import Foundation

enum FloatMirror {

    /// Does a float with this keyword stand at the end of the lines of its block?
    static func isAtEnd(_ keyword: String, rtl: Bool) -> Bool {
        switch keyword {
        case "RIGHT": return !rtl
        case "LEFT": return rtl
        case "INLINE_END": return true
        default: return false
        }
    }

    static func turned(_ edges: FloatFlowEdges, rtl: Bool) -> FloatFlowEdges {
        rtl ? FloatFlowEdges(top: edges.top, right: edges.left, bottom: edges.bottom, left: edges.right) : edges
    }

    static func turned(_ clear: FloatClear, rtl: Bool) -> FloatClear {
        guard rtl, clear.contains(.left) != clear.contains(.right) else { return clear }
        return clear.contains(.left) ? .right : .left
    }
}

//
//  MulticolBoxLayers.swift
//  StyleEngine/columns — wave 59 lane L2. Paint order and opacity of MulticolBoxFlow's pieces.
//
//  CSS 2.1 Appendix E: a positioned box and a box with `opacity` paint above
//  the plain boxes around them, in tree order; floats stand between the two.
//  Compose twin: MulticolBoxLayers.kt, same test rows.
//

import Foundation

struct MulticolBoxLayers {
    typealias Box = MulticolBoxFlow.Box

    /// The opacity of the boxes that declare one, by `Box.id`.
    private var opacity: [String: Double] = [:]
    /// The level of every box, and the opacity its paint is drawn with.
    private(set) var level: [String: Double] = [:]
    private(set) var alpha: [String: Double] = [:]

    mutating func add(_ box: Box, opacity value: Double?) {
        if let value, value < 1 { opacity[box.id] = value }
    }

    /// Reads the levels once the whole tree is known.
    mutating func finish(_ root: Box) throws {
        var next = 0.0
        try walk(root, level: 0, alpha: 1, &next)
    }

    private mutating func walk(_ box: Box, level around: Double, alpha outer: Double, _ next: inout Double) throws {
        var own = around
        if box.absolute || box.relative || box.insets != nil || opacity[box.id] != nil {
            next += 1
            own = next
        } else if box.floats {
            own = around + 0.5
        }
        // A group of boxes that cover each other is not the sum of its boxes.
        if opacity[box.id] != nil && Self.painters(box) > 1 {
            throw MulticolBoxFlow.Refused(reason: "opacity over more than one painted box")
        }
        let used = outer * (opacity[box.id] ?? 1)
        level[box.id] = own
        if used < 1 { alpha[box.id] = used }
        for child in box.children { try walk(child, level: own, alpha: used, &next) }
    }

    /// Text counts as two: its glyphs are drawn by the component itself.
    private static func painters(_ box: Box) -> Int {
        let own = box.lineCount > 0 && box.width != 0 ? 2 : (box.paints ? 1 : 0)
        return box.children.reduce(own) { $0 + painters($1) }
    }
}

//
//  MulticolBoxGate.swift
//  StyleEngine/columns — wave 58 lane L4. The shapes MulticolBoxFlow does not know.
//
//  Each line is a shape where the plan and Chrome 155 differed on random boxes
//  (mostly: which of two bad breaks a browser takes). None is in the corpus.
//

import Foundation

enum MulticolBoxGate {
    typealias Box = MulticolBoxFlow.Box
    typealias Refused = MulticolBoxFlow.Refused

    /// What the walk needs to know of the boxes around a box.
    private struct Around {
        var avoid = false, clone = false
        /// An auto-height box that paints: a forced break ends its piece early.
        var growing = false
        var declared = false
    }

    static func check(_ root: Box, columns: MulticolBoxFlow.Columns, rowPx: Double?,
                      spanners: Bool, endsWithSpanner: Bool) throws {
        if spanners && columns.heightPx != nil && rowPx != nil {
            throw Refused(reason: "a spanner in rows of a definite height")
        }
        if rowPx != nil && endsWithSpanner { throw Refused(reason: "rows that end with a spanner") }
        for child in root.children { try walk(child, Around(), columns, spanners) }
    }

    private static func walk(_ box: Box, _ around: Around, _ columns: MulticolBoxFlow.Columns,
                             _ spanners: Bool) throws {
        let overflows = box.height.map { box.contentSize > $0 } ?? false
        if overflows && (box.avoid || around.avoid) { throw Refused(reason: "overflow in a box that avoids breaks") }
        if overflows && spanners && !box.whole { throw Refused(reason: "overflow beside a spanner") }
        if overflows && box.children.contains(where: stiff) {
            throw Refused(reason: "overflow with a box that must stay whole")
        }
        if box.clone && (around.clone || !columns.fillAuto || columns.heightPx == nil) {
            throw Refused(reason: "a cloned border in balanced columns or in another one")
        }
        let unknownBreak = around.growing || (around.declared && !columns.fillAuto)
            || (columns.fillAuto && columns.heightPx == nil)
        if box.breakBefore && unknownBreak { throw Refused(reason: "a forced break in this box") }
        let plain = box.top + box.bottom == 0 && box.height == nil && box.lineCount == 0
            && !box.whole && !box.avoid && !box.clone
        if !plain && box.children.contains(where: holdsSpanner) { throw Refused(reason: "a spanner in this box") }
        let inside = Around(avoid: around.avoid || box.avoid, clone: around.clone || box.clone,
                            growing: around.growing || (box.height == nil && box.paints),
                            declared: around.declared || box.height != nil)
        for child in box.children { try walk(child, inside, columns, spanners) }
    }

    /// Something at its start or in it cannot be cut.
    private static func stiff(_ box: Box) -> Bool {
        !box.absolute && (box.whole || box.avoid || box.top > 0 || box.children.contains(where: stiff))
    }

    static func holdsSpanner(_ box: Box) -> Bool { box.spanner || box.children.contains(where: holdsSpanner) }
}

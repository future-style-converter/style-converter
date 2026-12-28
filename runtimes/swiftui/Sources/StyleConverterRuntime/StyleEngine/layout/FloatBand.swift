//
//  FloatBand.swift
//  StyleEngine/layout — wave 60 (floats, step S3).
//
//  The floats a block sees, as rectangles from the corner of its own content box
//  (CSS 2.1 §9.5): how much of a line is free beside them, where the next one
//  goes, and what `clear` asks for. A plain value: equal bands are equal, so it
//  can travel in the environment without redrawing anything.
//
//  Browsers count lengths in 1/64 px and cut the rest off; a line that touches a
//  float by one such unit is already short. Measured: fixtures/float-flow.
//
//  Twin: layout/FloatBand.kt on Compose, same names.
//

import Foundation

enum FloatEdge: Equatable { case left, right }

/// `clear`, as sides (CSS 2.1 §9.5.2). Logical words are resolved for left-to-right text.
struct FloatClear: OptionSet, Equatable {
    let rawValue: Int
    static let left = FloatClear(rawValue: 1), right = FloatClear(rawValue: 2)
    static let both: FloatClear = [.left, .right]

    static func extract(_ properties: [IRProperty]) -> FloatClear {
        let data = properties.last { $0.type == "Clear" }?.data
        switch data.flatMap({ ValueExtractors.extractKeyword($0) })?.uppercased().replacingOccurrences(of: "-", with: "_") {
        case "BOTH": return .both
        case "LEFT", "INLINE_START": return .left
        case "RIGHT", "INLINE_END": return .right
        default: return []
        }
    }
}

struct FloatBand: Equatable {

    /// The margin box of one float.
    struct Rect: Equatable {
        var edge: FloatEdge
        var x0: Double, y0: Double, x1: Double, y1: Double
        /// What its lines follow instead (css-shapes-1 §3).
        var shape: FloatShape?
    }

    /// The free part of a line: x of its two ends.
    struct Room: Equatable {
        var left: Double, right: Double
        var width: Double { max(0, right - left) }
    }

    /// Width of the content box that looks at the floats.
    var width: Double
    var rects: [Rect] = []

    /// Half a layout unit: an overlap of one whole unit counts, equal edges do not.
    static let slack = 1.0 / 128

    /// Cut to 1/64 px, the unit browsers lay out in.
    static func units(_ px: Double) -> Double { (px * 64 + 1e-6).rounded(.down) / 64 }

    /// The floats beside a line (or a box) of height `h` at `y`.
    func beside(_ y: Double, _ h: Double) -> [Rect] {
        // A box without height still asks for the floats at its top edge.
        let end = y + max(h, 1.0 / 64)
        return rects.filter { $0.y0 < end - Self.slack && $0.y1 > y + Self.slack }
    }

    func room(_ y: Double, _ h: Double) -> Room {
        var out = Room(left: 0, right: width)
        for rect in beside(y, h) {
            if rect.edge == .left { out.left = max(out.left, rect.x1) } else { out.right = min(out.right, rect.x0) }
        }
        return out
    }

    /// Where the lowest float ends, or nil without floats.
    /// `room` for a line: only lines follow the shape of a float (css-shapes-1 §3).
    func lineRoom(_ y: Double, _ h: Double) -> Room {
        guard rects.contains(where: { $0.shape != nil }) else { return room(y, h) }
        var out = Room(left: 0, right: width)
        for rect in beside(y, h) {
            let whole = 0...max(0, rect.x1 - rect.x0)
            guard let across = rect.shape.map({ $0.across(y - rect.y0, y + h - rect.y0) }) ?? whole else { continue }
            if rect.edge == .left { out.left = max(out.left, rect.x0 + across.upperBound) } else { out.right = min(out.right, rect.x0 + across.lowerBound) }
        }
        return out
    }

    /// `nextLine` for a line: beside a shape the room may change with every px.
    func nextRoom(_ y: Double, _ h: Double) -> Double? {
        beside(y, h).map { $0.shape == nil ? $0.y1 : min($0.y1, y + 1) }.min()
    }

    var bottom: Double? { rects.map(\.y1).max() }

    /// The next `y` below which a float beside this line has ended; nil when none is beside it.
    func nextLine(_ y: Double, _ h: Double) -> Double? { beside(y, h).map(\.y1).min() }

    /// `clear`: the lowest end of the floats of those sides.
    func clearLine(_ clear: FloatClear) -> Double? {
        rects.filter { clear.contains($0.edge == .left ? .left : .right) }.map(\.y1).max()
    }

    /// The place of the next float with a margin box of `w` × `h`, not above `top`
    /// (§9.5.1): never higher than an earlier float (rule 5), at the first line where it fits
    /// (rules 7 and 8), or below all floats when it fits nowhere.
    func placed(_ edge: FloatEdge, _ w: Double, _ h: Double, top: Double) -> Rect {
        var y = max(top, rects.map(\.y0).max() ?? top)
        while room(y, 0).right - room(y, 0).left + Self.slack < w, let next = nextLine(y, 0) { y = next }
        let free = room(y, 0)
        let x = edge == .left ? free.left : free.right - w
        return Rect(edge: edge, x0: x, y0: y, x1: x + w, y1: y + h)
    }

    func plus(_ rect: Rect) -> FloatBand { FloatBand(width: width, rects: rects + [rect]) }

    /// The band as a block inside sees it: its content box starts at (`left`, `top`) and is
    /// `width` wide. Floats that end above it are gone; the others stay even when they lie
    /// outside its sides, because `clear` still looks at them.
    func inside(left: Double, top: Double, width: Double) -> FloatBand {
        let moved = rects.filter { $0.y1 > top + Self.slack }.map {
            Rect(edge: $0.edge, x0: $0.x0 - left, y0: $0.y0 - top, x1: $0.x1 - left, y1: $0.y1 - top, shape: $0.shape)
        }
        return FloatBand(width: width, rects: moved)
    }

    /// True when some line of this block has less than its whole width.
    var shortensLines: Bool {
        rects.contains { $0.edge == .left ? $0.x1 > Self.slack : $0.x0 < width - Self.slack }
    }
}

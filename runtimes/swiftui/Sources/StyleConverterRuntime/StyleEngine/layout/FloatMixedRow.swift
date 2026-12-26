//
//  FloatMixedRow.swift
//  Wave 59 (lane L9) — left and right floats beside each other (a page header:
//  `<img style="float:left"><nav style="float:right">`). FloatRowPacking ends a run
//  where the side changes, and its runs stack, so the second float stood one row too
//  low. CSS 2.1 §9.5.1 rules 1, 3 and 8: each goes to its own edge, as high as it fits.
//
//  Simplification: a float that no longer fits starts a new band below the highest box
//  of the last one; Chrome may put it earlier beside a higher box.
//  Pure; the adapter is FloatBlockLayout. Twin of the Compose FloatMixedRow.kt.
//

enum FloatMixedRow {
    typealias Segment = FloatRowPacking.Segment

    /// `none` and `both` go with one row of both sides; `oneSide` (in the box or below it) starts beside the other side.
    enum Clearing { case none, both, oneSide }

    /// `clear` of `box`, and of the boxes in it: those may move up to the floats too (CSS 2.1 §9.5.2).
    static func clearing(_ box: IRComponent) -> Clearing {
        let data = box.properties.last(where: { $0.type == "Clear" })?.data
        let own = data.flatMap { ValueExtractors.extractKeyword($0) }?.uppercased() ?? "NONE"
        if own != "NONE", own != "BOTH" { return .oneSide }
        if (box.children ?? []).contains(where: { clearing($0) == .oneSide }) { return .oneSide }
        return own == "BOTH" ? .both : .none
    }

    /// The segments with neighbouring float segments of both sides joined into one. A float
    /// whose width is no absolute length and no content width stays out: a run measures
    /// its boxes without the containing block (FloatRowPacking.ChildFacts.fixedWidth). So
    /// do floats that clear, and floats before a box that clears one side only: a row is
    /// as high as its highest box, and that box starts below the floats of its side.
    static func joined(_ segments: [Segment], facts: [FloatRowPacking.ChildFacts]) -> [Segment] {
        var out: [Segment] = []
        var group: [Segment] = []
        func flush() {
            let all = group.flatMap(\.indices)
            let rights = Set(all.filter { facts[$0].floatsRight })
            let alone = all.contains { facts[$0].relativeWidth || facts[$0].clearing != .none }
            let after = facts.dropFirst((all.last ?? facts.count) + 1)
            if rights.isEmpty || rights.count == all.count || alone || after.contains(where: { $0.clearing == .oneSide }) {
                out += group
            } else {
                var one = Segment(indices: all, isRun: true, strutted: group.last?.strutted ?? false)
                one.rights = rights
                out.append(one)
            }
            group = []
        }
        for s in segments {
            if s.indices.allSatisfy({ facts[$0].floatsLeft || facts[$0].floatsRight }) { group.append(s); continue }
            flush()
            out.append(s)
        }
        flush()
        return out
    }

    /// Where the boxes stand on a `line` of this width; without one, their own sum.
    static func layout(right: [Bool], widths: [Double], heights: [Double],
                       line: Double?, strutPx: Double) -> FloatRowPacking.RunLayout {
        let room = line ?? widths.reduce(0, +)
        var left = 0.0, end = room, top = 0.0, bottom = 0.0
        var x: [Double] = [], y: [Double] = []
        for i in widths.indices {
            // Rule 7: the first box of a band stands there even when it is too wide.
            let started = left > 0 || end < room
            if started && widths[i] > end - left + 0.01 { top = bottom; left = 0; end = room }
            if right[i] { end -= widths[i]; x.append(end) } else { x.append(left); left += widths[i] }
            y.append(top)
            bottom = max(bottom, top + heights[i])
        }
        return FloatRowPacking.RunLayout(x: x, y: y, width: room, height: max(bottom, strutPx))
    }
}

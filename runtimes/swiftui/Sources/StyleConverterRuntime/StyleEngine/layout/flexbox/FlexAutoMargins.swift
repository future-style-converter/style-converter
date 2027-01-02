//
//  FlexAutoMargins.swift
//  StyleEngine/layout/flexbox — wave 59 (lane L8, U2).
//
//  `margin: auto` on an item of a one-line flex box.
//
//  css-flexbox-1 §8.1: "prior to alignment via justify-content and align-self,
//  any positive free space is distributed to auto margins in that dimension."
//   - along the line (§9.5 step 12) the free space is shared equally by all auto
//     margins of the line, and justify-content has nothing left to do;
//   - across the line (§9.6 step 13) the item's own free space goes to its auto
//     margins: both, it is centred; one, it stands at the other side. An item
//     longer than the line keeps its start edge and overflows at the end;
//   - an item with an auto margin across the line is not stretched (§8.3).
//  MarginApplier can only fill a frame it is offered, and the flex line offers
//  each item its own size, so an auto margin did nothing at all here.
//  Lines that wrap keep the old rules. Twin: Compose FlexAutoMargins.kt.
//

import CoreGraphics

/// Which physical margins of an item are `auto`.
struct FlexAutoSides: Equatable {
    var top = false, right = false, bottom = false, left = false
    var any: Bool { top || right || bottom || left }
}

/// One axis of an item: is the margin at its start, at its end, `auto`?
struct FlexAutoEnds: Equatable {
    var start = false, end = false
    var count: CGFloat { (start ? 1 : 0) + (end ? 1 : 0) }
}

enum FlexAutoMargins {

    /// The `auto` margins of an item. The logical longhands map as they do for the
    /// other flex facts: horizontal, left to right (css-logical-1 §4.2).
    static func sides(_ properties: [IRProperty]) -> FlexAutoSides {
        func auto(_ types: String...) -> Bool {
            guard let last = properties.last(where: { types.contains($0.type) }) else { return false }
            return ValueExtractors.extractKeyword(last.data)?.lowercased() == "auto"
        }
        return FlexAutoSides(top: auto("MarginTop", "MarginBlockStart"), right: auto("MarginRight", "MarginInlineEnd"),
                             bottom: auto("MarginBottom", "MarginBlockEnd"), left: auto("MarginLeft", "MarginInlineStart"))
    }

    /// The sides along one axis; `flipped` when that axis runs right to left or upwards.
    static func ends(_ s: FlexAutoSides, horizontal: Bool, flipped: Bool) -> FlexAutoEnds {
        let first = horizontal ? s.left : s.top
        let second = horizontal ? s.right : s.bottom
        return flipped ? FlexAutoEnds(start: second, end: first) : FlexAutoEnds(start: first, end: second)
    }

    /// §9.5 step 12: where each item starts, or nil when the line has no auto margin
    /// or no free space (justify-content then places the items).
    static func mainOffsets(sizes: [CGFloat], outers: [CGFloat], ends: [FlexAutoEnds],
                            available: CGFloat?, gap: CGFloat) -> [CGFloat]? {
        let count = ends.reduce(CGFloat(0)) { $0 + $1.count }
        guard count > 0, let room = available, room.isFinite, !sizes.isEmpty else { return nil }
        let used = sizes.reduce(0, +) + outers.reduce(0, +) + gap * CGFloat(sizes.count - 1)
        guard room > used else { return nil }
        let share = (room - used) / count
        var cursor: CGFloat = 0
        var out: [CGFloat] = []
        for (i, size) in sizes.enumerated() {
            if ends[i].start { cursor += share }
            out.append(cursor)
            cursor += size + outers[i] + gap
            if ends[i].end { cursor += share }
        }
        return out
    }

    /// How much wider (`horizontal`) or higher than its line a stretched item is, whose OUTER size is the line's
    /// (css-flexbox-1 §9.4 step 11): more with negative margins, less (wave 64) with positive ones.
    static func bleed(_ properties: [IRProperty], horizontal: Bool) -> CGFloat {
        let sides = horizontal ? ["MarginLeft", "MarginRight"] : ["MarginTop", "MarginBottom"]
        let sum = sides.reduce(0.0) { all, side in all + Double(ValueExtractors.extractPx(properties.last { $0.type == side }?.data) ?? 0) }
        return CGFloat(-sum)
    }

    /// The px minimum of the content of a box that is as long as its content, else nil.
    static func leastContent(_ style: ComponentStyle, horizontal: Bool) -> CGFloat? {
        let size = style.size
        // Wave 60: a minimum in `em` or `vh` counts too; a percentage needs the parent's size.
        guard let px = SizeApplierResolve.exact(horizontal ? size.minWidth : size.minHeight, ctx: style.spacing.context,
                                                parent: 0, allowPercent: false) else { return nil }
        if size.boxSizing == .contentBox { return CGFloat(px) }
        // A border-box minimum holds the padding and the border as well.
        let bands = StyleBuilder.paddingAndBorderBands(style)
        return max(0, CGFloat(px) - (horizontal ? bands.h : bands.v))
    }

    /// §9.6 step 13: the item's place across the line, or nil without an auto margin there.
    static func crossOffset(_ ends: FlexAutoEnds, itemCross: CGFloat, lineCross: CGFloat) -> CGFloat? {
        guard ends.count > 0 else { return nil }
        let free = max(0, lineCross - itemCross)
        return ends.start ? free / ends.count : 0
    }
}

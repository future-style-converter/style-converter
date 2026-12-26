//
//  KnownFloatFlow.swift
//  StyleEngine/layout — wave 59 (lane L8, U4).
//
//  The block layout of one formatting context whose sizes are all px (CSS 2.1
//  §9.4.1, §9.5, §8.3.1), for KnownFloatContext. Every function answers nil (or
//  false) for a case it does not know. Coordinates start at the context's content
//  edge. Twin: Compose KnownFloatFlow.kt.
//

import Foundation

final class KnownFloatFlow {

    /// Where the flow stands after some boxes, and the margins still open there (§8.3.1).
    struct End {
        var y: CGFloat
        var held: [CGFloat]
    }

    /// The margin box of a float.
    private struct Placed {
        var isLeft: Bool
        var x0, y0, x1, y1: CGFloat
    }

    private typealias Known = KnownFloatContext

    private var floats: [Placed] = []
    private var blocks: [IRComponent] = []
    private var floated: [IRComponent] = []
    private var lines: [IRComponent] = []
    private var waiting: [IRComponent] = []
    private var positioned: [IRComponent] = []

    /// The content may reach down to here: below a line's baseline stands a strut of unknown depth (§10.8.1).
    private(set) var leastSure: CGFloat = 0

    var floatBottom: CGFloat { floats.map(\.y1).max() ?? 0 }
    var painted: [IRComponent] { blocks + floated + lines + positioned }

    /// Lays `kids` out in a box whose content edge is at `left`, `top` and `width` wide.
    /// `taken`: the box stood at the collapsed margin of its first block already.
    func children(_ kids: [IRComponent], left: CGFloat, width: CGFloat, top: CGFloat, taken: Bool = false) -> End? {
        var end = End(y: top, held: [])
        var skipMargin = taken
        for kid in kids {
            if isAbsolute(kid) {
                waiting.append(kid)
            } else if leastSure > 0 {
                return nil                                      // the place after a line is not known
            } else if isFloat(kid) {
                guard end.held.allSatisfy({ $0 == 0 }), float(kid, left: left, width: width, y: end.y) else { return nil }
            } else if Known.keyword(kid, "Display") == "INLINE_BLOCK" {
                let inFlow = kids.filter { !isAbsolute($0) && !isFloat($0) }
                guard inFlow.count == 1, let y = line(kid, left: left, width: width, y: end.y) else { return nil }
                end.y = y
            } else {
                guard let next = block(kid, left: left, width: width, after: end, taken: skipMargin) else { return nil }
                end = next
                skipMargin = false
            }
        }
        return end
    }

    private func block(_ c: IRComponent, left: CGFloat, width: CGFloat, after: End, taken: Bool) -> End? {
        guard Known.isBox(c, Self.block), Known.only(c, "Display", ["BLOCK"]),
              let group = taken ? [] : topMargins(c) else { return nil }
        // §9.5.2: clearance puts the border edge at the bottom of the floats; past them the margins stand.
        let at = max(after.y + Known.collapse(after.held + group), clearLine(c))
        let ml = Known.px(c, "MarginLeft") ?? 0
        let w = Known.px(c, "Width") ?? (width - ml - (Known.px(c, "MarginRight") ?? 0))
        let own = blocks.count
        guard let inner = children(c.children ?? [], left: left + ml, width: w, top: at, taken: true) else { return nil }
        let bottom = Known.px(c, "MarginBottom") ?? 0
        let declared = Known.px(c, "Height")
        let height = declared ?? (inner.y - at)
        // An empty box of automatic height lets margins through: not modelled.
        if height == 0, !(group + inner.held + [bottom] + after.held).allSatisfy({ $0 == 0 }) { return nil }
        if let box = paint(c, x: left + ml, y: at, w: w, h: height) { blocks.insert(box, at: own) }
        return declared != nil ? End(y: at + height, held: [bottom]) : End(y: inner.y, held: inner.held + [bottom])
    }

    /// §8.3.1: the top margin of `c` and of the first blocks inside it, which nothing separates.
    private func topMargins(_ c: IRComponent) -> [CGFloat]? {
        let own = Known.px(c, "MarginTop") ?? 0
        guard let first = (c.children ?? []).first(where: { !isAbsolute($0) && !isFloat($0) }),
              Known.keyword(first, "Display") != "INLINE_BLOCK" else { return [own] }
        // A clearing box in there would pull the floats of its parents along: FloatClearance's case.
        guard Known.only(first, "Clear", ["NONE"]), let rest = topMargins(first) else { return nil }
        return [own] + rest
    }

    private func clearLine(_ c: IRComponent) -> CGFloat {
        let clear = Known.keyword(c, "Clear") ?? "NONE"
        let passed = floats.filter { clear == "BOTH" || clear == ($0.isLeft ? "LEFT" : "RIGHT") }
        return passed.map(\.y1).max() ?? -.infinity
    }

    /// §9.5.1: as high as possible, not above an earlier float, then as far to its side as possible.
    private func float(_ c: IRComponent, left: CGFloat, width: CGFloat, y: CGFloat) -> Bool {
        let side = Known.keyword(c, "Float")
        guard Known.isBox(c, Self.floated), (c.children ?? []).isEmpty, side == "LEFT" || side == "RIGHT",
              Known.only(c, "Clear", ["NONE", "LEFT", "RIGHT", "BOTH"]),
              let w = Known.px(c, "Width"), let h = Known.px(c, "Height") else { return false }
        let ml = Known.px(c, "MarginLeft") ?? 0
        let mt = Known.px(c, "MarginTop") ?? 0
        let outerW = ml + w + (Known.px(c, "MarginRight") ?? 0)
        let outerH = mt + h + (Known.px(c, "MarginBottom") ?? 0)
        guard outerW > 0, outerH > 0 else { return false }
        var at = max(y, floats.map(\.y0).max() ?? y, clearLine(c))
        while true {
            let (from, to) = room(left: left, width: width, y: at, h: outerH)
            let near = beside(at, outerH)
            if to - from >= outerW || near.isEmpty {
                let x = side == "LEFT" ? from : to - outerW
                floats.append(Placed(isLeft: side == "LEFT", x0: x, y0: at, x1: x + outerW, y1: at + outerH))
                if let box = paint(c, x: x + ml, y: at + mt, w: w, h: h) { floated.append(box) }
                return true
            }
            at = near.map(\.y1).min() ?? at
        }
    }

    /// One inline-block alone on its line, which the floats beside it shorten (§9.5).
    private func line(_ c: IRComponent, left: CGFloat, width: CGFloat, y: CGFloat) -> CGFloat? {
        guard Known.isBox(c, Self.atom, tags: ["div", "span"]), (c.children ?? []).isEmpty,
              let w = Known.px(c, "Width"), let h = Known.px(c, "Height") else { return nil }
        let (from, to) = room(left: left, width: width, y: y, h: h)
        // Higher than the text would be, it stands at the top of its line.
        guard h >= Self.ascent, to - from >= w else { return nil }
        if let box = paint(c, x: from, y: y, w: w, h: h) { lines.append(box) }
        leastSure = y + h + Self.descent
        return y + h
    }

    private func beside(_ y: CGFloat, _ h: CGFloat) -> [Placed] { floats.filter { $0.y0 < y + h && $0.y1 > y } }

    private func room(left: CGFloat, width: CGFloat, y: CGFloat, h: CGFloat) -> (CGFloat, CGFloat) {
        let near = beside(y, h)
        let from = near.filter(\.isLeft).map(\.x1).max() ?? left
        let to = near.filter { !$0.isLeft }.map(\.x0).min() ?? (left + width)
        return (max(left, from), min(left + width, to))
    }

    /// §10.3.7, §10.6.4 with a side and a size on each axis; the context is the containing block.
    func placePositioned(width: CGFloat, height: CGFloat) -> Bool {
        for c in waiting {
            guard Known.isBox(c, Self.absolute), (c.children ?? []).isEmpty, Known.keyword(c, "Position") == "ABSOLUTE",
                  let w = Known.px(c, "Width"), let h = Known.px(c, "Height"),
                  let x = Known.px(c, "Left") ?? Known.px(c, "Right").map({ width - $0 - w }),
                  let y = Known.px(c, "Top") ?? Known.px(c, "Bottom").map({ height - $0 - h }) else { return false }
            if let box = paint(c, x: x, y: y, w: w, h: h) { positioned.append(box) }
        }
        return true
    }

    /// `c` as an absolute box at its place, nil when it paints nothing.
    private func paint(_ c: IRComponent, x: CGFloat, y: CGFloat, w: CGFloat, h: CGFloat) -> IRComponent? {
        guard let fill = c.properties.last(where: { $0.type == "BackgroundColor" }), w > 0, h > 0 else { return nil }
        let place = [Known.pixels("Left", x), Known.pixels("Top", y), Known.pixels("Width", w), Known.pixels("Height", h)]
        return c.withProperties([fill, IRProperty(type: "Position", data: .string("ABSOLUTE"))] + place)
    }

    private func isAbsolute(_ c: IRComponent) -> Bool {
        let position = Known.keyword(c, "Position")
        return position == "ABSOLUTE" || position == "FIXED"
    }

    private func isFloat(_ c: IRComponent) -> Bool { !isAbsolute(c) && !Known.only(c, "Float", ["NONE"]) }

    /// More than the ascent of a 16 px line, and more than what it has below its baseline.
    private static let ascent: CGFloat = 24
    private static let descent: CGFloat = 8
    private static let margins: Set<String> = ["MarginTop", "MarginRight", "MarginBottom", "MarginLeft"]
    private static let atom: Set<String> = ["Display", "Width", "Height", "BackgroundColor"]
    private static let block = atom.union(margins).union(["Clear"])
    private static let floated = block.union(["Float"])
    private static let absolute = atom.union(["Position", "Top", "Right", "Bottom", "Left"])
}

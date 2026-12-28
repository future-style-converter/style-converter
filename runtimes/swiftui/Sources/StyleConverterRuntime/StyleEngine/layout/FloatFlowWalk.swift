//
//  FloatFlowWalk.swift
//  StyleEngine/layout — wave 60 (floats, step S3).
//
//  Block layout with floats (CSS 2.1 §9.4.1, §9.5): one walk down the children
//  that places floats, blocks and boxes. Sizes come from the caller, so the same
//  walk serves the first estimate and the layout pass.
//
//  Twin: layout/FloatFlowWalk.kt on Compose, same names.
//

import Foundation

enum FloatFlowWalk {

    struct Size: Equatable {
        var width: Double, height: Double
        /// The floats of a block that does not enclose them (§10.6.3), from its border corner.
        var hanging: [FloatBand.Rect] = []
    }

    /// One child's border box, from the host's content corner. `band` is what the child sees of
    /// the floats, from its own content corner; nil when none reaches it.
    struct Placed: Equatable {
        var id: String
        var x: Double, y: Double, width: Double, height: Double
        var band: FloatBand?
    }

    struct Result: Equatable {
        var placed: [Placed]
        var height: Double
        /// The bottom margin of the last block, part of `height`.
        var heldMargin: Double
        /// Every float of the host and those handed in: what a box after the host still sees.
        var band: FloatBand
        /// A float of one block stands beside a later one.
        var reachesNext = false
    }

    /// `measure`: the border-box size of an item offered this width, with the floats that reach below its
    /// top; only a `.block` draws with them.
    /// `encloses`: the host is as high as its floats; a plain block is not, its floats hang out of it (§10.6.3).
    /// `lineTop`: for a float with `behind`, where it starts in the block that holds its words; `Need` says how much room it wants.
    static func walk(_ plan: FloatFlowPlan, band start: FloatBand, encloses: Bool = true,
                     lineTop: (FloatItem, FloatItem, FloatReport.Need, FloatBand) -> Double? = { float, _, _, _ in float.lineTop },
                     measure: (FloatItem, Double?, FloatBand?) -> Size) -> Result {
        var band = start
        var out: [Placed] = []
        var bottom = 0.0                 // of the last block's border box
        var held = plan.heldMargin       // its bottom margin, not spent yet
        var hung = false                 // a rect of `band` came out of a block
        var reaches = false
        if plan.topIsOpen, let first = plan.items.first(where: { !$0.isFloat }) { held = max(held, first.margins.top) }

        for (index, item) in plan.items.enumerated() {
            if case .float(let edge) = item.kind {
                let size = units(measure(item, item.width, nil))
                let margins = units(item.margins)
                // §9.5.1: not above the block before it (rule 6); its own margins never collapse.
                var top = max(bottom + held, band.clearLine(item.clear) ?? 0)
                // Rule 8: as high as the line that holds it, when there is room beside the words before it.
                if item.behind != nil, let block = plan.items[index...].first(where: { !$0.isFloat }) {
                    let y = bottom + joined(held, block.margins.top)
                    let inner = band.inside(left: block.margins.left + block.insets.left, top: y + block.insets.top,
                                            width: band.width - block.margins.across - block.insets.across)
                    let need = FloatReport.Need(width: size.width + margins.across, clear: top - y - block.insets.top)
                    top = max(top, y + block.insets.top + (lineTop(item, block, need, inner) ?? 0))
                }
                var rect = band.placed(edge, size.width + margins.across, size.height + margins.down, top: top)
                rect.shape = item.shape?.over(width: rect.x1 - rect.x0, height: rect.y1 - rect.y0)
                band = band.plus(rect)
                out.append(Placed(id: item.id, x: rect.x0 + margins.left, y: rect.y0 + margins.top,
                                  width: size.width, height: size.height, band: nil))
                continue
            }
            var clear = item.clear
            if case .below = item.kind {
                // Only when a float takes something from its lines.
                let at = bottom + joined(held, item.margins.top)
                let own = band.inside(left: item.margins.left + item.insets.left, top: at + item.insets.top,
                                      width: (item.width ?? band.width - item.margins.across) - item.insets.across)
                if own.shortensLines { clear = .both }
            }
            let cleared = band.clearLine(clear)
            // §8.3.1: the margin is counted as if the floats were not there; §9.5.2: `clear` moves the box below them.
            var y = max(bottom + joined(held, item.margins.top), cleared ?? -.infinity)
            var x = item.margins.left
            var width = item.width ?? max(0, band.width - item.margins.across)
            if item.width != nil { x += item.pushed(band.width - item.margins.across - width) }
            if case .box = item.kind { (x, y, width) = beside(item, at: y, in: band) }

            let inner = band.inside(left: x + item.insets.left, top: y + item.insets.top, width: width - item.insets.across)
            var seen: FloatBand? = inner.rects.isEmpty ? nil : inner
            if hung, band.rects.contains(where: { $0.y1 > y + FloatBand.slack }) { reaches = true }
            let size = measure(item, width, seen)
            if item.kind != .block { seen = nil }
            out.append(Placed(id: item.id, x: x, y: y, width: size.width, height: size.height, band: seen))
            if size.height == 0, cleared == nil, item.kind == .block {
                // §8.3.1: the margins of an empty block collapse through it.
                held = joined(joined(held, item.margins.top), item.margins.bottom)
            } else {
                bottom = y + size.height
                held = item.margins.bottom
            }
            for rect in size.hanging {
                band = band.plus(.init(edge: rect.edge, x0: rect.x0 + x, y0: rect.y0 + y, x1: rect.x1 + x, y1: rect.y1 + y, shape: rect.shape))
                hung = true
            }
        }
        let height = encloses ? max(bottom + held, floatBottom(band, start)) : bottom + held
        return Result(placed: out, height: height, heldMargin: held, band: band, reachesNext: reaches)
    }

    /// §9.5: the border box of a formatting context must not overlap a float's margin box. Its
    /// own margin may lie under the float. With a width of its own it goes down until it fits.
    private static func beside(_ item: FloatItem, at start: Double, in band: FloatBand) -> (Double, Double, Double) {
        var y = start
        if let width = item.width {
            while band.room(y, 0).right - band.room(y, 0).left + FloatBand.slack < width, let next = band.nextLine(y, 0) { y = next }
            let x = max(item.margins.left, band.room(y, 0).left)
            return (x + item.pushed(min(band.room(y, 0).right, band.width - item.margins.right) - x - width), y, width)
        }
        // Without a float at that side the margin counts alone, and may reach out of the block.
        let room = band.room(y, 0)
        let x = room.left > 0 ? max(item.margins.left, room.left) : item.margins.left
        let end = room.right < band.width ? min(room.right, band.width - item.margins.right) : band.width - item.margins.right
        return (x, y, max(0, end - x))
    }

    /// Two margins that touch (CSS 2.1 §8.3.1): the largest above zero and the smallest below zero.
    static func joined(_ a: Double, _ b: Double) -> Double { max(a, b, 0) + min(a, b, 0) }

    /// The host is as high as its own floats (CSS 2.1 §10.6.7); those handed in are the parent's.
    private static func floatBottom(_ band: FloatBand, _ start: FloatBand) -> Double {
        band.rects.dropFirst(start.rects.count).map(\.y1).max() ?? 0
    }

    private static func units(_ size: Size) -> Size {
        Size(width: FloatBand.units(size.width), height: FloatBand.units(size.height))
    }

    private static func units(_ edges: FloatFlowEdges) -> FloatFlowEdges {
        FloatFlowEdges(top: FloatBand.units(edges.top), right: FloatBand.units(edges.right),
                       bottom: FloatBand.units(edges.bottom), left: FloatBand.units(edges.left))
    }
}

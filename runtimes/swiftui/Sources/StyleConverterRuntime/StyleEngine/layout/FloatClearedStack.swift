//
//  FloatClearedStack.swift
//  StyleEngine/layout — wave 58, lane L33.
//
//  Floats that also clear (CSS 2.1 §9.5.1 + §9.5.2), then ONE auto-width
//  formatting context beside them (§9.5): CSS2/floats-clear/floats-bfc-003.
//  Twin: Compose layout/FloatClearedStack.kt, same names, same numbers.
//
//  A cleared float starts below the earlier floats of its side, so such floats
//  stand in a stack of different widths. The context beside it takes the width
//  the stack leaves over the WHOLE height the context has, and that height can
//  depend on the width (its own floats wrap). Everything is proven px, so the
//  answer is found here once and FloatAvoidLayout only applies it.
//
//  FloatClearance.resolve asks for this plan when its own model refuses the
//  scope, as it does for a box that both floats and clears. Nil keeps the frozen rendering.
//

import Foundation

enum FloatClearedStack {

    /// The solved geometry in CSS px: floats in order, then the context.
    struct Solution: Equatable { let x: [Double]; let y: [Double]; let bfcWidthPx: Double }

    /// A plan for the scope `root` opens, or nil. The container may be `root`
    /// or stand below it through only children: no outside float reaches it.
    static func plan(_ root: IRComponent) -> FloatClearance.Plan? {
        var box = root
        var bfcRoot = root.slot?.parent == nil || FloatAvoidPlan.establishesBfc(root.properties)
        while (box.children ?? []).count == 1, let only = box.children?.first {
            guard plainBlock(box) else { return nil }
            bfcRoot = bfcRoot || FloatAvoidPlan.establishesBfc(only.properties)
            box = only
        }
        guard bfcRoot, let shape = shape(box), let bfc = box.children?.last else { return nil }
        // No scope ids: the §8.3.1 margins around the container stay as they are.
        return FloatClearance.Plan(scopeIds: [], adjustments: [:], stacks: [box.id: shape], wrapRow: bfc.id)
    }

    /// The container's shape: px floats with at least one that clears, then the context.
    private static func shape(_ box: IRComponent) -> FloatAvoidPlan.Shape? {
        guard plainBlock(box), let w = FloatAvoidPlan.lengthPx(box, "Width"),
              let kids = box.children, kids.count >= 2, let bfc = kids.last else { return nil }
        let floats = Array(kids.dropLast())
        guard floats.allSatisfy(pxFloat), floats.contains(where: { clearOf($0) != nil }) else { return nil }
        guard FloatAvoidPlan.sideOf(bfc) == nil, clearOf(bfc) == nil, plainBlock(bfc), !FloatAvoidPlan.boxBails(bfc),
              FloatAvoidPlan.establishesBfc(bfc.properties),
              !bfc.properties.contains(where: { $0.type == "Width" }) else { return nil }
        guard let solution = solve(containerWidth: w, floats: floats, bfc: bfc) else { return nil }
        return FloatAvoidPlan.Shape(
            sides: floats.compactMap(FloatAvoidPlan.sideOf),
            floatWidthsPx: floats.compactMap { FloatAvoidPlan.lengthPx($0, "Width") },
            floatHeightsPx: floats.compactMap { FloatAvoidPlan.lengthPx($0, "Height") },
            bfcInlineSizePx: solution.bfcWidthPx, containerWidthPx: w,
            containerIsBfc: FloatAvoidPlan.establishesBfc(box.properties), bfcFillsGap: true, solved: solution)
    }

    private struct Rect { let l, t, r, b: Double; let left: Bool }

    /// §9.5.1 with `clear`, then the first top where the context fits.
    private static func solve(containerWidth w: Double, floats: [IRComponent], bfc: IRComponent) -> Solution? {
        var rects: [Rect] = []
        var floor = 0.0                                                // rule 5: not above an earlier float
        for f in floats {
            guard let side = FloatAvoidPlan.sideOf(f), let fw = FloatAvoidPlan.lengthPx(f, "Width"),
                  let fh = FloatAvoidPlan.lengthPx(f, "Height") else { return nil }
            let clear = clearOf(f)
            let passed = rects.filter { clear == "BOTH" || (clear != nil && (clear == "LEFT") == $0.left) }
            var y = max(floor, passed.map(\.b).max() ?? 0)             // §9.5.2: below the floats it clears
            while true {
                let (l, r) = gap(rects, y, fh, w)
                let next = rects.map(\.b).filter { $0 > y }.min()
                if r - l >= fw || next == nil {
                    let x = side == .left ? l : r - fw
                    rects.append(Rect(l: x, t: y, r: x + fw, b: y + fh, left: side == .left))
                    break
                }
                y = next!                                              // rule 7: too narrow, go down
            }
            floor = y
        }
        for top in Set([0.0] + rects.map(\.b)).sorted() {
            // A narrower context can only get taller and so meet more floats:
            // the width never grows again and the loop ends after k steps.
            var height = 0.0
            for _ in 0...rects.count {
                let (l, r) = gap(rects, top, height, w)
                guard let h = self.height(bfc, width: r - l) else { break }
                if h == height {
                    return Solution(x: rects.map(\.l) + [l], y: rects.map(\.t) + [top], bfcWidthPx: r - l)
                }
                height = h
            }
        }
        return nil
    }

    /// The context's height at a used width, or nil when it does not fit or
    /// is not provable: only its own px left floats, packed in rows, prove one.
    private static func height(_ bfc: IRComponent, width: Double) -> Double? {
        guard width > 0 else { return nil }
        let kids = bfc.children ?? []
        guard !kids.isEmpty, kids.allSatisfy({ pxFloat($0) && FloatAvoidPlan.sideOf($0) == .left && clearOf($0) == nil }),
              !bfc.properties.contains(where: { $0.type == "Height" }) else { return nil }
        let widths = kids.compactMap { FloatAvoidPlan.lengthPx($0, "Width") }
        if (widths.max() ?? 0) > width { return nil }                  // a float would stick out
        return FloatRowPacking.layout(widths: widths, heights: kids.compactMap { FloatAvoidPlan.lengthPx($0, "Height") },
                                      availableWidth: width, strutPx: 0).height
    }

    /// The float-free span over [y, y+h); a zero height is the line y itself.
    private static func gap(_ rects: [Rect], _ y: Double, _ h: Double, _ w: Double) -> (Double, Double) {
        let hit = rects.filter { $0.b > y && ($0.t < y + h || $0.t <= y) }
        return (hit.filter(\.left).map(\.r).max() ?? 0, hit.filter { !$0.left }.map(\.l).min() ?? w)
    }

    /// A childless px float without bands, in normal block display.
    private static func pxFloat(_ c: IRComponent) -> Bool {
        FloatAvoidPlan.sideOf(c) != nil && plainBlock(c) && (c.children ?? []).isEmpty && !FloatAvoidPlan.boxBails(c)
            && FloatAvoidPlan.lengthPx(c, "Width") != nil && FloatAvoidPlan.lengthPx(c, "Height") != nil
    }

    /// Static block box without own text, block-axis bands or an axis remap.
    private static func plainBlock(_ c: IRComponent) -> Bool {
        let p = c.properties
        return FloatAvoidPlan.plainBox(c)
            && [nil, "BLOCK", "FLOW_ROOT"].contains(FloatAvoidPlan.keyword(p, "Display"))
            && [nil, "STATIC"].contains(FloatAvoidPlan.keyword(p, "Position"))
            && !p.contains { $0.type != "Float" && FloatAvoidPlan.containerBails.contains($0.type) }
            && !p.contains { $0.type.hasPrefix("Padding") || $0.type.hasPrefix("Border") }
    }

    /// The used physical `clear` keyword under the LTR pin, or nil.
    private static func clearOf(_ c: IRComponent) -> String? {
        let last = c.properties.last { $0.type == "Clear" }.map { [$0] } ?? []
        switch FloatAvoidPlan.keyword(last, "Clear") {
        case "LEFT", "INLINE_START": return "LEFT"
        case "RIGHT", "INLINE_END": return "RIGHT"
        case "BOTH": return "BOTH"
        default: return nil
        }
    }
}

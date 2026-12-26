//
//  FloatDrop.swift
//  StyleEngine/layout — wave 59 (lane L5, U2): where a left float goes that
//  does not fit beside the floats before it.
//
//  CSS 2.1 §9.5.1, rules 3, 7 and 8: it goes DOWN, only as far as it must, and
//  then to the left as far as the floats still standing there allow. A new line
//  under the whole row is right only when all floats of the row are as high as
//  each other. In css-writing-modes/direction-upright-001 two tall boxes and a
//  low one fill the first line, and the fourth box stands under the low one,
//  beside the tall ones.
//
//  `cleared`: the box under the row. It clears the floats, so its border edge
//  stands at their lower edge and its own top margin goes into the clearance
//  (§9.5.2: the clearance is what is missing, the margin is not added to it).
//
//  Pure; FloatRowPacking.layout asks it when a run wraps between floats of
//  different heights. Compose twin: layout/FloatDrop.kt.
//

import Foundation

enum FloatDrop {

    /// Room for the rounding of measured widths.
    private static let slack = 0.01

    /// The origins of the margin boxes, in the order of the floats, and the
    /// extent of them all.
    static func layout(widths: [Double], heights: [Double], availableWidth: Double,
                       strutPx: Double) -> FloatRowPacking.RunLayout {
        var x: [Double] = []
        var y: [Double] = []
        for i in widths.indices {
            // Rule 5: no higher than the float before it.
            var top = y.last ?? 0
            while true {
                // The floats that reach into this line, and the edge they leave free.
                let beside = (0..<i).filter { y[$0] <= top + slack && y[$0] + heights[$0] > top + slack }
                let left = beside.map { x[$0] + widths[$0] }.max() ?? 0
                // Alone on its line it may be too wide (rule 7).
                if beside.isEmpty || left + widths[i] <= availableWidth + slack {
                    x.append(left)
                    y.append(top)
                    break
                }
                // Else down to where the first of them ends.
                top = beside.map { y[$0] + heights[$0] }.min() ?? top
            }
        }
        let width = widths.indices.map { x[$0] + widths[$0] }.max() ?? 0
        let bottom = heights.indices.map { y[$0] + heights[$0] }.max() ?? 0
        return FloatRowPacking.RunLayout(x: x, y: y, width: width, height: max(bottom, strutPx))
    }

    /// `next` without its top margin when it clears `floats` and one of them is
    /// surely higher than that margin; else `next` itself.
    static func cleared(_ next: IRComponent, below floats: [IRComponent]) -> IRComponent {
        let clear = next.properties.last { $0.type == "Clear" }
            .flatMap { ValueExtractors.extractKeyword($0.data) }?.uppercased()
        guard clear == "LEFT" || clear == "BOTH",
              let at = next.properties.lastIndex(where: { $0.type == "MarginTop" }),
              let margin = px(next, "MarginTop"), margin > 0,
              floats.contains(where: { isHigher($0, than: margin) }) else { return next }
        var properties = next.properties
        properties[at] = IRProperty(type: "MarginTop", data: .object(["px": .double(0)]))
        return next.withProperties(properties)
    }

    /// A declared height or font size (one line of text) above `margin`.
    private static func isHigher(_ float: IRComponent, than margin: Double) -> Bool {
        if let height = px(float, "Height") { return height > margin }
        guard let text = float.text, !text.allSatisfy(\.isWhitespace) else { return false }
        return (px(float, "FontSize") ?? 0) > margin
    }

    private static func px(_ c: IRComponent, _ type: String) -> Double? {
        c.properties.last { $0.type == type }?.data["px"]?.doubleValue
    }
}

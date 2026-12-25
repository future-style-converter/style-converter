//
//  ClipRoundCorners.swift
//  StyleEngine/effects/clip — independent corner radii of inset() / rect() /
//  xywh(), the wire's `roundCorners` (wave 56, L9 U4):
//  `{"h":[TL,TR,BR,BL], "v":[…]?}`, each an IRLength, written by the converter
//  for `round 50% 50% 0 0` and `round 10px / 5px`. The one-value `round` keeps
//  its older field and path. Twin of Android's ClipCornerRadii.kt.
//

import SwiftUI

enum ClipRoundCorners {

    /// Reads the wire object, or nil when it is absent or malformed. An axis in
    /// a unit with no points here (em, vw) reads as 0, like `round` does.
    static func fromWire(_ node: IRValue?) -> BorderRadiusConfig? {
        guard let o = node?.objectValue, let h = axes(o["h"]) else { return nil }
        // No `v`: the vertical radii repeat the horizontal values.
        let v = axes(o["v"]) ?? h
        let c = (0..<4).map {
            BorderRadiusCorner(x: h[$0].points, y: v[$0].points,
                               xPercent: h[$0].percent, yPercent: v[$0].percent)
        }
        return BorderRadiusConfig(topLeft: c[0], topRight: c[1], bottomRight: c[2], bottomLeft: c[3])
    }

    /// Four IRLengths as points plus an optional 0…100 percent.
    private static func axes(_ node: IRValue?) -> [(points: CGFloat, percent: CGFloat?)]? {
        guard case .array(let items)? = node, items.count == 4 else { return nil }
        return items.map { item in
            // Negative radii are invalid CSS; clamp instead of drawing them.
            let points = CGFloat(max(0, item.objectValue?["px"]?.doubleValue ?? 0))
            let original = item.objectValue?["original"]?.objectValue
            let percent = original?["u"]?.stringValue == "PERCENT" ? original?["v"]?.doubleValue : nil
            return (points, percent.map { CGFloat(max(0, $0)) })
        }
    }

    /// `rect` with these corners. Percentages take the REFERENCE box's sides
    /// (Blink's BasicShapeInset; WPT clip-path-inset-round-percent); the
    /// css-backgrounds-3 §5.5 overlap rule then runs on `rect` itself.
    static func path(_ rect: CGRect, _ corners: BorderRadiusConfig, reference: CGSize) -> Path {
        let r = ClipReferenceBox.usedRadii(corners, in: rect, percentBasis: reference)
        return ClipReferenceBox.roundedPath(ClipReferenceFrame(
            rect: rect, topLeft: r[0], topRight: r[1], bottomRight: r[2], bottomLeft: r[3]))
    }
}

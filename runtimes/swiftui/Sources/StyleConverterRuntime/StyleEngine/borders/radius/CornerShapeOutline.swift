//
//  CornerShapeOutline.swift
//  StyleEngine/borders/radius — wave 58.
//
//  The outline of a border box whose corners have css-borders-4 shapes: one
//  closed polygon, for the box itself, for an edge inside it (a border's inner
//  edge) or around it (a shadow's spread). BorderRadiusShape hands over to it
//  for a shaped box, so every painter that uses that Shape follows.
//  Twin: CornerShapeOutline.kt.
//

import SwiftUI

enum CornerShapeOutline {

    /// The path of the edge `inset` inside `box` (outside when negative).
    static func path(_ radius: BorderRadiusConfig, box: CGRect, inset: CGFloat) -> Path {
        let corners = [radius.topLeft, radius.topRight, radius.bottomRight, radius.bottomLeft]
        let resolved = corners.map { $0.resolved(in: box.size) }
        let radii = resolved.map { CGSize(width: max(0, $0.x), height: max(0, $0.y)) }
        let line = points(box.size, radii: radii, shapes: radius.shapes.clockwise, inset: inset)
        var path = Path()
        if line.isEmpty { return path }
        path.addLines(line.map { CGPoint(x: box.minX + $0.x, y: box.minY + $0.y) })
        path.closeSubpath()
        return path
    }

    /// Clockwise points from the left edge's top end, relative to the border
    /// box. `radii` and `shapes` run top left, top right, bottom right, bottom
    /// left.
    static func points(_ size: CGSize, radii: [CGSize], shapes: [Double], inset: CGFloat) -> [CGPoint] {
        let w = size.width, h = size.height
        // An edge moved past the middle of the box encloses nothing.
        if w - 2 * inset <= 0 || h - 2 * inset <= 0 { return [] }
        let adjacent = adjacentScale(size, radii)
        let f = min(adjacent, CornerShapeOverlap.oppositeScale(size, radii, shapes))
        let r = radii.map { CGSize(width: $0.width * f, height: $0.height * f) }
        let right = CGPoint(x: 1, y: 0), down = CGPoint(x: 0, y: 1)
        let left = CGPoint(x: -1, y: 0), up = CGPoint(x: 0, y: -1)
        // Per corner: the box corner, and the way to the curve's start and end.
        let frames = [
            Frame(at: .zero, toStart: down, toEnd: right),
            Frame(at: CGPoint(x: w, y: 0), toStart: left, toEnd: down),
            Frame(at: CGPoint(x: w, y: h), toStart: up, toEnd: left),
            Frame(at: CGPoint(x: 0, y: h), toStart: right, toEnd: up),
        ]
        var corners = (0..<4).map { i in
            corner(frames[i], radius: r[i], k: shapes[i], size: size, inset: inset)
        }
        // The straight edge after each corner; two concave cuts that meet on
        // it end in a point.
        let edges = [right, down, left, up]
        for i in 0..<4 {
            let next = (i + 1) % 4
            let joined = CornerShapeOverlap.join(corners[i], corners[next], along: edges[i])
            corners[i] = joined.0
            corners[next] = joined.1
        }
        return corners.flatMap { $0 }
    }

    private struct Frame {
        let at: CGPoint
        let toStart: CGPoint
        let toEnd: CGPoint
    }

    private static func corner(_ f: Frame, radius: CGSize, k: Double,
                               size: CGSize, inset: CGFloat) -> [CGPoint] {
        let insetX = usedInset(radius.width, inset, radius, size)
        let insetY = usedInset(radius.height, inset, radius, size)
        // The start edge lies across `toEnd`, so it moves along that axis.
        let startsVertical = f.toStart.y != 0
        let curve = CornerShapeCurve(startRadius: startsVertical ? radius.height : radius.width,
                                     endRadius: startsVertical ? radius.width : radius.height,
                                     startInset: startsVertical ? insetX : insetY,
                                     endInset: startsVertical ? insetY : insetX, k: k)
        // The curve is laid out from the TARGET edge's own corner.
        let s = inset - curve.endInset, e = inset - curve.startInset
        return curve.points().map { p -> CGPoint in
            let alongStart = p.x + s, alongEnd = p.y + e
            let x = f.at.x + f.toStart.x * alongStart + f.toEnd.x * alongEnd
            let y = f.at.y + f.toStart.y * alongStart + f.toEnd.y * alongEnd
            return CGPoint(x: x, y: y)
        }
    }

    /// css-borders-4 "outset-adjusted border radius": a small corner grows by
    /// less than the spread.
    private static func usedInset(_ radius: CGFloat, _ inset: CGFloat,
                                  _ both: CGSize, _ size: CGSize) -> CGFloat {
        let outset = -inset
        // A box without a width or height has no share to take: 0 / 0 would
        // make the whole outline NaN.
        let hasArea = size.width > 0 && size.height > 0
        let coverage = hasArea ? 2 * min(both.width / size.width, both.height / size.height) : 0
        if outset <= 0 || radius > outset || coverage > 1 { return inset }
        let ratio = 1 - radius / outset
        let small = ratio * ratio * ratio * (1 - coverage * coverage * coverage)
        return -outset * (1 - small)
    }

    /// css-backgrounds-3 §4.5: adjacent radii that do not fit shrink all
    /// corners by one factor.
    private static func adjacentScale(_ size: CGSize, _ r: [CGSize]) -> CGFloat {
        func ratio(_ side: CGFloat, _ sum: CGFloat) -> CGFloat { sum > side ? side / sum : 1 }
        let top = ratio(size.width, r[0].width + r[1].width)
        let bottom = ratio(size.width, r[3].width + r[2].width)
        let left = ratio(size.height, r[0].height + r[3].height)
        let right = ratio(size.height, r[1].height + r[2].height)
        return min(min(top, bottom), min(left, right))
    }
}

/// What lies between two edges of a shaped box, by their distance inside the
/// border box: a uniform border runs from 0 to its width. Fill it with the
/// even-odd rule. Twin: CornerShapedBox.band (CornerShapeOutline.kt).
struct CornerShapeBand: Shape {
    let radius: BorderRadiusConfig
    let from: CGFloat
    let to: CGFloat

    /// The corners are physical: left stays left in right-to-left text.
    @available(iOS 17.0, macCatalyst 17.0, *)
    var layoutDirectionBehavior: LayoutDirectionBehavior { radius.layoutDirectionBehavior }

    func path(in rect: CGRect) -> Path {
        var band = CornerShapeOutline.path(radius, box: rect, inset: from)
        band.addPath(CornerShapeOutline.path(radius, box: rect, inset: to))
        return band
    }
}

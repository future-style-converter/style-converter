//
//  RoundedBorderRing.swift
//  StyleEngine/borders/radius — wave 58 (lane L26): the band between the two
//  edges of a rounded border.
//
//  css-backgrounds-3 §5.2: the outer edge follows the border radius, the inner
//  one the radius minus the border width. A stroke along the middle line gives
//  the same band only while that line's radius fits the middle box. With ONE
//  corner of 100% on a 100-px box and a 25-px border the middle line needs a
//  radius of 87.5 in a box of 75; it was shrunk to 75 and the disc of
//  css-backgrounds/background-clip-content-box-with-border-radius-002 came out
//  7% too large.
//

import SwiftUI

/// Fill it with the even-odd rule.
struct RoundedBorderRing: Shape {
    let radius: BorderRadiusConfig
    /// The border width, equal on all sides.
    let width: CGFloat

    /// The corners are physical: left stays left in right-to-left text.
    @available(iOS 17.0, macCatalyst 17.0, *)
    var layoutDirectionBehavior: LayoutDirectionBehavior { radius.layoutDirectionBehavior }

    func path(in rect: CGRect) -> Path {
        var ring = BorderRadiusShape(radius: radius).path(in: rect)
        // The two bands meet: the border is the whole box.
        guard rect.width > 2 * width, rect.height > 2 * width else { return ring }
        ring.addPath(BorderRadiusShape(radius: radius, inset: width).path(in: rect))
        return ring
    }
}

/// An inner edge whose corner curve is larger than the inner box. Only a square
/// neighbour leaves a corner that much room. Chrome keeps the curve's centre and
/// radius and lets the box sides cut it (measured on Chrome 155: border 20 and
/// background-clip on a box with one 100% corner).
enum InnerCornerCut {

    /// Does any corner reach past the opposite side?
    static func isNeeded(_ rect: CGRect, tl: BorderRadiusCorner, tr: BorderRadiusCorner,
                         br: BorderRadiusCorner, bl: BorderRadiusCorner) -> Bool {
        // Rounding noise of the used radii must not leave the plain path.
        let w = rect.width + 0.01, h = rect.height + 0.01
        return [tl, tr, br, bl].contains { $0.x > 0 && $0.y > 0 && ($0.x > w || $0.y > h) }
    }

    /// The box cut by every corner's curve. A quarter ellipse is the common part
    /// of the half planes below its tangents, so the box is cut by one tangent
    /// per degree; at a radius of 100 px that is within 0.004 px of the curve.
    static func path(_ rect: CGRect, tl: BorderRadiusCorner, tr: BorderRadiusCorner,
                     br: BorderRadiusCorner, bl: BorderRadiusCorner) -> Path {
        var points = [CGPoint(x: rect.minX, y: rect.minY), CGPoint(x: rect.maxX, y: rect.minY),
                      CGPoint(x: rect.maxX, y: rect.maxY), CGPoint(x: rect.minX, y: rect.maxY)]
        // Each corner with its outward direction.
        let corners: [(r: BorderRadiusCorner, dx: CGFloat, dy: CGFloat)] = [
            (tl, -1, -1), (tr, 1, -1), (br, 1, 1), (bl, -1, 1),
        ]
        for corner in corners where corner.r.x > 0 && corner.r.y > 0 {
            let centerX = corner.dx < 0 ? rect.minX + corner.r.x : rect.maxX - corner.r.x
            let centerY = corner.dy < 0 ? rect.minY + corner.r.y : rect.maxY - corner.r.y
            for degree in 1..<90 {
                let angle = CGFloat(degree) * .pi / 180
                // The tangent at this angle: nx·x + ny·y = 1 around the centre.
                let nx = corner.dx * cos(angle) / corner.r.x
                let ny = corner.dy * sin(angle) / corner.r.y
                points = cut(points) { nx * ($0.x - centerX) + ny * ($0.y - centerY) - 1 }
            }
        }
        var path = Path()
        path.addLines(points)
        path.closeSubpath()
        return path
    }

    /// One half-plane cut of a convex polygon: keeps the points where `side` is
    /// not positive, and adds the crossing on every edge that changes side.
    private static func cut(_ points: [CGPoint], _ side: (CGPoint) -> CGFloat) -> [CGPoint] {
        var kept: [CGPoint] = []
        for (i, a) in points.enumerated() {
            let b = points[(i + 1) % points.count]
            let sa = side(a), sb = side(b)
            if sa <= 0 { kept.append(a) }
            if (sa < 0 && sb > 0) || (sa > 0 && sb < 0) {
                let t = sa / (sa - sb)
                kept.append(CGPoint(x: a.x + t * (b.x - a.x), y: a.y + t * (b.y - a.y)))
            }
        }
        return kept
    }
}

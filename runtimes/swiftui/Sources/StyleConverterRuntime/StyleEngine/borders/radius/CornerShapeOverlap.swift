//
//  CornerShapeOverlap.swift
//  StyleEngine/borders/radius — wave 58.
//
//  What two CONCAVE corners do to each other: they can meet, which rounded
//  ones never do. Twin: CornerShapeOverlap.kt.
//

import CoreGraphics

enum CornerShapeOverlap {

    /// css-borders-4 "Constraining opposite radii": the largest factor (at
    /// most 1) at which the cuts of two diagonally opposite corners do not
    /// overlap.
    static func oppositeScale(_ size: CGSize, _ r: [CGSize], _ shapes: [Double]) -> CGFloat {
        min(pairScale(size, r[0], shapes[0], r[2], shapes[2]),
            pairScale(size, r[1], shapes[1], r[3], shapes[3]))
    }

    private static func pairScale(_ size: CGSize, _ a: CGSize, _ ka: Double,
                                  _ b: CGSize, _ kb: Double) -> CGFloat {
        // Radii that fit side by side only collide when one cut is concave.
        if ka >= 0 && kb >= 0 { return 1 }
        // A corner without a radius cuts nothing, and its hull has no edge to
        // take a normal from.
        if a.width <= 0 || a.height <= 0 || b.width <= 0 || b.height <= 0 { return 1 }
        let first = hull(a, ka), second = hull(b, kb)
        // The hulls stay apart as long as ONE direction separates them: the
        // best of all edge normals.
        var best: CGFloat = 0
        for n in normals(first) + normals(second) {
            let reach = extent(first, n) + extent(second, n)
            if reach > 1e-4 { best = max(best, (size.width * n.x + size.height * n.y) / reach) }
        }
        return min(1, best)
    }

    private static func extent(_ hull: [CGPoint], _ n: CGPoint) -> CGFloat {
        hull.map { $0.x * n.x + $0.y * n.y }.max() ?? 0
    }

    /// "Normalized inner corner hull": the cut, from its own box corner
    /// towards the middle.
    private static func hull(_ r: CGSize, _ k: Double) -> [CGPoint] {
        let x = CGPoint(x: r.width, y: 0), y = CGPoint(x: 0, y: r.height)
        if k >= 0 { return [.zero, x, y] }
        // The tangent in the middle of the curve cuts the two inner sides here.
        let left = 1 - min(1, CGFloat(2 * CornerShapeCurve.halfCorner(k)))
        let nearX = CGPoint(x: r.width, y: r.height * left)
        let nearY = CGPoint(x: r.width * left, y: r.height)
        return [.zero, x, nearX, nearY, y]
    }

    /// Outward edge normals that point into the box (both parts >= 0): only
    /// those can separate.
    private static func normals(_ hull: [CGPoint]) -> [CGPoint] {
        hull.indices.compactMap { i -> CGPoint? in
            let next = hull[(i + 1) % hull.count]
            let n = CGPoint(x: next.y - hull[i].y, y: hull[i].x - next.x)
            return n.x >= 0 && n.y >= 0 && (n.x > 0 || n.y > 0) ? n : nil
        }
    }

    /// Two neighbouring curves along one edge. When the second starts before
    /// the first has ended (two scoops at 50% with a border), both stop where
    /// they cross.
    static func join(_ first: [CGPoint], _ second: [CGPoint],
                     along edge: CGPoint) -> ([CGPoint], [CGPoint]) {
        guard let end = first.last, let start = second.first else { return (first, second) }
        let gap = (start.x - end.x) * edge.x + (start.y - end.y) * edge.y
        if gap >= 0 { return (first, second) }
        for i in stride(from: first.count - 1, to: 0, by: -1) {
            for j in 1..<max(1, second.count) {
                if let p = crossing(first[i - 1], first[i], second[j - 1], second[j]) {
                    return (Array(first[..<i]) + [p], [p] + Array(second[j...]))
                }
            }
        }
        return (first, second)
    }

    /// Where two segments cross, or nil.
    private static func crossing(_ a: CGPoint, _ b: CGPoint, _ c: CGPoint, _ d: CGPoint) -> CGPoint? {
        let rx = b.x - a.x, ry = b.y - a.y
        let sx = d.x - c.x, sy = d.y - c.y
        let den = rx * sy - ry * sx
        if abs(den) < 1e-9 { return nil }
        let qx = c.x - a.x, qy = c.y - a.y
        let t = (qx * sy - qy * sx) / den
        let u = (qx * ry - qy * rx) / den
        guard t >= 0, t <= 1, u >= 0, u <= 1 else { return nil }
        return CGPoint(x: a.x + rx * t, y: a.y + ry * t)
    }
}

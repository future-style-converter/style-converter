//
//  CornerShapeCurve.swift
//  StyleEngine/borders/radius — wave 58.
//
//  One corner of a shaped box: its radii, its superellipse parameter, and how
//  far the drawn edge lies inside the border box at its two sides (negative:
//  outside, a shadow's spread). Twin: CornerShapeGeometry.kt.
//
//  Coordinates are the corner's own: `x` runs from the box corner towards the
//  point where the curve STARTS on a clockwise walk, `y` towards the point
//  where it ENDS. The start edge is therefore `y = startInset` and the end
//  edge `x = endInset`.
//

import CoreGraphics
import Foundation

struct CornerShapeCurve {
    let startRadius: CGFloat
    let endRadius: CGFloat
    let startInset: CGFloat
    let endInset: CGFloat
    let k: Double

    private static let segments = 48
    private static let eps: CGFloat = 1e-4
    /// Under a hundredth of a point there is no corner to bend.
    private static let minRadius: CGFloat = 0.01

    /// css-borders-4 "normalized superellipse half corner": where the curve
    /// crosses its diagonal.
    static func halfCorner(_ k: Double) -> Double {
        if k.isInfinite { return k > 0 ? 1 : 0 }
        let convex = pow(0.5, 1 / pow(2, abs(k)))
        return k < 0 ? 1 - convex : convex
    }

    /// The clockwise curve of css-borders-4 "border-aligned corner clip-out
    /// path", kept to the part inside the two edges. A single point, the
    /// corner of the drawn edge, when nothing is cut.
    func points() -> [CGPoint] {
        let edge = CGPoint(x: endInset, y: startInset)
        let a = startRadius, b = endRadius
        if k == .infinity || a < Self.minRadius || b < Self.minRadius { return [edge] }
        guard let (startControl, endControl) = controls(a, b) else { return [edge] }
        // The two ends move along their normals by the inset of their own side.
        let startNormal = Self.unit((1 - startControl) * b, startControl * a)
        let endNormal = Self.unit(endControl * b, (1 - endControl) * a)
        var start = CGPoint(x: a + startNormal.x * startInset, y: startNormal.y * startInset)
        var end = CGPoint(x: endNormal.x * endInset, y: b + endNormal.y * endInset)
        let startTangent = CGPoint(x: -startNormal.y, y: startNormal.x)
        let endTangent = CGPoint(x: -endNormal.y, y: endNormal.x)
        // Outside the border box each end runs on along its tangent to the edge.
        var miterStart = start, miterEnd = end
        if startInset < 0 {
            miterStart = Self.meet(start, startTangent, edge, CGPoint(x: 1, y: 0)) ?? start
        }
        if endInset < 0 {
            miterEnd = Self.meet(end, endTangent, edge, CGPoint(x: 0, y: 1)) ?? end
        }
        if k >= 0 { start = miterStart; end = miterEnd }

        var line = [miterStart]
        if let fold = fold(miterStart, start, startTangent, miterEnd, end, endTangent) {
            line.append(fold)
        } else {
            line += curve(start, startTangent, end, endTangent)
        }
        line.append(miterEnd)
        let inside = insideEdges(line)
        return inside.isEmpty ? [edge] : inside
    }

    /// Where the quadratic that stands for the curve has its control point,
    /// seen from each end (0 scoop … 1 round); nil when no cut is left.
    private func controls(_ a: CGFloat, _ b: CGFloat) -> (CGFloat, CGFloat)? {
        let raw = Self.halfCorner(k) / (2.0.squareRoot() - 1) - 0.5.squareRoot()
        let control = CGFloat(min(1, max(0, raw)))
        // Unequal insets turn the curve: a bevel between two different borders
        // is not parallel.
        let diff = min(a, max(-b, endInset - startInset))
        if k <= 0 && (diff == -b || diff == a) { return nil }
        if diff == 0 { return (control, control) }
        let root = (a * a + b * b - diff * diff).squareRoot()
        let nx = a * diff + b * root
        let ny = a * root - b * diff
        let bevel = b * ny / (b * ny + a * nx)
        let startControl = k < 0 ? bevel * 2 * control : 1 - (1 - bevel) * 2 * (1 - control)
        return (startControl, 2 * control - startControl)
    }

    /// A concave curve pushed out past its own radius folds; the two tangents
    /// then meet instead.
    private func fold(_ ms: CGPoint, _ s: CGPoint, _ st: CGPoint,
                      _ me: CGPoint, _ e: CGPoint, _ et: CGPoint) -> CGPoint? {
        guard k < 0, startInset < 0, endInset < 0 else { return nil }
        if -endInset >= endRadius, let p = Self.meet(ms, st, me, et), Self.between(ms, s, p) { return p }
        if -startInset >= startRadius, let p = Self.meet(me, et, ms, st), Self.between(me, e, p) { return p }
        return nil
    }

    private func curve(_ start: CGPoint, _ startTangent: CGPoint,
                       _ end: CGPoint, _ endTangent: CGPoint) -> [CGPoint] {
        let inner = CGPoint(x: start.x, y: end.y)
        if k == -.infinity { return [inner] }
        // Between bevel and scoop the curve is the quadratic itself, else the
        // superellipse.
        let soft = k > -1 && k < 0
        let c: CGPoint
        if soft {
            c = Self.meet(start, startTangent, end, endTangent) ?? start
        } else {
            c = k < 0 ? CGPoint(x: end.x, y: start.y) : inner
        }
        let power = 1 / pow(2, abs(k))
        return (0...Self.segments).map { i -> CGPoint in
            // sin² spreads the samples evenly over both ends, where the curve
            // bends most.
            let turn = sin(Double(i) * .pi / 2 / Double(Self.segments))
            let t = i == Self.segments ? 1.0 : turn * turn
            let toEnd = CGFloat(soft ? 1 - (1 - t).squareRoot() : pow(t, power))
            let toStart = CGFloat(soft ? 1 - t.squareRoot() : pow(1 - t, power))
            let x = c.x + (end.x - c.x) * toEnd + (start.x - c.x) * toStart
            let y = c.y + (end.y - c.y) * toEnd + (start.y - c.y) * toStart
            return CGPoint(x: x, y: y)
        }
    }

    /// The part of a line with `x >= endInset` and `y >= startInset`, cut
    /// exactly at both edges.
    private func insideEdges(_ line: [CGPoint]) -> [CGPoint] {
        func inside(_ p: CGPoint) -> Bool {
            p.x >= endInset - Self.eps && p.y >= startInset - Self.eps
        }
        var out: [CGPoint] = []
        for (i, p) in line.enumerated() {
            let q = i == 0 ? p : line[i - 1]
            if inside(p) != inside(q) {
                // The crossing is the last edge met going in, the first going out.
                let cuts = [Self.cut(q.x, p.x, endInset), Self.cut(q.y, p.y, startInset)].compactMap { $0 }
                if let t = inside(p) ? cuts.max() : cuts.min() {
                    out.append(CGPoint(x: q.x + (p.x - q.x) * t, y: q.y + (p.y - q.y) * t))
                }
            }
            if inside(p) { out.append(p) }
        }
        return out
    }

    private static func cut(_ from: CGFloat, _ to: CGFloat, _ at: CGFloat) -> CGFloat? {
        (from < at) != (to < at) ? (at - from) / (to - from) : nil
    }

    private static func unit(_ x: CGFloat, _ y: CGFloat) -> CGPoint {
        let length = hypot(x, y)
        return CGPoint(x: x / length, y: y / length)
    }

    private static func between(_ a: CGPoint, _ b: CGPoint, _ p: CGPoint) -> Bool {
        let x = p.x >= min(a.x, b.x) - eps && p.x <= max(a.x, b.x) + eps
        let y = p.y >= min(a.y, b.y) - eps && p.y <= max(a.y, b.y) + eps
        return x && y
    }

    /// Where two lines (point + direction) meet; nil when parallel.
    private static func meet(_ a: CGPoint, _ u: CGPoint, _ b: CGPoint, _ v: CGPoint) -> CGPoint? {
        let den = u.x * v.y - u.y * v.x
        if abs(den) < 1e-6 { return nil }
        let t = ((b.x - a.x) * v.y - (b.y - a.y) * v.x) / den
        return CGPoint(x: a.x + u.x * t, y: a.y + u.y * t)
    }
}

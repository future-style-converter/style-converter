//
//  BackdropMapping.swift
//  StyleEngine/effects/backdrop — wave 59 (lane L4).
//
//  Where a box with a backdrop filter really stands on the page.
//
//  The filtered backdrop is a picture of the PAGE: Chrome inverts or blurs
//  what is behind a turned box and turns nothing (filter-effects/backdrop-
//  filter-transform). So the page is read under the upright bounds of the
//  turned box, filtered, and drawn back through the INVERSE of the box's own
//  mapping, which the transform above then cancels.
//
//  LIMIT, named (the Compose twin has it too, BackdropSlot.mapping): a
//  `perspective` of the parent (ParentPerspective) is drawn by an effect the
//  layout does not see, so it is not in the mapping and turns the backdrop.
//
//  THIS FILE IS A TWIN of effects/backdrop/BackdropMapping.kt (Compose).
//

import CoreGraphics
import SwiftUI

/// A plane projection, row-major 3x3, acting on (x, y, 1). Pure numbers.
struct BackdropMapping {
    let m: [Double]

    /// The image of one point, or nil when it lies on or behind the camera.
    func map(_ p: CGPoint) -> CGPoint? {
        let x = Double(p.x), y = Double(p.y)
        let w = m[6] * x + m[7] * y + m[8]
        guard w > 1e-6 else { return nil }
        let px = m[0] * x + m[1] * y + m[2]
        let py = m[3] * x + m[4] * y + m[5]
        return CGPoint(x: px / w, y: py / w)
    }

    /// `self` after `first`: the matrix product self * first.
    func after(_ first: BackdropMapping) -> BackdropMapping {
        var out = [Double](repeating: 0, count: 9)
        for r in 0..<3 {
            for c in 0..<3 {
                for k in 0..<3 { out[r * 3 + c] += m[r * 3 + k] * first.m[k * 3 + c] }
            }
        }
        return BackdropMapping(m: out)
    }

    /// Nil for a box seen edge-on: it shows no backdrop at all.
    func inverse() -> BackdropMapping? {
        let (a, b, c) = (m[0], m[1], m[2])
        let (d, e, f) = (m[3], m[4], m[5])
        let (g, h, i) = (m[6], m[7], m[8])
        let det1 = a * (e * i - f * h)
        let det2 = b * (d * i - f * g)
        let det3 = c * (d * h - e * g)
        let det = det1 - det2 + det3
        guard abs(det) >= 1e-9 else { return nil }
        var out = [Double](repeating: 0, count: 9)
        out[0] = (e * i - f * h) / det
        out[1] = (c * h - b * i) / det
        out[2] = (b * f - c * e) / det
        out[3] = (f * g - d * i) / det
        out[4] = (a * i - c * g) / det
        out[5] = (c * d - a * f) / det
        out[6] = (d * h - e * g) / det
        out[7] = (b * g - a * h) / det
        out[8] = (a * e - b * d) / det
        return BackdropMapping(m: out)
    }

    /// True when a box of `size` is only MOVED: its page pixels are then copied
    /// one to one, without a second drawing through a matrix.
    func onlyMoves(_ size: CGSize) -> Bool {
        guard let o = map(.zero),
              let r = map(CGPoint(x: size.width, y: 0)),
              let b = map(CGPoint(x: 0, y: size.height)),
              let e = map(CGPoint(x: size.width, y: size.height)) else { return false }
        func near(_ p: CGPoint, _ x: CGFloat, _ y: CGFloat) -> Bool {
            abs(p.x - o.x - x) < Self.moveTolerance && abs(p.y - o.y - y) < Self.moveTolerance
        }
        return near(r, size.width, 0) && near(b, 0, size.height) && near(e, size.width, size.height)
    }

    /// Upright bounds of the mapped box, or nil behind the camera.
    func bounds(_ size: CGSize) -> CGRect? {
        guard let p = corners(size) else { return nil }
        let xs = p.map(\.x), ys = p.map(\.y)
        guard let l = xs.min(), let r = xs.max(), let t = ys.min(), let b = ys.max() else { return nil }
        return CGRect(x: l, y: t, width: r - l, height: b - t)
    }

    /// How much larger a length of the box is on the page (root of the area factor).
    func lengthScale(_ size: CGSize) -> CGFloat {
        guard size.width > 0, size.height > 0, let p = corners(size) else { return 1 }
        var twice: CGFloat = 0
        for k in 0..<4 {
            let a = p[k], b = p[(k + 1) % 4]
            twice += a.x * b.y - b.x * a.y
        }
        let area = abs(twice) / 2
        return min(100, (area / (size.width * size.height)).squareRoot())
    }

    /// The corners in drawing order, or nil when one lies behind the camera.
    private func corners(_ size: CGSize) -> [CGPoint]? {
        guard let a = map(.zero),
              let b = map(CGPoint(x: size.width, y: 0)),
              let c = map(CGPoint(x: size.width, y: size.height)),
              let d = map(CGPoint(x: 0, y: size.height)) else { return nil }
        return [a, b, c, d]
    }

    /// The same numbers for `.projectionEffect`, which multiplies row vectors.
    var projection: ProjectionTransform {
        var t = ProjectionTransform()
        t.m11 = CGFloat(m[0]); t.m21 = CGFloat(m[1]); t.m31 = CGFloat(m[2])
        t.m12 = CGFloat(m[3]); t.m22 = CGFloat(m[4]); t.m32 = CGFloat(m[5])
        t.m13 = CGFloat(m[6]); t.m23 = CGFloat(m[7]); t.m33 = CGFloat(m[8])
        return t
    }

    /// Layout works in floats: a hundredth of a point is rounding, not a turn.
    private static let moveTolerance: CGFloat = 0.01

    /// The projection that sends the corners of a box of `size` to the four
    /// points. Nil for a box without area or a collapsed corner set.
    static func fromCorners(_ size: CGSize, topLeft p0: CGPoint, topRight p1: CGPoint,
                            bottomLeft p2: CGPoint, bottomRight p3: CGPoint) -> BackdropMapping? {
        let all = [p0, p1, p2, p3]
        guard size.width > 0, size.height > 0,
              all.allSatisfy({ $0.x.isFinite && $0.y.isFinite }) else { return nil }
        let dx1 = Double(p1.x - p3.x), dy1 = Double(p1.y - p3.y)
        let dx2 = Double(p2.x - p3.x), dy2 = Double(p2.y - p3.y)
        let sx = Double(p0.x - p1.x) + Double(p3.x - p2.x)
        let sy = Double(p0.y - p1.y) + Double(p3.y - p2.y)
        let den = dx1 * dy2 - dx2 * dy1
        guard abs(den) >= 1e-9 else { return nil }
        let g = (sx * dy2 - dx2 * sy) / den
        let h = (dx1 * sy - sx * dy1) / den
        let w = Double(size.width), hh = Double(size.height)
        var out = [Double](repeating: 0, count: 9)
        out[0] = (Double(p1.x - p0.x) + g * Double(p1.x)) / w
        out[1] = (Double(p2.x - p0.x) + h * Double(p2.x)) / hh
        out[2] = Double(p0.x)
        out[3] = (Double(p1.y - p0.y) + g * Double(p1.y)) / w
        out[4] = (Double(p2.y - p0.y) + h * Double(p2.y)) / hh
        out[5] = Double(p0.y)
        out[6] = g / w
        out[7] = h / hh
        out[8] = 1
        return BackdropMapping(m: out)
    }
}

/// Reads where the corners of the box it fills stand in a named space, turns
/// and projections of every ancestor included, and hands the mapping on (nil
/// for a box without area).
///
/// Four readers without a size, one inside the other: `frame(in:)` of a box
/// that is turned gives only its upright bounds, but of a POINT it gives the point.
struct BackdropCornerReader<Inner: View>: View {
    let space: String
    @ViewBuilder let content: (BackdropMapping?, CGSize) -> Inner

    var body: some View {
        GeometryReader { box in
            let s = box.size
            corner(.zero) { p0 in
                corner(CGPoint(x: s.width, y: 0)) { p1 in
                    corner(CGPoint(x: 0, y: s.height)) { p2 in
                        corner(CGPoint(x: s.width, y: s.height)) { p3 in
                            content(BackdropMapping.fromCorners(s, topLeft: p0, topRight: p1,
                                                                bottomLeft: p2, bottomRight: p3), s)
                                .frame(width: s.width, height: s.height, alignment: .topLeading)
                        }
                    }
                }
            }
        }
    }

    /// A reader standing on `at`; what it holds is drawn from the box's corner again.
    private func corner<V: View>(_ at: CGPoint,
                                 @ViewBuilder _ inner: @escaping (CGPoint) -> V) -> some View {
        GeometryReader { point in
            inner(point.frame(in: .named(space)).origin)
                .offset(x: -at.x, y: -at.y)
        }
        .frame(width: 0, height: 0)
        .offset(x: at.x, y: at.y)
    }
}

//
//  MixedBorderMitre.swift
//  StyleEngine/borders/sides — wave 60, round 8.
//
//  A dotted side beside a side of another style (css-backgrounds-3 §4.2: the corner is shared by both sides). Each
//  side keeps its half of that corner square, cut on the diagonal: the first dot shows in the corner and the solid
//  neighbour ends in a slope. A corner without a dotted side, or of two dotted ones, is not cut: the sides overlap
//  there, and a cut would leave a hairline.
//
//  Twin: MixedBorderMitre.kt on Compose.
//

import SwiftUI

enum MixedBorderMitre {

    /// The corners cut on the diagonal, clockwise from the one of the top and the left side.
    static func cuts(_ s: AllBordersConfig) -> [Bool] {
        let pairs = [(s.start, s.top), (s.top, s.end), (s.end, s.bottom), (s.bottom, s.start)]
        return pairs.map { a, b in
            guard a.hasBorder, b.hasBorder, a.style != b.style else { return false }
            return a.style == .dotted || b.style == .dotted
        }
    }

    /// The part of the border of a box of `size` that belongs to `side`: its strip, less the halves cut off at `cuts`.
    static func part(_ side: BorderRingPlan.Side, _ w: EdgeInsets, _ size: CGSize, _ cuts: [Bool]) -> [CGPoint] {
        let r = size.width, b = size.height
        let right = r - w.trailing, low = b - w.bottom
        let inner = [CGPoint(x: w.leading, y: w.top), CGPoint(x: right, y: w.top),
                     CGPoint(x: right, y: low), CGPoint(x: w.leading, y: low)]
        func corner(_ i: Int, _ x: CGFloat, _ y: CGFloat) -> CGPoint { cuts[i] ? inner[i] : CGPoint(x: x, y: y) }
        switch side {
        case .top: return [CGPoint(x: 0, y: 0), CGPoint(x: r, y: 0), corner(1, r, w.top), corner(0, 0, w.top)]
        case .right: return [CGPoint(x: r, y: 0), CGPoint(x: r, y: b), corner(2, right, b), corner(1, right, 0)]
        case .bottom: return [CGPoint(x: r, y: b), CGPoint(x: 0, y: b), corner(3, 0, low), corner(2, r, low)]
        case .left: return [CGPoint(x: 0, y: b), CGPoint(x: 0, y: 0), corner(0, w.leading, 0), corner(3, w.leading, b)]
        }
    }

    /// `ctx`, cut to the part of the border that belongs to `side`.
    static func within(_ side: BorderRingPlan.Side, _ cfg: AllBordersConfig, _ size: CGSize,
                       _ cuts: [Bool], _ ctx: GraphicsContext) -> GraphicsContext {
        guard cuts.contains(true) else { return ctx }
        var part = ctx
        var path = Path()
        path.addLines(Self.part(side, AllBordersConfig.bandInsets(cfg), size, cuts))
        path.closeSubpath()
        // Without smoothing: the two halves of a corner would leave a pale line between them.
        part.clip(to: path, style: FillStyle(antialiased: false))
        return part
    }
}

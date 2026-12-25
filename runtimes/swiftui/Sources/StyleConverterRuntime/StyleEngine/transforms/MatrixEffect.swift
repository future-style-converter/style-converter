//
//  MatrixEffect.swift
//  StyleEngine/transforms — wave 56 (lane L10, U1).
//
//  CSS `matrix()` / `matrix3d()` about `transform-origin`, perspective row
//  included.
//
//  THE DEFECT. `.matrix` was the last transform function still drawn with a
//  bare `.projectionEffect`, which maps about the view's TOP-LEADING corner;
//  css-transforms-1 §4 composes every function as T(origin) · M · T(−origin)
//  with an initial origin of 50% 50%. On top of that `matrix3d()` was cut
//  down to its six affine entries, dropping the w row. Measured on
//  css-view-transitions (iOS, run wave56-open):
//    • 3d-transform-outgoing — the rotated square 25 px left and 15 px low,
//      exactly M·(50,50) − (50,50) away from the reference;
//    • content-with-transform-new-image — `matrix(2,0,0,3,0,0)` grew from
//      the corner instead of from the centre;
//    • 3d-transform-incoming — a parallelogram where the reference (d2 =
//      −0.0034202) is a trapezoid.
//

import SwiftUI

/// The part of a CSS 4×4 matrix that reaches the screen for flat (z = 0)
/// content: columns 1, 2 and 4, rows x, y and w. Column 3 multiplies z = 0
/// and row z is discarded by the projection, so nothing else can show.
struct ProjectiveMatrix: Equatable {
    // x' = a·x + c·y + e   (css-transforms-1 §8 matrix() naming)
    var a: CGFloat, c: CGFloat, e: CGFloat
    // y' = b·x + d·y + f
    var b: CGFloat, d: CGFloat, f: CGFloat
    // w' = g·x + h·y + w — matrix3d()'s d1, d2, d4. (0, 0, 1) is affine.
    var g: CGFloat = 0, h: CGFloat = 0, w: CGFloat = 1

    /// T(c) · M · T(−c), written out instead of concatenated: it does not
    /// depend on any library's operand order, and for a pure translation
    /// (a = d = 1, the common case) `e` and `f` come back bit-exact, so a
    /// whole-pixel box is never pushed onto a fractional edge.
    func anchored(at p: CGPoint) -> ProjectiveMatrix {
        let cx = p.x, cy = p.y
        // Constant terms of M · T(−c): what M does to the shifted origin.
        let wAtOrigin = w - g * cx - h * cy
        var r = self
        // T(c) adds cx·w' to x' and cy·w' to y'; w' itself is untouched by
        // a translation, only its constant term moves.
        r.a = a + cx * g
        r.c = c + cx * h
        r.e = e + cx * (wAtOrigin - a) - c * cy
        r.b = b + cy * g
        r.d = d + cy * h
        r.f = f + cy * (wAtOrigin - d) - b * cx
        r.w = wAtOrigin
        return r
    }

    /// SwiftUI's carrier. ProjectionTransform multiplies ROW vectors
    /// ([x y 1] · M), so each CSS row becomes a column here.
    var projection: ProjectionTransform {
        var t = ProjectionTransform()
        t.m11 = a; t.m12 = b; t.m13 = g
        t.m21 = c; t.m22 = d; t.m23 = h
        t.m31 = e; t.m32 = f; t.m33 = w
        return t
    }
}

/// A GeometryEffect for the reason its siblings are (SkewEffect,
/// AnchoredScaleEffect): it receives the laid-out size — the reference box
/// the origin resolves against — without taking part in layout.
struct MatrixEffect: GeometryEffect {
    var matrix: ProjectiveMatrix
    /// Fractional transform-origin; `.center` is the CSS initial value.
    var anchor: UnitPoint
    /// Length origin components; non-nil wins on its own axis only.
    var anchorXPx: CGFloat?
    var anchorYPx: CGFloat?

    func effectValue(size: CGSize) -> ProjectionTransform {
        matrix.anchored(at: CGPoint(
            x: anchorXPx ?? size.width * anchor.x,
            y: anchorYPx ?? size.height * anchor.y)).projection
    }
}

//
//  ParentPerspective.swift
//  StyleEngine/transforms — wave 58, lane L32 (U2).
//
//  The `perspective` PROPERTY reaches the children.
//
//  css-transforms-2 §8: `perspective` on an element projects its 3D
//  transformed CHILDREN through a camera `distance` away, looking at the
//  `perspective-origin` point of the element's own box. The child's matrix
//  becomes translate(origin) · perspective(d) · translate(−origin) · its own
//  §6 matrix, the origin written in the child's coordinates.
//
//  Before, TransformsApplier drew every element alone: filter-effects/
//  backdrop-filter-nested-3d-transform-perspective drew its rotateY(45deg)
//  card as an upright rectangle where Chrome draws a trapezoid.
//
//  LIMITS, named (the Compose twin ParentPerspective.kt has the same):
//  only children whose own transform has depth take this route; a child
//  that is itself transformed does not hand the perspective on, even under
//  preserve-3d (no shared 3D space in this runtime); planes are not cut or
//  sorted by depth. iOS only: of a matrix3d() only the z translation is kept
//  (depthOfMatrix3d); other z terms are logged and drawn flat.
//

import SwiftUI
import QuartzCore

/// The border box of the element that declares the perspective. A class, so
/// the size its own reader notes is seen by the children's effects in the
/// same pass (ImageRenderer draws once; a @State would arrive too late).
final class ParentPerspectiveBox {
    var size: CGSize? = nil
}

/// Where one projected child sits in the declaring element's box.
final class ParentPerspectivePlace {
    var origin: CGPoint? = nil
}

/// What a parent gives its children.
struct ParentPerspective {
    /// Camera distance in px, already clamped to 1 px (§8).
    let distancePx: CGFloat
    /// `perspective-origin` as fractions of the box (50% 50% by default).
    let origin: UnitPoint
    /// …or as lengths in px, which win over the fraction per axis.
    var originXPx: CGFloat? = nil
    var originYPx: CGFloat? = nil
    /// Name of the coordinate space laid on the declaring border box.
    let space: String
    let box: ParentPerspectiveBox
}

private struct PerspectiveForChildrenKey: EnvironmentKey {
    static let defaultValue: ParentPerspective? = nil
}
private struct PerspectiveFromParentKey: EnvironmentKey {
    static let defaultValue: ParentPerspective? = nil
}
private struct PerspectiveOwnKey: EnvironmentKey {
    static let defaultValue: ParentPerspective? = nil
}

extension EnvironmentValues {
    /// Written by every element for its direct children (nil when none).
    var cssPerspectiveForChildren: ParentPerspective? {
        get { self[PerspectiveForChildrenKey.self] }
        set { self[PerspectiveForChildrenKey.self] = newValue }
    }
    /// What this element's own parent gave it; read by TransformsApplier.
    var cssPerspectiveFromParent: ParentPerspective? {
        get { self[PerspectiveFromParentKey.self] }
        set { self[PerspectiveFromParentKey.self] = newValue }
    }
    /// Set only on the element that DECLARES a perspective, so that its
    /// TransformsApplier marks the border box.
    var cssPerspectiveOwn: ParentPerspective? {
        get { self[PerspectiveOwnKey.self] }
        set { self[PerspectiveOwnKey.self] = newValue }
    }
}

/// Pure decisions and matrices, split out for XCTest.
enum ParentPerspectiveMath {

    /// The element's own used `perspective`: distance and origin, nil for `none`.
    static func declared(_ agg: TransformsAggregate?) -> (CGFloat, UnitPoint)? {
        guard let p = agg?.perspective, let d = p.distancePx else { return nil }
        return (max(d, 1), p.origin)                       // §8: below 1px is 1px
    }

    /// §4.1.2: an untransformed preserve-3d box extends the 3D rendering
    /// context, so its children are still projected by the ancestor.
    static func handsOn(_ agg: TransformsAggregate?) -> Bool {
        guard let a = agg, a.preserve3D else { return false }
        return a.functions.isEmpty && a.translate == nil && a.rotate == nil
            && a.scale == nil && !a.transformInherits
    }

    /// Does the element's own transform leave the z = 0 plane?
    static func hasDepth(_ agg: TransformsAggregate) -> Bool {
        let all = agg.functions + [agg.translate, agg.rotate].compactMap { $0 }
        for fn in all {
            if case .rotate(let x, let y, _, let deg) = fn, deg != 0, x != 0 || y != 0 { return true }
            if case .translate(_, _, let z, _, _) = fn, z != 0 { return true }
        }
        return false
    }

    /// matrix3d() = translateZ(c4) · its flat part when the rest of its z row
    /// and column is the identity (css-transforms-2 §12.2, column-major: c4 is
    /// the z translation). Only under a perspective does that depth show.
    /// Other z terms (a real 3D rotation written as a matrix) are not drawn.
    static func depthOfMatrix3d(_ fields: [String: IRValue]) -> TransformFn? {
        func v(_ k: String, _ identity: Double) -> Double { fields[k]?.doubleValue ?? identity }
        let tz = v("c4", 0)
        let column = v("a3", 0) == 0 && v("b3", 0) == 0 && v("c3", 1) == 1 && v("d3", 0) == 0
        let row = v("c1", 0) == 0 && v("c2", 0) == 0
        guard column && row else {
            _ = PropertyTracker.logOnce(
                key: "Transform[matrix3d-z-terms]",
                message: "transform: matrix3d() with z terms other than a translation — drawn flat")
            return nil
        }
        return tz == 0 ? nil : .translate(x: 0, y: 0, z: CGFloat(tz))
    }

    /// One function as a 4x4 (Core Animation's row-vector convention).
    static func matrix(_ fn: TransformFn, size: CGSize) -> CATransform3D {
        switch fn {
        case .translate(let x, let y, let z, let xFrac, let yFrac):
            let tx = x + size.width * xFrac
            let ty = y + size.height * yFrac
            return CATransform3DMakeTranslation(tx, ty, z)
        case .scale(let x, let y, let z):
            return CATransform3DMakeScale(x, y, z)
        case .rotate(let x, let y, let z, let deg):
            // §12.2: an axis that cannot be normalised makes no rotation.
            if x == 0 && y == 0 && z == 0 { return CATransform3DIdentity }
            return CATransform3DMakeRotation(deg * .pi / 180, x, y, z)
        case .skew(let xDeg, let yDeg):
            var m = CATransform3DIdentity
            m.m21 = tan(xDeg * .pi / 180)                  // x' = x + y·tan(αx)
            m.m12 = tan(yDeg * .pi / 180)                  // y' = y + x·tan(αy)
            return m
        case .matrix(let a, let b, let c, let d, let e, let f):
            return CATransform3DMakeAffineTransform(CGAffineTransform(a: a, b: b, c: c, d: d, tx: e, ty: f))
        case .projective(let p):
            var m = CATransform3DIdentity
            m.m11 = p.a; m.m12 = p.b; m.m14 = p.g
            m.m21 = p.c; m.m22 = p.d; m.m24 = p.h
            m.m41 = p.e; m.m42 = p.f; m.m44 = p.w
            return m
        case .perspective(let d):
            var m = CATransform3DIdentity
            m.m34 = -1 / max(d, 1)
            return m
        }
    }

    /// The element's own §6 matrix about its transform origin: translate ·
    /// rotate · scale · the list left to right, so the LAST function maps the
    /// point first — which is the first concatenation in Core Animation.
    static func ownMatrix(_ agg: TransformsAggregate, size: CGSize) -> CATransform3D {
        let unit = agg.origin?.unit ?? .center
        let cx = agg.origin?.xPx ?? size.width * unit.x
        let cy = agg.origin?.yPx ?? size.height * unit.y
        var m = CATransform3DMakeTranslation(-cx, -cy, 0)
        for fn in agg.functions.reversed() { m = CATransform3DConcat(m, matrix(fn, size: size)) }
        if let s = agg.scale { m = CATransform3DConcat(m, matrix(s, size: size)) }
        if let r = agg.rotate { m = CATransform3DConcat(m, matrix(r, size: size)) }
        if let t = agg.translate { m = CATransform3DConcat(m, matrix(t, size: size)) }
        return CATransform3DConcat(m, CATransform3DMakeTranslation(cx, cy, 0))
    }

    /// §8: translate(origin) · perspective(d) · translate(−origin) · own.
    static func project(_ own: CATransform3D, distancePx: CGFloat, origin: CGPoint) -> CATransform3D {
        var camera = CATransform3DIdentity
        camera.m34 = -1 / distancePx
        var m = CATransform3DConcat(own, CATransform3DMakeTranslation(-origin.x, -origin.y, 0))
        m = CATransform3DConcat(m, camera)
        return CATransform3DConcat(m, CATransform3DMakeTranslation(origin.x, origin.y, 0))
    }

    /// The perspective origin in the declaring box: a length wins per axis.
    static func originPoint(_ p: ParentPerspective, boxSize: CGSize) -> CGPoint {
        let x = p.originXPx ?? boxSize.width * p.origin.x
        let y = p.originYPx ?? boxSize.height * p.origin.y
        return CGPoint(x: x, y: y)
    }

    /// Where the plane point (x, y) is drawn — for tests.
    static func point(_ m: CATransform3D, _ x: CGFloat, _ y: CGFloat) -> CGPoint {
        let w = x * m.m14 + y * m.m24 + m.m44
        let px = x * m.m11 + y * m.m21 + m.m41
        let py = x * m.m12 + y * m.m22 + m.m42
        return CGPoint(x: px / w, y: py / w)
    }
}

/// Applied to every component by ComponentRenderer: reads what the parent
/// gives and sets what this element gives its own children.
struct ParentPerspectiveScope: ViewModifier {
    let properties: [IRProperty]
    let id: String
    @Environment(\.cssPerspectiveForChildren) private var above: ParentPerspective?
    // What an ANCESTOR's scope wrote for its own element and SwiftUI hands
    // further down: it must be cleared here, or a grandchild under a flat or
    // transformed box is still projected by the grandparent's camera (§8:
    // the perspective reaches the direct children only).
    @Environment(\.cssPerspectiveFromParent) private var stale: ParentPerspective?
    // One box per declaring element, kept across updates.
    @State private var box = ParentPerspectiveBox()

    func body(content: Content) -> some View {
        // Cheap exit: nothing above, nothing left over, nothing declared here.
        let declares = properties.contains { $0.type == "Perspective" }
        if above == nil && stale == nil && !declares {
            return AnyView(content)
        }
        let agg = TransformsExtractor.extract(from: properties)
        var own: ParentPerspective? = nil
        if let (d, origin) = ParentPerspectiveMath.declared(agg) {
            own = ParentPerspective(distancePx: d, origin: origin,
                                    originXPx: agg?.perspective?.originXPx,
                                    originYPx: agg?.perspective?.originYPx,
                                    space: "css-perspective-" + id, box: box)
        }
        let forChildren = own ?? (ParentPerspectiveMath.handsOn(agg) ? above : nil)
        return AnyView(content
            .environment(\.cssPerspectiveFromParent, above)
            .environment(\.cssPerspectiveOwn, own)
            .environment(\.cssPerspectiveForChildren, forChildren))
    }
}

/// The child's whole transform under the parent's perspective, in one effect.
struct ParentProjectionEffect: GeometryEffect {
    let agg: TransformsAggregate
    let parent: ParentPerspective
    let place: ParentPerspectivePlace

    func effectValue(size: CGSize) -> ProjectionTransform {
        let own = ParentPerspectiveMath.ownMatrix(agg, size: size)
        guard let boxSize = parent.box.size, let at = place.origin else {
            // Not measured in this pass: the element's own matrix alone, and say so.
            _ = PropertyTracker.logOnce(
                key: "Perspective[parent-box-unknown]",
                message: "perspective of the parent: the boxes were not measured, drawn without it")
            return ProjectionTransform(own)
        }
        let inBox = ParentPerspectiveMath.originPoint(parent, boxSize: boxSize)
        let ox = inBox.x - at.x
        let oy = inBox.y - at.y
        let m = ParentPerspectiveMath.project(own, distancePx: parent.distancePx, origin: CGPoint(x: ox, y: oy))
        return ProjectionTransform(m)
    }
}

extension View {
    /// On the declaring element's border box: name the space, note the size.
    func cssPerspectiveBox(_ own: ParentPerspective) -> some View {
        self.background(GeometryReader { g -> Color in
            own.box.size = g.size
            return Color.clear
        })
        .coordinateSpace(name: own.space)
    }

    /// On a child with depth: note where it sits, then draw it projected.
    func cssProjected(_ agg: TransformsAggregate, by parent: ParentPerspective,
                      place: ParentPerspectivePlace) -> some View {
        self.background(GeometryReader { g -> Color in
            place.origin = g.frame(in: .named(parent.space)).origin
            return Color.clear
        })
        // The effect must not move the frame the reader above reports.
        .modifier(ParentProjectionEffect(agg: agg, parent: parent, place: place).ignoredByLayout())
    }
}

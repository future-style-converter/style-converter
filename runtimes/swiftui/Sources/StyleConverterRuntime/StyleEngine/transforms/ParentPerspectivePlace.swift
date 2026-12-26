//
//  ParentPerspectivePlace.swift
//  StyleEngine/transforms — wave 58 (L32 U2), wave 59 (L4).
//
//  Where a box stands under the camera of its parent, and its plane in a
//  shared 3D space (css-transforms-2 §4.1.2). See ParentPerspective.swift.
//

import QuartzCore

/// Where one projected child sits in the declaring element's box, and for a
/// box of a shared 3D space what its plane is made of.
final class ParentPerspectivePlace {
    var origin: CGPoint? = nil
    var size: CGSize? = nil
    var agg = TransformsAggregate()
    /// What the parent gives; nil for the box that opens the space.
    var above: ParentPerspective? = nil
    var space: Space3D? = nil
    /// This box is preserve-3d itself.
    var sharesSpace = false
    var opaque = false
    /// Kept with the element, so that a second pass finds the same space.
    lazy var ownSpace = Space3D()

    /// This box's plane in its space; nil before the boxes are measured.
    func matrix() -> CATransform3D? {
        guard let size else { return nil }
        let own = ParentPerspectiveMath.ownMatrix(agg, size: size)
        guard let above else { return own }
        guard let origin, let boxSize = above.box.size else { return nil }
        var m = own
        if above.distancePx.isFinite {
            let eye = ParentPerspectiveMath.originPoint(above, boxSize: boxSize)
            let here = CGPoint(x: eye.x - origin.x, y: eye.y - origin.y)
            m = ParentPerspectiveMath.project(own, distancePx: above.distancePx, origin: here)
        }
        m = CATransform3DConcat(m, CATransform3DMakeTranslation(origin.x, origin.y, 0))
        guard let parent = above.place else { return m }
        guard let onSpace = parent.matrix() else { return nil }
        return CATransform3DConcat(m, onSpace)
    }

    /// The box as one that hides others, or nil when it hides nothing.
    func plane() -> Plane3D? {
        guard opaque, let size, let m = matrix() else { return nil }
        if agg.backfaceHidden && !PlaneCut.facesViewer(m) { return nil }
        return Plane3D(matrix: m, size: size)
    }
}

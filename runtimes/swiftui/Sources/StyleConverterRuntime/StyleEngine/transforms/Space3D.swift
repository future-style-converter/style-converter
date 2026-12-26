//
//  Space3D.swift
//  StyleEngine/transforms — wave 59 (lane L4).
//
//  The shared 3D space of `transform-style: preserve-3d` (css-transforms-2
//  §4.1.2). Its boxes are not drawn over each other in document order: at
//  every point the one nearest to the viewer is seen, and two boxes that pass
//  through each other are cut along the line where they meet (css-transforms/
//  3dtransform-and-position-sticky-001, css-transform-3d-transform-style).
//
//  The boxes stay where the tree draws them. A box instead LEAVES OUT the part
//  that an earlier box of the space hides (`PlaneCut.hidden`): the difference
//  in depth of two planes is a linear function of the place, so that part is a
//  polygon in the box's own coordinates. Order and cut are then one rule.
//
//  LIMITS, named: only a box with an opaque background and square corners hides
//  others (`Space3D.isOpaque`); a box that is itself preserve-3d is not cut,
//  because its children would be cut with it; what overflows a box hides
//  nothing. iOS only: the painting order is the order of the document (z-index
//  is not in it).
//
//  THIS FILE IS A TWIN of transforms/Space3D.kt (Compose).
//

import SwiftUI
import QuartzCore

/// The boxes of one shared space.
final class Space3D {
    private struct Member { weak var place: ParentPerspectivePlace? }
    private var members: [Member] = []

    /// Called when the element's scope is built. SwiftUI builds level by level:
    /// siblings come in document order, but a box's children after all of the
    /// box's siblings. A second call changes nothing.
    func enter(_ place: ParentPerspectivePlace) {
        members.removeAll { $0.place == nil }
        if !members.contains(where: { $0.place === place }) { members.append(Member(place: place)) }
    }

    /// The boxes painted before `place`: a box, then its children with all that
    /// is in them, then its next sibling.
    func before(_ place: ParentPerspectivePlace) -> [ParentPerspectivePlace] {
        let own = path(place)
        return members.compactMap(\.place).filter { $0 !== place && path($0).lexicographicallyPrecedes(own) }
    }

    /// The numbers in `members` from the box that opened the space down to `place`.
    /// The box above a member is itself one: only a preserve-3d box hands the space on.
    private func path(_ place: ParentPerspectivePlace) -> [Int] {
        var out: [Int] = []
        var at: ParentPerspectivePlace? = place
        while let box = at, let k = members.firstIndex(where: { $0.place === box }) {
            out.append(k)
            at = box.above?.place
        }
        return out.reversed()
    }

    /// Properties that leave holes in the box or hide it: such a box hides nothing here.
    private static let seeThrough: Set<String> = [
        "ClipPath", "MaskImage", "Filter", "MixBlendMode", "BackgroundClip", "Visibility", "Opacity",
    ]

    /// Does the element's background cover its border box completely?
    static func isOpaque(_ properties: [IRProperty]) -> Bool {
        let holes = properties.contains { p in
            seeThrough.contains(p.type) || (p.type.hasPrefix("Border") && p.type.hasSuffix("Radius"))
        }
        guard !holes, let color = properties.last(where: { $0.type == "BackgroundColor" }),
              let srgb = color.data["srgb"]?.objectValue else { return false }
        return (srgb["a"]?.doubleValue ?? 1) >= 1
    }

    /// The USED transform-style (§4.1.1): preserve-3d, unless a property that
    /// needs the content in one flat picture forces `flat`.
    static func preserves3d(_ properties: [IRProperty]) -> Bool {
        func keyword(_ type: String) -> String? {
            properties.last { $0.type == type }?.data.stringValue?.uppercased()
        }
        guard keyword("TransformStyle") == "PRESERVE_3D" else { return false }
        let clips = ["OverflowX", "OverflowY"].contains { type in
            let used = keyword(type) ?? "VISIBLE"
            return used != "VISIBLE" && used != "CLIP"
        }
        return !clips && !BackdropRootRule.establishes(properties)
    }
}

/// One opaque box: where its plane lies in the space, and its size on that plane.
struct Plane3D {
    let matrix: CATransform3D
    let size: CGSize
}

/// Pure geometry of one box hidden by another.
enum PlaneCut {
    /// Two planes nearer to each other than this many px are one plane: document order decides.
    private static let samePlane = 0.05

    /// The part of the plane `behind` that `front` covers, as a polygon in the
    /// coordinates of `behind`; empty when it is nowhere nearer to the viewer.
    static func hidden(by front: Plane3D, behind: CATransform3D) -> [CGPoint] {
        let toScreen = homography(behind)
        let fromFront = homography(front.matrix)
        // Edge-on boxes have no area on the screen.
        guard let fromScreen = Self.back(toScreen), let frontBack = Self.back(fromFront) else { return [] }
        // Depth of the front plane as a row over screen points, times the
        // mapping of the other plane; minus that plane's own depth row.
        let row = times(times(depth(front.matrix), frontBack.m), toScreen.m)
        let own = depth(behind)
        let nearer = [row[0] - own[0], row[1] - own[1], row[2] - own[2]]
        func gap(_ p: CGPoint) -> Double {
            nearer[0] * Double(p.x) + nearer[1] * Double(p.y) + nearer[2]
        }

        var corners: [CGPoint] = []
        let s = front.size
        for p in [CGPoint.zero, CGPoint(x: s.width, y: 0),
                  CGPoint(x: s.width, y: s.height), CGPoint(x: 0, y: s.height)] {
            // Behind the camera: no cut rather than a wrong one.
            guard let screen = fromFront.map(p), let here = fromScreen.map(screen) else { return [] }
            corners.append(here)
        }
        guard corners.contains(where: { gap($0) > samePlane }) else { return [] }
        // Cut the box along the line where the two planes meet.
        var out: [CGPoint] = []
        for k in corners.indices {
            let a = corners[k]
            let b = corners[(k + 1) % corners.count]
            let ga = gap(a)
            let gb = gap(b)
            if ga >= 0 { out.append(a) }
            if (ga >= 0) != (gb >= 0) {
                let t = CGFloat(ga / (ga - gb))
                out.append(CGPoint(x: a.x + t * (b.x - a.x), y: a.y + t * (b.y - a.y)))
            }
        }
        return out
    }

    /// Does the plane show its front? (§5: a hidden back face covers nothing.)
    static func facesViewer(_ matrix: CATransform3D) -> Bool {
        let h = homography(matrix).m
        let a = h[0] * (h[4] * h[8] - h[5] * h[7])
        let b = h[1] * (h[3] * h[8] - h[5] * h[6])
        let c = h[2] * (h[3] * h[7] - h[4] * h[6])
        return a - b + c > 0
    }

    /// From the screen back to a plane; nil for one seen edge-on (cos 90° is 6e-17, not 0).
    static func back(_ h: BackdropMapping) -> BackdropMapping? {
        guard let inverse = h.inverse(), inverse.m.allSatisfy({ abs($0) < 1e6 }) else { return nil }
        return inverse
    }

    /// What the 4x4 does to the points of the box's own plane, for column vectors.
    static func homography(_ t: CATransform3D) -> BackdropMapping {
        let x = [Double(t.m11), Double(t.m21), Double(t.m41)]
        let y = [Double(t.m12), Double(t.m22), Double(t.m42)]
        let w = [Double(t.m14), Double(t.m24), Double(t.m44)]
        return BackdropMapping(m: x + y + w)
    }

    private static func depth(_ t: CATransform3D) -> [Double] {
        [Double(t.m13), Double(t.m23), Double(t.m43)]
    }

    private static func times(_ row: [Double], _ m: [Double]) -> [Double] {
        (0..<3).map { c -> Double in
            let a = row[0] * m[c]
            let b = row[1] * m[3 + c]
            return a + b + row[2] * m[6 + c]
        }
    }
}

/// Everything except what earlier boxes of the space hide. Larger than the
/// box, so that nothing that overflows it is lost.
private struct SeenPart: Shape {
    let place: ParentPerspectivePlace

    func path(in rect: CGRect) -> Path {
        let all = CGPath(rect: rect.insetBy(dx: -10_000, dy: -10_000), transform: nil)
        guard let own = place.matrix() else { return Path(all) }
        var seen = all
        for front in place.space?.before(place) ?? [] {
            guard let plane = front.plane() else { continue }
            let polygon = PlaneCut.hidden(by: plane, behind: own)
            guard polygon.count > 2 else { continue }
            let cut = CGMutablePath()
            cut.addLines(between: polygon)
            cut.closeSubpath()
            seen = seen.subtracting(cut)
        }
        return Path(seen)
    }
}

extension View {
    /// Inside the element's own transform: leave out what earlier boxes hide.
    @ViewBuilder
    func cssSeenInSpace(_ place: ParentPerspectivePlace?) -> some View {
        if let place, !place.sharesSpace {
            self.clipShape(SeenPart(place: place))
        } else {
            self
        }
    }

    /// Outside the element's own transform, where the layout frame is the untransformed box.
    @ViewBuilder
    func cssNotesPlace(_ place: ParentPerspectivePlace?, agg: TransformsAggregate) -> some View {
        if let place {
            self.background(GeometryReader { g -> Color in
                place.agg = agg
                place.size = g.size
                if let above = place.above { place.origin = g.frame(in: .named(above.space)).origin }
                return Color.clear
            })
        } else {
            self
        }
    }
}

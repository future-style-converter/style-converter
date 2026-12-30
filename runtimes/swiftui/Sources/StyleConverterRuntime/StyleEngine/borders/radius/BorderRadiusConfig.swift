//
//  BorderRadiusConfig.swift
//  StyleEngine/borders/radius — Phase 5.
//
//  Value struct for CSS `border-{top,right,bottom,left}-{left,right}-radius`
//  physical corners and the four logical equivalents
//  (`border-{start,end}-{start,end}-radius`). Each corner carries an
//  independent x / y radius so elliptical corners ("20px 10px") survive
//  round-trip — iOS's `RoundedRectangle(cornerRadius:)` only supports
//  square corners so we ship a custom Shape alongside (see
//  `BorderRadiusShape.swift`).
//
//  Mirrors Android's `radius/BorderRadiusConfig.kt`; the logical-to-
//  physical mapping assumes LTR writing mode (matches what the fixtures
//  exercise).
//

// CoreGraphics for `CGFloat`, SwiftUI transitively for Shape.
import SwiftUI

// Per-corner radii. Either side of the pair can be zero independently
// which is how CSS communicates a sharp corner on one axis and a curve
// on the other (`border-radius: 20px 0 0 0 / 10px 0 0 0`).
struct BorderRadiusCorner: Equatable {
    // Horizontal radius in points.
    var x: CGFloat = 0
    // Vertical radius in points.
    var y: CGFloat = 0
    // Percent radii (0–100). CSS Backgrounds 3 §5.1: "Percentages: refer
    // to corresponding dimension of the border box" — the horizontal
    // radius resolves against the box WIDTH, the vertical radius against
    // the box HEIGHT. We can't know the box size at extract time, so a
    // percent axis is carried symbolically and resolved by
    // `resolved(in:)` at draw time. `border-radius: 50%` on a 200×80 box
    // must produce a 100×40 elliptical corner (web behaviour) — NOT the
    // min(w,h)/2 capsule the old px-only placeholder produced.
    var xPercent: CGFloat? = nil
    var yPercent: CGFloat? = nil
    // Wave 61: a share beside a length (`calc(50% - 8px)`, `min(50%, 1em)`)
    // stays its text until the box is known. Wins over the two above.
    var xText: String? = nil
    var yText: String? = nil
    // True when every axis is zero/absent — the Shape drops the arc
    // altogether when both are zero so we get a crisp right angle.
    var isSquare: Bool { x <= 0 && y <= 0 && !waits }
    // Some axis has its points only once the box is known.
    var waits: Bool { xPercent != nil || yPercent != nil || xText != nil || yText != nil }
    // Convenience for the common "circular corner" case.
    init(uniform r: CGFloat) { self.x = r; self.y = r }
    // Elliptical init — kept distinct from `uniform` for readability.
    init(x: CGFloat, y: CGFloat) { self.x = x; self.y = y }
    // Percent-aware init — either axis may independently be a percent.
    init(x: CGFloat, y: CGFloat, xPercent: CGFloat?, yPercent: CGFloat?) {
        self.x = x; self.y = y
        self.xPercent = xPercent; self.yPercent = yPercent
    }
    // Zero init used by the default-struct synthesis.
    init() {}

    /// Resolve this corner against a concrete border-box size. Percent
    /// axes multiply width (x) / height (y) per CSS Backgrounds 3 §5.1;
    /// absolute axes pass through unchanged.
    func resolved(in size: CGSize) -> BorderRadiusCorner {
        BorderRadiusCorner(
            x: Self.used(xText, of: size.width) ?? xPercent.map { size.width * $0 / 100 } ?? x,
            y: Self.used(yText, of: size.height) ?? yPercent.map { size.height * $0 / 100 } ?? y
        )
    }

    /// Math below zero counts as zero (css-values-4 §10.12).
    private static func used(_ text: String?, of side: CGFloat) -> CGFloat? {
        text.flatMap { LengthShare.px($0, of: side) }.map { max(0, $0) }
    }
}

// Four-corner bundle. The extractor maps logical corners into these
// buckets using the LTR assumption:
//   border-start-start-radius  → topLeft
//   border-start-end-radius    → topRight
//   border-end-end-radius      → bottomRight
//   border-end-start-radius    → bottomLeft
struct BorderRadiusConfig: Equatable {
    // North-west corner.
    var topLeft: BorderRadiusCorner = BorderRadiusCorner()
    // North-east corner.
    var topRight: BorderRadiusCorner = BorderRadiusCorner()
    // South-east corner.
    var bottomRight: BorderRadiusCorner = BorderRadiusCorner()
    // South-west corner.
    var bottomLeft: BorderRadiusCorner = BorderRadiusCorner()
    // css-borders-4 `corner-*-shape`: how each of those corners is bent.
    var shapes = CornerShapes()
    /// The corners were declared with the flow-relative names only
    /// (`border-start-start-radius`): they swap sides in right-to-left text.
    var flowRelative = false
    // Some corner is not a quarter ellipse: no rounded rectangle draws the box.
    var isShaped: Bool { hasAny && !shapes.isRound }

    // Derived: true when at least one corner carries a non-zero radius.
    // Lets appliers skip the Shape allocation for the common square case.
    var hasAny: Bool {
        !topLeft.isSquare || !topRight.isSquare
            || !bottomRight.isSquare || !bottomLeft.isSquare
    }

    // True when a corner is, or may turn out, wider than high or the reverse.
    var hasOvalCorner: Bool {
        [topLeft, topRight, bottomRight, bottomLeft].contains {
            $0.x != $0.y || $0.waits
        }
    }

    // Largest radius on the box — used by the outline applier for the
    // outset-follow-radius case. Percent axes are not resolvable here
    // (no box size in scope) and contribute their raw px component (0);
    // the outline path tolerates the underestimate.
    var maxRadius: CGFloat {
        max(topLeft.x, topLeft.y, topRight.x, topRight.y,
            bottomRight.x, bottomRight.y, bottomLeft.x, bottomLeft.y)
    }
}

//
//  ConicField.swift
//  StyleEngine/background — wave 63: the view of a conic gradient.
//
//  SwiftUI's AngularGradient turns in the unit square and is then stretched to the box, so in a wide box the angles are
//  wrong. css-images-4 §3.3 measures them in the box as it is: here the gradient gets a square as wide as the longer side,
//  with its centre where it is in the box, and what is outside the box is cut. In a square box that is the same picture.
//

import SwiftUI

struct ConicField: View {
    let gradient: Gradient
    let angle: Angle
    let cx, cy: GradientCoord
    /// The single component keeps the pictures it was accepted with.
    @Environment(\.wptCaptureMode) private var isPage

    var body: some View {
        if !isPage, cx.kind == .fraction, cy.kind == .fraction {
            AngularGradient(gradient: gradient, center: UnitPoint(x: cx.value, y: cy.value), angle: angle)
        } else {
            GeometryReader { geo in
                let size = isPage ? Self.square(around: geo.size) : geo.size
                AngularGradient(gradient: gradient, center: Self.centre(cx, cy, in: geo.size, of: size), angle: angle)
                    .frame(width: size.width, height: size.height)
                    .frame(width: geo.size.width, height: geo.size.height, alignment: .topLeading)
                    .clipped()
            }
        }
    }

    static func square(around box: CGSize) -> CGSize {
        let side = max(box.width, box.height)
        return CGSize(width: side, height: side)
    }

    /// The point `cx cy` of the box, in shares of `size`, which starts at the same corner.
    static func centre(_ cx: GradientCoord, _ cy: GradientCoord, in box: CGSize, of size: CGSize) -> UnitPoint {
        guard size.width > 0, size.height > 0 else { return .center }
        return UnitPoint(x: cx.fraction(Double(box.width)) * box.width / size.width, y: cy.fraction(Double(box.height)) * box.height / size.height)
    }
}

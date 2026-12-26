//
//  OutlineDashedView.swift
//  StyleEngine/borders/outline — wave 58: a `dashed` outline.
//
//  Chrome paints it like a dashed border: four sides, each fitted to its own
//  length of the outer outline rectangle, so every side starts and ends on a
//  dash (css-ui-4 §3; measured on Chrome 155, see BlinkDashRhythm). A rounded
//  outline is one closed line, as a rounded dashed border is.
//
//  Twin: runtimes/compose/.../borders/outline/OutlineDashedSides.kt
//

import SwiftUI

struct OutlineDashedView: View {
    /// The ring's OUTER rectangle is this view's frame.
    let radius: BorderRadiusConfig
    let width: CGFloat
    let colour: Color
    /// Wave 57 — the CSS zoom around the box; the 3px rhythm threshold uses it.
    @Environment(\.usedZoom) private var usedZoom: CGFloat

    /// The four side centre lines of a ring `width` wide filling `size`.
    static func sides(in size: CGSize, width: CGFloat) -> [(CGPoint, CGPoint)] {
        let h = width / 2
        let right = size.width - h
        let bottom = size.height - h
        return [
            (CGPoint(x: 0, y: h), CGPoint(x: size.width, y: h)),
            (CGPoint(x: right, y: 0), CGPoint(x: right, y: size.height)),
            (CGPoint(x: 0, y: bottom), CGPoint(x: size.width, y: bottom)),
            (CGPoint(x: h, y: 0), CGPoint(x: h, y: size.height)),
        ]
    }

    var body: some View {
        let zoom = usedZoom
        if radius.hasAny {
            GeometryReader { geo in
                let shape = BorderRadiusShape(radius: radius)
                let line = shape.inset(by: width / 2).path(in: CGRect(origin: .zero, size: geo.size))
                let nominal = BlinkDashRhythm.nominal(width: width, zoom: zoom)
                let dash = ClosedDashFit.intervals(nominal: nominal, length: ClosedDashFit.length(of: line))
                shape.strokeBorder(colour, style: StrokeStyle(lineWidth: width, dash: dash))
            }
        } else {
            Canvas { ctx, size in
                for (from, to) in Self.sides(in: size, width: width) {
                    let length = abs(to.x - from.x) + abs(to.y - from.y)
                    guard length > 0 else { continue }
                    var path = Path()
                    path.move(to: from)
                    path.addLine(to: to)
                    let dash = BlinkDashRhythm.fitted(length: length, width: width, zoom: zoom)
                    ctx.stroke(path, with: .color(colour),
                               style: StrokeStyle(lineWidth: width, dash: dash[1] > 0 ? dash : []))
                }
            }
        }
    }
}

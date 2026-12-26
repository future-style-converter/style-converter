//
//  ShadowRoom.swift
//  StyleEngine/effects/shadow — wave 59 (lane L9).
//
//  css-backgrounds-3 §6.1: the shadow of a box is its border box, moved, grown and
//  blurred. A box of zero height still casts one: a divider made of `height: 0` and
//  a shadow is a common one. SwiftUI skips the effect layers of a view without an
//  area, so nothing was drawn. The shape is drawn in a frame with `room` on every
//  side instead, at the place it had.
//

import SwiftUI

struct ShadowRoom<Base: Shape>: Shape {
    /// Drawn in the box, which lies `room` px inside the frame.
    let shape: Base
    let room: CGFloat

    /// The room a layer needs, in whole px: a fraction would move the edges off the pixels.
    static func px(_ layer: BoxShadowLayer) -> CGFloat {
        let reach = 2 * layer.blur + max(layer.spread, 0) + max(abs(layer.x), abs(layer.y))
        return reach.rounded(.up) + 1
    }

    func path(in rect: CGRect) -> Path {
        // Not `insetBy`: a height that comes out as -0.0001 would be no rectangle at all.
        let size = CGSize(width: max(0, rect.width - 2 * room), height: max(0, rect.height - 2 * room))
        return shape.path(in: CGRect(origin: CGPoint(x: rect.minX + room, y: rect.minY + room), size: size))
    }

    @available(iOS 17.0, macCatalyst 17.0, *)
    var layoutDirectionBehavior: LayoutDirectionBehavior { shape.layoutDirectionBehavior }
}

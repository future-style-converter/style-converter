//
//  PhysicalShape.swift
//  StyleEngine/borders/radius — wave 58 (lane L44): shapes that right-to-left
//  text does not mirror.
//
//  SwiftUI mirrors the path of a Shape in a right-to-left environment unless
//  the shape says otherwise. In CSS left stays left: `border-top-left-radius`
//  (css-backgrounds-3 §4.1), the coordinates of `clip-path` (css-shapes-1 §3.1)
//  and the offset of a shadow (css-backgrounds-3 §6.1) do not follow
//  `direction`. Only the flow-relative corner names do (css-logical-1 §4.5).
//

import SwiftUI

/// A shape whose coordinates are all physical.
protocol PhysicalShape: Shape {}

@available(iOS 17.0, macCatalyst 17.0, *)
extension PhysicalShape {
    var layoutDirectionBehavior: LayoutDirectionBehavior { .fixed }
}

@available(iOS 17.0, macCatalyst 17.0, *)
extension BorderRadiusConfig {
    /// For a shape that has these corners and no other left or right.
    var layoutDirectionBehavior: LayoutDirectionBehavior { flowRelative ? .mirrors : .fixed }
}

extension BorderRadiusConfig {
    /// The corners where they are on the screen, for a shape that is fixed because
    /// something else in it is physical (the offset of an inset shadow).
    func physical(isRTL: Bool) -> BorderRadiusConfig {
        guard flowRelative, isRTL else { return self }
        var turned = self
        swap(&turned.topLeft, &turned.topRight)
        swap(&turned.bottomLeft, &turned.bottomRight)
        turned.shapes = CornerShapes(topLeft: shapes.topRight, topRight: shapes.topLeft,
                                     bottomRight: shapes.bottomLeft, bottomLeft: shapes.bottomRight)
        turned.flowRelative = false
        return turned
    }
}

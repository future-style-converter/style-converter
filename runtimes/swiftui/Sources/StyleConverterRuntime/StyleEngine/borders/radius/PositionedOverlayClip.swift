//
//  PositionedOverlayClip.swift
//  StyleEngine/borders/radius — wave 58 (lane L26): the round clip of a box's
//  absolutely positioned children.
//
//  css-overflow-3 §3.1.2: a box that clips its overflow clips it at the CURVED
//  padding edge, and its positioned descendants are part of that overflow. They
//  are drawn in an overlay attached after BorderRadiusApplier's clip, so only
//  the square clip of VisibilityApplier reached them: in filter-effects/
//  backdrop-filter-nested-border-radius-clip the backdrop child stuck out of the
//  round box with four square corners.
//

import SwiftUI

struct PositionedOverlayClip: ViewModifier {
    let style: ComponentStyle

    func body(content: Content) -> some View {
        if let r = style.borderRadius, Self.applies(style) {
            // The overlay takes its children's size; the frame gives it the
            // border box, which the curve is measured on.
            content
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
                .clipShape(RoundedPaddingEdge(radius: r, bands: AllBordersConfig.bandInsets(style.borderSides)))
        } else {
            content
        }
    }

    /// A rounded box that clips on BOTH axes and is the containing block of its
    /// absolute children. A static box is not (CSS 2.1 §10.1), and a box that
    /// clips one axis only has no curve to clip at (css-overflow-3 §3.1.2).
    static func applies(_ style: ComponentStyle) -> Bool {
        guard style.borderRadius?.hasAny == true, let v = style.visibility, v.touched,
              (style.layout7?.position ?? .staticPos) != .staticPos else { return false }
        let x = v.overflowX ?? OverflowKind.visible, y = v.overflowY ?? OverflowKind.visible
        return OverflowClipRules.axisClips(OverflowClipRules.usedOverflow(x, other: y))
            && OverflowClipRules.axisClips(OverflowClipRules.usedOverflow(y, other: x))
    }
}

/// The padding edge of a rounded border box: every corner's used radius less
/// the border beside it (css-backgrounds-3 §5.2). Lay it out on the border box.
struct RoundedPaddingEdge: Shape {
    let radius: BorderRadiusConfig
    let bands: EdgeInsets

    func path(in rect: CGRect) -> Path {
        let used = BorderRadiusShape(radius: radius).usedRadius(in: rect.size)
        let inner = CGRect(x: rect.minX + bands.leading, y: rect.minY + bands.top,
                           width: max(0, rect.width - bands.leading - bands.trailing),
                           height: max(0, rect.height - bands.top - bands.bottom))
        func less(_ c: BorderRadiusCorner, _ dx: CGFloat, _ dy: CGFloat) -> BorderRadiusCorner {
            BorderRadiusCorner(x: max(0, c.x - dx), y: max(0, c.y - dy))
        }
        var r = BorderRadiusConfig()
        r.topLeft = less(used.topLeft, bands.leading, bands.top)
        r.topRight = less(used.topRight, bands.trailing, bands.top)
        r.bottomRight = less(used.bottomRight, bands.trailing, bands.bottom)
        r.bottomLeft = less(used.bottomLeft, bands.leading, bands.bottom)
        return BorderRadiusShape(radius: r).path(in: inner)
    }
}

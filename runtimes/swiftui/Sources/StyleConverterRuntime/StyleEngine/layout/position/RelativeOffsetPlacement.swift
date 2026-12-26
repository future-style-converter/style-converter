//
//  RelativeOffsetPlacement.swift
//  StyleEngine/layout/position — wave 58 (lane L37): the PHYSICAL x of a
//  relative box inside a right-to-left container.
//
//  ## The defect
//  css-backgrounds/background-attachment-local/attachment-local-positioning-3
//  and -4: a `position: relative; left: 40px` box in a `direction: rtl` block
//  stood 40px to the LEFT of its place. SwiftUI resolves the x of `.offset` in
//  the ambient layoutDirection (the measurement PositionedRtlOrigin.swift
//  records for absolute boxes), so `left: 40px` moved the box 40px left.
//
//  ## The rule
//  CSS 2.1 §9.4.3: `left` moves a relative box to the right and `right` moves
//  it to the left, whatever the `direction`. Only the logical insets follow the
//  direction (css-logical-1 §4.1), and for those the mirror is the answer.
//
//  The Compose runtime needs no twin: it places relative boxes with
//  `Modifier.absoluteOffset`, which is physical already.
//

import SwiftUI

enum RelativeOffsetPlacement {

    /// Is the x of this box a physical one? `.physical` is one px `left` or
    /// `right`; `.notPx` is one percentage side, resolved to px by the caller.
    /// Two insets on the axis keep today's placement (PositionedRtlOrigin
    /// leaves its breadcrumb for them), and a box with logical insets only
    /// wants the mirror.
    static func isPhysical(_ origin: PositionedRtlOrigin) -> Bool {
        switch origin {
        case .physical, .notPx: return true
        case .directionRelative, .bothInsets: return false
        }
    }

    /// The x to hand to `.offset` so that the box moves by the physical `x`:
    /// under a right-to-left environment SwiftUI negates it once more.
    static func offsetX(physical x: CGFloat, ambientIsRTL: Bool) -> CGFloat {
        ambientIsRTL ? -x : x
    }

    /// `view` moved by (x, y). A box without a physical inline inset, and any
    /// box that only moves down or up, keeps the plain offset it always had.
    static func place(_ view: AnyView, x: CGFloat, y: CGFloat,
                      origin: PositionedRtlOrigin) -> AnyView {
        guard x != 0, isPhysical(origin) else {
            return AnyView(view.offset(x: x, y: y))
        }
        return AnyView(view.modifier(PhysicalRelativeOffset(x: x, y: y)))
    }
}

/// A ViewModifier because PositionApplier is a static function and only a
/// modifier can read the ambient direction (the AnchoredInsetPlacement pattern).
struct PhysicalRelativeOffset: ViewModifier {
    /// The CONTAINER's direction: this modifier sits outside the box's own
    /// typography chain.
    @Environment(\.layoutDirection) private var ambient

    /// The physical move: x to the right, y down.
    let x: CGFloat
    let y: CGFloat

    func body(content: Content) -> some View {
        let isRTL = ambient == .rightToLeft
        // SwiftUI's `.offset` (x mirrored under right-to-left).
        content.offset(x: RelativeOffsetPlacement.offsetX(physical: x, ambientIsRTL: isRTL), y: y)
    }
}

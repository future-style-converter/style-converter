//
//  PhysicalInsets.swift
//  StyleEngine/borders/sides — wave 57 (lane L5, U2): keep the space of a
//  border or a padding on the side it was declared for.
//
//  `border-left` and `padding-left` are PHYSICAL (css-logical-1 §4): `direction`
//  never moves them. SwiftUI's EdgeInsets has no left and right, only leading
//  and trailing, and `.padding` mirrors those under a right-to-left
//  environment. The border painter draws on the physical side, so an rtl box
//  with unequal sides kept its room free on the wrong one:
//  css-flexbox/abspos/abspos-autopos-*-rtl (20 left, 10 right) showed a 10-px
//  red strip beside the green box.
//
//  Compose twin: `absolutePadding` in StyleApplier.borderContentInset and
//  PaddingApplier.
//

import SwiftUI

extension EdgeInsets {
    /// These insets, whose `leading` was filled from the LEFT side, as SwiftUI
    /// needs them under `direction` for the left side to stay left.
    func physical(_ direction: LayoutDirection) -> EdgeInsets {
        // Left-to-right: leading already is left.
        guard direction == .rightToLeft else { return self }
        return EdgeInsets(top: top, leading: trailing, bottom: bottom, trailing: leading)
    }
}

/// `.padding` with physical sides: reads the direction it is laid out in.
struct PhysicalPadding: ViewModifier {
    /// `leading` = left, `trailing` = right.
    let insets: EdgeInsets
    /// The direction `.padding` would mirror by at exactly this place.
    @Environment(\.layoutDirection) private var direction

    func body(content: Content) -> some View {
        content.padding(insets.physical(direction))
    }
}

extension View {
    /// Pad by physical sides. Equal sides cannot be mirrored, so they keep the
    /// plain modifier and no extra view node.
    @ViewBuilder
    func physicalPadding(_ insets: EdgeInsets) -> some View {
        if insets.leading == insets.trailing {
            padding(insets)
        } else {
            modifier(PhysicalPadding(insets: insets))
        }
    }
}

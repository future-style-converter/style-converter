//
//  BackgroundClipBox.swift
//  StyleEngine/background
//
//  The background PAINTING area when it is smaller than the border box
//  (css-backgrounds-3 §2.4; wave 58, lane L28). Twin of Compose
//  `color/BackgroundClipBox.kt`.
//

import SwiftUI

enum BackgroundClipBox {

    /// §2.5: with `background-attachment: local` on a scroll container the background
    /// scrolls with the content, so it is painted on the scrolled area, which ends at
    /// the PADDING edge. WPT css-backgrounds/background-attachment-local/
    /// attachment-local-clipping-color-4 shows the page through the gap of a double
    /// border where the border box would have been filled.
    static func localEndsAtPaddingBox(_ style: ComponentStyle) -> Bool {
        guard style.backgroundAttachment?.layers.first == .local else { return false }
        let x = style.visibility?.overflowX ?? OverflowKind.visible
        let y = style.visibility?.overflowY ?? OverflowKind.visible
        // `visible` and `clip` do not make a scroll container (css-overflow-3 §3.1).
        let used = [OverflowClipRules.usedOverflow(x, other: y), OverflowClipRules.usedOverflow(y, other: x)]
        return used.contains { $0 != .visible && $0 != .clip }
    }
}

extension View {
    /// This paint, laid out in the box `insets` inside the border box and cut at that
    /// box's rounded edge. Physical insets: `leading` is left, in right-to-left text too.
    @ViewBuilder
    func backgroundClipBox(_ insets: EdgeInsets, radius: BorderRadiusConfig?) -> some View {
        if insets != EdgeInsets(), let radius, radius.hasAny {
            physicalPadding(insets).clipShape(InsetBoxShape(radius: radius, bands: insets))
        } else {
            physicalPadding(insets)
        }
    }
}

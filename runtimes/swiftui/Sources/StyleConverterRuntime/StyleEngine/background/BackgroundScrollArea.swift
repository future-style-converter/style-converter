//
//  BackgroundScrollArea.swift
//  StyleEngine/background — wave 58: what a box scrolls, for
//  `background-attachment: local`.
//
//  css-backgrounds-3 §2.4: a `local` image is fixed to the element's contents,
//  so its positioning area is the whole scrollable content, not the box on
//  screen. WPT css-backgrounds/background-attachment-350 holds two 100px lines
//  in a 100px box: its `right bottom` image stands on the second line, out of
//  sight; sized against the box it covered the first one.
//
//  Height only: a line wraps at the box's width, so content is rarely wider.
//  Twin of Compose `color/BackgroundScrollArea.kt`.
//

import SwiftUI

/// Written by the layout pass (`BackgroundScrollProbe`), read by the image
/// layers when they draw, which comes after it.
final class BackgroundScrollArea {
    /// Top plus bottom padding between the content and the painted box.
    private let padding: CGFloat
    /// Natural height of the content, known once the box is laid out.
    var content: CGFloat = 0

    init(padding: CGFloat) { self.padding = padding }

    /// How much further down than a `box` tall box the scrolled content reaches.
    func below(_ box: CGFloat) -> CGFloat { max(0, content + padding - box) }

    /// The element's scroll area; nil when no image layer is `local`, or when
    /// the box is no scroll container (then `local` is `scroll`).
    static func of(_ style: ComponentStyle) -> BackgroundScrollArea? {
        guard style.backgroundImage?.hasAny == true,
              style.backgroundAttachment?.layers.contains(.local) == true,
              scrolls(style.visibility) else { return nil }
        let inner = StyleBuilder.backgroundBoxInsets(style, contentBox: true)
        let border = StyleBuilder.backgroundBoxInsets(style, contentBox: false)
        let padding = (inner.top + inner.bottom) - (border.top + border.bottom)
        // The painted box is short by the background-clip band.
        let clip = StyleBuilder.backgroundClipInsets(style)
        return BackgroundScrollArea(padding: padding - clip.top - clip.bottom)
    }

    /// css-overflow-3 §3.1: `clip` makes no scroll container; one `visible`
    /// axis beside a scrolling one computes to `auto`.
    private static func scrolls(_ config: VisibilityConfig?) -> Bool {
        let axes = [config?.overflowX, config?.overflowY]
        return axes.contains { $0 == .hidden || $0 == .scroll || $0 == .auto }
    }
}

/// Transparent wrapper around the content: asks it for its height at the width
/// it was given, and leaves its size and place alone.
private struct BackgroundScrollProbe: Layout {
    let area: BackgroundScrollArea

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout Void) -> CGSize {
        subviews.first?.sizeThatFits(proposal) ?? .zero
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout Void) {
        guard let content = subviews.first else { return }
        area.content = content.sizeThatFits(ProposedViewSize(width: bounds.width, height: nil)).height
        content.place(at: bounds.origin, proposal: proposal)
    }
}

extension View {
    /// Identity without a scroll area, so no other element gains a layout.
    @ViewBuilder
    func measuresScrolledContent(_ area: BackgroundScrollArea?) -> some View {
        if let area { BackgroundScrollProbe(area: area) { self } } else { self }
    }
}

//
//  PaintContainmentClip.swift
//  StyleEngine/performance
//
//  `contain: paint` (also in `content` and `strict`): nothing inside the box paints
//  outside its overflow clip edge (css-contain-2 §3.5). That edge is the padding
//  edge, moved out by `overflow-clip-margin` (css-overflow-4 §3.2) and curved with
//  the border radius (wave 58, lane L28).
//
//  WPT css-view-transitions/inline-child-with-filter: a blurred child ran on past the 40px
//  margin of its container, over the page. Attached to the content before the box's
//  own background and border, so those are not cut. Twin of Compose
//  `PaintContainmentClip.kt`.
//

import SwiftUI

enum PaintContainmentClip {

    /// The `overflow-clip-margin` (0 when undeclared) of a box that contains its
    /// paint; nil for every other box.
    static func margin(_ properties: [IRProperty]) -> CGFloat? {
        guard let contain = properties.last(where: { $0.type == "Contain" }) else { return nil }
        guard keywords(contain.data).contains(where: { ["PAINT", "CONTENT", "STRICT"].contains($0) })
        else { return nil }
        let margin = properties.last(where: { $0.type == "OverflowClipMargin" })
        return margin.flatMap { ValueExtractors.extractPx($0.data) } ?? 0
    }

    /// The wire is a list of keywords; one bare string holds them space-separated.
    private static func keywords(_ data: IRValue) -> [String] {
        if case .array(let items) = data { return items.compactMap { $0.stringValue?.uppercased() } }
        return (data.stringValue ?? "").uppercased().split(separator: " ").map(String.init)
    }

    static func shape(_ style: ComponentStyle) -> InsetBoxShape? {
        guard let margin = style.paintContainmentMargin else { return nil }
        let band = AllBordersConfig.bandInsets(style.borderSides)
        return InsetBoxShape(radius: style.borderRadius, bands: EdgeInsets(
            top: band.top - margin, leading: band.leading - margin,
            bottom: band.bottom - margin, trailing: band.trailing - margin))
    }
}

extension View {
    /// Cuts this view, which fills the border box, to the clip edge; nil = no cut.
    @ViewBuilder
    func enginePaintContainment(_ shape: InsetBoxShape?) -> some View {
        if let shape { clipShape(shape) } else { self }
    }

    /// The same for an overlay whose own frame is not the border box: a clear box of
    /// that size carries it. The overlay is placed as it was.
    @ViewBuilder
    func paintContainedOverlay(_ shape: InsetBoxShape?) -> some View {
        if let shape {
            Color.clear.overlay(alignment: .topLeading) { self }.clipShape(shape)
        } else { self }
    }
}

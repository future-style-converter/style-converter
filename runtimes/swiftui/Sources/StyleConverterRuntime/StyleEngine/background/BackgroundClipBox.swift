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

    /// The box of every image layer as insets from the border box; empty where all of them share the box of
    /// `StyleBuilder.backgroundClipInsets` (§2.4: each layer has its own painting area).
    static func bands(_ style: ComponentStyle) -> [EdgeInsets] {
        guard let clip = style.backgroundClip, clip.mode != .text else { return [] }
        guard clip.layers.contains(where: { $0 != clip.mode }) else { return [] }
        return clip.layers.map { StyleBuilder.backgroundClipInsets(style, mode: $0) }
    }

    /// The images drawn as boxes: a layer cut to the letters is drawn by the text, and holds its place here.
    static func boxImages(_ style: ComponentStyle) -> BackgroundImageConfig? {
        guard let clip = style.backgroundClip else { return style.backgroundImage }
        if clip.mode == .text { return nil }
        guard clip.mixesTextAndBoxes, var images = style.backgroundImage else { return style.backgroundImage }
        for (i, mode) in clip.layers.enumerated() where mode == .text && i < images.layers.count {
            images.layers[i] = .none
        }
        return images
    }

    /// The topmost image drawn in the letters (css-backgrounds-4 §2.2).
    static func textImage(_ style: ComponentStyle) -> BackgroundImageLayer? {
        guard let clip = style.backgroundClip, let images = style.backgroundImage?.layers else { return nil }
        guard let at = clip.layers.firstIndex(of: .text), at < images.count else { return nil }
        return images[at]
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

//
//  StylePageRules.swift
//  Page — wave 60: what the renderer must know about the page it draws on.
//  The sheet and the layer of pinned boxes put the same values round their boxes.
//

import SwiftUI

struct StylePageRules: ViewModifier {
    let document: IRDocument
    let layout: StylePageLayout
    /// The sheet's height once it is known, for a viewport that follows it.
    let measuredHeight: CGFloat
    /// What a page that scrolls by itself scrolls in; nil for the layer that stays (StylePagePinnedLayer).
    var window: String?

    func body(content: Content) -> some View {
        content
            .environment(\.styleViewport, StyleViewport(
                width: Double(layout.icbWidth),
                height: Double(layout.viewportHeight(measured: measuredHeight)),
                rootContainingBlock: Double(layout.flowWidth)))
            // The browser rules and the document's keyframes: nobody who shows a
            // page can be asked to know them. The default of both stays off.
            .environment(\.styleKeyframes, document.keyframes)
            .environment(\.wptCaptureMode, true)
            .environment(\.stylePageMetrics, layout.geometry.metrics)
            .modifier(StylePageSticky(document: document, layout: layout, window: window))
    }
}

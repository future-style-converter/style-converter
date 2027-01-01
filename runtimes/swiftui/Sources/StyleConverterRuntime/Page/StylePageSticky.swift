//
//  StylePageSticky.swift
//  Page — wave 63: what a page tells its `position: sticky` boxes.
//
//  Nothing at all when it holds none, and nothing when the app scrolls: then nobody knows where the page stands, and the
//  boxes stay at their normal place (StickyRefusal).
//

import SwiftUI

struct StylePageSticky: ViewModifier {
    let document: IRDocument
    let layout: StylePageLayout
    /// The space the page scrolls in; nil for the layer of pinned boxes, which does not scroll.
    let window: String?
    @Environment(\.colorScheme) private var scheme

    func body(content: Content) -> some View {
        if let around = Self.around(document, layout, window: window, prefersDark: scheme == .dark) {
            content.environment(\.stickyAround, around)
        } else {
            content
        }
    }

    static func around(_ document: IRDocument, _ layout: StylePageLayout, window: String?, prefersDark: Bool) -> StickyAround? {
        guard layout.geometry.pinsFixed, StickyLimit.anywhere(document.components) else { return nil }
        let surface = MediaQueryEvaluator.Environment(surfaceWidthPx: Double(layout.icbWidth), prefersDark: prefersDark)
        let refused = StickyRefusal.found(in: document.components, surface, pageScrolls: true)
        return StickyAround(screen: StickyScreen(window: window, width: layout.icbWidth, height: layout.viewportHeight(measured: 0)),
                            refused: Set(refused.keys), free: StickyLimit.free(document.components))
    }
}

/// The containing block of the top-level boxes: the body's content box (css-position-3 §2.1).
struct StylePageRootBlock: ViewModifier {
    let bands: EdgeInsets
    let isRTL: Bool
    @Environment(\.stickyAround) private var around

    func body(content: Content) -> some View {
        if let around {
            let block = StickyBlock(id: "page-body", bands: bands, isRTL: isRTL)
            content.stickyBlock(block, in: around.with(block))
        } else {
            content
        }
    }
}

extension StylePageRoots {

    var isRTL: Bool {
        document.components.first { $0.meta?.role == "body-root" }
            .flatMap { DirectionExtractor.extract(from: $0.properties)?.direction } == .rightToLeft
    }

    /// What the stack of blocks holds beside the body's content box: the margin of its first and of its last block, where
    /// it goes through the body's edge (CSS 2.1 §8.3.1: no padding, no border there, and below no minimum height either).
    func rootBands(_ plans: [UABlockMargin.RootStackMargin], _ spacing: (leading: [CGFloat], trailing: CGFloat),
                   _ layout: StylePageLayout) -> EdgeInsets {
        var top: CGFloat = 0
        for (plan, gap) in zip(plans, spacing.leading) {
            top += gap
            // An empty box is no edge: the margins meet through it.
            if !plan.noBox && !plan.marginTransparent { break }
        }
        let frame = layout.geometry.frame
        return EdgeInsets(top: layout.pad.top == frame ? top : 0, leading: 0,
                          bottom: layout.pad.bottom == frame && layout.flowMinHeight == nil ? spacing.trailing : 0, trailing: 0)
    }
}

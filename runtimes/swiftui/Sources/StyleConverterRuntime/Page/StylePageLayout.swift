//
//  StylePageLayout.swift
//  Page — wave 60: the arithmetic of a page as plain numbers, without drawing.
//  StylePageCanvas reads its widths and its viewport here. Its page height is
//  what the stack comes to; `pageHeight` says the same number for the tests.
//  Twin: Compose StylePageLayout.kt. The numbers of both are in
//  tools/titan/fixtures/page-view/expected.json.
//

import SwiftUI

struct StylePageLayout: Equatable {
    let geometry: StylePageGeometry
    /// Frame plus the body's own border and padding per side (`bodyBorder`, `resolvedPadding`).
    let pad: EdgeInsets
    /// The positive part of the body's margin; a negative one moves the flow
    /// and does not narrow it (`StylePageRoots.marginInset`).
    let margin: EdgeInsets
    /// The negative part, which moves it (`StylePageRoots.marginOffset`).
    let shift: CGSize
    /// The width the body itself declares, if any (`UABlockMargin.canvasBodyWidth`).
    let bodyWidth: CGFloat?
    /// The body's minimum height in px (`StylePageRoots.bodyMinHeight`), and
    /// whether it counts without the padding (`box-sizing: content-box`).
    private(set) var bodyMinHeight: CGFloat? = nil
    let bodyIsContentBox: Bool

    /// The layout of one document's page.
    init(_ page: StylePageRoots, geometry: StylePageGeometry) {
        self.geometry = geometry
        let edge = page.bodyBorder?.insets ?? EdgeInsets()
        let inner = page.resolvedPadding
        pad = EdgeInsets(top: inner.top + edge.top, leading: inner.leading + edge.leading,
                         bottom: inner.bottom + edge.bottom, trailing: inner.trailing + edge.trailing)
        margin = StylePageRoots.marginInset(page.resolvedMargin)
        shift = StylePageRoots.marginOffset(page.resolvedMargin)
        if case .fixed = geometry.viewport { bodyIsContentBox = page.bodyIsContentBox(onPage: true) } else { bodyIsContentBox = page.bodyIsContentBox(onPage: false) }
        // A `border-box` width holds the border too (css-sizing-3 §3.3).
        let taken = bodyIsContentBox ? 0 : edge.leading + edge.trailing
        bodyWidth = UABlockMargin.canvasBodyWidth(page.document.components).map { max(0, $0 - taken) }
        bodyMinHeight = page.bodyMinHeight(viewportHeight: fixedViewportHeight)
    }

    /// The width the page is laid out in: the sheet without its frame.
    var icbWidth: CGFloat { WPTCanvas.icbExtent(canvasExtent: geometry.width, frame: geometry.frame) }

    /// The width of the top-level blocks.
    /// A px `width` on the body is that width itself (wave 57, L7 U1).
    var flowWidth: CGFloat {
        let padded = geometry.width - pad.leading - pad.trailing
        return bodyWidth ?? (padded - margin.leading - margin.trailing)
    }

    /// Where the first block starts, before its own margin.
    var flowOrigin: CGPoint {
        CGPoint(x: pad.leading + margin.leading + shift.width, y: pad.top + margin.top + shift.height)
    }

    /// The viewport's height. `measured` is the sheet's height once it is known.
    func viewportHeight(measured: CGFloat) -> CGFloat {
        switch geometry.viewport {
        case .fixed(let height):
            return height
        case .followsContentOnce:
            return WPTCanvas.icbExtent(canvasExtent: max(measured, geometry.minHeight), frame: geometry.frame)
        }
    }

    /// The viewport's height when it is given, nil when it follows the content.
    var fixedViewportHeight: CGFloat? {
        guard case .fixed(let height) = geometry.viewport else { return nil }
        return height
    }

    /// The height of the sheet part that lifted boxes are placed in: the first
    /// screen (CSS 2.1 §10.1, the initial containing block). nil = the whole
    /// sheet, which is the first screen when the viewport follows the content.
    var firstScreenHeight: CGFloat? { fixedViewportHeight.map { $0 + 2 * geometry.frame } }

    private var bodyPaddings: CGFloat { pad.top + pad.bottom - 2 * geometry.frame }

    /// The least height of the stack of blocks, so that the body gets its
    /// minimum height; nil without one.
    var flowMinHeight: CGFloat? {
        bodyMinHeight.map { bodyIsContentBox ? $0 : max(0, $0 - bodyPaddings) }
    }

    /// The body's border box around `flowHeight` px of blocks.
    func bodyHeight(flowHeight: CGFloat) -> CGFloat {
        bodyPaddings + max(flowMinHeight ?? 0, flowHeight)
    }

    /// The height of the sheet around `flowHeight` px of blocks.
    func pageHeight(flowHeight: CGFloat) -> CGFloat {
        let outside = 2 * geometry.frame + margin.top + margin.bottom
        return max(geometry.minHeight, outside + bodyHeight(flowHeight: flowHeight))
    }
}

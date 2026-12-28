//
//  StylePagePinned.swift
//  Page — wave 60 (step 7): the fixed boxes that stay on the screen while the
//  page scrolls (css-position-3 §3.1: their containing block is the viewport).
//
//  They lie in a layer OUTSIDE the scroller, so nobody reads the scroll offset
//  and nothing is drawn again while it changes. Twin: Compose StylePagePinned.kt.
//

import SwiftUI

enum StylePagePinned {

    /// The boxes lifted out of the flow, split into those the screen keeps and
    /// those that scroll with the page. FixedHoist has lifted a fixed box only
    /// when it has an inset and no transformed or clipping ancestor. One behind
    /// the blocks (`z-index` below 0) stays on the page, where it can lie behind
    /// them; under a clip path of the root all do, because the clip scrolls.
    static func partition(_ hoisted: [IRComponent], rootClips: Bool)
        -> (pinned: [IRComponent], page: [IRComponent]) {
        guard !rootClips else { return ([], hoisted) }
        var pinned: [IRComponent] = [], page: [IRComponent] = []
        for box in hoisted {
            let z = ItemPlacementExtractor.extract(from: box.properties).paint.zIndex ?? 0
            if FixedHoist.isFixed(box) && z >= 0 { pinned.append(box) } else { page.append(box) }
        }
        return (pinned, page)
    }
}

extension StylePageRoots {
    /// The lifted boxes of this page, for a page that pins or for one that does not.
    func lifted(_ hoisted: [IRComponent], pinsFixed: Bool) -> (pinned: [IRComponent], page: [IRComponent]) {
        guard pinsFixed else { return ([], hoisted) }
        return StylePagePinned.partition(hoisted, rootClips: RootCanvasClip.declaresRootClip(document.components))
    }
}

/// The pinned boxes, placed in the visible area and cut at its edge. Touches
/// beside a box go to the page below: nothing here but the boxes takes them.
struct StylePagePinnedLayer: View {
    let document: StylePageDocument
    let geometry: StylePageGeometry
    @Environment(\.displayScale) private var displayScale

    var body: some View {
        let _ = BorderPixelSnap.bind(displayScale: displayScale, wptCaptureMode: true, metrics: geometry.metrics)
        let page = StylePageRoots(document: document.ir, frame: geometry.frame)
        let layout = StylePageLayout(page, geometry: geometry)
        FixedHoistOverlay(components: document.pinnedBoxes, canvasFrame: geometry.frame)
            .frame(width: geometry.width, height: layout.firstScreenHeight)
            .clipped()
            .coordinateSpace(name: StylePageSpace.name)
            .modifier(StylePageRules(document: document.ir, layout: layout, measuredHeight: 0))
    }
}

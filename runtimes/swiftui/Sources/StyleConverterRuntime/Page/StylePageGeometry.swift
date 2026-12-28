//
//  StylePageGeometry.swift
//  Page — wave 60: every number that differs between the test pictures and an
//  app's page. StylePageCanvas has no second path: what is not here is the same
//  for both. Twin: Compose StylePageGeometry.kt.
//

import CoreGraphics

@_spi(Capture) public struct StylePageGeometry: Equatable {

    /// Where the viewport's height comes from (`vh`, and the box that boxes
    /// lifted out of the flow are placed in).
    @_spi(Capture) public enum Viewport: Equatable {
        /// The page is measured once and that height stays: the reference
        /// pictures are made this way. Wrong for a page whose size can change.
        case followsContentOnce
        /// A given height: what is visible at once.
        case fixed(CGFloat)
    }

    /// What happens to a box that hangs below the page's end.
    @_spi(Capture) public enum BottomEdge: Equatable {
        /// It is drawn: the reference pictures are never cropped there.
        case open
        /// It is cut with the page.
        case cut
    }

    /// The width of the whole sheet, its frame included.
    let width: CGFloat
    /// The white border of the test pictures, on all four sides.
    @_spi(Capture) public let frame: CGFloat
    /// The sheet is never lower than this.
    let minHeight: CGFloat
    let viewport: Viewport
    let bottomEdge: BottomEdge
    /// Fixed boxes stay on the screen while the page scrolls (StylePagePinned).
    let pinsFixed: Bool
    /// Whether borders snap to the screen's pixels or to the pictures'.
    let metrics: StylePageMetrics

    /// Whether these numbers make a page. A view is asked for its body before it
    /// has a place too, and an app may hand in what it does not know yet.
    var canBeDrawn: Bool {
        guard width.isFinite, width > 0, case .fixed(let height) = viewport else { return false }
        return height.isFinite && height >= 0
    }

    /// The test pictures. `tools/titan/capture-browser-ref.mjs` draws the
    /// references 390 wide with a 16 px frame and at least 600 high.
    @_spi(Capture) public static func capture(width: CGFloat = 390) -> StylePageGeometry {
        StylePageGeometry(width: width, frame: WPTCanvas.canvasFramePx, minHeight: 600,
                          viewport: .followsContentOnce, bottomEdge: .open, pinsFixed: false,
                          metrics: .reference)
    }

    /// An app's page that scrolls itself: at least as high as what is visible.
    static func page(width: CGFloat, visibleHeight: CGFloat) -> StylePageGeometry {
        StylePageGeometry(width: width, frame: 0, minHeight: visibleHeight,
                          viewport: .fixed(visibleHeight), bottomEdge: .cut, pinsFixed: true, metrics: .device)
    }

    /// A page inside a scroller of the app: as high as its content.
    static func host(width: CGFloat, viewportHeight: CGFloat) -> StylePageGeometry {
        StylePageGeometry(width: width, frame: 0, minHeight: 0,
                          viewport: .fixed(viewportHeight), bottomEdge: .cut, pinsFixed: false,
                          metrics: .device)
    }
}

//
//  StylePage.swift
//  Page — wave 60 (step 7): the view an app shows a whole document with.
//  It finds the page's width and height, scrolls it, keeps fixed boxes on the
//  screen and takes back what the screen round it hands down. The page itself is
//  drawn by StylePageCanvas, the one view the test pictures are made with.
//  Twin: Compose StylePage.kt.
//

import SwiftUI

/// Who scrolls the page.
public enum StylePageScrolling: Equatable, Sendable {
    /// The page fills the room it gets, scrolls by itself and keeps
    /// `position: fixed` boxes on the screen.
    case page
    /// The page is as high as its content and stands in a scroller of the app.
    /// `viewportHeight` is what is visible at once: `vh` counts from it. Fixed
    /// boxes scroll with the page, because it does not know where the app is.
    case host(width: CGFloat, viewportHeight: CGFloat)
}

/// What `prefers-color-scheme` and `light-dark()` answer. The page itself stays
/// white with black text unless the document colours it.
public enum StyleColorScheme: Sendable {
    case system, light, dark
}

/// Shows a whole document as a browser lays it out.
///
///     let page: StylePageDocument            // parsed once, outside body
///     var body: some View {
///         StylePage(page).background(page.canvasColor.ignoresSafeArea())
///     }
///
/// - `.page` needs a parent that gives it a height. Inside a `ScrollView` it
///   is 10 points high, and the log says so: use `.host(width:viewportHeight:)` there.
/// - Another document in the same view starts at its top.
/// - The text does not follow the phone's text size: letters would grow, line
///   boxes and line breaks would not.
/// - Form controls are drawn and take no input; links are not in the document.
/// - Only one page with fonts or pictures of its own can be on screen at a time.
/// - What a page cannot do is in the log, under the keys `page.…`.
public struct StylePage: View {
    private let document: StylePageDocument
    private let scrolling: StylePageScrolling
    private let scheme: StyleColorScheme
    @Environment(\.colorScheme) private var hostScheme
    @StateObject private var session = StylePageSession()

    public init(_ document: StylePageDocument, scrolling: StylePageScrolling = .page, colorScheme: StyleColorScheme = .system) {
        self.document = document
        self.scrolling = scrolling
        scheme = colorScheme
    }

    public var body: some View {
        Group {
            switch scrolling {
            case .page:
                GeometryReader { room in
                    let _ = checkHeight(room.size)
                    sheet(.page(width: room.size.width, visibleHeight: room.size.height))
                }
            case .host(let width, let viewportHeight):
                sheet(.host(width: width, viewportHeight: viewportHeight))
            }
        }
        // Another document is another page: it starts at its top, with no memory of this one.
        .id(document.serial)
        .modifier(StylePageReset(colorScheme: used))
        .onAppear { session.appear(document) }
    }

    private var used: ColorScheme {
        switch scheme {
        case .system: return hostScheme
        case .light: return .light
        case .dark: return .dark
        }
    }

    /// SwiftUI gives a view 10 points where the parent has no height to give. No phone shows a page in that.
    private func checkHeight(_ room: CGSize) {
        guard room.width > 0, abs(room.height - 10) < 0.01 else { return }
        document.logOnce(.noHeight, "the page got no height from its parent (a ScrollView?) and is 10 points high; give it one, or use .host(width:viewportHeight:)")
    }

    @ViewBuilder
    private func sheet(_ geometry: StylePageGeometry) -> some View {
        if !geometry.canBeDrawn {
            let _ = document.logOnce(.noSize, "no width to draw in, or no height a screen can have; nothing is drawn")
            Color.clear.frame(width: 0, height: 0)
        } else {
            // Before the first text is measured, and once per document.
            let _ = session.show(document, geometry, prefersDark: used == .dark)
            shown(geometry)
        }
    }

    @ViewBuilder
    private func shown(_ geometry: StylePageGeometry) -> some View {
        if geometry.pinsFixed {
            ScrollView(.vertical) { canvas(geometry).environment(\.fixedPictureSpace, StylePageSpace.window) }
                .coordinateSpace(name: StylePageSpace.window)
                .overlay(alignment: .topLeading) {
                    if !document.pinnedBoxes.isEmpty {
                        StylePagePinnedLayer(document: document, geometry: geometry).id(session.generation)
                    }
                }
        } else {
            // The sheet's own corner: nobody tells the page how far the app's scroller is.
            canvas(geometry).environment(\.fixedPictureSpace, StylePageSpace.name)
        }
    }

    /// Made again when the page's own files came back (`StylePageSession.appear`).
    private func canvas(_ geometry: StylePageGeometry) -> some View {
        StylePageCanvas(document: document.ir, geometry: geometry).id(session.generation)
    }
}

/// What a page on the screen does once and not at every look at its body.
@MainActor
final class StylePageSession: ObservableObject {
    /// Counts how often the page's files came back after another page had them.
    @Published private(set) var generation = 0
    private var shown: Int?

    /// Before the page is drawn: its faces, its files, and what it cannot do.
    func show(_ document: StylePageDocument, _ geometry: StylePageGeometry, prefersDark: Bool) {
        guard shown != document.serial else { return }
        let before = shown
        shown = document.serial
        BundledInter.register()
        StylePageAssetOwner.install(document, before: before)
        let surface = MediaQueryEvaluator.Environment(surfaceWidthPx: Double(geometry.width), prefersDark: prefersDark)
        for (refusal, message) in StylePageRefusal.found(in: document.ir, pinsFixed: geometry.pinsFixed, surface) {
            document.logOnce(refusal, message)
        }
    }

    /// The page is in front again: another one may have taken the registries.
    func appear(_ document: StylePageDocument) {
        if StylePageAssetOwner.install(document) { generation += 1 }
    }
}

//
//  FixedBackground.swift
//  StyleEngine/background — wave 60, round 8.
//
//  `background-attachment: fixed` (css-backgrounds-3 §2.5): the image is placed and sized in the viewport, and the box is a
//  window on it. The place of the box in its window is known only where it is drawn, so the view asks there. Only where a
//  page says how large its viewport is; a box elsewhere keeps its image.
//
//  Inside a transformed element the viewport has no meaning, and `fixed` is `scroll` there: `applied` takes the word away
//  where the document is read.
//
//  Twin: FixedBackground.kt on Compose.
//

import SwiftUI

enum FixedBackground {

    static func applied(_ root: IRComponent) -> IRComponent { concerns(root) ? walk(root, moved: false) : root }

    private static func concerns(_ c: IRComponent) -> Bool {
        c.properties.contains { $0.type == "BackgroundAttachment" } || (c.children ?? []).contains(where: concerns)
    }

    private static func walk(_ c: IRComponent, moved outer: Bool) -> IRComponent {
        let moved = outer || TransformContainingBlock.establishes(c.properties)
        let out = moved ? c.withProperties(c.properties.filter { $0.type != "BackgroundAttachment" || !isFixed($0) }) : c
        return out.withChildren(out.children.map { $0.map { walk($0, moved: moved) } })
    }

    private static func isFixed(_ p: IRProperty) -> Bool {
        BackgroundAttachmentExtractor.extract(from: [p])?.layers.contains(.fixed) == true
    }

    /// The insets from a box at `frame` of its canvas to the viewport, `size` big and `band` px in from the canvas's corner.
    static func insets(_ frame: CGRect, _ size: CGSize, band: CGFloat) -> EdgeInsets {
        EdgeInsets(top: band - frame.minY, leading: band - frame.minX,
                   bottom: frame.maxY - band - size.height, trailing: frame.maxX - band - size.width)
    }
}

/// A background layer whose positioning area is the viewport.
struct FixedBackgroundView<Content: View>: View {
    let content: (EdgeInsets?) -> Content
    @Environment(\.styleViewport) private var viewport
    /// The white band the test pictures have around their page.
    @Environment(\.backdropPageFrame) private var band
    @Environment(\.fixedPictureSpace) private var space

    var body: some View {
        if let viewport {
            GeometryReader { here in
                let place: CGRect = here.frame(in: .named(space))
                content(FixedBackground.insets(place, CGSize(width: viewport.width, height: viewport.height), band: band))
            }
        } else { content(nil) }
    }
}

/// Where the viewport is: the sheet's corner, as in a test picture and in a scroller of the app (nobody tells the page how
/// far that one has scrolled), or the screen a page scrolls in by itself (StylePage).
private struct FixedPictureSpaceKey: EnvironmentKey { static let defaultValue: String = BackdropCanvas.spaceName }

extension EnvironmentValues {
    var fixedPictureSpace: String {
        get { self[FixedPictureSpaceKey.self] }
        set { self[FixedPictureSpaceKey.self] = newValue }
    }
}

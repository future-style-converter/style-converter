//
//  StylePageRefusal.swift
//  Page — wave 60: what a page cannot do, said once per document in the log.
//  The keys are the same on both phones. Twin: Compose StylePageRefusal.kt.
//

import CoreGraphics

/// The log keys. One more, `page.body-box-unresolved`, is written by
/// StylePageOwnedBody, which reads those values.
enum StylePageRefusal: String, CaseIterable {
    case fixedNotPinned = "page.fixed-not-pinned"
    case sticky = "page.sticky"
    case stickyOrder = "page.sticky-order"
    case backdropFilter = "page.backdrop-filter"
    case bodyMaxWidth = "page.body-max-width"
    case assetsReplaced = "page.assets-replaced"
    case noSize = "page.no-size"
    case noHeight = "page.no-height"

    /// What an app's page draws otherwise than the document says, with the line
    /// for the log. `pinsFixed` is false for a page inside a scroller of the app; `surface` answers its media blocks.
    static func found(in document: IRDocument, pinsFixed: Bool,
                      _ surface: MediaQueryEvaluator.Environment = .init()) -> [(refusal: StylePageRefusal, message: String)] {
        var out: [(refusal: StylePageRefusal, message: String)] = []
        let boxes = shown(document.components)

        let fixed = boxes.filter(FixedHoist.isFixed)
        if !fixed.isEmpty {
            let page = StylePageRoots(document: document, frame: 0)
            let pinned = Set(page.lifted(page.splitRoots.hoisted, pinsFixed: pinsFixed).pinned.map(\.id))
            let left = fixed.filter { !pinned.contains($0.id) }
            if !left.isEmpty {
                let why = pinsFixed ? "no inset, z-index below 0, or under a transform or a clip" : "the app scrolls, the page does not know where"
                out.append((.fixedNotPinned, "\(left.count) fixed box(es) scroll with the page: \(why)"))
            }
        }
        if let message = StickyRefusal.message(StickyRefusal.found(in: document.components, surface, pageScrolls: pinsFixed)) {
            out.append((.sticky, message))
        }
        let covered = pinsFixed ? StickyPaint.covered(document.components, PlacedInForce(surface: surface)) : 0
        if covered > 0 { out.append((.stickyOrder, "\(covered) positioned box(es) are drawn under a sticky box")) }
        if BackdropCapture.needsTwoPass(boxes.map(withoutChildren)) {
            out.append((.backdropFilter, "backdrop-filter needs a second drawing pass; the boxes are drawn without it"))
        }
        let body = document.components.first { $0.meta?.role == "body-root" }
        if let body, StylePageRoots.standsForItsSiblings(body),
           body.properties.contains(where: { ($0.type == "MaxWidth" || $0.type == "MaxInlineSize") && !isNone($0.data) }) {
            out.append((.bodyMaxWidth, "max-width of the body is ignored"))
        }
        return out
    }

    /// Every box of the tree that is drawn at all.
    private static func shown(_ roots: [IRComponent]) -> [IRComponent] {
        roots.flatMap { box -> [IRComponent] in
            let display = box.properties.last { $0.type == "Display" }?.data.stringValue
            return display?.uppercased() == "NONE" ? [] : [box] + shown(box.children ?? [])
        }
    }

    private static func isNone(_ data: IRValue) -> Bool {
        (data.stringValue ?? data["type"]?.stringValue)?.lowercased() == "none"
    }

    private static func withoutChildren(_ box: IRComponent) -> IRComponent {
        IRComponent(id: box.id, name: box.name, properties: box.properties, selectors: nil, media: nil,
                    children: nil, slot: nil, text: nil, pseudos: nil, meta: nil)
    }
}

extension StylePageDocument {
    /// Writes the line the first time this document meets the limit.
    func logOnce(_ refusal: StylePageRefusal, _ message: String) {
        PropertyTracker.logOnce(key: "\(refusal.rawValue):\(serial)", message: "\(refusal.rawValue): \(message)")
    }
}

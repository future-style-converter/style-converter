//
//  StylePageOwnedBody.swift
//  Page — wave 60: one owner for the body's padding and minimum height.
//
//  The converter writes the body as an empty component and the page's blocks as
//  its SIBLINGS. The sheet pads the flow by the body's padding, but the empty
//  component was still drawn as the first block with that padding and with its
//  minimum height: `body { padding: 10px }` put 20 px too much above the page,
//  `min-height: 100vh` a whole empty screen. The margin has had one owner since
//  wave 52 (`UABlockMargin.withCanvasOwnedBodyMargin`); this is the same rule for
//  the rest of the body's box. Twin: Compose StylePageOwnedBody.kt.
//

import CoreGraphics

extension StylePageRoots {

    private static let paddingSides = ["PaddingTop", "PaddingRight", "PaddingBottom", "PaddingLeft"]
    private static let minHeights: Set<String> = ["MinHeight", "MinBlockSize"]
    /// On a page all four are the visible height: it has no bars that come and go.
    private static let viewportUnits: Set<String> = ["VH", "SVH", "LVH", "DVH"]

    /// The body when the sheet draws its box: an empty component that stands
    /// for the box round its siblings. A body with children, text, generated
    /// text or a height of its own is a real box and keeps everything.
    private var ownedBody: IRComponent? {
        guard let body = document.components.first(where: { $0.meta?.role == "body-root" }),
              Self.standsForItsSiblings(body) else { return nil }
        return body
    }

    static func standsForItsSiblings(_ body: IRComponent) -> Bool {
        guard (body.children ?? []).isEmpty, (body.text ?? "").isEmpty else { return false }
        // `*::before { box-sizing: … }` reaches the body too, but makes no box.
        for box in ["before", "after"] where body.pseudos?[box]?["properties"]?["content"] != nil { return false }
        return !body.properties.contains {
            ($0.type == "Height" || $0.type == "BlockSize") && $0.data.stringValue?.lowercased() != "auto"
        }
    }

    /// `roots` with the body's box left to the sheet: without the padding sides
    /// `resolvedPadding` could read, and without its minimum height. A side it
    /// could not read stays on the component, as an unread margin does.
    func withCanvasOwnedBodyBox(_ roots: [IRComponent]) -> [IRComponent] {
        guard let body = ownedBody else { return roots }
        logUnresolved(body)
        let hasBorder = bodyBorder != nil
        let isOwned = { (p: IRProperty) -> Bool in
            Self.minHeights.contains(p.type) || Self.isOwnedPadding(p) || (hasBorder && Self.isBorder(p))
        }
        let kept = body.properties.filter { !isOwned($0) }
        guard kept.count != body.properties.count else { return roots }
        return roots.map { root in
            guard root.meta?.role == "body-root" else { return root }
            return root.withProperties(root.properties.filter { !isOwned($0) })
        }
    }

    /// The minimum height of the body's box in px, nil when there is none.
    /// `viewportHeight` is the FIXED viewport's. In a test picture (nil) a `vh`
    /// value is ignored: there the viewport is measured from the page itself,
    /// which would push itself longer.
    func bodyMinHeight(viewportHeight: CGFloat?) -> CGFloat? {
        guard let data = ownedBody?.properties.last(where: { Self.minHeights.contains($0.type) })?.data else { return nil }
        if let px = Self.px(data) { return max(0, px) }
        guard let share = Self.viewportShare(data), let viewportHeight else { return nil }
        return max(0, share / 100 * viewportHeight)
    }

    /// In a test picture the body counts as `border-box`, like the reference pages, unless it says `content-box`
    /// (the rule of `UABlockMargin.canvasBodyWidth`). On a page (wave 64) the initial value counts, `content-box`
    /// (css-sizing-3 §3.3): `body { padding: 20px; min-height: 100vh }` is 40px higher than the screen.
    func bodyIsContentBox(onPage: Bool) -> Bool {
        let sizing = (ownedBody?.properties.last { $0.type == "BoxSizing" }?.data.stringValue ?? "").uppercased()
        return onPage ? !sizing.contains("BORDER") : sizing.contains("CONTENT")
    }

    // MARK: - reading the wire

    /// The two absolute shapes `resolvedPadding` reads.
    private static func px(_ data: IRValue) -> CGFloat? {
        (data["px"]?.doubleValue ?? data["original"]?["px"]?.doubleValue).map { CGFloat($0) }
    }

    private static func isOwnedPadding(_ property: IRProperty) -> Bool {
        paddingSides.contains(property.type) && px(property.data) != nil
    }

    /// N of `N vh`.
    private static func viewportShare(_ data: IRValue) -> CGFloat? {
        guard let original = data["original"], let unit = original["u"]?.stringValue,
              viewportUnits.contains(unit.uppercased()) else { return nil }
        return original["v"]?.doubleValue.map { CGFloat($0) }
    }

    private func logUnresolved(_ body: IRComponent) {
        let unread = body.properties.filter { p in
            if Self.paddingSides.contains(p.type) { return Self.px(p.data) == nil }
            return Self.minHeights.contains(p.type) && Self.px(p.data) == nil && Self.viewportShare(p.data) == nil
        }
        guard !unread.isEmpty else { return }
        let names = unread.map(\.type).joined(separator: ", ")
        PropertyTracker.logOnce(key: "page.body-box-unresolved:\(body.id)",
            message: "page.body-box-unresolved: \(names) of the body is not a plain px value; the page cannot use it")
    }
}

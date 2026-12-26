//
//  MulticolRunStrip.swift
//  StyleEngine/columns — wave 57 lane L7 (U2-strip-per-column).
//
//  Text, block, text directly inside a multicol container. All three are one
//  strip that the columns cut (css-multicol-1 §2, css-break-3 §4). Until this
//  file iOS stacked them in column one and Compose gave each its own column
//  (css-break block-max-height-001 to 003b, block-min-height-001 and 001b).
//
//  `resolve` admits the shape and proves every height from the IR, because
//  the clones per column are composed before any layout has run. The list of
//  admitted properties is an ALLOW-list: what nobody thought of keeps the old
//  render. MulticolStripBalance has the geometry. Compose twin:
//  MulticolRunStrip.kt, same admission rows in both test suites.
//

// CoreGraphics for the window rectangles.
import CoreGraphics
// Foundation for the white-space trim.
import Foundation

/// The admitted content of one container.
struct MulticolRunStrip {
    /// The strip items in `meta.runs` order: also the order in which
    /// `contentOrPlaceholder(interleaveRuns: true)` emits its subviews.
    let items: [MulticolStripBalance.Item]
    /// The container's children to compose: a child with `min-height` or
    /// `max-height` carries the used height as `height` instead.
    let children: [IRComponent]

    /// Declarations of the container that leave its lines as plain, whole,
    /// horizontal lines of one height.
    private static let containerProperties: Set<String> = [
        "ColumnCount", "ColumnGap", "BackgroundColor", "Color", "Width", "Height",
        "FontSize", "FontFamily", "LineHeight",
        "MarginTop", "MarginRight", "MarginBottom", "MarginLeft",
        "PaddingTop", "PaddingRight", "PaddingBottom", "PaddingLeft",
    ]

    /// The strip of `container`, or nil when it is another shape.
    ///
    /// - Parameter properties: the container's resolved list (inherited text
    ///   properties included: an inherited `word-break` counts too).
    static func resolve(_ container: IRComponent, properties: [IRProperty]) -> MulticolRunStrip? {
        // Cheap facts first: almost every component stops here.
        guard let runs = container.meta?.runs, let children = container.children, !children.isEmpty,
              properties.contains(where: { $0.type == "ColumnCount" }),
              properties.allSatisfy({ containerProperties.contains($0.type) }),
              container.pseudos == nil, container.meta?.markerText == nil
        else { return nil }
        // One used line height for every run, in px.
        guard let fontPx = px(properties, "FontSize"),
              let linePx = lineHeightPx(properties, fontPx: fontPx) else { return nil }
        var items: [MulticolStripBalance.Item] = []
        var composed: [IRComponent] = []
        for run in runs {
            if let text = run.text {
                // One plain word has no break point inside: one line, always.
                guard isOneWord(text) else { return nil }
                items.append(.init(flowPx: linePx, inkPx: linePx, isLine: true))
            } else {
                // The children in their own order, each exactly once.
                guard composed.count < children.count else { return nil }
                let child = children[composed.count]
                guard run.child == child.name || run.child == child.id,
                      let sized = withUsedHeight(child, fontPx: fontPx),
                      let e = MulticolInkExtent.extent(of: sized, lineWidthPx: 0, fontSizePx: fontPx)
                else { return nil }
                items.append(.init(flowPx: e.flowPx, inkPx: e.inkPx, isLine: false))
                composed.append(sized)
            }
        }
        // Without text it is the children-only shape MulticolSlicePlan owns.
        guard composed.count == children.count, items.contains(where: \.isLine) else { return nil }
        return MulticolRunStrip(items: items, children: composed)
    }

    /// The windows over the strip, or nil when a line sits on a column edge.
    func plan(in box: MulticolCaptureBox) -> MulticolSlicePlan? {
        // Always balanced: `resolve` refuses `column-fill` and `continue`.
        guard let strip = MulticolStripBalance.plan(
            items, columnCount: box.used.count, heightPx: box.heightPx) else { return nil }
        let w = box.used.widthPx, h = strip.columnHeightPx
        let windows = strip.columnStartsPx.enumerated().map { k, start in
            let x = Double(k) * (w + box.gapPx)
            return FragmentGeometry.Fragment(
                columnIndex: k, clipRect: CGRect(x: x, y: 0, width: w, height: h),
                translate: CGSize(width: x, height: -start))
        }
        return MulticolSlicePlan(
            offsetsPx: strip.offsetsPx, windows: windows,
            // A declared height stays the box height when the columns are shorter.
            blockSizePx: box.heightPx ?? h, columnWidthPx: w,
            // A word wider than its column overflows it on one line.
            itemWidthsPx: items.map { $0.isLine ? box.widthPx : w },
            // That overflow paints up to the middle of the gap.
            inlineOverhangPx: box.gapPx / 2)
    }

    /// `child` with its used content height declared, when `min-height` or
    /// `max-height` decide it (CSS 2.1 §10.7); `child` itself without them;
    /// nil when the answer needs a layout pass.
    static func withUsedHeight(_ child: IRComponent, fontPx: Double) -> IRComponent? {
        let clamps: Set<String> = ["MinHeight", "MaxHeight"]
        guard child.properties.contains(where: { clamps.contains($0.type) }) else { return child }
        // Under the initial `content-box` both clamp the content height.
        guard !child.properties.contains(where: { $0.type == "BoxSizing" }) else { return nil }
        let bare = child.properties.filter { !clamps.contains($0.type) }
        // The content height the box would have without the two clamps.
        guard let free = MulticolInkExtent.contentHeightPx(
            of: rebuilt(child, bare), lineWidthPx: 0, fontSizePx: fontPx) else { return nil }
        var used = free
        // Keywords and percentages are not px: no answer. Minimum wins.
        for type in ["MaxHeight", "MinHeight"] where child.properties.contains(where: { $0.type == type }) {
            guard let limit = px(child.properties, type) else { return nil }
            used = type == "MaxHeight" ? min(used, limit) : max(used, limit)
        }
        return MulticolCloneDecoration.fragmentChild(rebuilt(child, bare), declaredHeightPx: CGFloat(used))
    }

    /// The same component with another property list.
    private static func rebuilt(_ c: IRComponent, _ properties: [IRProperty]) -> IRComponent {
        IRComponent(id: c.id, name: c.name, properties: properties, selectors: c.selectors, media: c.media,
                    children: c.children, slot: c.slot, text: c.text, pseudos: c.pseudos, meta: c.meta,
                    variables: c.variables)
    }

    /// The px of the last declaration of a length, or nil.
    private static func px(_ properties: [IRProperty], _ type: String) -> Double? {
        properties.last { $0.type == type }?.data["px"]?.doubleValue
    }

    /// The used line height: a number times the font size, or px. `normal`
    /// (absent) depends on the font and is no proof.
    private static func lineHeightPx(_ properties: [IRProperty], fontPx: Double) -> Double? {
        guard let data = properties.last(where: { $0.type == "LineHeight" })?.data else { return nil }
        if let factor = data["multiplier"]?.doubleValue { return factor * fontPx }
        return data["px"]?.doubleValue
    }

    /// ASCII letters and digits only, white space around them aside: no
    /// hyphen, soft break or CJK break point can hide in there.
    private static func isOneWord(_ text: String) -> Bool {
        let word = text.trimmingCharacters(in: .whitespacesAndNewlines)
        return !word.isEmpty && word.allSatisfy { $0.isASCII && ($0.isLetter || $0.isNumber) }
    }
}

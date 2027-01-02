//
//  PageBodyMargin.swift
//  Page — wave 64: the margin of <body> and that of its first block are one.
//
//  `body { margin: 20px }` with an <h1> on top: a browser keeps the larger of the two margins above the title, not their
//  sum, because nothing stands between them (CSS 2.1 §8.3.1, "top margin of a box and top margin of its first in-flow
//  child"). The phones added them up, so an app's page began too low. The test pictures have a frame around the body, a
//  padding, which keeps the margins apart: nothing changes there. Compose twin: PageBodyMargin.kt.
//

import CoreGraphics

enum PageBodyMargin {

    private static let plainProperties: Set<String> = ["Float", "ColumnCount", "ColumnWidth", "Contain"]

    /// The body's margins that meet those of the first and the last of `flow`, its blocks; 0 where they stay apart.
    /// - Parameter framed: the page has a frame, padding or border at its top or bottom edge.
    static func meeting(_ flow: [IRComponent], body: IRComponent?, top: CGFloat, bottom: CGFloat,
                        framed: (top: Bool, bottom: Bool), hasMinHeight: Bool) -> (above: CGFloat, below: CGFloat) {
        guard let body, isPlainBlock(body) else { return (0, 0) }
        // Floats and placed boxes are not in the flow: the margin of the block after them still meets the body's (§9.3, §9.5).
        let blocks = flow.filter { $0.id != body.id && !isFloat($0) && !ComponentRenderer.isOutOfFlow($0) }
        // A minimum height ends the body below its last block (§8.3.1: both margins meet only under `height: auto`).
        return (framed.top || !isBlock(blocks.first) ? 0 : top,
                framed.bottom || hasMinHeight || !isBlock(blocks.last) ? 0 : bottom)
    }

    /// `plans` for a body whose margins meet others: its own empty box, the first of `flow`, lets them through.
    static func letThrough(_ plans: [UABlockMargin.RootStackMargin], _ flow: [IRComponent],
                           _ meeting: (above: CGFloat, below: CGFloat)) -> [UABlockMargin.RootStackMargin] {
        guard meeting != (0, 0), plans.count == flow.count, let at = flow.firstIndex(where: { $0.meta?.role == "body-root" }) else { return plans }
        var open = plans
        open[at] = UABlockMargin.RootStackMargin(top: 0, bottom: 0, stripDeclared: plans[at].stripDeclared, marginTransparent: true)
        return open
    }

    /// A body whose inside is not closed off: §8.3.1 keeps the margins of a box that lays out its own content for itself.
    private static func isPlainBlock(_ body: IRComponent) -> Bool {
        let display = keyword(body, "Display")
        guard display.isEmpty || display == "BLOCK" else { return false }
        return !body.properties.contains { plainProperties.contains($0.type) && !["NONE", "AUTO"].contains(keyword($0)) }
            && !["ABSOLUTE", "FIXED"].contains(keyword(body, "Position"))
    }

    /// A box on a line keeps its margins to itself: by its `display`, or by its tag (`<img>`) when none is written.
    private static func isBlock(_ root: IRComponent?) -> Bool {
        guard let root else { return false }
        return !BlockMarginRun.isInline(root, MarginCollapse.rawDisplayKeyword(root)) && !keyword(root, "Display").hasPrefix("INLINE")
    }

    private static func isFloat(_ root: IRComponent) -> Bool { !["", "NONE"].contains(keyword(root, "Float")) }

    private static func keyword(_ box: IRComponent, _ type: String) -> String {
        box.properties.last { $0.type == type }.map { keyword($0) } ?? ""
    }

    private static func keyword(_ property: IRProperty) -> String {
        (property.data.stringValue ?? property.data["type"]?.stringValue ?? "").uppercased().replacingOccurrences(of: "-", with: "_")
    }
}

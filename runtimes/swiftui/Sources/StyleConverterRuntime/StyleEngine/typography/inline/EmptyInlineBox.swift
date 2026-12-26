//
//  EmptyInlineBox.swift — wave 59 (lane L4)
//
//  An inline box with padding or borders and nothing on its line, alone in its block. CSS 2.1 §9.4.2: its edges make a
//  line box; §10.6.1 and §10.8.1: the line is as high as `line-height` and the vertical edges move nothing. It was drawn
//  as a block: filter-effects/backdrop-filter-backdrop-root-clip-path-2 (`display: inline; padding: 100px`, only an
//  absolute child) made its parent 400 px high where Chrome has 220.
//
//  The box becomes a block of the content area with zero content width, pulled over the line's edges by negative margins,
//  inside a block that keeps those margins to itself.
//  Twin of Compose typography/inline/EmptyInlineBox.kt. LoneInlineBox does the same for a box with text.
//

import SwiftUI

enum EmptyInlineBox {

    /// Tags that draw something of their own without text or children.
    private static let replaced: Set<String> = [
        "img", "input", "button", "select", "textarea", "video", "canvas", "svg", "iframe", "object", "br", "wbr",
    ]

    /// Has no effect on an inline box (§10.3.1, §10.6.1, §8.3), or is replaced by the numbers below.
    private static let dropped: Set<String> = [
        "Display", "Width", "Height", "MinWidth", "MinHeight", "MaxWidth", "MaxHeight", "BoxSizing",
        "MarginTop", "MarginBottom",
    ]

    /// `parent` with its only child, such a box, as a block; nil for every other parent.
    static func resolve(_ parent: IRComponent, inherited: [IRProperty],
                        face: LoneInlineBox.Face = LoneInlineBox.registered) -> IRComponent? {
        guard let kids = parent.children, kids.count == 1, let c = kids.first,
              (parent.text ?? "").isEmpty, (c.text ?? "").isEmpty, c.pseudos == nil,
              !replaced.contains(c.meta?.sourceTag ?? ""), InlineTagShrinkToFit.isInlineLevel(c),
              !leavesFlow(c), (c.children ?? []).allSatisfy(leavesFlow) else { return nil }
        if let display = ClampReads.keyword(parent.properties, "Display"),
           !["block", "flow-root", "list-item"].contains(display) { return nil }          // no line boxes
        guard let box = boxed(c, merged(inherited, parent.properties), face) else { return nil }
        return parent.withChildren([box])
    }

    private static func boxed(_ c: IRComponent, _ down: [IRProperty], _ face: LoneInlineBox.Face) -> IRComponent? {
        let style = merged(down, c.properties)
        guard !LineHeightNormal.isDeclaredNormal(style),
              let top = edge(c, "Top"), let bottom = edge(c, "Bottom"),
              let left = edge(c, "Left"), let right = edge(c, "Right"),
              // §9.4.2: without any edge there is no line box at all, and the element is nothing.
              top + bottom + left + right > 0,
              let strutFont = ClampReads.fontPx(down, parent: 16),
              let font = ClampReads.fontPx(c.properties, parent: strutFont),
              let line = lineBox(style, font), let strut = lineBox(down, strutFont),
              // The line is never lower than the parent's own style asks for (the strut); a lower box is not placed here.
              line >= strut, let area = face(style, font)?.area else { return nil }
        // §10.8.1: half the leading above, Blink floors it.
        let half = ((line - area) / 2).rounded(.down)
        let used = [IRProperty(type: "Display", data: .string("BLOCK")),
                    px("Width", 0), px("Height", area),
                    px("MarginTop", half - top), px("MarginBottom", line - area - half - bottom)]
        let inner = c.withProperties(c.properties.filter { !dropped.contains($0.type) } + used)
        return IRComponent(id: c.id + "-line", name: c.name + "-line",
                           properties: [IRProperty(type: "Display", data: .string("FLOW_ROOT"))],
                           selectors: nil, media: nil, children: [inner], slot: c.slot, text: nil, pseudos: nil, meta: nil)
    }

    private static func leavesFlow(_ c: IRComponent) -> Bool {
        let position = ClampReads.keyword(c.properties, "Position")
        if position == "absolute" || position == "fixed" { return true }
        return (ClampReads.keyword(c.properties, "Float") ?? "none") != "none"
    }

    private static func lineBox(_ style: [IRProperty], _ font: CGFloat) -> CGFloat? {
        let root = LineClampRootMetrics(fontSizePx: font, declaredLineHeightPx: nil, lineBoxPx: font,
                                        whiteSpace: nil, declaredMultiplier: nil)
        return LineClampChildMetrics.lineBoxPx(style, fontSizePx: font, root: root)
    }

    /// Padding and border of one side in px; nil when one is of unknown length.
    private static func edge(_ c: IRComponent, _ side: String) -> CGFloat? {
        var sum: CGFloat = 0
        for type in ["Padding\(side)", "Border\(side)Width"] {
            guard let data = c.properties.last(where: { $0.type == type })?.data else { continue }
            guard let v = ClampReads.px(data) else { return nil }
            sum += v
        }
        return sum
    }

    private static func px(_ type: String, _ v: CGFloat) -> IRProperty {
        IRProperty(type: type, data: .object(["px": .double(Double(v))]))
    }

    private static func merged(_ inherited: [IRProperty], _ own: [IRProperty]) -> [IRProperty] {
        inherited.filter { i in !own.contains { $0.type == i.type } } + own
    }
}

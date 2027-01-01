//
//  EmptyInlineBox.swift — wave 59 (lane L4)
//
//  An inline box with edges and nothing on its line, alone in its block. CSS 2.1 §9.4.2: a padding, a border or a margin
//  makes a line box; Chrome takes only the edges ALONG the line (left, right), and so does this file. §10.6.1 and
//  §10.8.1: the line is as high as `line-height` and the vertical edges move nothing. It was drawn
//  as a block: filter-effects/backdrop-filter-backdrop-root-clip-path-2 (`display: inline; padding: 100px`, only an
//  absolute child) made its parent 400 px high where Chrome has 220.
//
//  The box becomes a block of the content area with zero content width, pulled over the line's edges by negative margins,
//  inside a block that keeps those margins to itself. With edges above and below alone there is no line: the box paints
//  nothing, and only what is taken out of the flow inside it stays.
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

    private static let holding: Set<String> = [
        "Transform", "Translate", "Rotate", "Scale", "Perspective", "WillChange", "Contain", "Opacity", "ClipPath",
        "MaskImage", "Filter", "BackdropFilter", "MixBlendMode",
    ]

    private static let insets: Set<String> = ["Top", "Right", "Bottom", "Left"]

    /// What a box without a line does not paint or take up.
    private static let ink = ["Padding", "Border", "Background", "Outline", "BoxShadow"]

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
              let left = edge(c, "Left"), let right = edge(c, "Right") else { return nil }
        if left + right <= 0, !hasMargin(c, "Left"), !hasMargin(c, "Right") {
            // No line. A block without any edge is empty as it is.
            return top + bottom > 0 ? withoutLine(c) : nil
        }
        guard let strutFont = ClampReads.fontPx(down, parent: 16),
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
        // The margins move the box, not what is placed elsewhere: absolute children it does not hold go before it,
        // where the line starts, with what they inherit from it.
        let lifted = holdsChildren(c) ? [] : (c.children ?? []).filter(isAbsolute)
        var boxes = [inner]
        var handed = [IRProperty(type: "Display", data: .string("FLOW_ROOT"))]
        if !lifted.isEmpty {
            let kept = (c.children ?? []).filter { !isAbsolute($0) }
            boxes = lifted.map(overTheLine)
            boxes.append(inner.withChildren(kept.isEmpty ? nil : kept))
            handed.append(contentsOf: InheritedText.inheritable(from: c.properties))
        }
        return IRComponent(id: c.id + "-line", name: c.name + "-line",
                           properties: handed,
                           selectors: nil, media: nil, children: boxes, slot: c.slot, text: nil, pseudos: nil, meta: nil).made
    }

    /// The place of a box that made no line: nothing high, nothing wide, no ink.
    private static func withoutLine(_ c: IRComponent) -> IRComponent {
        let kept = c.properties.filter { p in
            !dropped.contains(p.type) && !ink.contains { p.type.hasPrefix($0) }
        }
        let used = [IRProperty(type: "Display", data: .string("BLOCK")), px("Width", 0), px("Height", 0)]
        return c.withProperties(kept + used)
    }

    /// Is there a margin on that side? Its length does not matter; `auto` is 0 on an inline box (§10.3.1).
    private static func hasMargin(_ c: IRComponent, _ side: String) -> Bool {
        let type = "Margin" + side
        guard let data = c.properties.last(where: { $0.type == type })?.data else { return false }
        if let length = ClampReads.px(data) { return length != 0 }
        return ClampReads.keyword(c.properties, type) != "auto"
    }

    /// Is the box the containing block of its absolute children, or drawn as one picture with them?
    private static func holdsChildren(_ c: IRComponent) -> Bool {
        if (ClampReads.keyword(c.properties, "Position") ?? "static") != "static" { return true }
        return c.properties.contains { holding.contains($0.type) }
    }

    /// A box without an inset stays in this block (one with an inset goes to the page) and is painted over it
    /// (Appendix E step 8), though it stands before it. The order counts inside the block alone.
    private static func overTheLine(_ c: IRComponent) -> IRComponent {
        if c.properties.contains(where: { insets.contains($0.type) || $0.type == "ZIndex" }) { return c }
        let over = IRProperty(type: "ZIndex", data: .object(["value": .double(1)]))
        return c.withProperties(c.properties + [over])
    }

    private static func isAbsolute(_ c: IRComponent) -> Bool {
        let position = ClampReads.keyword(c.properties, "Position")
        return position == "absolute" || position == "fixed"
    }

    private static func leavesFlow(_ c: IRComponent) -> Bool {
        if isAbsolute(c) { return true }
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

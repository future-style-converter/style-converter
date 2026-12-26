//
//  RootFloatOverhang.swift
//
//  Wave 58 (lane L8, U3) — a float that hangs below its page-level parent narrows
//  the flow-root of the NEXT page-level box. Twin of Compose layout/
//  RootFloatOverhang.kt.
//
//  CSS 2.1 §10.6.3: a float does not count for its parent's auto height, so it can
//  reach below the parent. §9.5: the border box of a box that establishes a block
//  formatting context must not overlap the margin box of a float of the same
//  context, so such a box in the next page-level box stands beside the float.
//  css-display/display-flow-root-001: a 40px float in a box of 18px content, a 1px
//  border and a 20px bottom margin hangs 1px into the next box, whose grey
//  flow-root therefore starts 21px to the right.
//
//  The canvas stacks page-level boxes and hands no measured height from one to the
//  next, so the overhang is PROVED from the wire or the page is left alone: the
//  parent's only in-flow child is a flow-root of one unbreakable line whose
//  `line-height` is a number (line box = number x font-size, §10.8.1). In memory
//  the next flow-root gets the float's right edge as its left margin: with an auto
//  width that is the same rectangle as the narrowed border box.
//  NOT modelled: a float that reaches past the next box, right floats, a flow-root
//  too wide to fit beside the float (it would move below it, §9.5).
//

import Foundation

enum RootFloatOverhang {

    /// `roots` with every proved overhang applied, or `roots` unchanged when none is proved.
    static func rewrite(_ roots: [IRComponent]) -> [IRComponent] {
        guard roots.count >= 2 else { return roots }
        var out = roots
        for i in 0..<(roots.count - 1) {
            guard let reach = reach(roots[i]) else { continue }
            guard let next = narrowed(roots[i + 1], below: reach.below, inset: reach.inset) else { continue }
            out[i + 1] = next
        }
        return out
    }

    /// How far the float of `a` hangs below `a`'s bottom margin edge (> 0), and the float's
    /// right edge measured from `a`'s left border edge; nil when either is not provable.
    static func reach(_ a: IRComponent) -> (below: Double, inset: Double)? {
        guard pageLevel(a), (a.text ?? "").isEmpty else { return nil }
        guard a.properties.allSatisfy({ parentWires.contains($0.type) }) else { return nil }
        guard let kids = a.children, kids.count == 2 else { return nil }
        let float = kids[0]
        let line = kids[1]
        // The float: childless, px-sized, no margins (whitelist), left.
        guard leaf(float), (float.text ?? "").isEmpty, keyword(float, "Float") == "LEFT" else { return nil }
        guard float.properties.allSatisfy({ floatWires.contains($0.type) }) else { return nil }
        guard let floatW = sizePx(float, "Width"), let floatH = sizePx(float, "Height") else { return nil }
        // The only in-flow child: a flow-root of ONE line (it stands beside the float, wave 56).
        guard leaf(line), let display = keyword(line, "Display"), flowRoots.contains(display) else { return nil }
        guard FloatAvoidInlineTail.unbreakable(line.text) else { return nil }
        guard line.properties.allSatisfy({ lineWires.contains($0.type) }) else { return nil }
        // A NUMBER line-height: the line box is number x font-size.
        guard let font = field(a, "FontSize", "px"), let number = field(a, "LineHeight", "multiplier") else { return nil }
        guard let top = band(line, "BorderTopWidth"), let bottom = band(line, "BorderBottomWidth") else { return nil }
        guard let ownBottom = band(a, "BorderBottomWidth"), let margin = band(a, "MarginBottom") else { return nil }
        guard let ownLeft = band(a, "BorderLeftWidth"), margin >= 0 else { return nil }
        let content = top + font * number + bottom
        let below = floatH - content - ownBottom - margin
        guard below > 0 else { return nil }
        return (below, ownLeft + floatW)
    }

    /// `b` with its flow-root moved right by `inset`, when that box provably is at least `below` tall.
    static func narrowed(_ b: IRComponent, below: Double, inset: Double) -> IRComponent? {
        guard pageLevel(b), (b.text ?? "").isEmpty else { return nil }
        guard b.properties.allSatisfy({ inherited.contains($0.type) }) else { return nil }
        guard let kids = b.children, kids.count == 1 else { return nil }
        let root = kids[0]
        guard quiet(root), (root.text ?? "").isEmpty else { return nil }
        guard let display = keyword(root, "Display"), flowRoots.contains(display) else { return nil }
        guard root.properties.allSatisfy({ rootWires.contains($0.type) }) else { return nil }
        // The float must end inside this box: an in-flow text child keeps its two margins apart (§8.3.1).
        guard let inner = root.children, inner.count == 1 else { return nil }
        let text = inner[0]
        guard leaf(text), !(text.text ?? "").isEmpty else { return nil }
        guard text.properties.allSatisfy({ textWires.contains($0.type) }) else { return nil }
        guard let above = band(text, "MarginTop"), let under = band(text, "MarginBottom") else { return nil }
        guard above >= 0, under >= 0, above + under >= below else { return nil }
        let margin = IRProperty(type: "MarginLeft", data: .object(["px": .double(inset)]))
        return b.withChildren([root.withProperties(root.properties + [margin])])
    }

    private static func pageLevel(_ c: IRComponent) -> Bool {
        c.meta?.role != "body-root" && c.slot?.parent == nil && quiet(c)
    }

    /// No runs, generated content or live state.
    private static func quiet(_ c: IRComponent) -> Bool {
        (c.meta?.runs ?? []).isEmpty && c.pseudos == nil && (c.selectors ?? []).isEmpty && (c.media ?? []).isEmpty
    }

    private static func leaf(_ c: IRComponent) -> Bool { quiet(c) && (c.children ?? []).isEmpty }

    private static func keyword(_ c: IRComponent, _ type: String) -> String? {
        let data = c.properties.last(where: { $0.type == type })?.data
        return data?.stringValue.map { $0.uppercased().replacingOccurrences(of: "-", with: "_") }
    }

    private static func field(_ c: IRComponent, _ type: String, _ key: String) -> Double? {
        c.properties.last(where: { $0.type == type })?.data[key]?.doubleValue
    }

    /// `{"type":"length","px":n}` only: a percentage or keyword size is not provable here.
    private static func sizePx(_ c: IRComponent, _ type: String) -> Double? {
        guard let data = c.properties.last(where: { $0.type == type })?.data else { return nil }
        guard data["type"]?.stringValue == "length" else { return nil }
        return data["px"]?.doubleValue
    }

    /// A margin or border width in px; absent is 0, a non-px value is nil (not provable).
    private static func band(_ c: IRComponent, _ type: String) -> Double? {
        guard c.properties.contains(where: { $0.type == type }) else { return 0 }
        return field(c, type, "px")
    }

    private static let flowRoots: Set<String> = ["FLOW_ROOT", "FLOW_ROOT_LIST_ITEM"]
    /// Inherited wires: they give a box no size of its own.
    private static let inherited: Set<String> = ["Color", "FontSize", "FontFamily", "LineHeight"]
    private static let borders: Set<String> = [
        "BorderTopWidth", "BorderRightWidth", "BorderBottomWidth", "BorderLeftWidth",
        "BorderTopStyle", "BorderRightStyle", "BorderBottomStyle", "BorderLeftStyle",
        "BorderTopColor", "BorderRightColor", "BorderBottomColor", "BorderLeftColor",
    ]
    private static let parentWires: Set<String> = inherited.union(borders).union(["MarginBottom"])
    private static let floatWires: Set<String> = ["Float", "Width", "Height", "BackgroundColor"]
    private static let lineWires: Set<String> = borders.union(["Display", "BackgroundColor", "Color"])
    private static let rootWires: Set<String> = ["Display", "BackgroundColor"]
    private static let textWires: Set<String> = ["MarginTop", "MarginRight", "MarginBottom", "MarginLeft", "Color"]
}

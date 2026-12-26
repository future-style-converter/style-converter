//
//  KnownFloatContext.swift
//  StyleEngine/layout — wave 59 (lane L8, U4).
//
//  A page-level block formatting context whose every box is known in px, laid out
//  here once instead of by the stack of the renderer.
//
//  FloatClearance corrects a stack; it cannot say that a context of automatic
//  height ends at the bottom of its lowest float (CSS 2.1 §10.6.7), that a line is
//  shortened by a float (§9.5), nor place anything that follows content in the
//  flow. With all sizes known none of that needs a measure: KnownFloatFlow does the
//  block layout, the root gets its height, and its painted boxes become absolute
//  children in the paint order of Appendix E (blocks, floats, lines, positioned).
//  CSS2/floats-clear/adjoining-float-nested-forced-clearance-003.
//
//  Only what FloatClearance refuses comes here, and one unknown size, text or
//  property leaves the box as it is. Twin: Compose KnownFloatContext.kt.
//

import Foundation

enum KnownFloatContext {

    static func rewrite(_ roots: [IRComponent]) -> [IRComponent] {
        // The page's text settings would change the height of a line.
        let body = roots.first { $0.meta?.role == "body-root" }
        if body?.properties.contains(where: { pageText.contains($0.type) }) == true { return roots }
        return roots.map { solved($0) ?? $0 }
    }

    private static func solved(_ root: IRComponent) -> IRComponent? {
        guard let kids = root.children, let first = kids.first,
              isBox(root, rootTypes), isContext(root), only(root, "Position", ["RELATIVE"]),
              holdsFloat(root), FloatClearance.resolve(root) == nil,
              let width = px(root, "Width") else { return nil }
        let flow = KnownFloatFlow()
        guard let end = flow.children(kids, left: 0, width: width, top: 0) else { return nil }
        // §10.6.7: down to the bottom margin edge of the last block or of a float below it.
        let height = max(end.y + collapse(end.held), flow.floatBottom)
        // The part of a line below its baseline depends on the font: it must not decide the height.
        guard flow.leastSure + collapse(end.held) <= height,
              flow.placePositioned(width: width, height: height) else { return nil }
        var properties = root.properties.filter { $0.type != "Position" }
        properties.append(IRProperty(type: "Position", data: .string("RELATIVE")))
        properties.append(pixels("Height", height))
        let boxes = flow.painted.map { box in
            IRComponent(id: box.id, name: box.name, properties: box.properties, selectors: box.selectors,
                        media: box.media, children: nil, slot: first.slot, text: nil, pseudos: nil,
                        meta: box.meta, variables: box.variables)
        }
        return root.withProperties(properties).withChildren(boxes)
    }

    /// §9.4.1, the two ways a page-level box in flow is a formatting context here.
    private static func isContext(_ c: IRComponent) -> Bool {
        keyword(c, "Display") == "FLOW_ROOT" || !only(c, "OverflowX", ["VISIBLE"]) || !only(c, "OverflowY", ["VISIBLE"])
    }

    private static func holdsFloat(_ c: IRComponent) -> Bool {
        (c.children ?? []).contains { !only($0, "Float", ["NONE"]) || holdsFloat($0) }
    }

    /// A div or anonymous box without text, conditions or generated content that declares only `types`.
    static func isBox(_ c: IRComponent, _ types: Set<String>, tags: Set<String> = ["div"]) -> Bool {
        guard c.meta?.sourceTag.map(tags.contains) ?? true, (c.text ?? "").isEmpty, (c.meta?.runs ?? []).isEmpty,
              c.pseudos == nil, (c.selectors ?? []).isEmpty, (c.media ?? []).isEmpty,
              c.meta?.markerText == nil else { return false }
        return c.properties.allSatisfy { types.contains($0.type) && (!lengths.contains($0.type) || px(c, $0.type) != nil) }
    }

    /// §8.3.1: the largest positive margin plus the most negative one.
    static func collapse(_ margins: [CGFloat]) -> CGFloat {
        max(margins.max() ?? 0, 0) + min(margins.min() ?? 0, 0)
    }

    static func pixels(_ type: String, _ v: CGFloat) -> IRProperty {
        IRProperty(type: type, data: .object(["type": .string("length"), "px": .double(Double(v))]))
    }

    static func px(_ c: IRComponent, _ type: String) -> CGFloat? {
        guard case .object(let o)? = c.properties.last(where: { $0.type == type })?.data,
              o["type"]?.stringValue != "percentage", let v = o["px"]?.doubleValue else { return nil }
        return CGFloat(v)
    }

    static func keyword(_ c: IRComponent, _ type: String) -> String? {
        ValueExtractors.extractKeyword(c.properties.last { $0.type == type }?.data)?
            .uppercased().replacingOccurrences(of: "-", with: "_")
    }

    /// Undeclared, or one of `values`.
    static func only(_ c: IRComponent, _ type: String, _ values: Set<String>) -> Bool {
        keyword(c, type).map(values.contains) ?? true
    }

    private static let rootTypes: Set<String> = [
        "OverflowX", "OverflowY", "Display", "Width", "BackgroundColor", "Position",
        "MarginTop", "MarginRight", "MarginBottom", "MarginLeft",
    ]
    private static let pageText: Set<String> = ["FontSize", "LineHeight", "WritingMode", "Direction", "TextAlign"]
    private static let lengths: Set<String> = [
        "Width", "Height", "Top", "Right", "Bottom", "Left", "MarginTop", "MarginRight", "MarginBottom", "MarginLeft",
    ]
}

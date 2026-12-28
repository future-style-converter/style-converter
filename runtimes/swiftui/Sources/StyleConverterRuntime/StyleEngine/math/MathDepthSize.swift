//
//  MathDepthSize.swift
//  StyleEngine/math — wave 60, round 8.
//
//  `font-size: math` (css-fonts-4 §2.5): the size of the parent, once 0.71 smaller for every step that `math-depth` is
//  deeper than the parent's. That is the scale of MathML Core for a font without a MATH table of constants.
//  The converter hands `math` on as it is written (`Generic`), so the size is worked out where the document is read.
//

import Foundation

enum MathDepthSize {

    static let step = 0.71

    static func applied(_ root: IRComponent) -> IRComponent { concerns(root) ? walk(root, px: 16, depth: 0) : root }

    private static func asks(_ c: IRComponent) -> Bool {
        c.properties.contains { $0.type == "Generic" && $0.data["propertyName"]?.stringValue == "font-size" && $0.data["rawValue"]?.stringValue == "math" }
    }

    private static func concerns(_ c: IRComponent) -> Bool { asks(c) || (c.children ?? []).contains(where: concerns) }

    /// `math-depth`: a number, or `add(n)`; `auto-add` counts only where `math-style` is compact, which is not read here.
    private static func depth(_ c: IRComponent, _ outer: Int) -> Int {
        guard let data = c.properties.last(where: { $0.type == "MathDepth" })?.data, let n = data["value"]?.doubleValue else { return outer }
        return data["type"]?.stringValue == "add" ? outer + Int(n) : Int(n)
    }

    private static func walk(_ c: IRComponent, px: Double, depth outer: Int) -> IRComponent {
        let own = depth(c, outer)
        var size = c.properties.last { $0.type == "FontSize" }.flatMap { ValueExtractors.extractPx($0.data) }.map { Double($0) } ?? px
        var out = c
        if asks(c) {
            size = px * pow(step, Double(own - outer))
            let kept = c.properties.filter { $0.type != "FontSize" }
            out = c.withProperties(kept + [IRProperty(type: "FontSize", data: .object(["px": .double(size)]))])
        }
        return out.withChildren(out.children.map { $0.map { walk($0, px: size, depth: own) } })
    }
}

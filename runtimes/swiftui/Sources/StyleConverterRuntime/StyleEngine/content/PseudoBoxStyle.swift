//
//  PseudoBoxStyle.swift
//  StyleEngine/content — wave 60 (cause 23, generated-box-with-radius-refused).
//
//  What a `::before` box of an ordinary page declares besides its size, place and
//  ground: the number in a circle of a recipe (`border-radius: 50%; text-align:
//  center; line-height: 28px; font-weight: 700`), the knob of a switch
//  (`box-shadow`, `transform: translateX(20px)`). The bucket holds the author's
//  text, not typed values; each is written here in the wire form that the ordinary
//  extractors read. PseudoBoxBridge refused the whole box for one of them.
//
//  nil for a property that is not in the table or a value it cannot read: the
//  bridge refuses then, and names it.
//
//  Twin: content/PseudoBoxStyle.kt on Compose, same table.
//

import Foundation

enum PseudoBoxStyle {

    private static let corners = ["BorderTopLeftRadius", "BorderTopRightRadius", "BorderBottomRightRadius", "BorderBottomLeftRadius"]

    static func typed(_ name: String, _ raw: String, in decls: [String: IRValue]) -> [IRProperty]? {
        let value = raw.trimmingCharacters(in: .whitespaces).lowercased()
        switch name {
        case "box-sizing":
            guard value == "border-box" || value == "content-box" else { return nil }
            return [IRProperty(type: "BoxSizing", data: .string(value == "border-box" ? "BORDER_BOX" : "CONTENT_BOX"))]
        case "color":
            guard case .typed(let color)? = PseudoRunStyle.convert(prop: name, raw: raw, emBasePx: 16) else { return nil }
            return [color]
        case "border-radius":
            guard let px = radius(value, decls) else { return nil }
            return corners.map { IRProperty(type: $0, data: .object(["px": .double(px)])) }
        case "font-weight":
            guard let weight = Int(value) ?? ["normal": 400, "bold": 700][value] else { return nil }
            return [IRProperty(type: "FontWeight", data: .int(weight))]
        case "text-align":
            guard ["left", "right", "center", "start", "end"].contains(value) else { return nil }
            return [IRProperty(type: "TextAlign", data: .string(value.uppercased()))]
        case "line-height":
            guard let px = pixels(value), value != "0" else { return nil }
            return [IRProperty(type: "LineHeight", data: .object(["original": .object(["type": .string("length"), "px": .double(px)])]))]
        case "box-shadow":
            return shadow(raw).map { [$0] }
        case "transform":
            return shift(value).map { [$0] }
        default:
            return nil
        }
    }

    /// `28px`, or a bare 0.
    private static func pixels(_ value: String) -> Double? {
        value == "0" ? 0 : value.hasSuffix("px") ? Double(value.dropLast(2)) : nil
    }

    /// One radius for all corners. A percentage needs both sides in px, and equal: else the corner is an ellipse.
    private static func radius(_ value: String, _ decls: [String: IRValue]) -> Double? {
        if let px = pixels(value) { return px }
        guard value.hasSuffix("%"), let percent = Double(value.dropLast()),
              let width = decls["width"]?.stringValue.flatMap(pixels),
              let height = decls["height"]?.stringValue.flatMap(pixels), width == height else { return nil }
        return width * percent / 100
    }

    /// `0 2px 5px rgba(…)`: two offsets, a blur, a colour; no `inset`, no list, no spread.
    private static func shadow(_ raw: String) -> IRProperty? {
        let parts = raw.split(separator: " ", maxSplits: 3).map(String.init)
        guard parts.count == 4, let x = pixels(parts[0]), let y = pixels(parts[1]), let blur = pixels(parts[2]),
              let c = CSSTokenParser.color(parts[3]) else { return nil }
        let px = { (v: Double) -> IRValue in .object(["px": .double(v)]) }
        let color: IRValue = .object(["srgb": .object(["r": .double(c.r), "g": .double(c.g), "b": .double(c.b), "a": .double(c.a)])])
        return IRProperty(type: "BoxShadow", data: .array([.object(["x": px(x), "y": px(y), "blur": px(blur), "c": color])]))
    }

    /// `translate(…px)`, `translateX(…px)`, `translateY(…px)`: one function, as the property `translate`.
    private static func shift(_ value: String) -> IRProperty? {
        guard value.hasSuffix(")"), let open = value.firstIndex(of: "(") else { return nil }
        let inside = value[value.index(after: open)...].dropLast().split(separator: ",").map {
            pixels($0.trimmingCharacters(in: .whitespaces))
        }
        guard let first = inside.first ?? nil else { return nil }
        let (x, y): (Double, Double)
        switch (String(value[..<open]), inside.count) {
        case ("translatex", 1): (x, y) = (first, 0)
        case ("translatey", 1): (x, y) = (0, first)
        case ("translate", 1): (x, y) = (first, 0)
        case ("translate", 2):
            guard let second = inside[1] else { return nil }
            (x, y) = (first, second)
        default: return nil
        }
        let px = { (v: Double) -> IRValue in .object(["px": .double(v)]) }
        return IRProperty(type: "Translate", data: .object(["type": .string("2d"), "x": px(x), "y": px(y)]))
    }
}

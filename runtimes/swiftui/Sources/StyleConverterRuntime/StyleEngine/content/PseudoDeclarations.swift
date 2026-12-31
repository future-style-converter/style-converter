//
//  PseudoDeclarations.swift
//  StyleEngine/content — wave 60 (pseudo-with-unknown-declaration-is-lost).
//
//  The declarations of a generated box arrive as CSS text ("padding": "0 6px"),
//  not as the typed values of an element. PseudoChild makes a real box of it, so
//  its declarations get the types the converter writes for an element
//  (schema/spec/02). One that is not known here is dropped ALONE and logged; the
//  text or the box stays.
//
//  Twin: content/PseudoDeclarations.kt on Compose.
//

import Foundation

enum PseudoDeclarations {

    /// What cannot change a still picture, or is read elsewhere (`content`, the counters are baked).
    private static let silent: Set<String> = [
        "content", "counter-increment", "counter-reset", "counter-set", "cursor", "pointer-events", "user-select",
        "transition", "animation", "will-change", "quotes", "speak", "-webkit-font-smoothing", "backface-visibility",
    ]

    /// The typed declarations of `role`, `em` its own computed font size.
    static func typed(_ decls: [String: IRValue], role: String, em: Double) -> [IRProperty] {
        var out: [IRProperty] = []
        // A side of its own stands after the shorthand it belongs to: "margin" < "margin-left".
        for name in decls.keys.sorted() {
            let key = name.trimmingCharacters(in: .whitespaces).lowercased()
            guard !silent.contains(key) else { continue }
            let raw = decls[name]?.stringValue ?? decls[name]?.doubleValue.map { "\($0)" } ?? ""
            if ["inherit", "initial", "unset", "revert"].contains(raw.lowercased()) { continue }
            guard let typed = one(key, raw.trimmingCharacters(in: .whitespaces), em) else {
                _ = PropertyTracker.logOnce(key: "pseudo-declaration:dropped:\(key)",
                                            message: "[Pseudo] ::\(role) '\(key): \(raw.prefix(60))' is not known — dropped alone")
                continue
            }
            out.removeAll { old in typed.contains { $0.type == old.type } }
            out += typed
        }
        return out
    }

    private static func one(_ name: String, _ raw: String, _ em: Double) -> [IRProperty]? {
        let word = raw.lowercased()
        let camel = name.split(separator: "-").map { $0.prefix(1).uppercased() + $0.dropFirst() }.joined()
        switch name {
        case "width", "height", "min-width", "min-height", "max-width", "max-height":
            return size(camel, word, em).map { [$0] }
        case "top", "right", "bottom", "left", "margin-top", "margin-right", "margin-bottom", "margin-left",
             "padding-top", "padding-right", "padding-bottom", "padding-left":
            return side(camel, word, em).map { [$0] }
        case "margin", "padding", "inset":
            guard let four = PseudoValues.four(word) else { return nil }
            let names = ["Top", "Right", "Bottom", "Left"].map { (name == "inset" ? "" : camel) + $0 }
            let typed = zip(names, four).compactMap { side($0, $1, em) }
            return typed.count == 4 ? typed : nil
        case "gap", "row-gap", "column-gap":
            guard let px = PseudoValues.px(word, em) else { return nil }
            let value: IRValue = .object(["type": .string("length"), "px": .double(px)])
            return (name == "gap" ? ["RowGap", "ColumnGap"] : [camel]).map { IRProperty(type: $0, data: value) }
        case "font-size":
            return PseudoValues.px(word, em).map { [IRProperty(type: camel, data: .object(["px": .double($0)]))] }
        case "letter-spacing", "word-spacing":
            return PseudoValues.px(word, em).map { [IRProperty(type: camel, data: .object(["px": .double($0)]))] }
        case "line-height":
            if let factor = Double(word) { return [IRProperty(type: camel, data: .object(["multiplier": .double(factor)]))] }
            if word == "normal" || word.hasSuffix("%") {
                return ComputedLine.read(word, LengthText.Bases(em: em)).map { [IRProperty(type: camel, data: $0)] }
            }
            guard let px = PseudoValues.px(word, em) else { return nil }
            return [IRProperty(type: camel, data: .object(["original": .object(["type": .string("length"), "px": .double(px)])]))]
        case "color", "background-color", "border-top-color", "border-right-color", "border-bottom-color", "border-left-color":
            return PseudoValues.color(raw).map { [IRProperty(type: camel, data: $0)] }
        case "background", "background-image":
            return PseudoValues.background(raw)
        case "background-size":
            return ["cover", "contain", "auto"].contains(word) ? [IRProperty(type: camel, data: .array([.string(word)]))] : nil
        case "background-repeat":
            return [IRProperty(type: camel, data: .array([.string(word)]))]
        case "border", "border-top", "border-right", "border-bottom", "border-left",
             "border-width", "border-style", "border-color", "border-radius":
            return PseudoValues.border(name, raw, em)
        case "border-top-left-radius", "border-top-right-radius", "border-bottom-left-radius", "border-bottom-right-radius":
            return PseudoValues.radius(word, em).map { [IRProperty(type: camel, data: $0)] }
        case "opacity":
            return Double(word).map { [IRProperty(type: camel, data: .object(["alpha": .double($0)]))] }
        case "z-index":
            return Int(word).map { [IRProperty(type: "ZIndex", data: .object(["value": .int($0)]))] }
        case "order":
            return Int(word).map { [IRProperty(type: camel, data: .int($0))] }
        case "flex", "flex-grow", "flex-shrink":
            return PseudoValues.flex(name, word, em)
        case "font-weight":
            return (Int(word) ?? ["normal": 400, "bold": 700, "bolder": 700][word]).map { [IRProperty(type: camel, data: .int($0))] }
        case "font-family":
            guard case .typed(let family)? = PseudoRunStyle.convert(prop: name, raw: raw, emBasePx: em) else { return nil }
            return [family]
        case "font-style":
            return [IRProperty(type: camel, data: .string(word))]
        case "text-decoration", "text-decoration-line":
            let lines = word.split(separator: " ").map(String.init).filter { ["underline", "overline", "line-through", "none"].contains($0) }
            guard lines.count == word.split(separator: " ").count else { return nil }
            return [IRProperty(type: "TextDecorationLine", data: .array(lines.map { .string(PseudoValues.keyword($0)) }))]
        case "vertical-align":
            if let px = PseudoValues.px(word, em) { return [IRProperty(type: camel, data: .object(["type": .string("length"), "px": .double(px)]))] }
            return [IRProperty(type: camel, data: .object(["type": .string("keyword"), "value": .string(PseudoValues.keyword(word))]))]
        case "box-shadow":
            return PseudoValues.shadow(raw, em).map { [IRProperty(type: camel, data: $0)] }
        case "transform":
            return PseudoValues.transform(word, em).map { [IRProperty(type: camel, data: $0)] }
        case "clip-path":
            return PseudoClip.shape(raw, em).map { [IRProperty(type: camel, data: $0)] }
        case "overflow":
            return ["OverflowX", "OverflowY"].map { IRProperty(type: $0, data: .string(PseudoValues.keyword(word))) }
        case "place-items", "place-content", "place-self":
            // The block axis, then the inline axis, or one word for both (css-align-3 §5.3, §6.3, §7.3).
            let words = word.split(separator: " ").map(String.init)
            guard let first = words.first, words.count <= 2 else { return nil }
            let axes = [("Align", first), ("Justify", words.last ?? first)]
            return axes.map { IRProperty(type: $0.0 + camel.dropFirst("Place".count), data: .string(PseudoValues.keyword($0.1))) }
        case "display", "position", "float", "clear", "box-sizing", "visibility", "text-align", "text-transform", "white-space",
             "align-self", "align-items", "align-content", "justify-self", "justify-items", "justify-content", "flex-direction", "flex-wrap", "overflow-x", "overflow-y":
            guard !word.contains(where: { $0 == " " || $0 == "(" }) else { return nil }
            return [IRProperty(type: camel, data: .string(PseudoValues.keyword(word)))]
        default:
            return nil
        }
    }

    private static func size(_ type: String, _ word: String, _ em: Double) -> IRProperty? {
        if word == "auto" || word == "none" { return IRProperty(type: type, data: .string(word)) }
        if let percent = PseudoValues.percent(word) {
            // The limits spell the number with another key than width and height.
            let key = type.hasPrefix("M") ? "percentage" : "value"
            return IRProperty(type: type, data: .object(["type": .string("percentage"), key: .double(percent)]))
        }
        return PseudoValues.px(word, em).map { IRProperty(type: type, data: .object(["type": .string("length"), "px": .double($0)])) }
    }

    /// Offsets, margins and padding: a percentage is a bare number on the wire.
    private static func side(_ type: String, _ word: String, _ em: Double) -> IRProperty? {
        if word == "auto" { return IRProperty(type: type, data: .string(word)) }
        if let percent = PseudoValues.percent(word) { return IRProperty(type: type, data: .double(percent)) }
        return PseudoValues.px(word, em).map { IRProperty(type: type, data: .object(["px": .double($0)])) }
    }
}

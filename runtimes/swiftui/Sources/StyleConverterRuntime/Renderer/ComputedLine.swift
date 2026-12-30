//
//  ComputedLine.swift
//  Renderer — wave 61. `line-height` with pixels (css-inline-3 §4.2). Its em and ch count
//  from the font of the box, its lh from the line of the parent, a per cent in calc() from
//  the font size. calc() can come to a number too, and a number is not a length: a box
//  below counts it from its own font.
//
//  Twin: core/renderer/ComputedLine.kt on Compose.
//

import Foundation

enum ComputedLine {

    /// `properties` with the line height the box computes; `above` are the parent's bases.
    static func resolved(_ properties: [IRProperty], _ bases: LengthText.Bases, _ above: LengthText.Bases) -> [IRProperty] {
        guard properties.contains(where: { $0.type == "LineHeight" }) else { return properties }
        var own = bases
        own.font = bases.font?.onLineHeight(in: above.font)
        return properties.map { $0.type == "LineHeight" ? IRProperty(type: $0.type, data: value($0.data, own)) : $0 }
    }

    /// The shape the converter gives to `line-height: 24px`.
    static func wire(px: Double) -> IRValue {
        .object(["original": .object(["type": .string("length"), "px": LengthText.value(px)])])
    }

    private static func value(_ data: IRValue, _ bases: LengthText.Bases) -> IRValue {
        guard data["px"] == nil, let written = data["original"] else { return data }
        guard let expression = written["expr"]?.stringValue else { return LengthWire.filled(data, bases) }
        guard let text = VarSubstitutor.substitute(expression, store: bases.variables) else { return data }
        return read(text, bases) ?? data
    }

    /// A line height as CSS text.
    static func read(_ text: String, _ bases: LengthText.Bases) -> IRValue? {
        let word = text.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        if word == "normal" { return .object(["multiplier": .double(1.2), "original": .string("normal")]) }
        if let share = WrittenTokens.percent(word) {
            return .object(["multiplier": .double(share / 100), "original": .object(["type": .string("percentage"), "value": .double(share)])])
        }
        // A math function can come to a number, and to one below 0, which is brought back to it (css-values-4 §10.12).
        let math = LengthScan.isOneFunction(word) ? CalcEvaluator.result(word) : nil
        let number = WrittenTokens.number(word) ?? (math?.kind == .number ? math.map { max(0, LengthText.rounded($0.v)) } : nil)
        if let number, number >= 0 {
            return .object(["multiplier": .double(number), "original": .object(["type": .string("number"), "value": .double(number)])])
        }
        return LengthText.evaluated(word, bases, percent: bases.em).map { wire(px: max(0, $0)) }
    }
}

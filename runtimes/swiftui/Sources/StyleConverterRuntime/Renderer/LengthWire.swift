//
//  LengthWire.swift
//  Renderer — wave 61. The wire shapes of a length, whatever property holds it
//  (schema/spec/02-values.md). Each becomes what the converter writes for the same
//  length in px, so no reader has to know the others:
//
//      { "original": { "v": 2, "u": "EM" } }            → { "px": 40 }
//      { "type": "length", "original": {…} }            → { "type": "length", "px": 40 }
//      { "expr": "calc(1em + 2px)" }                    → { "px": 22 }
//      { "type": "expression", "expr": "calc(…)" }      → { "type": "length", "px": 22 }
//      { "type": "raw", "value": "calc(…)" }            → { "type": "length", "px": 22 }
//      { "px": 0, "original": { …em… } }  (letter-spacing) → the px of both levels
//      { "px": 3, "original": "calc(…)" } (border widths)  → { "px": 22 }
//
//  Text that is more than one length is rewritten by LengthText.
//
//  Twin: core/renderer/LengthWire.kt on Compose.
//

import Foundation

enum LengthWire {

    /// Fields that hold an address or a name, never a length.
    private static let names: Set<String> = ["url", "src", "href", "name", "type", "u", "propertyName"]
    /// Fields of `cross-fade()` and `image()` that hold pictures: a bare text there is an address.
    private static let pictures: Set<String> = ["image", "srcs"]
    /// Types whose text is shown or names something: `text-overflow: "2em"`, an emphasis mark, a language.
    private static func isSpoken(_ type: String?) -> Bool {
        guard let type else { return false }
        return ["custom", "string", "language-tag"].contains(type) || type.hasSuffix(".CustomString")
    }
    /// Where the text of an expression stands, and the types it stands under.
    private static let texts = ["expr", "value", "raw"]

    static func filled(_ value: IRValue, _ bases: LengthText.Bases) -> IRValue {
        switch value {
        case .string(let text): return .string(LengthText.inPixels(text, bases))
        case .array(let items): return .array(items.map { filled($0, bases) })
        case .object(let fields): return object(fields, bases)
        default: return value
        }
    }

    /// A picture, a list of them, or the outline of a clip: a bare text is an address (`"img/2em.png"`), unless it is a function.
    static func filledBesideAddresses(_ value: IRValue, _ bases: LengthText.Bases) -> IRValue {
        let item = { (one: IRValue) in one.stringValue.map { WrittenTokens.functions($0) == nil } == true ? one : filled(one, bases) }
        return value.arrayValue.map { .array($0.map(item)) } ?? item(value)
    }

    private static func object(_ fields: [String: IRValue], _ bases: LengthText.Bases) -> IRValue {
        // A colour: its text is the author's.
        if fields["srgb"] != nil || isSpoken(fields["type"]?.stringValue) { return .object(fields) }
        if fields["px"] == nil, fields["normalizedPixels"] == nil {
            if let written = fields["original"], let v = written["v"]?.doubleValue, let unit = written["u"]?.stringValue {
                guard let px = bases.pixels(v, unit) else { return .object(fields) }
                // The written unit goes: several readers take a length with one for "not known".
                return length(fields, without: "original", px: px)
            }
            let type = fields["type"]?.stringValue
            // `value` is a number or a word but for an expression.
            for key in texts where key != "value" || type == "expression" || type == "raw" {
                guard let text = fields[key]?.stringValue, let px = LengthText.length(text, bases) else { continue }
                return length(fields, without: key, px: px)
            }
        }
        var out: [String: IRValue] = [:]
        for (key, value) in fields where !names.contains(key) {
            out[key] = pictures.contains(key) ? filledBesideAddresses(value, bases) : filled(value, bases)
        }
        for key in names { out[key] = fields[key] }
        return .object(lifted(out, from: fields, bases))
    }

    private static func length(_ fields: [String: IRValue], without key: String, px: Double) -> IRValue {
        var out = fields
        out[key] = nil
        // Another type says what the length is for (`circle`, `auto-length`) and stays.
        if ["expression", "raw"].contains(out["type"]?.stringValue) { out["type"] = .string("length") }
        out["px"] = LengthText.value(px)
        return .object(out)
    }

    /// Pixels that stood beside a relative length were a guess: they follow it.
    private static func lifted(_ out: [String: IRValue], from fields: [String: IRValue], _ bases: LengthText.Bases) -> [String: IRValue] {
        guard fields["px"] != nil, let before = fields["original"] else { return out }
        var lifted = out
        if let text = before.stringValue {
            guard let px = LengthText.length(text, bases) else { return out }
            lifted["px"] = LengthText.value(px)
            lifted["original"] = nil
        } else if before["px"] == nil, let after = out["original"], let px = after["px"] {
            lifted["px"] = px
            if after["type"] == nil { lifted["original"] = nil }
        }
        return lifted
    }
}

//
//  LengthVariables.swift
//  Renderer — wave 61. `gap: var(--g)`, `max-width: var(--measure)`: a custom property in
//  the place of a length. The converter keeps the text, in whatever shape the property
//  has for text; one it has no reader for comes as Generic. Here the variable is put in
//  and the value gets the shape it has without one.
//
//  The em of a custom property counts from the element that USES it (css-variables-1 §2),
//  so the text goes in before the lengths get their pixels.
//
//  Only a value that is a length then, or text of lengths that its reader knows. A colour,
//  a keyword and a reference to nothing stay for DynamicValueResolver, which knows what
//  they come to.
//
//  Twin: core/renderer/LengthVariables.kt on Compose.
//

import Foundation

enum LengthVariables {

    static func resolved(_ prop: IRProperty, _ bases: LengthText.Bases) -> IRProperty {
        guard var data = filled(prop.data, bases.variables) else { return prop }
        var type = prop.type
        if type == "Generic" {
            guard let name = data["propertyName"]?.stringValue, let text = data["rawValue"]?.stringValue else { return prop }
            type = name.split(separator: "-").map { $0.prefix(1).uppercased() + $0.dropFirst() }.joined()
            guard PropertyRegistry.migrated.contains(type) else { return prop }
            data = .object(["expr": .string(text)])
        }
        let typed = IRProperty(type: type, data: data)
        if let value = WrittenValue.typed(typed, bases, isNew: true) { return IRProperty(type: type, data: value) }
        let out = ComputedLengths.withPixels(typed, bases)
        guard isLength(out.data) else { return prop }
        return prop.type == "Generic" ? IRProperty(type: type, data: withType(out.data)) : out
    }

    /// Does a text in it have `var(`? A colour that is resolved has the author's word beside it.
    static func holds(_ data: IRValue) -> Bool {
        switch data {
        case .string(let text): return hasReference(text)
        case .array(let items): return items.contains(where: holds)
        case .object(let fields): return fields["srgb"] == nil && fields.values.contains(where: holds)
        default: return false
        }
    }

    private static func hasReference(_ text: String) -> Bool { text.utf8.contains(0x28) && text.contains("var(") }

    /// Nil when a reference has no value and no fallback.
    private static func filled(_ data: IRValue, _ variables: VariableStore) -> IRValue? {
        switch data {
        case .string(let text): return hasReference(text) ? VarSubstitutor.substitute(text, store: variables).map { .string($0) } : data
        case .array(let items):
            let out = items.compactMap { filled($0, variables) }
            return out.count == items.count ? .array(out) : nil
        case .object(let fields):
            let out = fields.compactMapValues { filled($0, variables) }
            return out.count == fields.count ? .object(out) : nil
        default: return data
        }
    }

    /// Pixels, or one math function that only waits for the box it is a share of.
    private static func isLength(_ data: IRValue) -> Bool {
        if data["px"] != nil || data["normalizedPixels"] != nil { return data["original"]?.stringValue == nil }
        let text = data["expr"]?.stringValue ?? (data["type"]?.stringValue == "raw" ? data["value"]?.stringValue : nil)
        return text.map { LengthScan.isOneFunction($0.trimmingCharacters(in: .whitespacesAndNewlines)) } ?? false
    }

    private static func withType(_ data: IRValue) -> IRValue {
        guard case .object(var fields) = data else { return data }
        fields["type"] = .string(fields["px"] == nil ? "expression" : "length")
        return .object(fields)
    }
}

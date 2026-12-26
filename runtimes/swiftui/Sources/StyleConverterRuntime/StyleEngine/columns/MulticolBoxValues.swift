//
//  MulticolBoxValues.swift
//  StyleEngine/columns — wave 58 lane L4, its own file since wave 59.
//
//  How MulticolBoxTree reads one property list. Compose twin: MulticolBoxValues.kt.
//

import Foundation

/// One property list; the last declaration of a type wins.
struct MulticolBoxValues {
    private let properties: [IRProperty]
    init(_ properties: [IRProperty]) { self.properties = properties }

    var types: [String] { properties.map(\.type) }
    func last(_ type: String) -> IRValue? { properties.last { $0.type == type }?.data }
    func has(_ type: String) -> Bool { last(type) != nil }

    func word(_ type: String) -> String? {
        let data = last(type)
        let word = data?.stringValue ?? data?["value"]?.stringValue
        return word?.uppercased().replacingOccurrences(of: "-", with: "_")
    }

    func words(_ type: String) -> [String] {
        (last(type)?.arrayValue ?? []).compactMap { $0.stringValue?.uppercased() }
    }

    func number(_ type: String) -> Double? { last(type)?.doubleValue }

    func number(in key: String, of type: String) -> Double? { last(type)?[key]?.doubleValue }

    /// A colour that can be seen: `transparent` paints nothing.
    func isColored(_ type: String) -> Bool { has(type) && last(type)?["srgb"]?["a"]?.doubleValue != 0 }

    func percent(_ type: String) -> Double? {
        guard let data = last(type), data["type"]?.stringValue == "percentage" else { return nil }
        return data["value"]?.doubleValue
    }

    /// The px of a length, nil when absent; a value that is no px is refused.
    func px(_ type: String) throws -> Double? {
        guard let data = last(type) else { return nil }
        // `line-height: 20px` keeps its px one level down.
        if let px = Self.absolute(data) ?? data["original"].flatMap(Self.absolute) { return px }
        if let sum = data["expr"]?.stringValue.flatMap(Self.pxSum) { return sum }
        throw MulticolBoxFlow.Refused(reason: "\(type) is no px")
    }

    /// The px of an absolute length; the authored unit rides beside it (`3in` is 288px).
    private static func absolute(_ data: IRValue) -> Double? {
        let absolute: Set<String> = ["PX", "PT", "CM", "MM", "IN", "PC", "Q"]
        if let unit = data["original"]?["u"]?.stringValue, !absolute.contains(unit.uppercased()) { return nil }
        return data["px"]?.doubleValue
    }

    /// `calc(70px + 70px)`.
    private static func pxSum(_ expression: String) -> Double? {
        let text = expression.trimmingCharacters(in: .whitespaces)
        guard text.hasPrefix("calc("), text.hasSuffix(")") else { return nil }
        var sum = 0.0
        for part in text.dropFirst(5).dropLast().split(separator: "+") {
            let term = part.trimmingCharacters(in: .whitespaces)
            guard term.hasSuffix("px"), let value = Double(term.dropLast(2)) else { return nil }
            sum += value
        }
        return sum
    }
}

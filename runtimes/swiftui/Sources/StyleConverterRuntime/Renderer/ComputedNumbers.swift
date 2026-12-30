//
//  ComputedNumbers.swift
//  Renderer — wave 61. A number, an angle or a time written with a math function:
//  `opacity: calc(0.25 + 0.25)`, `rotate: calc(var(--a) * 2)`, `order: max(1, 2)`.
//
//  The converter keeps the text, in the property's own expression form or as Generic,
//  and no reader took it. CalcEvaluator works it out here, once, on the composed tree,
//  and the property gets the shape the converter writes for the plain value.
//
//  The value is brought into the range of the property (css-values-4 §10.12) and, where
//  a whole number is wanted, to the nearest one, halfway up (§10.9.1). A value of another
//  type (`order: calc(1px)`) is no value: the declaration stays without a reader, as if
//  it were not there.
//
//  Angles, numbers and times INSIDE a longer text (a transform list, a filter, a
//  gradient) are LengthText.plain's.
//
//  Twin: core/renderer/ComputedNumbers.kt on Compose, same properties, same refusals.
//

import Foundation

enum ComputedNumbers {

    /// `prop` with its value worked out, or nil when it takes no number, has no function or cannot be read.
    static func typed(_ prop: IRProperty, _ bases: LengthText.Bases) -> IRProperty? {
        var type = prop.type
        if type == "Generic" {
            guard let name = prop.data["propertyName"]?.stringValue else { return nil }
            type = self.type(of: name)
        }
        guard let read = readers[type], let text = written(prop.data), text.contains("("),
              let said = VarSubstitutor.substitute(text, store: bases.variables) else { return nil }
        if let value = read(said.trimmingCharacters(in: .whitespacesAndNewlines)) { return IRProperty(type: type, data: value) }
        // `tab-size` takes a length too, and a word is for the reader of the property.
        if said.contains("("), LengthText.length(said, bases) == nil {
            PropertyTracker.logOnce(key: "number-math-\(type)", message: "[lengths] \(type): '\(said)' is no value of it")
        }
        return nil
    }

    /// `flex-grow` is FlexGrow.
    private static func type(of name: String) -> String {
        let own = name.hasPrefix("-webkit-") ? String(name.dropFirst(8)) : name
        return own.split(separator: "-").map { $0.prefix(1).uppercased() + $0.dropFirst() }.joined()
    }

    private static func written(_ data: IRValue) -> String? {
        if let text = data["rawValue"]?.stringValue ?? data["expr"]?.stringValue { return text }
        if data["type"]?.stringValue == "raw" { return data["value"]?.stringValue }
        return data["original"]?["expr"]?.stringValue
    }

    // MARK: - One value

    private static func valued(_ text: String, _ kind: CalcEvaluator.Kind) -> Double? {
        guard let value = CalcEvaluator.result(text), value.kind == kind else { return nil }
        return LengthText.rounded(value.v)
    }

    private static func number(_ text: String) -> Double? { valued(text, .number) }

    /// A number, or a share of 1: `50%` is 0.5.
    private static func factor(_ text: String) -> Double? { number(text) ?? valued(text, .share).map { LengthText.rounded($0 / 100) } }

    private static func whole(_ text: String) -> Int? {
        number(text).map { Int(min(max(($0 + 0.5).rounded(.down), Double(Int32.min)), Double(Int32.max))) }
    }

    private static func atLeastZero(_ text: String) -> Double? { number(text).map { max(0, $0) } }

    private static func within(_ v: Double) -> Double { min(max(v, 0), 1) }

    // MARK: - The shapes of the converter

    private typealias Reader = (String) -> IRValue?

    private static let readers: [String: Reader] = [
        "Opacity": opacity, "FillOpacity": shareOfOne, "StrokeOpacity": shareOfOne,
        "FlexGrow": { flex("FlexGrow", $0) }, "FlexShrink": { flex("FlexShrink", $0) },
        "Order": { whole($0).map { .int($0) } }, "ZIndex": zIndex,
        // The converter writes 900 for anything above it.
        "FontWeight": { whole($0).map { .int(min(max($0, 1), 900)) } },
        "ColumnCount": { whole($0).map { .double(Double(max($0, 1))) } },
        "LineClamp": lines, "TabSize": tabSize,
        "AspectRatio": ratio, "Rotate": rotate, "Scale": scale,
        "AnimationIterationCount": { each($0, count) },
        "AnimationDuration": durations, "AnimationDelay": { times($0) },
        "TransitionDuration": { times($0, from: 0) }, "TransitionDelay": { times($0) },
    ]

    private static func opacity(_ text: String) -> IRValue? {
        guard let v = factor(text) else { return nil }
        return .object(["alpha": .double(within(v)), "original": .object(["type": .string("number"), "value": .double(v)])])
    }

    private static func shareOfOne(_ text: String) -> IRValue? { factor(text).map { .double(within($0)) } }

    private static func flex(_ name: String, _ text: String) -> IRValue? {
        guard let v = atLeastZero(text) else { return nil }
        let type = "app.irmodels.properties.layout.flexbox.\(name)Property.\(name)Value.Number"
        return .object(["value": .object(["type": .string(type), "value": .double(v)]), "normalizedValue": .double(v)])
    }

    private static func zIndex(_ text: String) -> IRValue? {
        guard let level = whole(text) else { return nil }
        return .object(["value": .int(level), "original": .object(["type": .string("integer"), "value": .int(level)])])
    }

    private static func lines(_ text: String) -> IRValue? {
        whole(text).map { .object(["type": .string("lines"), "count": .double(Double(max($0, 1)))]) }
    }

    private static func tabSize(_ text: String) -> IRValue? {
        atLeastZero(text).map { .object(["type": .string("number"), "value": .double($0)]) }
    }

    // MARK: - Lists

    /// Every part between commas read, or none.
    private static func each(_ text: String, _ read: (String) -> IRValue?) -> IRValue? {
        let parts = WrittenTokens.split(text, comma: true)
        let values = parts.compactMap(read)
        return parts.isEmpty || values.count != parts.count ? nil : .array(values)
    }

    private static func count(_ part: String) -> IRValue? {
        part.lowercased() == "infinite" ? .string("infinite") : atLeastZero(part).map { .double($0) }
    }

    private static func times(_ text: String, from least: Double = -.infinity) -> IRValue? {
        each(text) { part in valued(part, .time).map { .object(["ms": .double(max(least, $0))]) } }
    }

    private static func durations(_ text: String) -> IRValue? {
        let type = "app.irmodels.properties.animations.AnimationDurationProperty.AnimationDurationValue.Durations"
        return times(text, from: 0).map { .object(["type": .string(type), "durations": $0]) }
    }

    // MARK: - Ratios and transforms

    /// css-sizing-4 §5.1: `<number>`, or two with a slash, and `auto` before or behind it. A ratio with 0 in it is none.
    private static func ratio(_ text: String) -> IRValue? {
        let parts = WrittenTokens.split(text)
        let given = parts.filter { $0.lowercased() != "auto" }
        let written = WrittenTokens.split(given.joined(separator: " ")) { $0 == "/" }
        let sides = written.compactMap(number).filter { $0 > 0 }
        guard sides.count == written.count, (1...2).contains(sides.count) else { return nil }
        var fields: [String: IRValue] = sides.count == 1 ? ["value": .double(sides[0])] : ["w": .double(sides[0]), "h": .double(sides[1])]
        if given.count < parts.count { fields["auto"] = .bool(true) }
        let normal = sides.count == 1 ? sides[0] : sides[0] / sides[1]
        return .object(["ratio": .object(fields), "normalizedRatio": .double(normal)])
    }

    private static let axes: [String: [Double]] = ["x": [1, 0, 0], "y": [0, 1, 0], "z": [0, 0, 1]]

    /// css-transforms-2 §5.1: an angle, before or behind it the axis by name or by three numbers.
    private static func rotate(_ text: String) -> IRValue? {
        let parts = WrittenTokens.split(text)
        let turns = parts.compactMap { valued($0, .angle) }
        guard turns.count == 1 else { return nil }
        let rest = parts.filter { valued($0, .angle) == nil }
        if rest.isEmpty { return .object(["type": .string("angle"), "deg": .double(turns[0])]) }
        let axis = rest.count == 1 ? axes[rest[0].lowercased()] ?? [] : rest.compactMap(number)
        guard axis.count == 3, rest.count == 1 || rest.count == 3 else { return nil }
        let angle = IRValue.object(["deg": .double(turns[0])])
        return .object(["type": .string("axis-angle"), "x": .double(axis[0]), "y": .double(axis[1]), "z": .double(axis[2]), "angle": angle])
    }

    /// css-transforms-2 §5.
    private static func scale(_ text: String) -> IRValue? {
        let parts = WrittenTokens.split(text)
        let by = parts.compactMap(factor)
        guard by.count == parts.count, let first = by.first else { return nil }
        switch by.count {
        case 1: return .object(["type": .string("uniform"), "value": .double(first)])
        case 2: return .object(["type": .string("2d"), "x": .double(first), "y": .double(by[1])])
        case 3: return .object(["type": .string("3d"), "x": .double(first), "y": .double(by[1]), "z": .double(by[2])])
        default: return nil
        }
    }
}

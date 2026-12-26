//
//  MulticolPlacedValues.swift
//  StyleEngine/columns — wave 59 lane L1. One property list, read for
//  MulticolPlacedReader: a value that is no px is refused, never guessed.
//

import Foundation

struct MulticolPlacedValues {
    typealias Refused = MulticolPlacedBoxes.Refused

    private let last: [String: IRValue]

    /// The last declaration of a type wins.
    init(_ properties: [IRProperty]) {
        var last: [String: IRValue] = [:]
        for p in properties { last[p.type] = p.data }
        self.last = last
    }

    var types: Set<String> { Set(last.keys) }
    func has(_ type: String) -> Bool { last[type] != nil }
    func data(_ type: String) -> IRValue? { last[type] }

    func word(_ type: String) -> String? {
        let word = last[type]?.stringValue ?? last[type]?["value"]?.stringValue
        return word?.uppercased().replacingOccurrences(of: "-", with: "_")
    }

    /// The px of a length, nil when absent.
    func px(_ type: String) throws -> Double? {
        guard let data = last[type] else { return nil }
        let unit = data["original"]?["u"]?.stringValue?.uppercased()
        guard unit == nil || unit == "PX", let px = data["px"]?.doubleValue else {
            throw Refused(reason: "\(type) is no px")
        }
        return px
    }

    /// The used border of a side: 0 without a style (css-backgrounds-3 §3.3).
    func borderPx(_ side: String) throws -> Double {
        guard let style = word("Border\(side)Style"), style != "NONE", style != "HIDDEN" else { return 0 }
        guard let width = try px("Border\(side)Width") else { throw Refused(reason: "border width of \(side)") }
        return width
    }

    /// Border plus padding of a side.
    func bandPx(_ side: String) throws -> Double {
        let padding = try px("Padding\(side)") ?? 0
        return try borderPx(side) + padding
    }

    /// Border plus padding on both sides of an axis.
    func bandsPx(_ a: String, _ b: String) throws -> Double {
        let first = try bandPx(a)
        return try first + bandPx(b)
    }

    var isAbsolute: Bool { ["ABSOLUTE", "FIXED"].contains(word("Position") ?? "") }
    var isTransformed: Bool { has("Transform") && word("Transform") != "NONE" }
    /// Painted in the positioned layer (CSS 2.1 Appendix E step 8, css-transforms-1 §2).
    var isPositioned: Bool { !["STATIC", nil].contains(word("Position")) || isTransformed }

    /// A transform that moves nothing: it makes a containing block and no more.
    func transformIsIdentity() -> Bool {
        guard isTransformed else { return true }
        guard let functions = last["Transform"]?["list"]?.arrayValue else { return false }
        let identity: [String: Double] = ["a": 1, "b": 0, "c": 0, "d": 1, "e": 0, "f": 0]
        return functions.allSatisfy { function in
            guard function["fn"]?.stringValue == "matrix" else { return false }
            return identity.allSatisfy { function[$0.key]?.doubleValue == $0.value }
        }
    }
}

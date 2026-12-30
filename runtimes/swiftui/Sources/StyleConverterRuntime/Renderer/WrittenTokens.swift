//
//  WrittenTokens.swift
//  Renderer — wave 61. The parts of a CSS text whose lengths are pixels by now, in
//  the shapes the converter gives them (schema/spec/02-values.md). Whatever is not
//  known here is nil, and WrittenValue leaves the whole value alone.
//
//  Twin: core/renderer/WrittenTokens.kt on Compose.
//

import Foundation

enum WrittenTokens {

    /// `text` at its blanks, or at its commas; brackets and quotes stay whole.
    static func split(_ text: String, comma: Bool = false) -> [String] { split(text) { comma ? $0 == "," : $0.isWhitespace } }

    static func split(_ text: String, at isEnd: (Character) -> Bool) -> [String] {
        var parts: [String] = [], part = "", depth = 0
        var quote: Character?
        for c in text {
            if let open = quote {
                if c == open { quote = nil }
            } else if c == "\"" || c == "'" {
                quote = c
            } else if c == "(" {
                depth += 1
            } else if c == ")" {
                depth -= 1
            } else if depth == 0, isEnd(c) {
                parts.append(part)
                part = ""
                continue
            }
            part.append(c)
        }
        parts.append(part)
        return parts.map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }.filter { !$0.isEmpty }
    }

    /// `blur(2px) opacity(0.5)` as names and arguments; nil when anything else stands between.
    static func functions(_ text: String) -> [(name: String, inside: String)]? {
        var out: [(name: String, inside: String)] = []
        for part in split(text) {
            guard let open = part.firstIndex(of: "("), part.hasSuffix(")") else { return nil }
            out.append((part[..<open].lowercased(), String(part[part.index(after: open)...].dropLast())))
        }
        return out.isEmpty ? nil : out
    }

    static func number(_ text: String) -> Double? {
        let t = text.trimmingCharacters(in: .whitespaces)
        guard let last = t.last, last.isNumber || last == "." else { return nil }
        return Double(t).flatMap { $0.isFinite ? $0 : nil }
    }

    static func percent(_ text: String) -> Double? {
        text.hasSuffix("%") ? number(String(text.dropLast())) : nil
    }

    private static let page = ["vw", "vh", "vmin", "vmax", "ch", "ex"]

    /// `{ "px": N }`; a share or a size of the page as the converter writes it.
    static func length(_ text: String) -> IRValue? {
        if let share = percent(text) { return .object(["original": .object(["v": .double(share), "u": .string("PERCENT")])]) }
        if let px = pixels(text) { return .object(["px": LengthText.value(px)]) }
        let lower = text.lowercased()
        guard let unit = page.first(where: lower.hasSuffix), let v = number(String(lower.dropLast(unit.count))) else { return nil }
        return .object(["original": .object(["v": .double(v), "u": .string(unit.uppercased())])])
    }

    /// A length, or `calc(50% + 10px)` as it stands, for a reader that knows the size (TranslatePercent).
    static func lengthOrShare(_ text: String) -> IRValue? {
        if let length = length(text) { return length }
        let written = IRValue.object(["expr": .string(text)])
        return LengthShare.readable(written) == nil ? nil : written
    }

    /// A number without a unit is no length, but for 0.
    static func pixels(_ text: String) -> Double? {
        if let bare = number(text) { return bare == 0 ? 0 : nil }
        guard case .px(let px)? = CSSTokenParser.length(text) else { return nil }
        return px
    }

    /// `{ "type": "length", "px": N }`, as a value among keywords.
    static func typedLength(_ text: String) -> IRValue? {
        guard case .object(var fields)? = length(text) else { return nil }
        fields["type"] = .string("length")
        return .object(fields)
    }

    private static let turns: [(unit: String, degrees: Double)] = [
        ("deg", 1), ("grad", 0.9), ("rad", 180 / Double.pi), ("turn", 360),
    ]

    static func degrees(_ text: String) -> Double? {
        let lower = text.lowercased()
        guard let turn = turns.first(where: { lower.hasSuffix($0.unit) }) else { return number(lower) == 0 ? 0 : nil }
        return number(String(lower.dropLast(turn.unit.count))).map { $0 * turn.degrees }
    }

    static func angle(_ text: String) -> IRValue? { degrees(text).map { .object(["deg": .double($0)]) } }

    static func color(_ text: String) -> IRValue? {
        if text.lowercased() == "currentcolor" { return .object(["original": .string("currentColor")]) }
        guard let c = CSSTokenParser.color(text) else { return WrittenColor.value(text) }
        var srgb: [String: IRValue] = ["r": .double(c.r), "g": .double(c.g), "b": .double(c.b)]
        if c.a != 1 { srgb["a"] = .double(c.a) }
        return .object(["srgb": .object(srgb), "original": .string(text)])
    }

    /// The four sides of `1px 2px 3px` (css-backgrounds-3 §3.3).
    static func sides(_ parts: [String]) -> [String: IRValue]? {
        guard (1...4).contains(parts.count) else { return nil }
        let right = parts.count > 1 ? parts[1] : parts[0]
        let bottom = parts.count > 2 ? parts[2] : parts[0]
        let left = parts.count > 3 ? parts[3] : right
        return ["top": .string(parts[0]), "right": .string(right), "bottom": .string(bottom), "left": .string(left)]
    }
}

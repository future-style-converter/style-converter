//
//  GeneratedFont.swift
//  Renderer — wave 61. The font of a generated box (`::before`, `::marker`), read from the
//  CSS text of its declarations: `font-size`, `font-family`, `line-height`, or all three
//  in `font` (css-fonts-4 §2.7). It says what the em and the ch of that box come to.
//
//  Twin: core/renderer/GeneratedFont.kt on Compose.
//

import Foundation

enum GeneratedFont {

    /// The bases of a generated box with these declarations in a box with `bases`.
    static func bases(_ declared: [String: String], _ bases: LengthText.Bases) -> LengthText.Bases {
        var size = declared["font-size"], family = declared["font-family"], line = declared["line-height"]
        // A size below 0 is no size (css-fonts-4 §2.5): the declaration is dropped.
        if size?.trimmingCharacters(in: .whitespaces).hasPrefix("-") == true { size = nil }
        if let font = declared["font"] {
            guard let parts = parts(font, bases) else {
                // `font: caption` is the system's: its size is not known.
                var unknown = bases
                unknown.em = nil
                unknown.font = bases.font?.below(px: nil, [])
                return unknown
            }
            (size, line, family) = (parts.size, parts.line, parts.family)
        }
        var own = bases
        if let size { own.em = LengthText.fontSize(size, inherited: bases.em, bases) }
        var face: [IRProperty] = []
        if let family { face.append(IRProperty(type: "FontFamily", data: .array(names(family)))) }
        if let weight = declared["font-weight"].flatMap({ ["bold": 700, "normal": 400][$0] ?? Int($0) }) {
            face.append(IRProperty(type: "FontWeight", data: .int(weight)))
        }
        own.font = bases.font?.below(px: own.em, face)
        if let line {
            var parents = own
            parents.font = own.font?.onLineHeight(in: bases.font)
            if let value = ComputedLine.read(line, parents) { own.font = own.font?.below(px: own.em, [IRProperty(type: "LineHeight", data: value)]) }
        }
        return own
    }

    /// The pieces of the shorthand (css-fonts-4 §2.7): the words before the size, the size, the line height, the names.
    private static func parts(_ font: String, _ bases: LengthText.Bases) -> (words: [String], size: String, line: String, family: String)? {
        // `48px / 1` is one piece as well.
        let parts = WrittenTokens.split(font.replacingOccurrences(of: "\\s*/\\s*", with: "/", options: .regularExpression))
        // The first part that is a size. A weight is a bare number.
        guard let at = parts.firstIndex(where: { part in
            let size = head(part)
            return (WrittenTokens.number(size) ?? 0) == 0 && LengthText.fontSize(size, inherited: bases.em, bases) != nil
        }) else { return nil }
        let line = parts[at].contains("/") ? WrittenTokens.split(parts[at]) { $0 == "/" }.last : nil
        return (parts[..<at].map { $0.lowercased() }, head(parts[at]), line ?? "normal", parts[(at + 1)...].joined(separator: " "))
    }

    /// Wave 62 — `declared` with the longhands of its `font`, which no reader of a generated box knows: a quote mark in
    /// `font: bold 48px/1 Arial` was drawn in the font of its element. The shorthand sets every one of them, also those it
    /// does not name. One of its own beside it stays: the wire does not say which is the later.
    static func withLonghands(_ declared: [String: IRValue], _ bases: LengthText.Bases) -> [String: IRValue] {
        guard let font = declared["font"]?.stringValue?.trimmingCharacters(in: .whitespacesAndNewlines) else { return declared }
        // The fonts of the system are not known here (nor is the page's own, for `initial`): as written.
        let named: Set<String> = ["caption", "icon", "menu", "message-box", "small-caption", "status-bar", "initial"]
        guard !named.contains(font.lowercased()) else { return declared }
        var out = declared
        out["font"] = nil
        // `inherit` is what happens without it, and a value that cannot be read is no declaration.
        guard let parts = parts(font, bases), !parts.family.isEmpty, let words = longhands(parts.words) else { return out }
        let px = LengthText.fontSize(parts.size, inherited: bases.em, bases).map { LengthText.written($0) }
        var set = words
        (set["font-size"], set["line-height"], set["font-family"]) = (px ?? parts.size, parts.line, parts.family)
        return out.merging(set.mapValues { .string($0) }) { own, _ in own }
    }

    /// Style and weight; nil for a word that is none of the shorthand's.
    private static func longhands(_ words: [String]) -> [String: String]? {
        var out = ["font-style": "normal", "font-weight": "normal"]
        for word in words {
            switch word {
            case "normal": break
            case "italic", "oblique": out["font-style"] = word
            case "bold", "bolder": out["font-weight"] = "bold"
            case "lighter": out["font-weight"] = "100"
            case "small-caps": out["font-variant"] = word
            case let word where word.hasSuffix("condensed") || word.hasSuffix("expanded"): out["font-stretch"] = word
            case let word where word.hasSuffix("deg") && out["font-style"] == "oblique": break
            default:
                guard let weight = WrittenTokens.number(word), (1...1000).contains(weight) else { return nil }
                out["font-weight"] = String(Int(weight))
            }
        }
        return out
    }

    private static func head(_ part: String) -> String { WrittenTokens.split(part) { $0 == "/" }.first ?? "" }

    private static func names(_ list: String) -> [IRValue] {
        WrittenTokens.split(list, comma: true).map { .string($0.trimmingCharacters(in: CharacterSet(charactersIn: " \"'"))) }
    }

    /// Math, or a unit that counts from the glyphs or the line of a font.
    static func isBeyondReaders(_ text: String) -> Bool {
        text.range(of: "(?i)\\(|[0-9.]r?(ch|ex|cap|ic|lh)\\s*$", options: .regularExpression) != nil
    }
}

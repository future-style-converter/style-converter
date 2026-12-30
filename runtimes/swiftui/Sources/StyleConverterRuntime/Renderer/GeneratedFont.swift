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
            let parts = WrittenTokens.split(font)
            // The first part that is a size. A weight is a bare number.
            guard let at = parts.firstIndex(where: { part in
                let size = head(part)
                return (WrittenTokens.number(size) ?? 0) == 0 && LengthText.fontSize(size, inherited: bases.em, bases) != nil
            }) else {
                // `font: caption` is the system's: its size is not known.
                var unknown = bases
                unknown.em = nil
                unknown.font = bases.font?.below(px: nil, [])
                return unknown
            }
            size = head(parts[at])
            line = parts[at].contains("/") ? WrittenTokens.split(parts[at]) { $0 == "/" }.last : "normal"
            family = parts[(at + 1)...].joined(separator: " ")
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

    private static func head(_ part: String) -> String { WrittenTokens.split(part) { $0 == "/" }.first ?? "" }

    private static func names(_ list: String) -> [IRValue] {
        WrittenTokens.split(list, comma: true).map { .string($0.trimmingCharacters(in: CharacterSet(charactersIn: " \"'"))) }
    }

    /// Math, or a unit that counts from the glyphs or the line of a font.
    static func isBeyondReaders(_ text: String) -> Bool {
        text.range(of: "(?i)\\(|[0-9.]r?(ch|ex|cap|ic|lh)\\s*$", options: .regularExpression) != nil
    }
}

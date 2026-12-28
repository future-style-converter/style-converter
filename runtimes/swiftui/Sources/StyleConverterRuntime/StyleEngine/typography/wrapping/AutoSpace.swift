//
//  AutoSpace.swift
//  StyleEngine/typography/wrapping — wave 60, round 8.
//
//  css-text-4, `text-autospace`: room between an ideograph and a letter or a digit beside it, an eighth of an ideograph.
//  The initial value leaves none in Chrome, so only a declaration adds it.
//
//  Twin: AutoSpace.kt on Compose.
//

import CoreGraphics

struct AutoSpace: Equatable {

    static let share: CGFloat = 0.125

    let letters: Bool, digits: Bool

    static func of(_ properties: [IRProperty]) -> AutoSpace? {
        guard let data = properties.last(where: { $0.type == "TextAutospace" })?.data else { return nil }
        let words = Set((data.arrayValue ?? [data]).map { ValueExtractors.normalize(ValueExtractors.extractKeyword($0)) })
        let all = words.contains("NORMAL") || words.contains("AUTO")
        let out = AutoSpace(letters: all || words.contains("IDEOGRAPH_ALPHA"), digits: all || words.contains("IDEOGRAPH_NUMERIC"))
        return out.letters || out.digits ? out : nil
    }

    /// The letters of `text` that get room behind them.
    func places(_ text: String) -> [Int] {
        let chars = Array(text)
        guard chars.count > 1 else { return [] }
        return (0..<(chars.count - 1)).filter { meets(chars[$0], chars[$0 + 1]) || meets(chars[$0 + 1], chars[$0]) }
    }

    private func meets(_ square: Character, _ other: Character) -> Bool {
        guard Self.isSquare(square), !Self.isSquare(other) else { return false }
        return (letters && other.isLetter) || (digits && other.isNumber)
    }

    /// Han and kana: the ideographs of css-text-4, without the punctuation.
    private static func isSquare(_ c: Character) -> Bool {
        guard let v = c.unicodeScalars.first?.value, c.isLetter else { return false }
        return (0x3041...0x30FF).contains(v) || (0x3400...0x9FFF).contains(v) || (0xF900...0xFAFF).contains(v) || (0x20000...0x323AF).contains(v)
    }
}

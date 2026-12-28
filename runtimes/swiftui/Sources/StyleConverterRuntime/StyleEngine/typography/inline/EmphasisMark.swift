//
//  EmphasisMark.swift
//  StyleEngine/typography/inline — wave 60, round 7 (text-emphasis).
//
//  `text-emphasis`: a letter of half the size in the middle over, or under, every letter
//  of the text (css-text-decor-3 §3). MemberBoxLayer draws it, for a member of a line and
//  for a whole paragraph alike. The marks do not make the line higher, as on Compose.
//  Twin: EmphasisMark.kt.
//

import SwiftUI

struct EmphasisMark: Equatable {
    var letter: String
    /// Nil: the colour of the text.
    var color: Color?
    var isUnder = false

    /// The shapes of §3.1; a fill or a shape that is not said is `filled` and, across the page, `circle`.
    private static let letters = [
        "dot": ("\u{2022}", "\u{25E6}"), "circle": ("\u{25CF}", "\u{25CB}"), "double-circle": ("\u{25C9}", "\u{25CE}"),
        "triangle": ("\u{25B2}", "\u{25B3}"), "sesame": ("\u{FE45}", "\u{FE46}"),
    ]

    static func of(_ properties: [IRProperty]) -> EmphasisMark? {
        guard let said = properties.last(where: { $0.type == "TextEmphasis" || $0.type == "TextEmphasisStyle" }) else { return nil }
        let shape = said.type == "TextEmphasis" ? said.data["style"] : said.data
        guard let shape, let letter = letter(shape) else { return nil }
        var mark = EmphasisMark(letter: letter)
        let ink = properties.last { $0.type == "TextEmphasisColor" }?.data ?? (said.type == "TextEmphasis" ? said.data["color"] : nil)
        if let ink, ink["srgb"] != nil {
            mark.color = StyleBuilder.build(from: [IRProperty(type: "Color", data: ink)]).text.color
        }
        if let place = properties.last(where: { $0.type == "TextEmphasisPosition" })?.data {
            mark.isUnder = (place["vertical"]?.stringValue ?? "").uppercased() == "UNDER"
        }
        return mark
    }

    private static func letter(_ shape: IRValue) -> String? {
        let type = (shape["type"]?.stringValue ?? shape.stringValue ?? "none").lowercased()
        // Only the first letter of a longer string counts.
        if type == "custom" { return shape["character"]?.stringValue?.trimmingCharacters(in: .whitespaces).first.map(String.init) }
        if type == "none" || type.isEmpty { return nil }
        let isOpen = type.hasPrefix("open")
        let name = type.replacingOccurrences(of: "filled-", with: "").replacingOccurrences(of: "open-", with: "")
        let pair = letters[name] ?? letters["circle"]!
        return isOpen ? pair.1 : pair.0
    }

    /// Letters without a mark: white space and controls (§3.4).
    static func takesMark(_ letter: Character) -> Bool {
        !letter.isWhitespace && letter != "\u{200B}" && letter.unicodeScalars.allSatisfy { $0.properties.generalCategory != .control }
    }

    /// The whole text as one marked member.
    func box(count: Int) -> MemberBox {
        MemberBox(start: 0, end: count, leadPx: 0, trailPx: 0, padTopPx: 0, padBottomPx: 0, borders: AllBordersConfig(),
                  radius: BorderRadiusConfig(), style: InlineSpanRing.Style(), mark: self)
    }
}

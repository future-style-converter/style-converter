//
//  TextAlignExtractor.swift
//  StyleEngine/typography/wrapping — Phase 6.
//

import SwiftUI

enum TextAlignProperty { static let name = "TextAlign" }

enum TextAlignExtractor {
    static func extract(from properties: [IRProperty]) -> TextAlignConfig? {
        var cfg = TextAlignConfig()
        var touched = false
        // Wave 60: SwiftUI's leading and trailing turn round with the direction;
        // `left` and `right` do not (css-text-3 §7.1).
        let rtl = MemberSideSpace.isRightToLeft(properties) && !isItsText(properties)
        for prop in properties where prop.type == TextAlignProperty.name {
            touched = true
            switch ValueExtractors.normalize(ValueExtractors.extractKeyword(prop.data)) {
            case "CENTER":        cfg.alignment = .center
            case "END":   cfg.alignment = .trailing
            case "START": cfg.alignment = .leading
            case "RIGHT": cfg.alignment = rtl ? .leading : .trailing
            case "LEFT":  cfg.alignment = rtl ? .trailing : .leading
            // `justify` / `justify-all` / `match-parent` → fall back to
            // leading; TODO via NSAttributedString.
            default:              cfg.alignment = .leading
            }
        }
        return touched ? cfg : nil
    }

    /// A line the converter placed by itself: an absolute box as wide and high as its one line.
    /// Nothing is left to align in it, and the face's own rounding must hang over at the end of
    /// the line, so the text stays at the start edge of its direction.
    private static func isItsText(_ properties: [IRProperty]) -> Bool {
        func word(_ type: String) -> String {
            ValueExtractors.normalize(ValueExtractors.extractKeyword(properties.last { $0.type == type }?.data))
        }
        func px(_ type: String) -> CGFloat? { ValueExtractors.extractPx(properties.last { $0.type == type }?.data) }
        guard word("Position") == "ABSOLUTE", word("WhiteSpace") == "PRE", px("Width") != nil else { return false }
        return px("Height") != nil && properties.contains { $0.type == "LineHeight" }
    }
}

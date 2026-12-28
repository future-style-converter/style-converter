//
//  TextUnderlinePositionExtractor.swift
//  StyleEngine/typography/decoration — Phase 6.
//

import Foundation

enum TextUnderlinePositionProperty { static let name = "TextUnderlinePosition" }

enum TextUnderlinePositionExtractor {
    static func extract(from properties: [IRProperty]) -> TextUnderlinePositionConfig? {
        var cfg = TextUnderlinePositionConfig()
        var touched = false
        for prop in properties where prop.type == TextUnderlinePositionProperty.name {
            touched = true
            // One word or two (`under left`); the block side decides here.
            let words = prop.data.arrayValue?.compactMap(\.stringValue) ?? [ValueExtractors.extractKeyword(prop.data) ?? ""]
            cfg.keyword = words.map { $0.lowercased() }.joined(separator: " ")
        }
        return touched ? cfg : nil
    }
}

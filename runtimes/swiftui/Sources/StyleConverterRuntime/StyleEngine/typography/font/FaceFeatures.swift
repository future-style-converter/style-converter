//
//  FaceFeatures.swift
//  StyleEngine/typography/font — wave 60, round 8.
//
//  The OpenType features a document asks its font for (css-fonts-4 §6 and §7.1): `font-feature-settings`, old-style and
//  other digits, `font-variant-position`, the east asian forms, and `font-kerning: none` (the feature `kern` off). A
//  feature the face does not have changes nothing, as in a browser. `font-variant-caps` and tabular digits keep their
//  own ways (MemberFace.smallCaps, `.monospacedDigit()`).
//

import UIKit
import CoreText

struct FaceFeature: Equatable {
    let tag: String
    let value: Int
}

enum FaceFeatures {

    static let types: Set<String> = [
        "FontFeatureSettings", "FontVariantNumeric", "FontVariantPosition", "FontVariantEastAsian", "FontKerning",
    ]

    private static let numeric: [String: String] = [
        "OLDSTYLE_NUMS": "onum", "LINING_NUMS": "lnum", "PROPORTIONAL_NUMS": "pnum",
        "DIAGONAL_FRACTIONS": "frac", "STACKED_FRACTIONS": "afrc", "ORDINAL": "ordn", "SLASHED_ZERO": "zero",
    ]
    private static let eastAsian: [String: String] = [
        "TRADITIONAL": "trad", "SIMPLIFIED": "smpl", "JIS78": "jp78", "JIS83": "jp83", "JIS90": "jp90", "JIS04": "jp04",
        "FULL_WIDTH": "fwid", "PROPORTIONAL_WIDTH": "pwid", "RUBY": "ruby",
    ]

    /// In the order they are applied: `font-feature-settings` has the last word (§7.2).
    static func of(_ properties: [IRProperty]) -> [FaceFeature] {
        var said: [String: IRValue] = [:]
        for p in properties where types.contains(p.type) { said[p.type] = p.data }
        guard !said.isEmpty else { return [] }
        var out: [FaceFeature] = []
        if words(said["FontKerning"]).contains("NONE") { out.append(.init(tag: "kern", value: 0)) }
        out += words(said["FontVariantNumeric"]).compactMap { numeric[$0] }.map { .init(tag: $0, value: 1) }
        out += words(said["FontVariantEastAsian"]).compactMap { eastAsian[$0] }.map { .init(tag: $0, value: 1) }
        for word in words(said["FontVariantPosition"]) {
            if word == "SUPER" { out.append(.init(tag: "sups", value: 1)) }
            if word == "SUB" { out.append(.init(tag: "subs", value: 1)) }
        }
        for one in said["FontFeatureSettings"]?["features"]?.arrayValue ?? [] {
            guard let tag = one["tag"]?.stringValue, tag.count == 4 else { continue }
            out.append(.init(tag: tag, value: one["value"]?.doubleValue.map { Int($0) } ?? 1))
        }
        return out
    }

    private static func words(_ data: IRValue?) -> [String] {
        guard let data else { return [] }
        let list = data.arrayValue?.compactMap(\.stringValue) ?? [ValueExtractors.extractKeyword(data) ?? ""]
        return list.map(ValueExtractors.normalize)
    }

    static func applied(_ font: UIFont, _ features: [FaceFeature]) -> UIFont {
        guard !features.isEmpty else { return font }
        let settings: [[String: Any]] = features.map {
            [kCTFontOpenTypeFeatureTag as String: $0.tag, kCTFontOpenTypeFeatureValue as String: $0.value]
        }
        let key = UIFontDescriptor.AttributeName(rawValue: kCTFontFeatureSettingsAttribute as String)
        return UIFont(descriptor: font.fontDescriptor.addingAttributes([key: settings]), size: font.pointSize)
    }
}

/// `font-stretch` below 100 % (css-fonts-4 §5.2: the width is matched before the weight) in a family that has
/// condensed faces: Helvetica Neue has a bold and a black one.
enum CondensedFace {

    static func isCondensed(_ face: String) -> Bool { face.lowercased().contains("condensed") }

    static func of(_ face: String, _ properties: [IRProperty], weight: Int?) -> String? {
        guard let stretch = properties.last(where: { $0.type == "FontStretch" })?.data["percentage"]?.doubleValue, stretch < 100,
              let family = UIFont(name: face, size: 16)?.familyName else { return nil }
        var byWeight: [Int: String] = [:]
        for name in UIFont.fontNames(forFamilyName: family) where isCondensed(name) {
            let plain = name.replacingOccurrences(of: "Condensed", with: "")
            if let w = FontFaceMatcher.weight(ofFaceName: plain, family: family) { byWeight[w] = name }
        }
        return FontFaceMatcher.pick(desired: weight ?? 400, available: Array(byWeight.keys)).flatMap { byWeight[$0] }
    }
}

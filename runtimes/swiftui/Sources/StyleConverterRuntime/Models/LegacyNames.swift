//
//  LegacyNames.swift
//  Models — wave 60, round 8.
//
//  Declarations that CSS defines as another name of a newer one are read under the newer name, so every rule of the
//  runtime for the newer name holds for them:
//    - `word-wrap` is `overflow-wrap` (css-text-3 §5.5),
//    - `page-break-inside` is `break-inside` (css-break-3 §3.4),
//    - `text-wrap-mode` is the part of `text-wrap` that says whether lines wrap (css-text-4 §6.1),
//    - `font-variation-settings: "wght" 900` is the weight itself: it beats `font-weight` (css-fonts-4 §7.2). The
//      faces of the bundle have no axes, so the nearest face is taken; other axes are not read.
//  `line-break: anywhere` is read by AnyBreak.
//
//  Twin: core/ir/LegacyNames.kt on Compose.
//

import Foundation

enum LegacyNames {

    /// `root` and everything in it, under the newer names.
    static func applied(_ root: IRComponent) -> IRComponent {
        let own = current(root.properties)
        let kids = root.children?.map(applied)
        let named = own == nil ? root : root.withProperties(own ?? [])
        return kids == nil ? named : named.withChildren(kids)
    }

    /// The list under the newer names, or nil when it has no old one.
    static func current(_ properties: [IRProperty]) -> [IRProperty]? {
        guard properties.contains(where: { old.contains($0.type) }) else { return nil }
        var out: [IRProperty] = []
        for p in properties {
            switch p.type {
            case "WordWrap": out.append(IRProperty(type: "OverflowWrap", data: p.data))
            case "PageBreakInside": out.append(IRProperty(type: "BreakInside", data: .string(word(p.data))))
            case "TextWrapMode": out.append(IRProperty(type: "TextWrap", data: .string(word(p.data))))
            case "FontVariationSettings":
                out.append(p)
                if let weight = axis(p.data, "wght") {
                    out.append(IRProperty(type: "FontWeight", data: .double(weight)))
                }
            default: out.append(p)
            }
        }
        // The axis wins wherever `font-weight` stands.
        guard let at = out.lastIndex(where: { $0.type == "FontVariationSettings" }),
              at + 1 < out.count, out[at + 1].type == "FontWeight", axis(out[at].data, "wght") != nil else { return out }
        let weight = out[at + 1]
        return out.filter { $0.type != "FontWeight" } + [weight]
    }

    private static let old: Set<String> = ["WordWrap", "PageBreakInside", "TextWrapMode", "FontVariationSettings"]

    private static func word(_ data: IRValue) -> String { ValueExtractors.normalize(ValueExtractors.extractKeyword(data)) }

    private static func axis(_ data: IRValue, _ name: String) -> Double? {
        data["variations"]?.arrayValue?.last { $0["axis"]?.stringValue == name }?["value"]?.doubleValue
    }
}

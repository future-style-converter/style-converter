//
//  UAPhraseFace.swift
//  StyleEngine/typography — wave 58 (item 58.37).
//
//  The face the browser's own style sheet gives an element that marks a phrase
//  (HTML §15.3.4): `strong, b { font-weight: bolder }` and
//  `cite, dfn, em, i, var { font-style: italic }`.
//
//  A phrase inside a sentence is drawn by the fold (InlineSpanRing) or by
//  `meta.textStyles`. This is for the element that is a box of its own:
//  css-transforms/backface-visibility-hidden-animated-001 floats an `<i>`, and
//  its word came out upright. Called by UAElementFontRule at the same place in
//  the cascade: the author's own declaration wins, an inherited one loses.
//  Twin: UAPhraseFace.kt.
//

import Foundation

enum UAPhraseFace {
    private static let bolderTags: Set<String> = ["strong", "b"]
    /// One step of the size (css-fonts-4 §2.5), as in ComputedLengths.
    private static let steps: [String: Double] = ["small": 5.0 / 6, "big": 1.2]
    private static let italicTags: Set<String> = ["cite", "dfn", "em", "i", "var"]

    /// `merged` with the sheet's declaration for `tag`, or nil when the sheet
    /// or the author says nothing new.
    static func apply(tag: String?, own: [IRProperty], merged: [IRProperty]) -> [IRProperty]? {
        let name = (tag ?? "").lowercased()
        let entry: IRProperty
        if bolderTags.contains(name) {
            // css-fonts-4 §2.2.1: relative to the inherited weight.
            let weight = PhraseStyles.bolder(inheritedWeight(merged))
            entry = IRProperty(type: "FontWeight", data: .object(["weight": .double(Double(weight))]))
        } else if italicTags.contains(name) {
            entry = IRProperty(type: "FontStyle", data: .string("italic"))
        } else if let step = steps[name] {
            // Wave 60 (round 7): `small { font-size: smaller }`, on a box of its own too.
            let inherited = merged.last { $0.type == "FontSize" }.flatMap { ValueExtractors.extractPx($0.data) } ?? 16
            entry = IRProperty(type: "FontSize", data: .object(["px": .double(Double(inherited) * step)]))
        } else {
            return nil
        }
        // `font` sets both longhands.
        if own.contains(where: { $0.type == entry.type || $0.type == "Font" }) { return nil }
        // One entry is left, so readers of the first and of the last one agree.
        var out = merged.filter { $0.type != entry.type }
        out.append(entry)
        return out
    }

    static func inheritedWeight(_ merged: [IRProperty]) -> Int {
        guard let entry = merged.last(where: { $0.type == "FontWeight" }) else { return 400 }
        return FontWeightExtractor.extract(from: [entry])?.numeric ?? 400
    }
}

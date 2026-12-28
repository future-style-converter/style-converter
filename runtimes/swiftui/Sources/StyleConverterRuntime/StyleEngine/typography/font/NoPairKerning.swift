//
//  NoPairKerning.swift
//  StyleEngine/typography/font — wave 60, round 8.
//
//  `font-kerning: none` (css-fonts-4 §6.4). The feature switch `kern` reaches faces with a GPOS table; Arial and others keep
//  their pairs in the old `kern` table, which CoreText applies whatever the switch says. The room such a pair took away is
//  given back behind its first letter, the way a justified line gets its room.
//

import UIKit

enum NoPairKerning {

    static func isAsked(_ features: [FaceFeature]) -> Bool { features.contains { $0.tag == "kern" && $0.value == 0 } }

    /// The px every letter of `text` gets behind it, by its place; letters without a pair are left out.
    static func gaps(_ text: String, font: UIFont) -> [(place: Int, px: CGFloat)] {
        let letters = Array(text)
        guard letters.count > 1 else { return [] }
        var known: [String: CGFloat] = [:]
        func width(_ s: String) -> CGFloat {
            if let w = known[s] { return w }
            let line = CTLineCreateWithAttributedString(NSAttributedString(string: s, attributes: [.font: font]))
            let w = CGFloat(CTLineGetTypographicBounds(line, nil, nil, nil))
            known[s] = w
            return w
        }
        var out: [(place: Int, px: CGFloat)] = []
        for i in 0..<(letters.count - 1) where !letters[i].isNewline && !letters[i + 1].isNewline {
            let one = String(letters[i]), next = String(letters[i + 1])
            let lost: CGFloat = width(one) + width(next) - width(one + next)
            if abs(lost) > 0.01 { out.append((i, lost)) }
        }
        return out
    }
}

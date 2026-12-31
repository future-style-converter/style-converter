//
//  StaticShare.swift
//  StyleEngine/layout/position — wave 62: which point of a lifted box stands at its
//  static place.
//
//  The box that stays in the wrapper has no size (StaticPlace), so alignment puts it
//  where that share of the real box has to be: in the middle of the line, half of the
//  box lies before it (css-flexbox-1 §4.1, css-grid-2 §10.2: "as if it were the sole
//  item"). A right-to-left block starts on the right, and the whole box lies before
//  that edge (CSS 2.1 §10.3.7).
//
//  Compose twin: StaticShare.kt.
//

import SwiftUI

/// The shares of the box before its static place, 0 to 1 on each axis.
struct StaticShare: Equatable {
    var x: CGFloat = 0, y: CGFloat = 0

    /// For `box` in `wrapper`, whose inherited declarations are `inherited`.
    static func of(_ box: IRComponent, in wrapper: IRComponent, inherited: [IRProperty]) -> StaticShare {
        let start: CGFloat = (word(wrapper.properties, "Direction") ?? word(inherited, "Direction")) == "RTL" ? 1 : 0
        func ofBox(_ own: String, _ items: String) -> String? {
            let said = word(box.properties, own)
            return said == nil || said == "AUTO" ? word(wrapper.properties, items) : said
        }
        switch word(wrapper.properties, "Display") {
        case "FLEX", "INLINE_FLEX":
            let direction = word(wrapper.properties, "FlexDirection") ?? "ROW"
            let back = direction.hasSuffix("REVERSE")
            let main = word(wrapper.properties, "JustifyContent"), cross = ofBox("AlignSelf", "AlignItems")
            return direction.hasPrefix("COLUMN")
                ? StaticShare(x: along(cross, start), y: along(main, back ? 1 : 0))
                : StaticShare(x: along(main, back ? 1 - start : start), y: along(cross, 0))
        case "GRID", "INLINE_GRID":
            return StaticShare(x: along(ofBox("JustifySelf", "JustifyItems"), start), y: along(ofBox("AlignSelf", "AlignItems"), 0))
        default:
            return StaticShare(x: start, y: 0)
        }
    }

    /// `start`: the share where the axis starts, 1 when it runs backwards. A lone item gets the space of `space-around` on both sides.
    private static func along(_ word: String?, _ start: CGFloat) -> CGFloat {
        var word = word ?? ""
        for prefix in ["SAFE_", "UNSAFE_"] where word.hasPrefix(prefix) { word.removeFirst(prefix.count) }
        switch word {
        case "CENTER", "SPACE_AROUND", "SPACE_EVENLY": return 0.5
        case "END", "FLEX_END", "SELF_END": return 1 - start
        case "LEFT": return 0
        case "RIGHT": return 1
        default: return start
        }
    }

    private static func word(_ properties: [IRProperty], _ type: String) -> String? {
        ValueExtractors.extractKeyword(properties.last { $0.type == type }?.data)?
            .uppercased().replacingOccurrences(of: "-", with: "_").replacingOccurrences(of: " ", with: "_")
    }
}

/// Moves a box back by that share of its own size, which only the layout knows.
struct StaticShareShift: GeometryEffect {
    let x: CGFloat, y: CGFloat

    func effectValue(size: CGSize) -> ProjectionTransform {
        ProjectionTransform(CGAffineTransform(translationX: -x * size.width, y: -y * size.height))
    }
}

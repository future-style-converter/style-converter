//
//  FieldsetValues.swift
//  StyleConverterRuntime — wave 57, lane L12 (U2).
//
//  The numbers a fieldset needs before it is laid out: the UA style sheet's
//  own declarations (HTML §15.3.13 "The fieldset and legend elements"), the
//  widths of its bands, and the width of a box whose content is all fixed.
//  Twin of Compose borders/FieldsetValues.kt; the two must read alike.
//

import Foundation

enum FieldsetValues {

    /// The four physical sides, in the order CSS lists them.
    static let sides = ["Top", "Right", "Bottom", "Left"]

    /// The keyword of the last `type` declaration, upper case, or nil.
    static func keyword(_ props: [IRProperty], _ type: String) -> String? {
        guard let p = props.last(where: { $0.type == type }) else { return nil }
        guard let raw = ValueExtractors.extractKeyword(p.data) else { return nil }
        return ValueExtractors.normalize(raw)                                    // "fit-content" → "FIT_CONTENT"
    }

    /// The px length of the last `type` declaration; nil when it has none.
    static func px(_ props: [IRProperty], _ type: String) -> Double? {
        guard let p = props.last(where: { $0.type == type }) else { return nil }
        guard case .exact(let v) = extractLength(p.data) else { return nil }     // %, em, keywords: not static
        return v
    }

    /// A px length in the wire's own shape.
    static func length(_ type: String, _ value: Double) -> IRProperty {
        IRProperty(type: type, data: .object(["px": .double(value)]))
    }

    /// A px size (`Width` / `Height`) in the wire's own shape.
    static func size(_ type: String, _ value: Double) -> IRProperty {
        IRProperty(type: type, data: .object(["type": .string("length"), "px": .double(value)]))
    }

    /// The used border width of one side: 0 without a visible style (CSS 2.1
    /// §8.5.3), 3px (`medium`) for a style without a width.
    static func border(_ props: [IRProperty], _ side: String) -> Double {
        guard let style = keyword(props, "Border\(side)Style") else { return 0 }
        if style == "NONE" || style == "HIDDEN" { return 0 }
        return px(props, "Border\(side)Width") ?? 3
    }

    /// The used padding of one side.
    static func padding(_ props: [IRProperty], _ side: String) -> Double {
        px(props, "Padding\(side)") ?? 0
    }

    /// Border plus padding of both sides of one axis.
    static func bands(_ props: [IRProperty], _ first: String, _ last: String) -> Double {
        let borders = border(props, first) + border(props, last)
        let paddings = padding(props, first) + padding(props, last)
        return borders + paddings
    }

    /// Does the list use flow-relative longhands (`padding-inline-start`, …)?
    /// Their side depends on the writing mode, which this file does not read.
    static func hasLogical(_ props: [IRProperty]) -> Bool {
        props.contains { p in
            let boxed = p.type.hasPrefix("Padding") || p.type.hasPrefix("Border") || p.type.hasPrefix("Margin")
            return boxed && (p.type.contains("Inline") || p.type.contains("Block"))
        }
    }

    /// Does one `Contain` declaration hold any of `words`?
    private static func contains(_ p: IRProperty, _ words: Set<String>) -> Bool {
        guard case .array(let list) = p.data else { return false }
        return list.contains { v in
            guard case .string(let s) = v else { return false }
            return words.contains(s)
        }
    }

    /// Size containment on both axes (css-contain-2 §3.1).
    static func containsSize(_ p: IRProperty) -> Bool { contains(p, ["SIZE", "STRICT"]) }

    /// The content does not count for the box's width (css-contain-3 §3.2).
    static func containsInlineSize(_ props: [IRProperty]) -> Bool {
        guard let p = props.last(where: { $0.type == "Contain" }) else { return false }
        return containsSize(p) || contains(p, ["INLINE_SIZE"])
    }

    /// `declared` with the UA sheet's declarations under it:
    /// `margin: 0 2px; padding: .35em .75em .625em; border: 2px groove`.
    /// `all` resets them, and a stretched content-box fieldset keeps its
    /// size (the stretch does not subtract the padding it would gain).
    static func withFieldsetDefaults(_ declared: [IRProperty], inherited: [IRProperty] = []) -> [IRProperty] {
        if declared.contains(where: { $0.type == "All" }) { return declared }
        var out = declared
        func add(_ p: IRProperty) {                                              // an author declaration wins
            if !declared.contains(where: { $0.type == p.type }) { out.append(p) }
        }
        add(length("MarginLeft", 2))
        add(length("MarginRight", 2))
        // em of the element's own font size, or the one it inherits.
        let em = px(declared, "FontSize") ?? px(inherited, "FontSize") ?? 16
        let outOfFlow = ["ABSOLUTE", "FIXED"].contains(keyword(declared, "Position") ?? "")
        if !outOfFlow || keyword(declared, "BoxSizing") == "BORDER_BOX" {
            add(length("PaddingTop", 0.35 * em))
            add(length("PaddingRight", 0.75 * em))
            add(length("PaddingBottom", 0.625 * em))
            add(length("PaddingLeft", 0.75 * em))
        }
        for side in sides {
            // Any border longhand of a side came from an author's shorthand: no UA border there.
            if declared.contains(where: { $0.type.hasPrefix("Border\(side)") }) { continue }
            add(length("Border\(side)Width", 2))
            add(IRProperty(type: "Border\(side)Style", data: .string("GROOVE")))
            // `ThreeDFace`, as Chrome resolves it.
            let channel = IRValue.double(239.0 / 255.0)
            let srgb = IRValue.object(["r": channel, "g": channel, "b": channel])
            add(IRProperty(type: "Border\(side)Color", data: .object(["srgb": srgb])))
        }
        return out
    }

    /// The border-box width of a box whose content has fixed widths only, or
    /// nil when it holds text, a widget or a width that layout must find.
    static func staticWidth(_ c: IRComponent) -> Double? {
        let props = c.properties
        let band = bands(props, "Left", "Right")
        if let w = px(props, "Width") {
            return keyword(props, "BoxSizing") == "BORDER_BOX" ? w : w + band
        }
        if containsInlineSize(props) { return band }                             // its content does not count
        guard c.text?.isEmpty != false, c.pseudos == nil, c.meta?.attrs == nil else { return nil }
        var widest = 0.0
        for child in c.children ?? [] {
            guard let w = staticWidth(child) else { return nil }
            let margins = (px(child.properties, "MarginLeft") ?? 0) + (px(child.properties, "MarginRight") ?? 0)
            widest = max(widest, w + margins)
        }
        return widest + band
    }
}

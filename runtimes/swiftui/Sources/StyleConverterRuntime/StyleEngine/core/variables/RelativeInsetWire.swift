//
//  RelativeInsetWire.swift
//  StyleEngine/core/variables — wave 57 (lane L3, unit U1).
//
//  Font-relative insets: `top: 1em`, `left: 2rem`, `inset-block-start: -1em`.
//  The converter keeps them without pixels, because em needs a font size only
//  the runtime knows:
//      { "type": "Top", "data": { "original": { "v": 1.0, "u": "EM" } } }
//  PositionExtractor reads pixels only, so such an inset was read as `auto`
//  and the box stayed at its static position (css-text-decor
//  text-decoration-subelements-002 painted both sentences on one line).
//  The Android twins: DynamicValueResolver (em, rem), GlyphLengthWire (ch, ex).
//

import Foundation

enum RelativeInsetWire {

    /// The four physical and four flow-relative insets (css-position-3 §3).
    static let types: Set<String> = [
        "Top", "Right", "Bottom", "Left",
        "InsetBlockStart", "InsetBlockEnd", "InsetInlineStart", "InsetInlineEnd",
    ]

    /// Pixels for an em, rem, ch or ex inset, or nil for every other value.
    ///
    /// `ownFontSizePx` is the element's OWN computed font size: em on any
    /// property except font-size refers to it (css-values-4 §6.1.1).
    /// `chPx` measures the advance of "0" in the element's font; it is asked
    /// only for a `ch` inset (wave 58, L5 U4; css-writing-modes/
    /// available-size-001). `cap`, `ic` and the like stay unread.
    static func px(type: String, data: IRValue, ownFontSizePx: Double,
                   chPx: () -> Double? = { nil }) -> Double? {
        // Only insets: margins and paddings have their own em readers.
        guard types.contains(type), case .object(let o) = data else { return nil }
        // Pixels already on the wire are authoritative.
        guard o["px"]?.doubleValue == nil else { return nil }
        // The px-less typed length: a number and an uppercase unit.
        guard case .object(let raw)? = o["original"],
              let v = raw["v"]?.doubleValue,
              let unit = raw["u"]?.stringValue?.uppercased() else { return nil }
        switch unit {
        case "EM":  return v * ownFontSizePx
        case "REM": return v * 16.0           // the harness root font size
        // css-values-4 §6.1.1: half an em stands in for an unmeasured glyph.
        case "CH":  return v * (chPx() ?? 0.5 * ownFontSizePx)
        case "EX":  return v * 0.5 * ownFontSizePx
        default:    return nil                // another reader's unit
        }
    }

    /// The `ch` of an element with these merged declarations: the number its
    /// sizes and paddings use (`StyleBuilder.chPx`).
    static func chPx(of properties: [IRProperty], fontSizePx: Double) -> Double? {
        var style = ComponentStyle()
        style.typography = TypographyExtractor.extract(from: properties)
        style.spacing.context.fontSizePx = fontSizePx
        return StyleBuilder.chPx(style, properties)
    }
}

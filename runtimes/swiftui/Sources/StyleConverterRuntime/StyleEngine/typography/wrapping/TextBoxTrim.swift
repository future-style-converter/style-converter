//
//  TextBoxTrim.swift
//  StyleEngine/typography/wrapping — wave 60, round 8.
//
//  `text-box-trim` and `text-box-edge` (css-inline-3 §6.1, §6.2): the box of a text loses the room over its first line and
//  under its last one, down to the named edges of the letters. The letters stay where they are drawn; only the box around
//  them is smaller. Only for a box that holds the text itself.
//
//  Twin: TextBoxTrim.kt on Compose.
//

import SwiftUI
import UIKit

/// Px cut off above the first line and below the last one.
struct TextBoxTrim: Equatable {
    var over: CGFloat, under: CGFloat

    static func of(_ properties: [IRProperty], _ read: TextConfig) -> TextBoxTrim? {
        func word(_ value: IRValue?) -> String { ValueExtractors.normalize(ValueExtractors.extractKeyword(value)) }
        let trim = word(properties.last { $0.type == "TextBoxTrim" }?.data)
        guard ["TRIM_BOTH", "TRIM_START", "TRIM_END"].contains(trim) else { return nil }
        let edge = properties.last { $0.type == "TextBoxEdge" }?.data
        // The face the text is drawn in: `read` knows only those a document brings.
        var text = read
        InstalledNamedFonts.apply(to: &text, properties: properties, enabled: true)
        let size = text.fontSize ?? 16
        let face = NormalLineBox.faceMetrics(fontSizePx: size, design: text.fontDesign, faceName: text.fontFaceName)
        let ascent = face.ascender.rounded(), descent = abs(face.descender).rounded()
        let line = ComponentRenderer.effectiveLineHeight(declared: text.lineHeight, declaredNormal: text.lineHeightIsNormal,
                                                         fontSizePx: size, wptCaptureMode: true) ?? (ascent + descent)
        let base = (line - ascent - descent) / 2 + ascent
        let named = text.fontFaceName.flatMap { UIFont(name: $0, size: size) }
        let top: CGFloat
        switch word(edge?["over"]) {
        // Inter's own heights where no named face is drawn.
        case "CAP": top = (named?.capHeight ?? 0.727 * size).rounded()
        case "EX": top = (named?.xHeight ?? 0.546 * size).rounded()
        default: top = ascent                                 // `text`, `auto`
        }
        let below = word(edge?["under"]) == "ALPHABETIC" ? 0 : descent
        return TextBoxTrim(over: trim == "TRIM_END" ? 0 : base - top, under: trim == "TRIM_START" ? 0 : line - base - below)
    }
}

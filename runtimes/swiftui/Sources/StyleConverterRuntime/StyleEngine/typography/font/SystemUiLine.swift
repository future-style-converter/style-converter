//
//  SystemUiLine.swift
//  StyleEngine/typography/font — wave 59 (lane L5, U1): the face and the line
//  height of `font-family: system-ui`.
//
//  `system-ui` is the system font (css-fonts-4 §2.1.3): SF, here and on the
//  reference machine. The label drew it as the bundled Inter, like every family
//  it has no face for, so the text of css-counter-styles/counter-style-at-rule/
//  disclosure-styles was wider than Chrome's and its rows 20 px instead of 18.
//
//  `line-height: normal` is a metric of that font (css-inline-3 §4.2): Chromium
//  rounds the ascent and the descent to a whole pixel each and adds them. The
//  numbers are constants, so that both natives have the same line.
//
//  WPT capture only: outside it every platform paints Inter, so that the three
//  runtimes agree. Compose twin of the line: typography/SystemUiLine.kt; its
//  system font is Roboto, so it has the line and not the face.
//

import SwiftUI
import UIKit

enum SystemUiLine {

    /// SF's ascent and descent in em, as CoreText reports them at text sizes.
    private static let ascentEm = 0.967
    private static let descentEm = 0.211

    /// The names that mean the system font in the reference browser.
    static let names: Set<String> = ["system-ui", "blinkmacsystemfont"]

    /// WebKit's own name for it. Chromium finds no font of that name and takes
    /// the next one in the list (css-fonts-4 §5.2), so it counts for nothing.
    private static let webkitName = "-apple-system"

    /// Stands for the system font where a style names its face: the font has no
    /// PostScript name that `UIFont(name:size:)` accepts.
    static let faceName = "system-ui"

    /// `UIFont(name:size:)` that also knows the system font.
    static func uiFont(name: String, size: CGFloat) -> UIFont? {
        name == faceName ? UIFont.systemFont(ofSize: size) : UIFont(name: name, size: size)
    }

    /// `Font.custom` that also knows the system font.
    /// With the reader's `textSize` a named face is drawn at exactly `size` (ExactFontSize).
    static func font(name: String, size: CGFloat, textSize: DynamicTypeSize? = nil) -> Font {
        if name == faceName { return .system(size: size) }
        guard let textSize else { return .custom(name, size: size) }
        return .css(name, size: size, textSize: textSize)
    }

    /// Is the system font the FIRST choice of `properties`? Only then is the
    /// line its line: every machine has a system font, so nothing falls through.
    static func isFirstFamily(_ properties: [IRProperty]) -> Bool {
        let list = properties.last { $0.type == "FontFamily" }?.data.arrayValue
        let families = (list ?? []).compactMap { $0.stringValue?.lowercased() }
        guard let first = families.first(where: { $0 != webkitName }) else { return false }
        return names.contains(first)
    }

    /// The length of ascent and descent together, in whole pixels: the `normal`
    /// line, and how far an upright glyph moves a vertical line down
    /// (css-writing-modes-4 §5.1, a font without vertical metrics).
    static func linePx(_ fontSizePx: Double) -> Double {
        let ascent = (ascentEm * fontSizePx).rounded()
        let descent = (descentEm * fontSizePx).rounded()
        return ascent + descent
    }

    /// `properties` with a declared `line-height: normal` as the number it is in
    /// the system font; the same list when that is not what they ask for. A
    /// number, because `normal` is inherited as a keyword and scales with the
    /// size of each descendant.
    static func apply(_ properties: [IRProperty], enabled: Bool) -> [IRProperty] {
        guard enabled,
              let at = properties.lastIndex(where: { $0.type == LineHeightNormal.propertyType }),
              LineHeightNormal.isDeclaredNormal(properties[at].data),
              isFirstFamily(properties) else { return properties }
        let size = properties.last { $0.type == "FontSize" }?.data["px"]?.doubleValue ?? 16
        guard size > 0 else { return properties }
        let ratio = linePx(size) / size
        // The wire form of a unitless line-height.
        let original: IRValue = .object(["type": .string("number"), "value": .double(ratio)])
        let data: IRValue = .object(["multiplier": .double(ratio), "original": original])
        var out = properties
        out[at] = IRProperty(type: LineHeightNormal.propertyType, data: data)
        return out
    }
}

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

    /// `UIFont(name:size:)` that also knows the system font, in `weight` (CSS number).
    static func uiFont(name: String, size: CGFloat, weight: Int? = nil, otherLetters: String? = nil) -> UIFont? {
        name == faceName ? with(otherLetters, system(size: size, weight: weight)) : UIFont(name: name, size: size)
    }

    /// Wave 60: the system font with `font-optical-sizing: auto`, the initial value
    /// (css-fonts-4 §8.1). UIKit's own system font keeps the spacing of its text
    /// styles: below 20px every letter stands 0.3px further from the next than in
    /// the reference, and lines broke a word too early.
    private static func system(size: CGFloat, weight: Int?) -> UIFont {
        opticallySized(UIFont.systemFont(ofSize: size, weight: uiWeight(weight)), axis: weight)
    }

    /// Wave 60: the system font has no Hebrew and no Arabic letters. A browser takes them from the next family of the
    /// list that has them (css-fonts-4 §5.3); CoreText took its own choice, wider ones, and lines broke a word early.
    private static func with(_ face: String?, _ font: UIFont) -> UIFont {
        guard let face else { return font }
        let next = CTFontDescriptorCreateWithNameAndSize(face as CFString, font.pointSize)
        let listed = CTFontDescriptorCreateCopyWithAttributes(
            CTFontCopyFontDescriptor(font as CTFont), [kCTFontCascadeListAttribute: [next]] as CFDictionary)
        return CTFontCreateWithFontDescriptor(listed, font.pointSize, nil) as UIFont
    }

    /// The italic face as it is drawn; the change of face loses the optical size.
    static func italic(_ font: UIFont) -> UIFont? {
        font.fontDescriptor.withSymbolicTraits(font.fontDescriptor.symbolicTraits.union(.traitItalic))
            .map { opticallySized(UIFont(descriptor: $0, size: font.pointSize)) }
    }

    /// `axis`: the weight as CSS names it. UIKit's own medium is 510 and its semibold 590 on the axis of the font; a
    /// browser puts the number itself there (css-fonts-4 §2.2), and a button full to its last pixel lost a word.
    private static func opticallySized(_ font: UIFont, axis: Int? = nil) -> UIFont {
        var wanted: [CFString: Any] = [kCTFontOpticalSizeAttribute: "auto"]
        if let axis, axis == 500 || axis == 600 { wanted[kCTFontVariationAttribute] = [weightAxis: axis] }
        let sized = CTFontDescriptorCreateCopyWithAttributes(
            CTFontCopyFontDescriptor(font as CTFont), wanted as CFDictionary)
        return CTFontCreateWithFontDescriptor(sized, font.pointSize, nil) as UIFont
    }

    /// `wght` as the number of the axis.
    private static let weightAxis = 0x7767_6874

    private static func uiWeight(_ css: Int?) -> UIFont.Weight {
        switch css ?? 400 {
        case ..<150: return .ultraLight
        case ..<250: return .thin
        case ..<350: return .light
        case ..<450: return .regular
        case ..<550: return .medium
        case ..<650: return .semibold
        case ..<750: return .bold
        case ..<850: return .heavy
        default: return .black
        }
    }

    /// Wave 60: `measure` for the question whether a line fits. SF moves its letters by a tracking value for each size.
    /// At whole sizes Chrome and CoreText have the same line to a hundredth of a pixel; at a size between two of them
    /// (15.2px) Chrome's line is up to half a font unit (1/2048 em) a letter narrower.
    static func fitting(_ measure: @escaping (String) -> CGFloat, face: String?, size: CGFloat?) -> (String) -> CGFloat {
        let size = size ?? 16
        guard face == faceName, size != size.rounded() else { return measure }
        let half = size / 2048 / 2
        return { measure($0) - half * CGFloat($0.utf16.count) }
    }

    /// `Font.custom` that also knows the system font.
    /// With the reader's `textSize` a named face is drawn at exactly `size` (ExactFontSize).
    static func font(name: String, size: CGFloat, textSize: DynamicTypeSize? = nil, weight: Int? = nil, otherLetters: String? = nil) -> Font {
        if name == faceName { return Font(with(otherLetters, system(size: size, weight: weight)) as CTFont) }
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

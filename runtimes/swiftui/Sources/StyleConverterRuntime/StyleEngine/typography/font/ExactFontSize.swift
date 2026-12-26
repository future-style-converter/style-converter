//
//  ExactFontSize.swift
//  StyleEngine/typography/font — wave 59 (lane L7, U10).
//
//  `Font.custom(_:size:)` follows Dynamic Type, and its scaling rounds to a whole
//  pixel even at the default text size, where the factor is 1: an <h3> of 18.72 px was
//  drawn with 19, five pixels too wide and with lines a pixel too far apart
//  (css-text-decor/text-decoration-color). CSS sizes keep their fraction
//  (css-fonts-4 §2.5), and the runtime measures lines with the exact size.
//

import SwiftUI

extension Font {
    /// The face `name` at exactly `size` px. A reader who set another text size
    /// than the default still gets the scaled one.
    static func css(_ name: String, size: CGFloat, textSize: DynamicTypeSize) -> Font {
        textSize == .large ? .custom(name, fixedSize: size) : .custom(name, size: size)
    }
}

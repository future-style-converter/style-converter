//
//  HangingSpaces.swift
//  StyleEngine/typography/wrapping — wave 58 lane L27.
//
//  Spaces at the end of a line hang: they take no part in the question whether
//  the line fits (css-text-3 §4.1.3, "other space separators"). U+0020 never
//  reaches a line end here (the fold splits on it), but the typographic spaces
//  do. Measured with them, the last word of WPT css-text-decor/
//  text-decoration-skip-spaces-001 was too wide by its trailing spaces and its
//  ogham space mark, the one space that has ink, moved down a line.
//

import Foundation

enum HangingSpaces {

    /// css-text-3 "other space separators": category Zs without U+0020 and the
    /// no-break spaces.
    static func isOtherSpace(_ s: Unicode.Scalar) -> Bool {
        switch s.value {
        case 0x1680, 0x2000...0x2006, 0x2008...0x200A, 0x205F, 0x3000: return true
        default: return false
        }
    }

    /// Does the string hold one at all? Almost none does.
    static func present(in text: String) -> Bool {
        text.unicodeScalars.contains(where: isOtherSpace)
    }

    /// The part of `line` that has to fit.
    static func fitting(_ line: String) -> String {
        trimmed(line) { hangs($0) }
    }

    /// `line` as it can be handed to TextKit, which would wrap an over-wide
    /// line again: without the inkless spaces at its end. The ogham mark stays.
    static func drawn(_ line: String) -> String {
        trimmed(line) { hangs($0) && $0.value != 0x1680 }
    }

    private static func trimmed(_ line: String, _ drop: (Unicode.Scalar) -> Bool) -> String {
        // The common case first: nothing at the end hangs.
        guard let last = line.unicodeScalars.last, drop(last) else { return line }
        var scalars = Array(line.unicodeScalars)
        while let s = scalars.last, drop(s) { scalars.removeLast() }
        return String(String.UnicodeScalarView(scalars))
    }

    /// U+2007 is no break point, but between hanging spaces it hangs with them.
    private static func hangs(_ s: Unicode.Scalar) -> Bool {
        isOtherSpace(s) || s.value == 0x2007
    }
}

//
//  LineBaseDirection.swift
//  StyleEngine/typography/line — wave 60 (time-ranges-run-the-other-way-round).
//
//  `10:00–13:00` in a right-to-left table cell: a browser takes the direction of the paragraph
//  from `direction` (css-writing-modes-4 §2.4.1), so the two times stand from right to left.
//  SwiftUI asks the first letter with a direction (UAX 9 P2, P3), and a time has none: the
//  range ran from left to right, and the full stop of a line that begins with a Latin word stood
//  at the wrong end. A mark without a glyph in front of such a line says its direction.
//

import Foundation

enum LineBaseDirection {

    private static let rightMark: Character = "\u{200F}", leftMark: Character = "\u{200E}"

    /// The lines of `text` whose letters would choose another direction: where they begin, and the mark they need.
    static func marks(_ text: String, rightToLeft: Bool) -> [Int: Character] {
        // The usual text: no right-to-left letter in a left-to-right box.
        guard rightToLeft || MemberBidi.hasRightToLeft(text) else { return [:] }
        var out: [Int: Character] = [:]
        var start = 0
        for line in text.split(separator: "\n", omittingEmptySubsequences: false) {
            let first = firstStrong(line)
            if rightToLeft, first != true, line.contains(where: { !$0.isWhitespace }) { out[start] = rightMark }
            if !rightToLeft, first == true { out[start] = leftMark }
            start += line.count + 1
        }
        return out
    }

    /// `piece`, which begins at `start` of that text, with the marks.
    static func marked(_ piece: String, from start: Int, _ marks: [Int: Character]) -> String {
        guard !marks.isEmpty else { return piece }
        var out = ""
        for (i, letter) in piece.enumerated() {
            if let mark = marks[start + i] { out.append(mark) }
            out.append(letter)
        }
        return out
    }

    /// Is the first letter with a direction a right-to-left one? nil: there is none.
    static func firstStrong(_ text: Substring) -> Bool? {
        for scalar in text.unicodeScalars {
            // The far right-to-left planes; the other letters and the pictures up there are not.
            let far = scalar.value >= 0x10000
            let isRight = far ? (0x10800...0x10FFF).contains(scalar.value) || (0x1E800...0x1EFFF).contains(scalar.value)
                              : MemberBidi.hasRightToLeft(String(scalar))
            if isRight { return scalar.value != 0x200E }
            if scalar.properties.isAlphabetic { return false }
        }
        return nil
    }
}

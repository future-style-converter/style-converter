//
//  RelativeMember.swift
//  StyleEngine/typography/inline — wave 60 (a-span-raised-with-relative-is-not-raised).
//
//  CSS 2.1 §9.4.3: `position: relative; top: -3px` draws a box away from its place and
//  leaves the line as it was. A text run can be raised, but then its line grows
//  (§10.8.1 counts a `vertical-align`, not an offset). A short inline element that moves
//  therefore stands on the line as one box (LineAtom), whose offset is its own affair.
//  A long one stays text and keeps its place: as one box its lines could not break.
//

import Foundation

enum RelativeMember {

    /// More letters than this may have to break.
    static let longest = 40

    static func moves(_ box: IRComponent) -> Bool {
        let position = box.properties.last { $0.type == "Position" }?.data
        guard ValueExtractors.normalize(ValueExtractors.extractKeyword(position)) == "RELATIVE", letters(box) <= longest else { return false }
        return box.properties.contains {
            ["Top", "Right", "Bottom", "Left"].contains($0.type) && (ValueExtractors.extractPx($0.data) ?? 0) != 0
        }
    }

    private static func letters(_ box: IRComponent) -> Int {
        max(box.text?.count ?? 0, (box.children ?? []).reduce(0) { $0 + letters($1) })
    }
}
